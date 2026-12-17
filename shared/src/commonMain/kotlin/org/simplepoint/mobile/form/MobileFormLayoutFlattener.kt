package org.simplepoint.mobile.form

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import org.simplepoint.mobile.core.location.GeoCoordinateMath
import org.simplepoint.mobile.core.temporal.TemporalFormatter
import org.simplepoint.mobile.feature.invoice.InvoiceFieldValueCodec

/**
 * Deterministic mobile single-column render items flattened from a PC {@link FormComponentDefinition}
 * tree (`layout.grid@1` / `layout.matrix@1` / `layout.group@1` / `layout.tabs@1`), eliminating
 * horizontal squishing without requiring a second mobile designer.
 */
sealed interface MobileRenderItem {
    val key: String

    data class GroupHeader(
        override val key: String,
        val title: String,
        val description: String? = null
    ) : MobileRenderItem

    data class TabBar(
        override val key: String,
        val tabs: List<TabPane>
    ) : MobileRenderItem {
        data class TabPane(
            val tabId: String,
            val title: String,
            val items: List<MobileRenderItem>
        )
    }

    /** Preserves PC `layout.matrix@1` grid structure (matching 390px phone preview bordered cells). */
    data class MatrixContainer(
        override val key: String,
        val title: String? = null,
        val columns: Int,
        val cells: List<List<MobileRenderItem>>
    ) : MobileRenderItem

    data class DisplayItem(
        override val key: String,
        val component: FormComponentDefinition,
        val safeMarkdownText: String? = null,
        val safeUrl: String? = null
    ) : MobileRenderItem

    data class FieldItem(
        override val key: String,
        val component: FormComponentDefinition,
        val field: ApplicationFormRuntimeFieldDefinition,
        val policy: EffectiveFieldPolicy
    ) : MobileRenderItem

    data class DetailTableItem(
        override val key: String,
        val component: FormComponentDefinition,
        val detail: ApplicationFormRuntimeDetailDefinition,
        val editable: Boolean
    ) : MobileRenderItem

    data class ActionItem(
        override val key: String,
        val component: FormComponentDefinition,
        val enabled: Boolean
    ) : MobileRenderItem

    /** Safe read-only fallback for unknown future component versions (never crashes or drops fields). */
    data class UnsupportedFallback(
        override val key: String,
        val component: FormComponentDefinition,
        val field: ApplicationFormRuntimeFieldDefinition?,
        val label: String
    ) : MobileRenderItem
}

/** Card summary projection mirroring Web {@code libs/components/FormRuntime/recordCards.ts}. */
data class RecordCardSummaryConfig(
    val titleFieldId: String?,
    val summaryFieldIds: List<String>
)

/**
 * Safe Markdown & URL sanitizer aligned with SimplePoint platform security standards:
 * strips raw HTML tags and rejects unsafe URL schemes (`javascript:`, `data:`, `vbscript:`).
 */
object SafeMarkdownSanitizer {
    private val HTML_TAG_REGEX = Regex("""<[^>]+>""")
    private val UNSAFE_LINK_REGEX = Regex("""\]\(\s*(javascript|vbscript|data):[^)]*\)""", RegexOption.IGNORE_CASE)

    fun sanitizeMarkdown(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val withoutHtml = HTML_TAG_REGEX.replace(raw, "")
        return UNSAFE_LINK_REGEX.replace(withoutHtml, "](#)")
    }

    fun sanitizeDisplayUrl(raw: String?): String {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty() || value.length > 2048) return ""
        if (value.any { it <= ' ' || it == '\\' || it.isISOControl() }) return ""
        if (value.startsWith("/") && !value.startsWith("//")) return value
        val lower = value.lowercase()
        if (lower.startsWith("https://") || lower.startsWith("http://")) {
            val authority = value.substringAfter("://").substringBefore('/')
            if (authority.contains('@')) return ""
            return value
        }
        return ""
    }
}

/** Deterministic flattener and card-summary projector for SimplePoint's 41 form components. */
object MobileFormLayoutFlattener {

