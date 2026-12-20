@file:OptIn(ExperimentalSerializationApi::class)

package org.simplepoint.mobile.feature.invoice

import io.ktor.http.encodeURLPathPart
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNames
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.put
import org.simplepoint.mobile.core.auth.TenantWorkspaceContext
import org.simplepoint.mobile.core.network.MobileErrorContext
import org.simplepoint.mobile.core.network.SimplePointHttpClient
import org.simplepoint.mobile.core.server.MobileDiscoveryDocument
import org.simplepoint.mobile.form.FormComponentDefinition
import kotlin.math.abs
import kotlin.math.roundToLong

// ---------------------------------------------------------------------------
// Flexible JSON Serializers & Envelope Unwrapping
// ---------------------------------------------------------------------------

/** Pure-KMP deterministic 2-decimal money formatting without JVM String.format or IEEE drift. */
object InvoiceMoneyFormatter {
    fun format(amount: Double): String {
        if (!amount.isFinite()) return "0.00"
        val cents = (amount * 100.0).roundToLong()
        val negative = cents < 0L
        val absCents = abs(cents)
        val whole = absCents / 100L
        val frac = absCents % 100L
        val fracStr = if (frac < 10L) "0$frac" else "$frac"
        return if (negative) "-$whole.$fracStr" else "$whole.$fracStr"
    }

    fun formatCurrency(amount: Double): String = "¥${format(amount)}"

    fun normalizeDecimalString(raw: String?): String {
        val parsed = raw?.trim()?.toDoubleOrNull()
        return if (parsed != null && parsed.isFinite()) format(parsed) else "0.00"
    }
}

/** Accepts JSON numbers (`1060.00`), numeric strings (`"1060.00"`), or `null` -> `0.0`. */
object FlexibleDoubleSerializer : KSerializer<Double> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleDouble", PrimitiveKind.DOUBLE)

    override fun serialize(encoder: Encoder, value: Double) {
        encoder.encodeDouble(value)
    }

    override fun deserialize(decoder: Decoder): Double {
        val jsonDecoder = decoder as? JsonDecoder ?: return decoder.decodeDouble()
        val element = jsonDecoder.decodeJsonElement()
        val primitive = element as? JsonPrimitive ?: return 0.0
        if (primitive is JsonNull) return 0.0
        return primitive.doubleOrNull ?: primitive.contentOrNull?.trim()?.toDoubleOrNull() ?: 0.0
    }
}

/** Accepts nullable JSON numbers or numeric strings. */
object FlexibleNullableDoubleSerializer : KSerializer<Double?> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleNullableDouble", PrimitiveKind.DOUBLE)

    override fun serialize(encoder: Encoder, value: Double?) {
        if (value == null) encoder.encodeNull() else encoder.encodeDouble(value)
    }

    override fun deserialize(decoder: Decoder): Double? {
        val jsonDecoder = decoder as? JsonDecoder
            ?: return if (decoder.decodeNotNullMark()) decoder.decodeDouble() else decoder.decodeNull()
        val element = jsonDecoder.decodeJsonElement()
        if (element is JsonNull) return null
        val primitive = element as? JsonPrimitive ?: return null
        return primitive.doubleOrNull ?: primitive.contentOrNull?.trim()?.toDoubleOrNull()
    }
}

/** Decodes either JSON strings (`"636.00"`) or JSON numbers (`636.00`) into clean decimal strings. */
object FlexibleMoneyStringSerializer : KSerializer<String> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleMoneyString", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: String) {
        encoder.encodeString(value)
    }

    override fun deserialize(decoder: Decoder): String {
        val jsonDecoder = decoder as? JsonDecoder ?: return decoder.decodeString()
        val element = jsonDecoder.decodeJsonElement()
        val primitive = element as? JsonPrimitive ?: return "0.00"
        if (primitive is JsonNull) return "0.00"
        val text = primitive.contentOrNull?.trim().orEmpty()
        if (text.isEmpty()) return "0.00"
        val num = text.toDoubleOrNull()
        return if (num != null && !text.contains('.') && !primitive.isString) {
            InvoiceMoneyFormatter.format(num)
        } else if (num != null && !primitive.isString) {
            InvoiceMoneyFormatter.format(num)
        } else {
            text
        }
    }
}

/** Transparently decodes both direct backend payloads and `{ "data": <payload> }` envelopes. */
internal class UnwrappingEnvelopeSerializer<T>(
    private val delegate: KSerializer<T>
) : KSerializer<T> {
    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun serialize(encoder: Encoder, value: T) {
        delegate.serialize(encoder, value)
    }

    override fun deserialize(decoder: Decoder): T {
        val jsonDecoder = decoder as? JsonDecoder ?: return delegate.deserialize(decoder)
        val element = jsonDecoder.decodeJsonElement()
        val target = if (element is JsonObject && element.containsKey("data")) {
            val dataEl = element["data"]
            val looksLikeEnvelope = element.containsKey("code") ||
                element.containsKey("success") ||
                element.containsKey("message") ||
                element.size == 1
            if (looksLikeEnvelope && dataEl != null && dataEl !is JsonNull) dataEl else element
        } else {
            element
        }
        return jsonDecoder.json.decodeFromJsonElement(delegate, target)
    }
}

// ---------------------------------------------------------------------------
// Domain Enums (1:1 with backend `InvoiceModels`)
// ---------------------------------------------------------------------------

@Serializable
enum class InvoiceWalletScope {
    MINE,
    SHARED,
    POOL,
    ALL
}

@Serializable
enum class InvoiceCategory {
    DIGITAL_VAT_SPECIAL,
    DIGITAL_VAT_NORMAL,
    TRAD_VAT_SPECIAL,
    TRAD_VAT_NORMAL,
    RAIL,
    AIR,
    TOLL,
    QUOTA,
    FISCAL,
    OTHER;

    fun displayLabel(locale: String = "zh-CN"): String {
        val isEn = locale.startsWith("en", ignoreCase = true)
        val isJa = locale.startsWith("ja", ignoreCase = true)
        return when {
            isEn -> when (this) {
                DIGITAL_VAT_SPECIAL -> "Digital VAT Special"
                DIGITAL_VAT_NORMAL -> "Digital VAT Normal"
                TRAD_VAT_SPECIAL -> "VAT Special"
                TRAD_VAT_NORMAL -> "VAT Normal"
                RAIL -> "Rail Ticket"
                AIR -> "Air Itinerary"
                TOLL -> "Toll Receipt"
                QUOTA -> "Quota Invoice"
                FISCAL -> "Fiscal Receipt"
                OTHER -> "Invoice"
            }
            isJa -> when (this) {
                DIGITAL_VAT_SPECIAL -> "電子増値税専用"
                DIGITAL_VAT_NORMAL -> "電子増値税普通"
                TRAD_VAT_SPECIAL -> "増値税専用"
                TRAD_VAT_NORMAL -> "増値税普通"
                RAIL -> "鉄道乗車券"
                AIR -> "航空行程票"
                TOLL -> "高速通行料"
                QUOTA -> "定額領収書"
                FISCAL -> "財政領収書"
                OTHER -> "証憑"
            }
            else -> when (this) {
                DIGITAL_VAT_SPECIAL -> "数电专票"
                DIGITAL_VAT_NORMAL -> "数电普票"
                TRAD_VAT_SPECIAL -> "增值税专票"
                TRAD_VAT_NORMAL -> "增值税普票"
                RAIL -> "铁路电子客票"
                AIR -> "航空行程单"
                TOLL -> "通行费发票"
                QUOTA -> "定额发票"
                FISCAL -> "财政票据"
                OTHER -> "其他发票"
            }
        }
    }

    companion object {
        fun fromRaw(raw: String?): InvoiceCategory =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: OTHER
    }
}

@Serializable
enum class InvoiceUsageStatus {
    UNUSED,
    PARTIALLY_USED,
    FULLY_USED
}

@Serializable
enum class InvoiceVerifyStatus {
    UNVERIFIED,
    VERIFIED,
    SANDBOX_VERIFIED,
    FAILED,
    VOIDED,
    RED_FLUSHED,
    PARTIAL_RED_FLUSHED,
    ABNORMAL
}

@Serializable
enum class OwnershipScope {
    PRIVATE,
    SHARED,
    ENTERPRISE_POOL
}

@Serializable
enum class SplitMode {
    FULL,
    BY_LINE,
    BY_AMOUNT
}

@Serializable
enum class AllocationStatus {
    RESERVED,
    CONSUMED,
    RELEASED,
    RISK_FLAGGED
}

@Serializable
enum class BudgetBasis {
    GROSS,
    EXCL_DEDUCTIBLE_TAX
}

@Serializable
enum class ShareTargetType {
    USER,
    DEPARTMENT,
    TENANT_POOL
}

@Serializable
enum class ExtractionConfidence {
    EXACT,
    HIGH,
    MEDIUM,
    LOW,
    MANUAL
}

// ---------------------------------------------------------------------------
// Transport DTOs (1:1 with backend `InvoiceModels`)
// ---------------------------------------------------------------------------

@Serializable
data class InvoiceComplianceItem(
    val ruleCode: String = "",
    val level: String = "PASS",
    val messageKey: String? = null,
    val message: String = "",
    val suggestion: String? = null
)

@Serializable
data class InvoiceComplianceReport(
    val overallLevel: String = "PASS",
    val items: List<InvoiceComplianceItem> = emptyList()
)

@Serializable
data class InvoiceLineItem(
    val id: String,
    val invoiceId: String = "",
    val lineNo: Int = 1,
    val goodsName: String = "",
    val specification: String? = null,
    val unit: String? = null,
    @Serializable(with = FlexibleNullableDoubleSerializer::class)
    val quantity: Double? = null,
    @Serializable(with = FlexibleNullableDoubleSerializer::class)
    val unitPrice: Double? = null,
    val taxClassCode: String? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val taxRate: Double = 0.0,
    val deductibleDefault: Boolean = false,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val lineNet: Double = 0.0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val lineTax: Double = 0.0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val lineGross: Double = 0.0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val reservedGross: Double = 0.0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val consumedGross: Double = 0.0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val availableGross: Double = 0.0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val availableNet: Double = 0.0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val availableTax: Double = 0.0
)

@Serializable
data class InvoiceItemView(
    val id: String,
    val tenantId: String = "",
    val dedupKey: String = "",
    val invoiceCategory: InvoiceCategory = InvoiceCategory.OTHER,
    val invoiceNo: String = "",
    val invoiceCode: String? = null,
    val checkCode: String? = null,
    val issueDate: String? = null,
    val buyerName: String? = null,
    val buyerTaxNo: String? = null,
    val sellerName: String? = null,
    val sellerTaxNo: String? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val totalAmount: Double = 0.0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val amountExclTax: Double = 0.0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val taxAmount: Double = 0.0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val reservedGross: Double = 0.0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val consumedGross: Double = 0.0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val reservedNet: Double = 0.0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val consumedNet: Double = 0.0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val reservedTax: Double = 0.0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val consumedTax: Double = 0.0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val availableGross: Double = 0.0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val availableNet: Double = 0.0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val availableTax: Double = 0.0,
    val usageStatus: InvoiceUsageStatus = InvoiceUsageStatus.UNUSED,
    val verifyStatus: InvoiceVerifyStatus = InvoiceVerifyStatus.UNVERIFIED,
    val lastVerifiedAt: String? = null,
    val ownershipScope: OwnershipScope = OwnershipScope.PRIVATE,
    val ownerUserId: String? = null,
    val storageObjectId: String? = null,
    val fileName: String? = null,
    val fileSha256: String? = null,
    val extractionConfidence: ExtractionConfidence = ExtractionConfidence.MANUAL,
    val extractionSource: String? = null,
    val remark: String? = null,
    val lines: List<InvoiceLineItem> = emptyList(),
    val complianceReport: InvoiceComplianceReport? = null,
    val activeShareCount: Int = 0,
    val activeAllocationCount: Int = 0,
    val canEdit: Boolean = false,
    val canShare: Boolean = false,
    val createdAt: String? = null,
    val updatedAt: String? = null,
    val version: Long? = null
) {
    val usedGross: Double get() = (totalAmount - availableGross).coerceAtLeast(0.0)

    val remainingFraction: Float
        get() = if (totalAmount > 0.0) {
            (availableGross / totalAmount).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        }

    val isVerifiedOk: Boolean
        get() = verifyStatus == InvoiceVerifyStatus.VERIFIED ||
            verifyStatus == InvoiceVerifyStatus.SANDBOX_VERIFIED

    val isRiskyVerifyStatus: Boolean
        get() = verifyStatus == InvoiceVerifyStatus.VOIDED ||
            verifyStatus == InvoiceVerifyStatus.RED_FLUSHED ||
            verifyStatus == InvoiceVerifyStatus.PARTIAL_RED_FLUSHED ||
            verifyStatus == InvoiceVerifyStatus.FAILED ||
            verifyStatus == InvoiceVerifyStatus.ABNORMAL

    val buyerCheckLevel: String
        get() = complianceReport?.items
            ?.firstOrNull { it.ruleCode.contains("BUYER", ignoreCase = true) }
            ?.level
            ?.uppercase()
            ?: "PASS"

    val hasAvailableQuota: Boolean get() = availableGross > 0.0001 && !isRiskyVerifyStatus
}

@Serializable
data class InvoiceWalletPageView(
    val content: List<InvoiceItemView> = emptyList(),
    @JsonNames("number")
    val page: Int = 0,
    val size: Int = InvoiceStore.DEFAULT_PAGE_SIZE,
    val totalElements: Long = 0L,
    val totalPages: Int = 0
)