    private val KNOWN_COMPONENTS: Set<String> =
        PlatformFormComponents.BATCH_1_CORE +
            PlatformFormComponents.BATCH_2_EXTENDED +
            setOf(
                PlatformFormComponents.FIELD_LOCATION_V1,
                PlatformFormComponents.FIELD_PHONE_V1,
                PlatformFormComponents.FIELD_INVOICE_V1
            )

    /**
     * Derives list card title + up to 4 visible summary fields matching Web {@code recordCards.ts}:
     * honors {@code presentation.listFieldOrder}, selects first STRING field or first field as title,
     * and excludes hidden fields.
     */
    fun deriveRecordCardConfig(document: ApplicationFormRuntimeDocument): RecordCardSummaryConfig {
        val order = document.presentation?.listFieldOrder.orEmpty()
        fun rank(fieldId: String): Int {
            val idx = order.indexOf(fieldId)
            return if (idx < 0) Int.MAX_VALUE else idx
        }
        val visibleFields = document.fields
            .filter { it.access?.edit != FormFieldAccess.EditMode.HIDDEN }
            .sortedBy { rank(it.fieldId) }

        val titleField = visibleFields.firstOrNull {
            it.type == FormFieldType.STRING && it.referenceValueMode != "LIVE"
        }
            ?: visibleFields.firstOrNull { it.type == FormFieldType.STRING }
            ?: visibleFields.firstOrNull()
        val summaryIds = visibleFields
            .filter { it.fieldId != titleField?.fieldId }
            .take(4)
            .map { it.fieldId }

        return RecordCardSummaryConfig(
            titleFieldId = titleField?.fieldId,
            summaryFieldIds = summaryIds
        )
    }

    /** Indexes fieldId -> FormComponentDefinition across all scenes for component-aware display formatting. */
    fun indexFieldComponents(document: ApplicationFormRuntimeDocument): Map<String, FormComponentDefinition> {
        val map = linkedMapOf<String, FormComponentDefinition>()
        fun walk(node: FormComponentDefinition) {
            node.fieldId?.takeIf { it.isNotBlank() }?.let { if (it !in map) map[it] = node }
            node.children.forEach(::walk)
        }
        document.mainScene()?.root?.let(::walk)
        document.scenes.forEach { it.root?.let(::walk) }
        return map
    }

    /** Formats a single record field value for list cards / detail summaries without raw UUIDs or raw JSON. */
    fun formatRecordFieldDisplay(
        record: ApplicationFormRecordView,
        field: ApplicationFormRuntimeFieldDefinition,
        locale: String = "zh-CN",
        document: ApplicationFormRuntimeDocument? = null,
        resolvedReferenceLabels: Map<String, String> = emptyMap(),
        resolvedIdentityLabels: Map<String, String> = emptyMap(),
        resolvedLiveValues: Map<String, JsonElement?> = emptyMap()
    ): String {
        val comp = document?.let { indexFieldComponents(it)[field.fieldId] }
        val storedRaw = record.values[field.fieldId]
        val raw = if (
            (storedRaw == null || storedRaw is JsonNull) &&
            field.referenceValueMode == "LIVE" &&
            document != null &&
            resolvedLiveValues.isNotEmpty()
        ) {
            resolveLiveFieldValueForRecord(document, record, field.fieldId, resolvedLiveValues)
        } else {
            storedRaw
        }
        val snapshotLabel = field.reference?.let { ref ->
            val rawId = (raw as? JsonPrimitive)?.contentOrNull?.trim()
            if (!rawId.isNullOrBlank()) {
                record.referenceSnapshots.firstOrNull {
                    it.detailId == null &&
                        it.relationId == ref.relationId &&
                        it.targetRecordId.equals(rawId, ignoreCase = true)
                }?.label?.takeIf { it.isNotBlank() }
            } else null
        }
        return formatFieldValueForDisplay(
            field = field,
            raw = raw,
            component = comp,
            valueLabel = snapshotLabel ?: record.valueLabels[field.fieldId]?.label,
            resolvedReferenceLabels = resolvedReferenceLabels,
            resolvedIdentityLabels = resolvedIdentityLabels,
            locale = locale
        )
    }