@Serializable
data class InvoiceSummaryView(
    val totalOwnCount: Long = 0L,
    val unusedCount: Long = 0L,
    val partiallyUsedCount: Long = 0L,
    val fullyUsedCount: Long = 0L,
    @JsonNames("totalAvailableGross")
    @Serializable(with = FlexibleDoubleSerializer::class)
    val ownAvailableGross: Double = 0.0,
    val sharedWithMeCount: Long = 0L,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val sharedAvailableGross: Double = 0.0,
    val enterprisePoolCount: Long = 0L,
    @JsonNames("openRiskCount")
    val openRiskAlertCount: Long = 0L
) {
    val availableCount: Long get() = unusedCount + partiallyUsedCount
    val totalAvailableGross: Double get() = ownAvailableGross
    val openRiskCount: Long get() = openRiskAlertCount
}

@Serializable
data class ParsedInvoiceDraftView(
    val invoiceCategory: InvoiceCategory = InvoiceCategory.OTHER,
    val invoiceNo: String? = null,
    val invoiceCode: String? = null,
    val checkCode: String? = null,
    val issueDate: String? = null,
    val buyerName: String? = null,
    val buyerTaxNo: String? = null,
    val sellerName: String? = null,
    val sellerTaxNo: String? = null,
    @Serializable(with = FlexibleNullableDoubleSerializer::class)
    val totalAmount: Double? = null,
    @Serializable(with = FlexibleNullableDoubleSerializer::class)
    val amountExclTax: Double? = null,
    @Serializable(with = FlexibleNullableDoubleSerializer::class)
    val taxAmount: Double? = null,
    val confidence: ExtractionConfidence = ExtractionConfidence.LOW,
    val source: String? = null,
    val remark: String? = null,
    val warnings: List<String> = emptyList()
)

@Serializable
data class InvoiceUploadParseResult(
    val duplicateReusable: Boolean = false,
    val existingInvoiceId: String? = null,
    @Serializable(with = FlexibleNullableDoubleSerializer::class)
    val existingAvailableGross: Double? = null,
    val existingInvoice: InvoiceItemView? = null,
    @JsonNames("invoices")
    val savedInvoices: List<InvoiceItemView> = emptyList(),
    val drafts: List<ParsedInvoiceDraftView> = emptyList(),
    val fileSha256: String? = null,
    val storageObjectId: String? = null,
    val fileName: String? = null,
    val warnings: List<String> = emptyList()
) {
    val invoices: List<InvoiceItemView> get() = savedInvoices
}

@Serializable
data class CreateManualInvoiceCommand(
    val invoiceCategory: InvoiceCategory = InvoiceCategory.DIGITAL_VAT_NORMAL,
    val invoiceNo: String,
    val invoiceCode: String? = null,
    val checkCode: String? = null,
    val issueDate: String? = null,
    val buyerName: String? = null,
    val buyerTaxNo: String? = null,
    val sellerName: String? = null,
    val sellerTaxNo: String? = null,
    val totalAmount: Double,
    val amountExclTax: Double? = null,
    val taxAmount: Double? = null,
    val ownershipScope: OwnershipScope = OwnershipScope.PRIVATE,
    val remark: String? = null,
    val autoVerify: Boolean = true
)

@Serializable
data class VerifyInvoiceCommand(
    val stage: String = "MANUAL",
    val providerCode: String? = null
)

@Serializable
data class InvoiceVerificationItem(
    val id: String = "",
    val invoiceId: String = "",
    val verifyStage: String = "MANUAL",
    val providerId: String? = null,
    val providerCode: String? = null,
    val providerType: String? = null,
    val verifyStatus: InvoiceVerifyStatus = InvoiceVerifyStatus.UNVERIFIED,
    val providerStatus: String? = null,
    val sandbox: Boolean = false,
    val message: String? = null,
    val verifiedBy: String? = null,
    val verifiedAt: String? = null
)

@Serializable
data class InvoiceShareGrantItem(
    val id: String,
    val invoiceId: String = "",
    val grantTargetType: ShareTargetType = ShareTargetType.USER,
    val grantTargetId: String? = null,
    val grantTargetName: String? = null,
    @Serializable(with = FlexibleNullableDoubleSerializer::class)
    val maxShareGross: Double? = null,
    val grantStatus: String = "ACTIVE",
    val grantedBy: String? = null,
    val grantedAt: String? = null,
    val revokedBy: String? = null,
    val revokedAt: String? = null
) {
    val isActive: Boolean get() = grantStatus.equals("ACTIVE", ignoreCase = true)
}

@Serializable
data class CreateInvoiceShareCommand(
    val grantTargetType: ShareTargetType,
    val grantTargetId: String? = null,
    val grantTargetName: String? = null,
    val maxShareGross: Double? = null
)

@Serializable
data class InvoiceAllocationPreviewItem(
    val invoiceId: String,
    val invoiceLineId: String? = null,
    val splitMode: SplitMode = SplitMode.FULL,
    val requestedGross: Double? = null,
    val taxDeductibleOverride: Boolean? = null,
    val expenseSubjectCode: String? = null,
    val budgetLedgerId: String? = null
)

@Serializable
data class InvoiceAllocationPreviewRequest(
    val budgetBasisOverride: BudgetBasis? = null,
    val requireVerifiedOverride: String? = null,
    val items: List<InvoiceAllocationPreviewItem> = emptyList()
)

@Serializable
data class InvoiceAllocationCalculationItem(
    val invoiceId: String,
    val invoiceLineId: String? = null,
    val splitMode: SplitMode = SplitMode.FULL,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val allocatedGross: Double = 0.0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val allocatedNet: Double = 0.0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val allocatedTax: Double = 0.0,
    val taxDeductible: Boolean = false,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val deductibleTaxAmount: Double = 0.0,
    val budgetBasis: BudgetBasis = BudgetBasis.GROSS,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val expenseBookAmount: Double = 0.0,
    val tailAdjusted: Boolean = false
)

@Serializable
data class InvoiceAllocationPreviewResponse(
    val items: List<InvoiceAllocationCalculationItem> = emptyList(),
    @Serializable(with = FlexibleDoubleSerializer::class)
    val grossTotal: Double = 0.0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val netTotal: Double = 0.0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val taxTotal: Double = 0.0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val deductibleTaxTotal: Double = 0.0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val expenseBookTotal: Double = 0.0,
    val complianceReport: InvoiceComplianceReport? = null,
    val blocked: Boolean = false
)

@Serializable
data class InvoiceAllocationLedgerItem(
    val id: String,
    val tenantId: String = "",
    val invoiceId: String = "",
    val invoiceLineId: String? = null,
    val idempotencyKey: String? = null,
    val splitMode: SplitMode = SplitMode.FULL,
    val sourceAppId: String? = null,
    val sourceFormId: String? = null,
    val sourceRecordId: String? = null,
    val sourceDetailRowId: String? = null,
    val workflowInstanceId: String? = null,
    val claimantUserId: String? = null,
    val expenseSubjectCode: String? = null,
    val budgetLedgerId: String? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val allocatedGross: Double = 0.0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val allocatedNet: Double = 0.0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val allocatedTax: Double = 0.0,
    val taxDeductible: Boolean = false,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val deductibleTaxAmount: Double = 0.0,
    val budgetBasis: BudgetBasis = BudgetBasis.GROSS,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val expenseBookAmount: Double = 0.0,
    val allocationStatus: AllocationStatus = AllocationStatus.RESERVED,
    val reason: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null
)

@Serializable
data class InvoiceAllocationEventItem(
    val id: String,
    val allocationId: String = "",
    val invoiceId: String = "",
    val eventType: String = "",
    val actorUserId: String? = null,
    val sourceRecordId: String? = null,
    val workflowInstanceId: String? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val deltaGross: Double = 0.0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val deltaNet: Double = 0.0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val deltaTax: Double = 0.0,
    val beforeStatus: String? = null,
    val afterStatus: String? = null,
    val reason: String? = null,
    val createdAt: String? = null
)

@Serializable
data class InvoiceTraceabilityItem(
    val invoice: InvoiceItemView? = null,
    val allocations: List<InvoiceAllocationLedgerItem> = emptyList(),
    val events: List<InvoiceAllocationEventItem> = emptyList(),
    @Serializable(with = FlexibleDoubleSerializer::class)
    val reservedTotal: Double = 0.0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val consumedTotal: Double = 0.0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val releasedTotal: Double = 0.0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val availableTotal: Double = 0.0,
    val balanced: Boolean = true,
    val balanceSummary: String = ""
)

// ---------------------------------------------------------------------------
// Canonical `field.invoice@1` Form Value Contract & Codec
// ---------------------------------------------------------------------------

@Serializable
data class InvoiceFieldAllocationSnapshot(
    val invoiceNo: String? = null,
    val invoiceCategory: String? = null,
    val sellerName: String? = null,
    val issueDate: String? = null,
    val goodsSummary: String? = null,
    val verifyStatus: String? = null,
    @Serializable(with = FlexibleMoneyStringSerializer::class)
    val totalAmount: String = "0.00",
    val sharedMultiClaim: Boolean = false
)

@Serializable
data class InvoiceFieldAllocationEntry(
    val allocationId: String? = null,
    val invoiceId: String,
    val invoiceLineId: String? = null,
    val splitMode: String = "FULL",
    @Serializable(with = FlexibleMoneyStringSerializer::class)
    val allocatedGross: String = "0.00",
    @Serializable(with = FlexibleMoneyStringSerializer::class)
    val allocatedNet: String = "0.00",
    @Serializable(with = FlexibleMoneyStringSerializer::class)
    val allocatedTax: String = "0.00",
    val taxDeductible: Boolean = false,
    @Serializable(with = FlexibleMoneyStringSerializer::class)
    val deductibleTaxAmount: String = "0.00",
    val budgetBasis: String = "GROSS",
    @Serializable(with = FlexibleMoneyStringSerializer::class)
    val expenseBookAmount: String = "0.00",
    val snapshot: InvoiceFieldAllocationSnapshot? = null
)

@Serializable
data class InvoiceFieldTotals(
    val count: Int = 0,
    @Serializable(with = FlexibleMoneyStringSerializer::class)
    val grossTotal: String = "0.00",
    @Serializable(with = FlexibleMoneyStringSerializer::class)
    val netTotal: String = "0.00",
    @Serializable(with = FlexibleMoneyStringSerializer::class)
    val taxTotal: String = "0.00",
    @Serializable(with = FlexibleMoneyStringSerializer::class)
    val deductibleTaxTotal: String = "0.00",
    @Serializable(with = FlexibleMoneyStringSerializer::class)
    val expenseBookTotal: String = "0.00"
)

@Serializable
data class InvoiceFieldSelectionPayload(
    val schemaVersion: Int = 1,
    val allocations: List<InvoiceFieldAllocationEntry> = emptyList(),
    val totals: InvoiceFieldTotals = InvoiceFieldTotals(),
    val fallbackSummary: String? = null
)

/** Parsed component properties from a `field.invoice@1` designer definition. */
data class InvoiceComponentConfig(
    val allowPartialSplit: Boolean = true,
    val allowMultiple: Boolean = true,
    val allowCrossUserShared: Boolean = true,
    val budgetBasisOverride: BudgetBasis? = null,
    val requireVerifiedOverride: String? = null,
    val grossTargetFieldId: String? = null,
    val expenseBookTargetFieldId: String? = null,
    val deductibleTaxTargetFieldId: String? = null
)