    private fun resolveLiveFieldValueForRecord(
        document: ApplicationFormRuntimeDocument,
        record: ApplicationFormRecordView,
        destinationFieldId: String,
        resolvedLiveValues: Map<String, JsonElement?>
    ): JsonElement? {
        for (source in document.fields) {
            val ref = source.reference ?: continue
            val hasMapping = ref.mappings.any { it.mode == "LIVE" && it.destinationFieldId == destinationFieldId }
            if (!hasMapping) continue
            val targetId = (record.values[source.fieldId] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            if (targetId.isEmpty()) continue
            val lowerKey = "${ref.relationId}:${targetId.lowercase()}:$destinationFieldId"
            if (resolvedLiveValues.containsKey(lowerKey)) return resolvedLiveValues[lowerKey]
            val exactKey = "${ref.relationId}:$targetId:$destinationFieldId"
            if (resolvedLiveValues.containsKey(exactKey)) return resolvedLiveValues[exactKey]
        }
        return null
    }

    /** Universal human-readable value formatter shared by list cards, detail cells, and read-only form views. */
    fun formatFieldValueForDisplay(
        field: ApplicationFormRuntimeFieldDefinition,
        raw: JsonElement?,
        component: FormComponentDefinition? = null,
        valueLabel: String? = null,
        resolvedReferenceLabels: Map<String, String> = emptyMap(),
        resolvedIdentityLabels: Map<String, String> = emptyMap(),
        locale: String = "zh-CN"
    ): String {
        val isEn = locale.startsWith("en", ignoreCase = true)
        val isJa = locale.startsWith("ja", ignoreCase = true)

        if (raw == null || raw is JsonNull) {
            return valueLabel?.takeIf { it.isNotBlank() } ?: "—"
        }

        val primitiveText = (raw as? JsonPrimitive)?.contentOrNull
        if (primitiveText == "***") return "***"

        // 1. Business reference field: snapshot / explicit label / batch-resolved label
        val relationId = field.reference?.relationId
        if (!relationId.isNullOrBlank()) {
            val targetId = primitiveText?.trim().orEmpty()
            if (targetId.isEmpty()) return "—"
            valueLabel?.takeIf { it.isNotBlank() }?.let { return it }
            resolvedReferenceLabels["$relationId:$targetId"]?.takeIf { it.isNotBlank() }?.let { return it }
            resolvedReferenceLabels["$relationId:${targetId.lowercase()}"]?.takeIf { it.isNotBlank() }?.let { return it }
            return targetId
        }

        // 2. Platform identity directory fields (`field.user`, `field.role`, `field.organization`, `field.tenant`)
        val identityKind = component?.let { IdentityDirectoryCodec.kindForComponent(it.componentType) }
        if (identityKind != null) {
            val multiple = IdentityDirectoryCodec.isMultiple(field, component)
            val ids = IdentityDirectoryCodec.parseIds(raw, multiple)
            if (ids.isEmpty()) return valueLabel?.takeIf { it.isNotBlank() } ?: "—"
            val resolved = ids.map { id ->
                resolvedIdentityLabels["${identityKind.name}:$id"]?.takeIf { it.isNotBlank() }
                    ?: resolvedIdentityLabels["${identityKind.name}:${id.lowercase()}"]?.takeIf { it.isNotBlank() }
                    ?: (if (!multiple) valueLabel?.takeIf { it.isNotBlank() } else null)
                    ?: id
            }
            if (resolved.isNotEmpty() && resolved.any { it !in ids }) {
                return resolved.joinToString(if (isEn) ", " else "、")
            }
            valueLabel?.takeIf { it.isNotBlank() }?.let { return it }
            return resolved.joinToString(if (isEn) ", " else "、")
        }

        // 3. Explicit server valueLabel for any other field
        valueLabel?.takeIf { it.isNotBlank() }?.let { return it }

        // 4. Component-specific rich JSON/structured formats
        when (component?.componentType) {
            "field.attachment" -> {
                val files = FormAttachmentCodec.parse(raw)
                if (files.isEmpty()) return "—"
                val first = files.first().name
                return if (files.size == 1) {
                    first
                } else if (isEn) {
                    "$first +${files.size - 1}"
                } else if (isJa) {
                    "$first ほか${files.size - 1}件"
                } else {
                    "$first 等 ${files.size} 个附件"
                }
            }
            "field.location" -> {
                val fix = GeoCoordinateMath.parseFieldLocationJson(raw)
                if (fix != null) {
                    return fix.poiName?.takeIf { it.isNotBlank() }
                        ?: fix.address?.takeIf { it.isNotBlank() }
                        ?: "${fix.latitude}, ${fix.longitude}"
                }
            }
            "field.cascader" -> {
                val options = SelectionOptionCodec.parseOptions(component.properties["options"]?.value)
                val keys = SelectionOptionCodec.parseSelectedKeys(raw)
                if (keys.isNotEmpty()) return SelectionOptionCodec.formatPath(options, keys)
            }
            "field.transfer" -> {
                val options = SelectionOptionCodec.parseOptions(component.properties["options"]?.value)
                val keys = SelectionOptionCodec.parseSelectedKeys(raw)
                if (keys.isNotEmpty()) return SelectionOptionCodec.formatMultiple(options, keys)
            }
            "field.schedule-rule" -> {
                return ScheduleRuleCodec.formatSummary(raw, locale)
            }
            "field.invoice" -> {
                return InvoiceFieldValueCodec.formatSummary(raw, locale)
            }
            "field.rating" -> {
                val score = primitiveText?.trim()?.takeIf { it.isNotEmpty() } ?: return "—"
                val maxStars = component.properties["count"]?.value?.toIntOrNull()?.coerceIn(1, 10) ?: 5
                return "$score / $maxStars ★"
            }
        }

        // 5. Choices, Booleans, Temporal values, and general primitives
        if (primitiveText != null) {
            if (primitiveText.isBlank()) return "—"
            field.choices.firstOrNull { it.value == primitiveText }?.let { return it.localizedLabel(locale) }
            when (field.type) {
                FormFieldType.BOOLEAN -> return when (primitiveText.lowercase()) {
                    "true" -> when {
                        isEn -> "Yes"
                        isJa -> "はい"
                        else -> "是"
                    }
                    "false" -> when {
                        isEn -> "No"
                        isJa -> "いいえ"
                        else -> "否"
                    }
                    else -> primitiveText
                }
                FormFieldType.DATE -> return TemporalFormatter.formatCalendarDate(primitiveText).ifBlank { primitiveText }
                FormFieldType.TIME -> return TemporalFormatter.formatCivilTime(primitiveText).ifBlank { primitiveText }
                FormFieldType.DATETIME -> return TemporalFormatter.formatInstant(primitiveText).ifBlank { primitiveText }
                else -> Unit
            }
            return primitiveText
        }
        if (field.type == FormFieldType.JSON && InvoiceFieldValueCodec.looksLikeInvoiceFieldJson(raw)) {
            return InvoiceFieldValueCodec.formatSummary(raw, locale)
        }
        return raw.toString()
    }

    /** Flattens a form scene (main or secondary DIALOG/DRAWER scene) into deterministic mobile render items. */
    fun flatten(
        document: ApplicationFormRuntimeDocument,
        values: Map<String, JsonElement?>,
        currentRecordState: FormRecordState?,
        canWriteRecord: Boolean,
        locale: String = "zh-CN",
        sceneId: String? = null,
        readOnlyView: Boolean = false
    ): List<MobileRenderItem> {
        val targetScene = if (!sceneId.isNullOrBlank()) {
            document.scenes.firstOrNull { it.sceneId == sceneId }
        } else {
            document.mainScene()
        }
        val root = targetScene?.root ?: return fallbackFlatFields(
            document = document,
            currentRecordState = currentRecordState,
            canWriteRecord = canWriteRecord,
            readOnlyView = readOnlyView
        )
        val ruleStates = FormConditionEngine.evaluateRules(document, values)
        val fieldsById = document.fields.associateBy { it.fieldId }
        val detailsById = document.details.associateBy { it.detailId }
        val detailSumTargets = document.constraints
            .filter { it.kind == FormValidationConstraint.Kind.DETAIL_SUM }
            .mapNotNull { it.fieldId }
            .toSet()

        fun visitNode(
            node: FormComponentDefinition,
            parentDisabled: Boolean,
            out: MutableList<MobileRenderItem>
        ) {
            val ruleState = ruleStates[node.componentId] ?: ComponentRuleState()
            if (!ruleState.visible) return
            val effectiveDisabled = parentDisabled || node.readOnly || !ruleState.enabled

            val fullType = node.fullTypeId
            when (node.componentType) {
                "layout.form", "layout.grid", "layout.cell" -> {
                    node.children.forEach { visitNode(it, effectiveDisabled, out) }
                }
                "layout.matrix" -> {
                    val cols = node.properties["columns"]?.value?.toIntOrNull()?.coerceIn(1, 6) ?: 2
                    val cellLists = node.children.map { cell ->
                        val cellItems = mutableListOf<MobileRenderItem>()
                        visitNode(cell, effectiveDisabled, cellItems)
                        cellItems
                    }
                    if (cellLists.any { it.isNotEmpty() }) {
                        val title = node.localizedLabel(locale).takeIf { it.isNotBlank() }
                        out.add(
                            MobileRenderItem.MatrixContainer(
                                key = node.componentId,
                                title = title,
                                columns = cols,
                                cells = cellLists
                            )
                        )
                    }
                }
                "layout.group" -> {
                    val label = node.localizedLabel(locale)
                    if (label.isNotBlank()) {
                        out.add(MobileRenderItem.GroupHeader(node.componentId, label, node.description))
                    }
                    node.children.forEach { visitNode(it, effectiveDisabled, out) }
                }
                "layout.tabs" -> {
                    val panes = node.children.mapIndexedNotNull { idx, child ->
                        val childRule = ruleStates[child.componentId] ?: ComponentRuleState()
                        if (!childRule.visible) return@mapIndexedNotNull null
                        val childDisabled = effectiveDisabled || child.readOnly || !childRule.enabled
                        val paneItems = mutableListOf<MobileRenderItem>()
                        if (child.children.isNotEmpty()) {
                            child.children.forEach { visitNode(it, childDisabled, paneItems) }
                        } else if (child.fieldId != null || child.componentType.startsWith("display.") || child.componentType == "data.detail") {
                            visitNode(child, effectiveDisabled, paneItems)
                        }
                        MobileRenderItem.TabBar.TabPane(
                            tabId = child.componentId,
                            title = child.localizedLabel(locale).ifBlank { "分页 ${idx + 1}" },
                            items = paneItems
                        )
                    }
                    if (panes.isNotEmpty()) {
                        out.add(MobileRenderItem.TabBar(node.componentId, panes))
                    }
                }
                "display.text", "display.divider", "display.image",
                "display.alert", "display.progress", "display.icon", "display.markdown" -> {
                    val md = if (node.componentType == "display.markdown") {
                        SafeMarkdownSanitizer.sanitizeMarkdown(
                            node.properties["text"]?.value
                                ?: node.properties["content"]?.value
                                ?: node.description
                        )
                    } else null
                    val url = if (node.componentType == "display.image") {
                        SafeMarkdownSanitizer.sanitizeDisplayUrl(
                            node.properties["src"]?.value ?: node.properties["url"]?.value
                        )
                    } else null
                    out.add(MobileRenderItem.DisplayItem(node.componentId, node, md, url))
                }
                "data.detail" -> {
                    val detailId = node.properties["detailId"]?.value ?: node.fieldId ?: return
                    val detail = detailsById[detailId] ?: return
                    out.add(
                        MobileRenderItem.DetailTableItem(
                            key = node.componentId,
                            component = node,
                            detail = detail,
                            editable = canWriteRecord && !readOnlyView && !effectiveDisabled
                        )
                    )
                }
                "action.save", "action.submit", "action.reset",
                "action.open-dialog", "action.open-drawer", "action.close", "action.apply" -> {
                    val actionVisible = !readOnlyView ||
                        node.componentType == "action.close" ||
                        node.componentType.startsWith("action.open-")
                    if (actionVisible) {
                        out.add(
                            MobileRenderItem.ActionItem(
                                key = node.componentId,
                                component = node,
                                enabled = !effectiveDisabled
                            )
                        )
                    }
                }
                else -> {
                    val field = node.fieldId?.let { fieldsById[it] }
                    if (fullType !in KNOWN_COMPONENTS) {
                        out.add(
                            MobileRenderItem.UnsupportedFallback(
                                key = node.componentId,
                                component = node,
                                field = field,
                                label = node.localizedLabel(locale).ifBlank { field?.localizedLabel(locale) ?: node.componentType }
                            )
                        )
                    } else if (field != null) {
                        val policy = FormConditionEngine.resolveFieldPolicy(
                            field = field,
                            componentReadOnly = effectiveDisabled,
                            ruleState = ruleState,
                            currentRecordState = currentRecordState,
                            canWriteRecord = canWriteRecord,
                            isDetailSumTarget = field.fieldId in detailSumTargets,
                            readOnlyView = readOnlyView
                        )
                        if (policy.visible) {
                            out.add(MobileRenderItem.FieldItem(node.componentId, node, field, policy))
                        }
                    }
                }
            }
        }

        val items = mutableListOf<MobileRenderItem>()
        visitNode(root, parentDisabled = false, out = items)
        return items
    }

    private fun fallbackFlatFields(
        document: ApplicationFormRuntimeDocument,
        currentRecordState: FormRecordState?,
        canWriteRecord: Boolean,
        readOnlyView: Boolean = false
    ): List<MobileRenderItem> {
        val out = mutableListOf<MobileRenderItem>()
        val detailSumTargets = document.constraints
            .filter { it.kind == FormValidationConstraint.Kind.DETAIL_SUM }
            .mapNotNull { it.fieldId }
            .toSet()
        for (field in document.fields) {
            val compType = inferComponentType(field)
            val comp = FormComponentDefinition(
                componentId = "auto-${field.fieldId}",
                componentType = compType,
                fieldId = field.fieldId,
                label = field.label,
                labelLocalization = field.labelLocalization
            )
            val policy = FormConditionEngine.resolveFieldPolicy(
                field = field,
                componentReadOnly = false,
                ruleState = ComponentRuleState(),
                currentRecordState = currentRecordState,
                canWriteRecord = canWriteRecord,
                isDetailSumTarget = field.fieldId in detailSumTargets,
                readOnlyView = readOnlyView
            )
            if (policy.visible) {
                out.add(MobileRenderItem.FieldItem(comp.componentId, comp, field, policy))
            }
        }
        for (detail in document.details) {
            val comp = FormComponentDefinition(
                componentId = "auto-detail-${detail.detailId}",
                componentType = "data.detail",
                fieldId = detail.detailId,
                label = detail.label,
                labelLocalization = detail.labelLocalization
            )
            out.add(MobileRenderItem.DetailTableItem(comp.componentId, comp, detail, canWriteRecord && !readOnlyView))
        }
        return out
    }

    private fun inferComponentType(field: ApplicationFormRuntimeFieldDefinition): String = when {
        field.generatedSerialNumber == true -> "field.serial-number"
        field.reference != null -> "field.reference"
        field.choices.isNotEmpty() -> "field.select"
        field.type == FormFieldType.TEXT -> "field.textarea"
        field.type == FormFieldType.BOOLEAN -> "field.switch"
        field.type == FormFieldType.INT32 || field.type == FormFieldType.INT64 || field.type == FormFieldType.DECIMAL -> "field.number"
        field.type == FormFieldType.DATE -> "field.date"
        field.type == FormFieldType.TIME -> "field.time"
        field.type == FormFieldType.DATETIME -> "field.datetime"
        field.type == FormFieldType.JSON -> "field.json"
        else -> "field.text"
    }
}