/** Codec & human-readable formatter for `field.invoice@1` stored JSON values. */
object InvoiceFieldValueCodec {
    private val lenientJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        coerceInputValues = true
    }

    /** Returns true when a raw JSON element looks like a `field.invoice@1` payload object or JSON string. */
    fun looksLikeInvoiceFieldJson(raw: JsonElement?): Boolean {
        if (raw == null || raw is JsonNull) return false
        val obj = when (raw) {
            is JsonObject -> raw
            is JsonPrimitive -> {
                val txt = raw.contentOrNull?.trim().orEmpty()
                if (!txt.startsWith("{") || !txt.contains("allocations")) return false
                runCatching { lenientJson.parseToJsonElement(txt) as? JsonObject }.getOrNull()
            }
            else -> null
        } ?: return false
        return obj.containsKey("allocations") && (obj.containsKey("totals") || obj.containsKey("schemaVersion"))
    }

    fun parse(raw: JsonElement?): InvoiceFieldSelectionPayload? {
        if (raw == null || raw is JsonNull) return null
        return when (raw) {
            is JsonObject -> runCatching {
                lenientJson.decodeFromJsonElement(InvoiceFieldSelectionPayload.serializer(), raw)
            }.getOrNull()
            is JsonPrimitive -> {
                val txt = raw.contentOrNull?.trim().orEmpty()
                if (txt.isEmpty() || txt == "***" || !txt.startsWith("{")) return null
                runCatching {
                    lenientJson.decodeFromString(InvoiceFieldSelectionPayload.serializer(), txt)
                }.getOrNull()
            }
            else -> null
        }
    }

    /** Encodes canonical `field.invoice@1` JSON object matching backend `InvoiceViewMapper.buildFieldInvoiceSnapshot`. */
    fun encode(payload: InvoiceFieldSelectionPayload): JsonObject = buildJsonObject {
        put("schemaVersion", payload.schemaVersion)
        put("allocations", buildJsonArray {
            payload.allocations.forEach { alloc ->
                add(buildJsonObject {
                    alloc.allocationId?.let { put("allocationId", it) }
                    put("invoiceId", alloc.invoiceId)
                    alloc.invoiceLineId?.let { put("invoiceLineId", it) }
                    put("splitMode", alloc.splitMode)
                    put("allocatedGross", InvoiceMoneyFormatter.normalizeDecimalString(alloc.allocatedGross))
                    put("allocatedNet", InvoiceMoneyFormatter.normalizeDecimalString(alloc.allocatedNet))
                    put("allocatedTax", InvoiceMoneyFormatter.normalizeDecimalString(alloc.allocatedTax))
                    put("taxDeductible", alloc.taxDeductible)
                    put("deductibleTaxAmount", InvoiceMoneyFormatter.normalizeDecimalString(alloc.deductibleTaxAmount))
                    put("budgetBasis", alloc.budgetBasis)
                    put("expenseBookAmount", InvoiceMoneyFormatter.normalizeDecimalString(alloc.expenseBookAmount))
                    alloc.snapshot?.let { snap ->
                        put("snapshot", buildJsonObject {
                            snap.invoiceNo?.let { put("invoiceNo", it) }
                            snap.invoiceCategory?.let { put("invoiceCategory", it) }
                            snap.sellerName?.let { put("sellerName", it) }
                            snap.issueDate?.let { put("issueDate", it) }
                            snap.goodsSummary?.let { put("goodsSummary", it) }
                            snap.verifyStatus?.let { put("verifyStatus", it) }
                            put("totalAmount", InvoiceMoneyFormatter.normalizeDecimalString(snap.totalAmount))
                            put("sharedMultiClaim", snap.sharedMultiClaim)
                        })
                    }
                })
            }
        })
        put("totals", buildJsonObject {
            put("count", payload.totals.count)
            put("grossTotal", InvoiceMoneyFormatter.normalizeDecimalString(payload.totals.grossTotal))
            put("netTotal", InvoiceMoneyFormatter.normalizeDecimalString(payload.totals.netTotal))
            put("taxTotal", InvoiceMoneyFormatter.normalizeDecimalString(payload.totals.taxTotal))
            put("deductibleTaxTotal", InvoiceMoneyFormatter.normalizeDecimalString(payload.totals.deductibleTaxTotal))
            put("expenseBookTotal", InvoiceMoneyFormatter.normalizeDecimalString(payload.totals.expenseBookTotal))
        })
        payload.fallbackSummary?.takeIf { it.isNotBlank() }?.let { put("fallbackSummary", it) }
    }

    /** Builds a canonical `field.invoice@1` payload from a server `AllocationPreviewResponse` + invoice cache. */
    fun buildFromPreview(
        preview: InvoiceAllocationPreviewResponse,
        invoicesById: Map<String, InvoiceItemView>
    ): InvoiceFieldSelectionPayload {
        val entries = preview.items.map { calc ->
            val inv = invoicesById[calc.invoiceId]
            val line = calc.invoiceLineId?.let { lineId -> inv?.lines?.firstOrNull { it.id == lineId } }
            val multiClaim = if (inv != null) {
                calc.allocatedGross + 0.005 < inv.totalAmount || inv.activeShareCount > 0 || inv.activeAllocationCount > 0
            } else {
                calc.splitMode != SplitMode.FULL
            }
            InvoiceFieldAllocationEntry(
                allocationId = null,
                invoiceId = calc.invoiceId,
                invoiceLineId = calc.invoiceLineId,
                splitMode = calc.splitMode.name,
                allocatedGross = InvoiceMoneyFormatter.format(calc.allocatedGross),
                allocatedNet = InvoiceMoneyFormatter.format(calc.allocatedNet),
                allocatedTax = InvoiceMoneyFormatter.format(calc.allocatedTax),
                taxDeductible = calc.taxDeductible,
                deductibleTaxAmount = InvoiceMoneyFormatter.format(calc.deductibleTaxAmount),
                budgetBasis = calc.budgetBasis.name,
                expenseBookAmount = InvoiceMoneyFormatter.format(calc.expenseBookAmount),
                snapshot = inv?.let {
                    InvoiceFieldAllocationSnapshot(
                        invoiceNo = it.invoiceNo,
                        invoiceCategory = it.invoiceCategory.name,
                        sellerName = it.sellerName,
                        issueDate = it.issueDate,
                        goodsSummary = line?.goodsName ?: it.lines.firstOrNull()?.goodsName ?: it.sellerName,
                        verifyStatus = it.verifyStatus.name,
                        totalAmount = InvoiceMoneyFormatter.format(it.totalAmount),
                        sharedMultiClaim = multiClaim
                    )
                }
            )
        }
        val totals = InvoiceFieldTotals(
            count = entries.size,
            grossTotal = InvoiceMoneyFormatter.format(preview.grossTotal),
            netTotal = InvoiceMoneyFormatter.format(preview.netTotal),
            taxTotal = InvoiceMoneyFormatter.format(preview.taxTotal),
            deductibleTaxTotal = InvoiceMoneyFormatter.format(preview.deductibleTaxTotal),
            expenseBookTotal = InvoiceMoneyFormatter.format(preview.expenseBookTotal)
        )
        val draft = InvoiceFieldSelectionPayload(
            schemaVersion = 1,
            allocations = entries,
            totals = totals
        )
        return draft.copy(fallbackSummary = formatPayloadSummary(draft, "zh-CN"))
    }

    /** Formats a `field.invoice@1` raw JSON value into a readable one-line summary for cards & forms. */
    fun formatSummary(raw: JsonElement?, locale: String = "zh-CN"): String {
        if (raw == null || raw is JsonNull) return "—"
        if ((raw as? JsonPrimitive)?.contentOrNull == "***") return "***"
        val parsed = parse(raw) ?: return "—"
        return formatPayloadSummary(parsed, locale)
    }

    fun formatPayloadSummary(payload: InvoiceFieldSelectionPayload, locale: String = "zh-CN"): String {
        val isEn = locale.startsWith("en", ignoreCase = true)
        val isJa = locale.startsWith("ja", ignoreCase = true)
        if (payload.allocations.isEmpty()) {
            return payload.fallbackSummary?.takeIf { it.isNotBlank() } ?: "—"
        }
        val first = payload.allocations.first()
        val category = InvoiceCategory.fromRaw(first.snapshot?.invoiceCategory).displayLabel(locale)
        val gross = InvoiceMoneyFormatter.normalizeDecimalString(
            payload.totals.grossTotal.takeIf { it.isNotBlank() && it != "0.00" } ?: first.allocatedGross
        )
        val uniqueInvoices = payload.allocations.map { it.invoiceId }.distinct().size
        return if (uniqueInvoices <= 1 && payload.allocations.size == 1) {
            val reusableSuffix = if (first.snapshot?.sharedMultiClaim == true) {
                when {
                    isEn -> " (Reusable balance)"
                    isJa -> " (残額再利用可)"
                    else -> " (剩余可复用)"
                }
            } else {
                ""
            }
            "$category · ¥$gross$reusableSuffix"
        } else {
            val count = maxOf(uniqueInvoices, payload.allocations.size)
            when {
                isEn -> "$category +${count - 1} · ¥$gross"
                isJa -> "$category ほか${count - 1}件 · ¥$gross"
                else -> "${category}等 $count 项 · ¥$gross"
            }
        }
    }

    /** Extracts `field.invoice@1` configuration and linked auto-fill target field IDs. */
    fun extractConfig(component: FormComponentDefinition?): InvoiceComponentConfig {
        if (component == null) return InvoiceComponentConfig()
        val props = component.properties
        fun propString(vararg keys: String): String? =
            keys.firstNotNullOfOrNull { k -> props[k]?.value?.trim()?.takeIf { it.isNotEmpty() } }

        fun propBoolean(key: String, default: Boolean): Boolean =
            props[key]?.value?.trim()?.lowercase()?.let {
                when (it) {
                    "true", "1", "yes" -> true
                    "false", "0", "no" -> false
                    else -> null
                }
            } ?: default

        val basis = propString("budgetBasisOverride")?.let { raw ->
            BudgetBasis.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
        }
        val reqVerified = propString("requireVerifiedOverride")?.takeUnless {
            it.equals("INHERIT_TENANT", ignoreCase = true)
        }
        return InvoiceComponentConfig(
            allowPartialSplit = propBoolean("allowPartialSplit", true),
            allowMultiple = propBoolean("allowMultiple", true),
            allowCrossUserShared = propBoolean("allowCrossUserShared", true),
            budgetBasisOverride = basis,
            requireVerifiedOverride = reqVerified,
            grossTargetFieldId = propString(
                "grossTargetFieldId",
                "grossAmountFieldId",
                "reimburseAmountFieldId",
                "amountTargetFieldId",
                "grossFieldId"
            ),
            expenseBookTargetFieldId = propString(
                "expenseBookTargetFieldId",
                "budgetChargeFieldId",
                "budgetAmountFieldId",
                "expenseBookFieldId"
            ),
            deductibleTaxTargetFieldId = propString(
                "deductibleTaxTargetFieldId",
                "deductibleTaxFieldId",
                "taxTargetFieldId"
            )
        )
    }
}

// ---------------------------------------------------------------------------
// Invoice Store (Single Source of Truth in KMP `shared`)
// ---------------------------------------------------------------------------

data class InvoiceUiState(
    val activeScope: InvoiceWalletScope = InvoiceWalletScope.MINE,
    val keyword: String = "",
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val uploading: Boolean = false,
    val submitting: Boolean = false,
    val verifyingInvoiceId: String? = null,
    val items: List<InvoiceItemView> = emptyList(),
    val page: Int = 0,
    val size: Int = InvoiceStore.DEFAULT_PAGE_SIZE,
    val totalElements: Long = 0L,
    val summary: InvoiceSummaryView? = null,
    val lastUploadResult: InvoiceUploadParseResult? = null,
    val activeSharesInvoiceId: String? = null,
    val sharesLoading: Boolean = false,
    val shares: List<InvoiceShareGrantItem> = emptyList(),
    val previewLoading: Boolean = false,
    val lastPreview: InvoiceAllocationPreviewResponse? = null,
    val previewError: String? = null,
    val traceLoading: Boolean = false,
    val activeTrace: InvoiceTraceabilityItem? = null,
    val errorMessage: String? = null,
    val loadMoreError: String? = null,
    val statusMessage: String? = null
) {
    val hasMore: Boolean get() = items.size.toLong() < totalElements
}

/**
 * Shared KMP Invoice Management store implementing personal/shared/enterprise wallet pagination,
 * multipart XML/OFD/PDF/image upload with smart duplicate-reusable handling, manual creation,
 * live verification, cross-user sharing grants, split preview calculation, and full allocation
 * traceability. Immediately resets all state and fences in-flight requests on scope changes.
 */
class InvoiceStore(
    private val api: SimplePointHttpClient
) {
    companion object {
        const val DEFAULT_PAGE_SIZE: Int = 20
    }

    private val _state = MutableStateFlow(InvoiceUiState())
    val state: StateFlow<InvoiceUiState> = _state.asStateFlow()

    private var loadSeq: Long = 0L
    private var summarySeq: Long = 0L
    private var sharesSeq: Long = 0L
    private var previewSeq: Long = 0L
    private var traceSeq: Long = 0L

    /** Mandatory 3-layer isolation cleanup called on server/tenant/role switch or logout. */
    fun clearForScopeChange() {
        loadSeq++
        summarySeq++
        sharesSeq++
        previewSeq++
        traceSeq++
        _state.value = InvoiceUiState()
    }

    fun clearFeedback() {
        _state.value = _state.value.copy(
            errorMessage = null,
            statusMessage = null,
            lastUploadResult = null
        )
    }

    fun clearPreview() {
        previewSeq++
        _state.value = _state.value.copy(
            previewLoading = false,
            lastPreview = null,
            previewError = null
        )
    }

    fun closeShares() {
        sharesSeq++
        _state.value = _state.value.copy(
            activeSharesInvoiceId = null,
            sharesLoading = false,
            shares = emptyList()
        )
    }

    fun closeTrace() {
        traceSeq++
        _state.value = _state.value.copy(
            traceLoading = false,
            activeTrace = null
        )
    }

    private fun basePath(discovery: MobileDiscoveryDocument): String =
        discovery.endpoints.invoice.trim().ifEmpty { "/common/invoice" }.trimEnd('/')

    /** Loads wallet summary counters & balances for header metrics and home quick entry. */
    suspend fun loadSummary(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext
    ): Result<InvoiceSummaryView> {
        val reqSeq = ++summarySeq
        return try {
            val summary = api.get(
                discovery = discovery,
                path = "${basePath(discovery)}/wallet/summary",
                deserializer = UnwrappingEnvelopeSerializer(InvoiceSummaryView.serializer()),
                workspace = workspace
            )
            if (reqSeq == summarySeq) {
                _state.value = _state.value.copy(summary = summary)
            }
            Result.success(summary)
        } catch (ex: Exception) {
            Result.failure(ex)
        }
    }

    /** Loads page 0 (or appended page) of the invoice wallet with strict sequence fencing. */
    suspend fun loadWallet(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        scope: InvoiceWalletScope = _state.value.activeScope,
        keyword: String = _state.value.keyword,
        page: Int = 0,
        size: Int = DEFAULT_PAGE_SIZE,
        append: Boolean = false
    ) {
        val reqSeq = ++loadSeq
        val normalizedKeyword = keyword.trim()
        _state.value = if (append) {
            _state.value.copy(loadingMore = true, loadMoreError = null)
        } else {
            _state.value.copy(
                activeScope = scope,
                keyword = keyword,
                loading = true,
                loadingMore = false,
                errorMessage = null,
                loadMoreError = null
            )
        }
        try {
            val queryParams = buildMap<String, String?> {
                put("scope", scope.name)
                if (normalizedKeyword.isNotEmpty()) put("keyword", normalizedKeyword)
                put("page", page.coerceAtLeast(0).toString())
                put("size", size.coerceIn(1, 100).toString())
            }
            val result = api.get(
                discovery = discovery,
                path = "${basePath(discovery)}/wallet",
                deserializer = UnwrappingEnvelopeSerializer(InvoiceWalletPageView.serializer()),
                workspace = workspace,
                queryParams = queryParams
            )
            if (reqSeq != loadSeq) return
            val merged = if (append) {
                (_state.value.items + result.content).distinctBy { it.id }
            } else {
                result.content
            }
            val effectiveTotal = if (append && result.content.isEmpty()) {
                merged.size.toLong()
            } else {
                maxOf(result.totalElements, merged.size.toLong())
            }
            _state.value = _state.value.copy(
                activeScope = scope,
                loading = false,
                loadingMore = false,
                items = merged,
                page = result.page,
                size = result.size.takeIf { it > 0 } ?: size,
                totalElements = effectiveTotal,
                errorMessage = null,
                loadMoreError = null
            )
        } catch (ex: Exception) {
            if (reqSeq != loadSeq) return
            _state.value = if (append) {
                _state.value.copy(
                    loadingMore = false,
                    loadMoreError = api.formatError(ex, MobileErrorContext.LOAD_MORE)
                )
            } else {
                _state.value.copy(
                    loading = false,
                    loadingMore = false,
                    errorMessage = api.formatError(ex, MobileErrorContext.LOAD)
                )
            }
        }
    }

    /** Loads the next wallet page for infinite scroll when more items remain. */
    suspend fun loadMoreWallet(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext
    ) {
        val current = _state.value
        if (current.loading || current.loadingMore || !current.hasMore) return
        loadWallet(
            discovery = discovery,
            workspace = workspace,
            scope = current.activeScope,
            keyword = current.keyword,
            page = current.page + 1,
            size = current.size,
            append = true
        )
    }

    /** Refreshes both wallet summary and active scope page 0. */
    suspend fun refreshWalletAndSummary(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        scope: InvoiceWalletScope = _state.value.activeScope,
        keyword: String = _state.value.keyword
    ) {
        loadSummary(discovery, workspace)
        loadWallet(discovery, workspace, scope = scope, keyword = keyword, page = 0, append = false)
    }

    /**
     * Uploads an XML/OFD/PDF/image invoice file via multipart/form-data (`autoVerify=true`).
     * Recognizes `duplicateReusable` so users are cleanly guided to reuse remaining balance.
     */
    suspend fun uploadInvoiceFile(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        bytes: ByteArray,
        filename: String,
        contentType: String,
        autoVerify: Boolean = true,
        ownershipScope: OwnershipScope? = null
    ): Result<InvoiceUploadParseResult> {
        _state.value = _state.value.copy(
            uploading = true,
            errorMessage = null,
            statusMessage = null,
            lastUploadResult = null
        )
        return try {
            val fields = buildMap {
                put("autoVerify", autoVerify.toString())
                if (ownershipScope != null) put("ownershipScope", ownershipScope.name)
            }
            val result = api.uploadMultipartFile(
                discovery = discovery,
                path = "${basePath(discovery)}/wallet/upload",
                fileName = filename,
                mimeType = contentType.ifBlank { "application/octet-stream" },
                bytes = bytes,
                fields = fields,
                deserializer = UnwrappingEnvelopeSerializer(InvoiceUploadParseResult.serializer()),
                workspace = workspace
            )
            val current = _state.value
            val updatedItems = when {
                result.savedInvoices.isNotEmpty() -> {
                    (result.savedInvoices + current.items).distinctBy { it.id }
                }
                result.duplicateReusable && result.existingInvoice != null -> {
                    val existing = result.existingInvoice
                    if (current.items.any { it.id == existing.id }) {
                        current.items.map { if (it.id == existing.id) existing else it }
                    } else {
                        listOf(existing) + current.items
                    }
                }
                else -> current.items
            }
            val statusMsg = when {
                result.duplicateReusable -> {
                    val avail = result.existingAvailableGross
                        ?: result.existingInvoice?.availableGross
                        ?: 0.0
                    "该发票已在票夹中，当前剩余可报销 ${InvoiceMoneyFormatter.formatCurrency(avail)}，可直接复用"
                }
                result.savedInvoices.isNotEmpty() -> {
                    "已识别并入夹 ${result.savedInvoices.size} 张发票"
                }
                result.warnings.isNotEmpty() -> result.warnings.first()
                else -> "上传完成，请核对发票信息"
            }
            _state.value = current.copy(
                uploading = false,
                items = updatedItems,
                totalElements = maxOf(current.totalElements, updatedItems.size.toLong()),
                lastUploadResult = result,
                statusMessage = statusMsg,
                errorMessage = null
            )
            runCatching { loadSummary(discovery, workspace) }
            Result.success(result)
        } catch (ex: Exception) {
            _state.value = _state.value.copy(
                uploading = false,
                errorMessage = api.formatError(ex, MobileErrorContext.UPLOAD)
            )
            Result.failure(ex)
        }
    }

    /** Manually records an invoice into the wallet and refreshes summary metrics. */
    suspend fun createManualInvoice(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        command: CreateManualInvoiceCommand
    ): Result<InvoiceItemView> {
        _state.value = _state.value.copy(submitting = true, errorMessage = null, statusMessage = null)
        return try {
            val created = api.post(
                discovery = discovery,
                path = "${basePath(discovery)}/wallet/manual",
                body = command,
                serializer = CreateManualInvoiceCommand.serializer(),
                deserializer = UnwrappingEnvelopeSerializer(InvoiceItemView.serializer()),
                workspace = workspace,
                idempotent = false
            )
            val current = _state.value
            val updated = (listOf(created) + current.items).distinctBy { it.id }
            _state.value = current.copy(
                submitting = false,
                items = updated,
                totalElements = maxOf(current.totalElements + 1L, updated.size.toLong()),
                statusMessage = "已录入发票 ${created.invoiceNo.ifBlank { created.id }}",
                errorMessage = null
            )
            runCatching { loadSummary(discovery, workspace) }
            Result.success(created)
        } catch (ex: Exception) {
            _state.value = _state.value.copy(
                submitting = false,
                errorMessage = api.formatError(ex, MobileErrorContext.SUBMIT)
            )
            Result.failure(ex)
        }
    }

    /** Triggers manual authenticity verification on one invoice and updates cached status. */
    suspend fun verifyInvoice(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        invoiceId: String,
        providerCode: String? = null
    ): Result<InvoiceVerificationItem> {
        _state.value = _state.value.copy(
            verifyingInvoiceId = invoiceId,
            errorMessage = null,
            statusMessage = null
        )
        return try {
            val result = api.post(
                discovery = discovery,
                path = "${basePath(discovery)}/${invoiceId.encodeURLPathPart()}/verify",
                body = VerifyInvoiceCommand(stage = "MANUAL", providerCode = providerCode),
                serializer = VerifyInvoiceCommand.serializer(),
                deserializer = UnwrappingEnvelopeSerializer(InvoiceVerificationItem.serializer()),
                workspace = workspace,
                idempotent = true
            )
            val updatedItems = _state.value.items.map { item ->
                if (item.id == invoiceId) {
                    item.copy(
                        verifyStatus = result.verifyStatus,
                        lastVerifiedAt = result.verifiedAt ?: item.lastVerifiedAt
                    )
                } else {
                    item
                }
            }
            _state.value = _state.value.copy(
                verifyingInvoiceId = null,
                items = updatedItems,
                statusMessage = result.message?.takeIf { it.isNotBlank() } ?: "发票验真已完成",
                errorMessage = null
            )
            Result.success(result)
        } catch (ex: Exception) {
            _state.value = _state.value.copy(
                verifyingInvoiceId = null,
                errorMessage = api.formatError(ex, MobileErrorContext.VERIFY)
            )
            Result.failure(ex)
        }
    }

    /** Loads all active and historical share grants for one invoice. */
    suspend fun loadShares(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        invoiceId: String
    ): Result<List<InvoiceShareGrantItem>> {
        val reqSeq = ++sharesSeq
        _state.value = _state.value.copy(
            activeSharesInvoiceId = invoiceId,
            sharesLoading = true,
            errorMessage = null
        )
        return try {
            val grants = api.get(
                discovery = discovery,
                path = "${basePath(discovery)}/${invoiceId.encodeURLPathPart()}/shares",
                deserializer = UnwrappingEnvelopeSerializer(ListSerializer(InvoiceShareGrantItem.serializer())),
                workspace = workspace
            )
            if (reqSeq == sharesSeq) {
                _state.value = _state.value.copy(
                    sharesLoading = false,
                    shares = grants
                )
            }
            Result.success(grants)
        } catch (ex: Exception) {
            if (reqSeq == sharesSeq) {
                _state.value = _state.value.copy(
                    sharesLoading = false,
                    errorMessage = api.formatError(ex, MobileErrorContext.LOAD)
                )
            }
            Result.failure(ex)
        }
    }

    /** Shares an invoice with a colleague, department, or the enterprise pool. */
    suspend fun shareInvoice(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        invoiceId: String,
        targetType: ShareTargetType,
        targetId: String?,
        targetName: String? = null,
        maxShareGross: Double? = null
    ): Result<InvoiceShareGrantItem> {
        _state.value = _state.value.copy(submitting = true, errorMessage = null, statusMessage = null)
        return try {
            val grant = api.post(
                discovery = discovery,
                path = "${basePath(discovery)}/${invoiceId.encodeURLPathPart()}/shares",
                body = CreateInvoiceShareCommand(
                    grantTargetType = targetType,
                    grantTargetId = targetId?.trim()?.takeIf { it.isNotEmpty() },
                    grantTargetName = targetName?.trim()?.takeIf { it.isNotEmpty() },
                    maxShareGross = maxShareGross?.takeIf { it > 0.0 }
                ),
                serializer = CreateInvoiceShareCommand.serializer(),
                deserializer = UnwrappingEnvelopeSerializer(InvoiceShareGrantItem.serializer()),
                workspace = workspace,
                idempotent = false
            )
            val updatedShares = if (_state.value.activeSharesInvoiceId == invoiceId) {
                (listOf(grant) + _state.value.shares).distinctBy { it.id }
            } else {
                _state.value.shares
            }
            val updatedItems = _state.value.items.map { inv ->
                if (inv.id == invoiceId) inv.copy(activeShareCount = inv.activeShareCount + 1) else inv
            }
            _state.value = _state.value.copy(
                submitting = false,
                shares = updatedShares,
                items = updatedItems,
                statusMessage = "已成功共享发票",
                errorMessage = null
            )
            Result.success(grant)
        } catch (ex: Exception) {
            _state.value = _state.value.copy(
                submitting = false,
                errorMessage = api.formatError(ex, MobileErrorContext.SHARE)
            )
            Result.failure(ex)
        }
    }

    /** Revokes an active share grant while preserving already-submitted allocations. */
    suspend fun revokeShare(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        invoiceId: String,
        grantId: String
    ): Result<Unit> {
        _state.value = _state.value.copy(submitting = true, errorMessage = null, statusMessage = null)
        return try {
            api.delete(
                discovery = discovery,
                path = "${basePath(discovery)}/${invoiceId.encodeURLPathPart()}/shares/${grantId.encodeURLPathPart()}",
                workspace = workspace
            )
            val updatedShares = _state.value.shares.map { grant ->
                if (grant.id == grantId) grant.copy(grantStatus = "REVOKED") else grant
            }
            val updatedItems = _state.value.items.map { inv ->
                if (inv.id == invoiceId) {
                    inv.copy(activeShareCount = (inv.activeShareCount - 1).coerceAtLeast(0))
                } else {
                    inv
                }
            }
            _state.value = _state.value.copy(
                submitting = false,
                shares = updatedShares,
                items = updatedItems,
                statusMessage = "已撤回共享授权",
                errorMessage = null
            )
            Result.success(Unit)
        } catch (ex: Exception) {
            _state.value = _state.value.copy(
                submitting = false,
                errorMessage = api.formatError(ex, MobileErrorContext.SHARE)
            )
            Result.failure(ex)
        }
    }

    /** Dry-run calculates split gross/net/tax, deductible VAT, expense book total, and compliance. */
    suspend fun previewSplit(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        items: List<InvoiceAllocationPreviewItem>,
        budgetBasisOverride: BudgetBasis? = null,
        requireVerifiedOverride: String? = null
    ): Result<InvoiceAllocationPreviewResponse> {
        val reqSeq = ++previewSeq
        if (items.isEmpty()) {
            _state.value = _state.value.copy(
                previewLoading = false,
                lastPreview = null,
                previewError = null
            )
            return Result.success(InvoiceAllocationPreviewResponse())
        }
        _state.value = _state.value.copy(previewLoading = true, previewError = null)
        return try {
            val response = api.post(
                discovery = discovery,
                path = "${basePath(discovery)}/allocations/preview",
                body = InvoiceAllocationPreviewRequest(
                    budgetBasisOverride = budgetBasisOverride,
                    requireVerifiedOverride = requireVerifiedOverride,
                    items = items
                ),
                serializer = InvoiceAllocationPreviewRequest.serializer(),
                deserializer = UnwrappingEnvelopeSerializer(InvoiceAllocationPreviewResponse.serializer()),
                workspace = workspace,
                idempotent = true
            )
            if (reqSeq == previewSeq) {
                _state.value = _state.value.copy(
                    previewLoading = false,
                    lastPreview = response,
                    previewError = null
                )
            }
            Result.success(response)
        } catch (ex: Exception) {
            if (reqSeq == previewSeq) {
                _state.value = _state.value.copy(
                    previewLoading = false,
                    previewError = api.formatError(ex, MobileErrorContext.LOAD)
                )
            }
            Result.failure(ex)
        }
    }

    /** Loads full cross-workflow traceability and mathematical balance proof for one invoice. */
    suspend fun loadTraceability(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        invoiceId: String
    ): Result<InvoiceTraceabilityItem> {
        val reqSeq = ++traceSeq
        _state.value = _state.value.copy(
            traceLoading = true,
            activeTrace = null,
            errorMessage = null
        )
        return try {
            val trace = api.get(
                discovery = discovery,
                path = "${basePath(discovery)}/allocations/trace/invoice/${invoiceId.encodeURLPathPart()}",
                deserializer = UnwrappingEnvelopeSerializer(InvoiceTraceabilityItem.serializer()),
                workspace = workspace
            )
            if (reqSeq == traceSeq) {
                _state.value = _state.value.copy(
                    traceLoading = false,
                    activeTrace = trace
                )
            }
            Result.success(trace)
        } catch (ex: Exception) {
            if (reqSeq == traceSeq) {
                _state.value = _state.value.copy(
                    traceLoading = false,
                    errorMessage = api.formatError(ex, MobileErrorContext.LOAD)
                )
            }
            Result.failure(ex)
        }
    }
}
