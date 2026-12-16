package org.simplepoint.mobile.form

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import org.simplepoint.mobile.core.i18n.LocalizedText

/** Mirrors backend {@code FormFieldType}. */
@Serializable
enum class FormFieldType {
    STRING,
    TEXT,
    BOOLEAN,
    INT32,
    INT64,
    DECIMAL,
    DATE,
    TIME,
    DATETIME,
    UUID,
    JSON
}

/** Mirrors backend {@code FormValueKind}. */
@Serializable
enum class FormValueKind {
    STRING,
    INTEGER,
    DECIMAL,
    BOOLEAN,
    DATE,
    TIME,
    DATETIME,
    UUID,
    JSON,
    NULL
}

/** Canonical typed literal in form metadata and condition rules. */
@Serializable
data class FormValue(
    val kind: FormValueKind,
    val value: String? = null
)

/** Mirrors backend {@code FormRecordState}. */
@Serializable
enum class FormRecordState {
    DRAFT,
    SUBMITTED
}

/** Business write boundary evaluated against persisted record state, independent of UI/permissions. */
@Serializable
enum class FormFieldWritePolicy {
    EDITABLE,
    CREATE_ONLY,
    UNTIL_SUBMITTED;

    /** Null {@code currentState} denotes creation; target state never grants write access. */
    fun allows(currentState: FormRecordState?): Boolean = when (this) {
        EDITABLE -> true
        CREATE_ONLY -> currentState == null
        UNTIL_SUBMITTED -> currentState != FormRecordState.SUBMITTED
    }
}

/** Mirrors backend {@code FormFieldAccess} intersecting create/edit visibility & writability. */
@Serializable
data class FormFieldAccess(
    val readOnly: Boolean = false,
    val create: CreateMode = CreateMode.WRITE,
    val edit: EditMode = EditMode.WRITE
) {
    @Serializable
    enum class CreateMode { WRITE, HIDDEN }

    @Serializable
    enum class EditMode { WRITE, READ, HIDDEN }

    fun allowsWrite(currentState: FormRecordState?): Boolean =
        !readOnly && (if (currentState == null) create == CreateMode.WRITE else edit == EditMode.WRITE)

    fun isVisible(currentState: FormRecordState?): Boolean =
        if (currentState == null) create != CreateMode.HIDDEN else edit != EditMode.HIDDEN

    companion object {
        fun intersect(left: FormFieldAccess?, right: FormFieldAccess?): FormFieldAccess? {
            if (left == null) return right
            if (right == null) return left
            return FormFieldAccess(
                readOnly = left.readOnly || right.readOnly,
                create = if (left.create == CreateMode.HIDDEN || right.create == CreateMode.HIDDEN) {
                    CreateMode.HIDDEN
                } else {
                    CreateMode.WRITE
                },
                edit = when {
                    left.edit == EditMode.HIDDEN || right.edit == EditMode.HIDDEN -> EditMode.HIDDEN
                    left.edit == EditMode.READ || right.edit == EditMode.READ -> EditMode.READ
                    else -> EditMode.WRITE
                }
            )
        }
    }
}

/** Mirrors backend {@code FormFieldValidation}. */
@Serializable
data class FormFieldValidation(
    val minLength: Int? = null,
    val maxLength: Int? = null,
    val pattern: String? = null,
    val patternMessage: String? = null
)

@Serializable
data class FormChoiceOption(
    val value: String,
    val label: String,
    val labelLocalization: LocalizedText? = null
) {
    fun localizedLabel(locale: String): String =
        labelLocalization?.resolve(locale)?.takeIf { it.isNotBlank() } ?: label
}

/** All 13 bounded declarative operators accepted by SimplePoint form rules. */
@Serializable
enum class FormConditionOperator {
    AND,
    OR,
    NOT,
    EQUALS,
    NOT_EQUALS,
    IN,
    NOT_IN,
    GREATER_THAN,
    GREATER_THAN_OR_EQUAL,
    LESS_THAN,
    LESS_THAN_OR_EQUAL,
    IS_EMPTY,
    IS_NOT_EMPTY
}

@Serializable
data class FormCondition(
    val operator: FormConditionOperator,
    val fieldId: String? = null,
    val values: List<FormValue> = emptyList(),
    val children: List<FormCondition> = emptyList(),
    val compareFieldId: String? = null
)

@Serializable
enum class FormRuleEffect {
    SHOW,
    HIDE,
    ENABLE,
    DISABLE,
    REQUIRE,
    OPTIONAL
}

@Serializable
data class FormRuleDefinition(
    val ruleId: String,
    val targetComponentId: String,
    val effect: FormRuleEffect,
    val condition: FormCondition
)

/** Mirrors all 8 aggregate validation constraint kinds in {@code FormValidationConstraint}. */
@Serializable
data class FormValidationConstraint(
    val constraintId: String,
    val kind: Kind,
    val fieldId: String? = null,
    val otherFieldId: String? = null,
    val detailId: String? = null,
    val detailFieldId: String? = null,
    val minimum: String? = null,
    val maximum: String? = null,
    val message: String,
    val operator: String? = null,
    val scopeFieldIds: List<String> = emptyList(),
    val startFieldId: String? = null,
    val endFieldId: String? = null,
    val excludeFieldId: String? = null,
    val excludeValues: List<String> = emptyList(),
    val relationId: String? = null,
    val targetFieldId: String? = null,
    val condition: FormCondition? = null
) {
    @Serializable
    enum class Kind {
        RANGE,
        AFTER,
        COMPARE,
        DETAIL_COUNT,
        DETAIL_RANGE,
        DETAIL_SUM,
        NO_OVERLAP,
        RELATION_LIMIT
    }
}

@Serializable
data class FormRuntimeReference(
    val relationId: String,
    val allowDrillThrough: Boolean = false,
    val contextual: Boolean? = null,
    val searchable: Boolean? = null,
    val contextInputs: List<ContextInput> = emptyList(),
    val mappings: List<Mapping> = emptyList(),
    val mappingWritable: Boolean? = null,
    val autoSelectSingle: Boolean? = null
) {
    @Serializable
    data class ContextInput(
        val source: String,
        val fieldId: String,
        val type: FormFieldType
    )

    @Serializable
    data class Mapping(
        val mappingId: String,
        val destinationFieldId: String,
        val mode: String,
        val nullPolicy: String? = null
    )

    fun hasWritableMappings(): Boolean =
        mappingWritable != false && mappings.any { it.mode != "LIVE" }

    fun hasLiveMappings(): Boolean =
        mappings.any { it.mode == "LIVE" }
}

@Serializable
data class ApplicationFormRuntimeFieldDefinition(
    val fieldId: String,
    val label: String,
    val type: FormFieldType,
    val submitRequired: Boolean = false,
    val length: Int? = null,
    val precision: Int? = null,
    val scale: Int? = null,
    val defaultValue: FormValue? = null,
    val choices: List<FormChoiceOption> = emptyList(),
    val writePolicy: FormFieldWritePolicy? = null,
    val validation: FormFieldValidation? = null,
    val access: FormFieldAccess? = null,
    val calculated: Boolean? = null,
    val labelLocalization: LocalizedText? = null,
    val reference: FormRuntimeReference? = null,
    val referenceValueMode: String? = null,
    val generatedSerialNumber: Boolean? = null
) {
    val effectiveWritePolicy: FormFieldWritePolicy
        get() = writePolicy ?: FormFieldWritePolicy.EDITABLE

    fun localizedLabel(locale: String): String =
        labelLocalization?.resolve(locale)?.takeIf { it.isNotBlank() } ?: label
}

@Serializable
data class ApplicationFormRuntimeDetailDefinition(
    val detailId: String,
    val label: String,
    val fields: List<ApplicationFormRuntimeFieldDefinition> = emptyList(),
    val readOnlyFieldIds: List<String> = emptyList(),
    val labelLocalization: LocalizedText? = null
) {
    fun localizedLabel(locale: String): String =
        labelLocalization?.resolve(locale)?.takeIf { it.isNotBlank() } ?: label
}

@Serializable
data class FormComponentDefinition(
    val componentId: String,
    val componentType: String,
    val componentVersion: String = "1",
    val fieldId: String? = null,
    val columnSpan: Int = 24,
    val label: String? = null,
    val description: String? = null,
    val placeholder: String? = null,
    val targetSceneId: String? = null,
    val readOnly: Boolean = false,
    val properties: Map<String, FormValue> = emptyMap(),
    val children: List<FormComponentDefinition> = emptyList(),
    val labelLocalization: LocalizedText? = null
) {
    val fullTypeId: String get() = "$componentType@$componentVersion"

    fun localizedLabel(locale: String): String =
        labelLocalization?.resolve(locale)?.takeIf { it.isNotBlank() } ?: label.orEmpty()
}

@Serializable
enum class FormSceneType {
    MAIN,
    DIALOG,
    DRAWER
}

@Serializable
data class FormSceneDefinition(
    val sceneId: String,
    val code: String = "",
    val name: String = "",
    val type: FormSceneType = FormSceneType.MAIN,
    val width: Int? = null,
    val root: FormComponentDefinition? = null
)

@Serializable
data class FormPresentation(
    val listFieldOrder: List<String> = emptyList(),
    val labelWidth: Int? = null
)

@Serializable
data class ApplicationFormRuntimeDocument(
    val contractVersion: String = "1",
    val fields: List<ApplicationFormRuntimeFieldDefinition> = emptyList(),
    val scenes: List<FormSceneDefinition> = emptyList(),
    val rules: List<FormRuleDefinition> = emptyList(),
    val details: List<ApplicationFormRuntimeDetailDefinition> = emptyList(),
    val constraints: List<FormValidationConstraint> = emptyList(),
    val presentation: FormPresentation? = null
) {
    fun mainScene(): FormSceneDefinition? =
        scenes.firstOrNull { it.type == FormSceneType.MAIN } ?: scenes.firstOrNull()

    fun fieldById(fieldId: String): ApplicationFormRuntimeFieldDefinition? =
        fields.firstOrNull { it.fieldId == fieldId }

    fun detailById(detailId: String): ApplicationFormRuntimeDetailDefinition? =
        details.firstOrNull { it.detailId == detailId }
}

@Serializable
data class ApplicationFormRuntimeCapabilities(
    val canCreate: Boolean = false,
    val canEdit: Boolean = false,
    val canDelete: Boolean = false,
    val canStartProcess: Boolean = false,
    val workflowBound: Boolean = false,
    val canViewProcessHistory: Boolean? = null
) {
    /** True when the page has a bound workflow or existing historical approval submissions. */
    val supportsApprovalHistory: Boolean
        get() = canViewProcessHistory ?: (workflowBound || canStartProcess)
}

@Serializable
data class ApplicationFormRuntimeView(
    val applicationId: String,
    val pageId: String,
    val pageName: String = "",
    val formId: String,
    val formName: String = "",
    val formVersion: Int,
    val sceneId: String? = null,
    val resourceCode: String? = null,
    val capabilities: ApplicationFormRuntimeCapabilities = ApplicationFormRuntimeCapabilities(),
    val document: ApplicationFormRuntimeDocument = ApplicationFormRuntimeDocument(),
    val writePolicyVersion: Int = formVersion
) {
    fun runtimeIdentity(): ApplicationFormRuntimeIdentity =
        ApplicationFormRuntimeIdentity(formId = formId, formVersion = formVersion)
}

@Serializable
data class ApplicationFormRuntimeIdentity(
    val formId: String,
    val formVersion: Int
)

/** All 17 bounded filter operators accepted by backend APP record queries. */
@Serializable
enum class ApplicationFormRecordFilterOperator {
    AND,
    OR,
    NOT,
    EQUALS,
    NOT_EQUALS,
    IN,
    NOT_IN,
    LIKE,
    NOT_LIKE,
    GREATER_THAN,
    LESS_THAN,
    GREATER_THAN_OR_EQUAL,
    LESS_THAN_OR_EQUAL,
    BETWEEN,
    NOT_BETWEEN,
    IS_NULL,
    IS_NOT_NULL
}

@Serializable
data class ApplicationFormRecordFilter(
    val operator: ApplicationFormRecordFilterOperator,
    val fieldId: String? = null,
    val values: List<JsonElement> = emptyList(),
    val children: List<ApplicationFormRecordFilter> = emptyList()
)

@Serializable
data class ApplicationFormRecordSort(
    val fieldId: String,
    val direction: String = "DESC"
)

@Serializable
data class ApplicationFormRecordPageQuery(
    val page: Int = 0,
    val size: Int = 50,
    val fieldIds: List<String> = emptyList(),
    val filter: ApplicationFormRecordFilter? = null,
    val sorts: List<ApplicationFormRecordSort> = emptyList()
)

@Serializable
data class FormRecordReferenceLabel(
    val id: String? = null,
    val label: String? = null
)

/** Mirrors backend {@code FormReferenceSnapshot} frozen on submitted records. */
@Serializable
data class FormReferenceSnapshot(
    val relationId: String,
    val detailId: String? = null,
    val sourceRecordId: String = "",
    val fieldId: String = "",
    val targetRecordId: String,
    val targetVersion: Long = 0,
    val labelFieldId: String = "",
    val label: String? = null
)

/**
 * Owned detail-table row envelope mirroring backend/Web {@code {id, version, values}}.
 * Preserves optimistic-lock {@code id}/{@code version} for existing rows while omitting them on new rows.
 */
data class FormDetailRow(
    val id: String? = null,
    val version: Long? = null,
    val clientId: String? = null,
    val values: Map<String, JsonElement?> = emptyMap()
) {
    val stableRowKey: String
        get() = id ?: clientId ?: ""

    companion object {
        /**
         * Unpacks either the standard server envelope {@code {"id","version","values":{...}}}
         * or a legacy flat map (e.g. from older local drafts) into a canonical {@link FormDetailRow}.
         */
        fun fromJsonObject(obj: JsonObject, fallbackClientId: String? = null): FormDetailRow {
            val nestedValues = obj["values"] as? JsonObject
            return if (nestedValues != null) {
                FormDetailRow(
                    id = (obj["id"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() },
                    version = (obj["version"] as? JsonPrimitive)?.longOrNull,
                    clientId = (obj["clientId"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }
                        ?: fallbackClientId,
                    values = nestedValues.toMap()
                )
            } else {
                // Backward compatibility for flat test fixtures or pre-envelope offline drafts
                FormDetailRow(
                    id = null,
                    version = null,
                    clientId = fallbackClientId,
                    values = obj.toMap()
                )
            }
        }
    }
}

@Serializable
data class ApplicationFormRecordView(
    val id: String,
    val version: Long = 0,
    val state: FormRecordState = FormRecordState.DRAFT,
    val values: JsonObject = JsonObject(emptyMap()),
    val systemValues: JsonObject = JsonObject(emptyMap()),
    val systemLabels: Map<String, FormRecordReferenceLabel> = emptyMap(),
    val referenceSnapshots: List<FormReferenceSnapshot> = emptyList(),
    val valueLabels: Map<String, FormRecordReferenceLabel> = emptyMap()
)

@Serializable
data class ApplicationFormRecordPageView(
    val page: Int = 0,
    val size: Int = 50,
    val total: Long = 0,
    val records: List<ApplicationFormRecordView> = emptyList()
)

@Serializable
data class ApplicationFormRecordPreviewView(
    val runtime: ApplicationFormRuntimeIdentity,
    val values: JsonObject = JsonObject(emptyMap()),
    val details: Map<String, List<JsonObject>> = emptyMap()
)

@Serializable
data class ApplicationFormRecordMutationView(
    val recordId: String = "",
    val id: String = "",
    val version: Long = 0,
    val state: FormRecordState = FormRecordState.DRAFT,
    val currentRecord: ApplicationFormRecordView? = null
) {
    val effectiveRecordId: String
        get() = recordId.ifBlank { id }
}

@Serializable
data class FormReferenceMappingObservation(
    val revision: String,
    val targetRecordId: String? = null,
    val targetVersion: Long? = null
)

@Serializable
data class FormReferenceMappingConfirmation(
    val relationId: String,
    val detailId: String? = null,
    val rowIndex: Int? = null,
    val sourceRowId: String? = null,
    val observation: FormReferenceMappingObservation,
    val applyDefaultMappingIds: List<String> = emptyList()
)

@Serializable
data class FormReferenceMappingIntent(
    val contractVersion: String = "1",
    val confirmations: List<FormReferenceMappingConfirmation> = emptyList()
)

@Serializable
data class CreateApplicationFormRecordCommand(
    val runtime: ApplicationFormRuntimeIdentity,
    val idempotencyKey: String,
    val state: FormRecordState,
    val values: Map<String, JsonElement>,
    val referenceMappings: FormReferenceMappingIntent? = null
)

@Serializable
data class UpdateApplicationFormRecordCommand(
    val runtime: ApplicationFormRuntimeIdentity,
    val expectedVersion: Long,
    val idempotencyKey: String,
    val state: FormRecordState,
    val values: Map<String, JsonElement>,
    val referenceMappings: FormReferenceMappingIntent? = null
)

@Serializable
data class PreviewApplicationFormRecordCommand(
    val runtime: ApplicationFormRuntimeIdentity,
    val recordId: String? = null,
    val expectedVersion: Long? = null,
    val state: FormRecordState = FormRecordState.DRAFT,
    val values: Map<String, JsonElement>,
    val referenceMappings: FormReferenceMappingIntent? = null
)

@Serializable
data class FormReferenceOption(
    val id: String,
    val version: Long = 0,
    val label: String = "",
    val values: JsonObject = JsonObject(emptyMap()),
    val canDrillThrough: Boolean = false
)

@Serializable
data class FormReferencePage(
    val page: Int = 0,
    val size: Int = 50,
    val total: Long = 0,
    val records: List<FormReferenceOption> = emptyList()
)

/** Mirrors backend {@code FormReferenceDetail} for authorized reference drill-through jumps. */
@Serializable
data class FormReferenceDetail(
    val form: ApplicationFormRuntimeView,
    val record: ApplicationFormRecordView
)

/** Mirrors backend {@code FormReferenceSearchContext} for contextual cascading reference searches. */
@Serializable
data class FormReferenceSearchContext(
    val fields: Map<String, FormValue> = emptyMap(),
    val row: Map<String, FormValue> = emptyMap()
)

/** Mirrors backend {@code FormReferenceMappingQuery}. */
@Serializable
data class FormReferenceMappingQuery(
    val runtime: ApplicationFormRuntimeIdentity,
    val recordId: String? = null,
    val expectedVersion: Long? = null,
    val targetRecordId: String? = null,
    val applyDefaultMappingIds: List<String> = emptyList(),
    val sourceRowId: String? = null,
    val newDetailRow: Boolean? = null
)

/** Mirrors backend {@code FormReferenceMappingView}. */
@Serializable
data class FormReferenceMappingView(
    val observation: FormReferenceMappingObservation,
    val snapshots: Map<String, FormValue> = emptyMap(),
    val defaults: Map<String, FormValue> = emptyMap(),
    val valueLabels: Map<String, FormRecordReferenceLabel> = emptyMap()
)

/** Mirrors backend {@code FormReferenceLiveBatchQuery}. */
@Serializable
data class FormReferenceLiveBatchQuery(
    val runtime: ApplicationFormRuntimeIdentity,
    val targetRecordIds: List<String>
)

/** Mirrors backend {@code FormReferenceLiveView}. */
@Serializable
data class FormReferenceLiveView(
    val targetRecordId: String? = null,
    val targetVersion: Long? = null,
    val values: Map<String, FormValue> = emptyMap(),
    val valueLabels: Map<String, FormRecordReferenceLabel> = emptyMap()
)

/** Mirrors backend {@code FormInverseViewSummary}. */
@Serializable
data class FormInverseViewSummary(
    val viewId: String,
    val label: String = "",
    val labelLocalization: LocalizedText? = null
) {
    fun localizedLabel(locale: String): String =
        labelLocalization?.resolve(locale)?.takeIf { it.isNotBlank() } ?: label
}

/** Mirrors backend {@code FormInverseRuntimeView}. */
@Serializable
data class FormInverseRuntimeView(
    val source: ApplicationFormRuntimeView,
    val fieldId: String,
    val detailId: String? = null,
    val canUnlink: Boolean = false
)

/** Mirrors backend {@code CollectionView} on record collections. */
@Serializable
data class FormCollectionView(
    val id: String,
    val inverse: Boolean = false,
    val label: String = "",
    val labelLocalization: LocalizedText? = null,
    val canLink: Boolean = false,
    val canUnlink: Boolean = false
) {
    fun localizedLabel(locale: String): String =
        labelLocalization?.resolve(locale)?.takeIf { it.isNotBlank() } ?: label
}

/** Workflow definition summary compatible with a published form (`GET .../submissions/definitions`). */
@Serializable
data class FormWorkflowDefinitionSummary(
    val id: String,
    val version: Int = 1,
    val name: String = ""
)

@Serializable
data class ApplicationFormWorkflowDefinitions(
    val content: List<FormWorkflowDefinitionSummary> = emptyList(),
    val totalElements: Long = 0
)

@Serializable
data class FormSubmissionVariable(
    val name: String,
    val label: String = "",
    val type: String = "STRING",
    val scope: String? = null,
    val required: Boolean = false,
    val defaultValue: JsonElement? = null
)

@Serializable
data class ApplicationFormSubmissionPreparation(
    val definitionId: String,
    val definitionVersion: Int,
    val form: ApplicationFormRuntimeView,
    val title: String = "",
    val ccUserIds: List<String> = emptyList(),
    val variables: List<FormSubmissionVariable> = emptyList(),
    val values: JsonObject = JsonObject(emptyMap()),
    val record: ApplicationFormRecordView? = null,
    val previousSubmissionId: String? = null,
    val copyOnResubmission: Boolean = false
)

@Serializable
data class SubmitApplicationFormCommand(
    val runtime: ApplicationFormRuntimeIdentity,
    val idempotencyKey: String,
    val recordId: String? = null,
    val expectedVersion: Long? = null,
    val definitionId: String,
    val definitionVersion: Int,
    val previousSubmissionId: String? = null,
    val title: String,
    val values: Map<String, JsonElement> = emptyMap(),
    val variables: Map<String, JsonElement> = emptyMap(),
    val ccUserIds: List<String> = emptyList(),
    val referenceMappings: FormReferenceMappingIntent? = null
)

@Serializable
data class ApplicationFormSubmissionView(
    val id: String,
    val status: String = "",
    val processInstanceId: String? = null,
    val errorCode: String? = null,
    val updatedAt: String? = null
)

/** Mirrors backend {@code ApplicationFormSubmissionSnapshot} returned by workflow business-form endpoints. */
@Serializable
data class ApplicationFormSubmissionSnapshot(
    val submission: ApplicationFormSubmissionView? = null,
    val form: ApplicationFormRuntimeView,
    val record: ApplicationFormRecordView
)

/** Attachment contract matching Web `FormAttachmentsWidget.tsx` (`[{"id","name","size"}]`). */
@Serializable
data class FormAttachmentItem(
    val id: String,
    val name: String,
    val size: Long = 0
)

@Serializable
data class UploadedObjectView(
    val id: String,
    val originalFileName: String? = null,
    val contentLength: Long? = null
)

object FormAttachmentCodec {
    private val codec = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true }
    const val MAX_FILES: Int = 10
    const val MAX_FILE_BYTES: Long = 10L * 1024L * 1024L

    fun parse(raw: JsonElement?): List<FormAttachmentItem> {
        val text = when (raw) {
            null, is JsonNull -> return emptyList()
            is JsonPrimitive -> raw.content
            is JsonArray -> raw.toString()
            else -> return emptyList()
        }.trim()
        if (text.isEmpty() || text == "[]") return emptyList()
        return runCatching {
            codec.decodeFromString(ListSerializer(FormAttachmentItem.serializer()), text)
                .filter { it.id.isNotBlank() }
                .take(MAX_FILES)
        }.getOrElse { emptyList() }
    }

    fun encode(items: List<FormAttachmentItem>): JsonElement? {
        if (items.isEmpty()) return null
        return JsonPrimitive(codec.encodeToString(ListSerializer(FormAttachmentItem.serializer()), items.take(MAX_FILES)))
    }

    fun isImageFileName(name: String): Boolean {
        val ext = name.substringAfterLast('.', "").lowercase()
        return ext in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif")
    }

    fun formatSize(bytes: Long): String = when {
        bytes <= 0L -> "0 B"
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> "${(bytes + 1023L) / 1024L} KB"
        else -> {
            val tenths = (bytes * 10L) / (1024L * 1024L)
            "${tenths / 10}.${tenths % 10} MB"
        }
    }
}

/** Hierarchical option contract matching Web `FormComponents/Standard/model.ts` (`cascader` / `transfer`). */
@Serializable
data class SelectionOption(
    val value: String,
    val label: String,
    val children: List<SelectionOption> = emptyList()
)

object SelectionOptionCodec {
    private val codec = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    fun parseOptions(raw: String?): List<SelectionOption> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val list = codec.decodeFromString(ListSerializer(SelectionOption.serializer()), raw)
            var count = 0
            fun clean(items: List<SelectionOption>, depth: Int): List<SelectionOption> {
                if (depth > 6) return emptyList()
                return items.mapNotNull { item ->
                    if (item.value.isBlank() || ++count > 200) return@mapNotNull null
                    SelectionOption(
                        value = item.value,
                        label = item.label.ifBlank { item.value },
                        children = if (item.children.isNotEmpty()) clean(item.children, depth + 1) else emptyList()
                    )
                }
            }
            clean(list, 1)
        }.getOrElse { emptyList() }
    }

    fun parseSelectedKeys(raw: JsonElement?): List<String> {
        return when (raw) {
            null, is JsonNull -> emptyList()
            is JsonArray -> raw.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.takeIf { s -> s.isNotBlank() } }
            is JsonPrimitive -> {
                val content = raw.content.trim()
                if (content.isEmpty()) return emptyList()
                if (content.startsWith("[")) {
                    runCatching {
                        codec.decodeFromString(ListSerializer(String.serializer()), content)
                            .filter { it.isNotBlank() }
                    }.getOrElse { emptyList() }
                } else {
                    listOf(content)
                }
            }
            else -> emptyList()
        }
    }

    fun encodeSelectedKeys(keys: List<String>): JsonElement? {
        val cleaned = keys.filter { it.isNotBlank() }
        if (cleaned.isEmpty()) return null
        return JsonPrimitive(codec.encodeToString(ListSerializer(String.serializer()), cleaned))
    }

    /** Resolves a cascader value path `["cn","zj","hz"]` to `"中国 / 浙江 / 杭州"`. */
    fun formatPath(options: List<SelectionOption>, keys: List<String>): String {
        if (keys.isEmpty()) return ""
        val labels = mutableListOf<String>()
        var current = options
        for (key in keys) {
            val found = current.firstOrNull { it.value == key }
            if (found != null) {
                labels.add(found.label)
                current = found.children
            } else {
                labels.add(key)
                current = emptyList()
            }
        }
        return labels.joinToString(" / ")
    }

    /** Resolves transfer selected keys `["k1","k2"]` to `"选项1、选项2"`. */
    fun formatMultiple(options: List<SelectionOption>, keys: List<String>): String {
        if (keys.isEmpty()) return ""
        val index = linkedMapOf<String, String>()
        fun collect(list: List<SelectionOption>) {
            for (opt in list) {
                index[opt.value] = opt.label
                if (opt.children.isNotEmpty()) collect(opt.children)
            }
        }
        collect(options)
        return keys.joinToString("、") { index[it] ?: it }
    }
}

/** Schedule rule contract matching Web `FormComponents/ScheduleRule/model.ts`. */
@Serializable
data class ScheduleRuleValue(
    val mode: String = "CRON",
    val fireAt: String? = null,
    val cronExpression: String? = "0 9 * * *",
    val intervalSeconds: Int? = null,
    val timeZone: String = "Asia/Shanghai",
    val calendarCode: String? = null,
    val holidayPolicy: String = "RUN",
    val startAt: String? = null,
    val endAt: String? = null
)

object ScheduleRuleCodec {
    private val codec = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true }

    fun parse(raw: JsonElement?, defaultTimeZone: String = "Asia/Shanghai"): ScheduleRuleValue? {
        val text = when (raw) {
            null, is JsonNull -> return null
            is JsonObject -> raw.toString()
            is JsonPrimitive -> raw.content.trim()
            else -> return null
        }
        if (text.isEmpty()) return null
        return runCatching {
            val decoded = codec.decodeFromString(ScheduleRuleValue.serializer(), text)
            val mode = if (decoded.mode in setOf("ONCE", "CRON", "INTERVAL")) decoded.mode else "CRON"
            val policy = if (decoded.holidayPolicy in setOf("RUN", "SKIP", "NEXT_WORKDAY")) decoded.holidayPolicy else "RUN"
            decoded.copy(
                mode = mode,
                holidayPolicy = policy,
                timeZone = decoded.timeZone.ifBlank { defaultTimeZone },
                cronExpression = if (mode == "CRON") decoded.cronExpression?.takeIf { it.isNotBlank() } ?: "0 9 * * *" else null,
                intervalSeconds = if (mode == "INTERVAL") (decoded.intervalSeconds ?: 300).coerceAtLeast(1) else null,
                fireAt = if (mode == "ONCE") decoded.fireAt?.takeIf { it.isNotBlank() } else null
            )
        }.getOrNull()
    }

    fun encode(rule: ScheduleRuleValue): JsonElement =
        JsonPrimitive(
            codec.encodeToString(
                ScheduleRuleValue.serializer(),
                rule.copy(
                    timeZone = rule.timeZone.ifBlank { "Asia/Shanghai" },
                    fireAt = if (rule.mode == "ONCE") rule.fireAt?.takeIf { it.isNotBlank() } else null,
                    cronExpression = if (rule.mode == "CRON") rule.cronExpression?.takeIf { it.isNotBlank() } ?: "0 9 * * *" else null,
                    intervalSeconds = if (rule.mode == "INTERVAL") (rule.intervalSeconds ?: 300).coerceAtLeast(1) else null,
                    holidayPolicy = if (!rule.calendarCode.isNullOrBlank()) rule.holidayPolicy else "RUN"
                )
            )
        )

    fun formatSummary(raw: JsonElement?, locale: String = "zh-CN"): String {
        val rule = parse(raw) ?: return "—"
        val isEn = locale.startsWith("en", ignoreCase = true)
        val main = when (rule.mode) {
            "ONCE" -> if (!rule.fireAt.isNullOrBlank()) {
                if (isEn) "Once: ${rule.fireAt}" else "单次：${rule.fireAt}"
            } else {
                if (isEn) "Once (unset)" else "单次（未设时间）"
            }
            "INTERVAL" -> {
                val secs = (rule.intervalSeconds ?: 300).coerceAtLeast(1)
                val (v, unit) = when {
                    secs % 86400 == 0 -> secs / 86400 to (if (isEn) "d" else "天")
                    secs % 3600 == 0 -> secs / 3600 to (if (isEn) "h" else "小时")
                    secs % 60 == 0 -> secs / 60 to (if (isEn) "min" else "分钟")
                    else -> secs to (if (isEn) "s" else "秒")
                }
                if (isEn) "Every $v $unit" else "每 $v $unit"
            }
            else -> "Cron: ${rule.cronExpression ?: "0 9 * * *"}"
        }
        val cal = rule.calendarCode?.takeIf { it.isNotBlank() }?.let { code ->
            val pol = when (rule.holidayPolicy) {
                "NEXT_WORKDAY" -> if (isEn) "Next workday" else "节假日顺延"
                "SKIP" -> if (isEn) "Skip holidays" else "节假日跳过"
                else -> if (isEn) "Normal" else "照常"
            }
            if (isEn) " · Cal $code ($pol)" else " · 日历 $code ($pol)"
        }.orEmpty()
        return "$main$cal"
    }
}

/** Platform identity directory picker kinds matching Web `DomainSelectWidget` & `OrganizationSelect`. */
enum class IdentityDirectoryKind {
    USER,
    ROLE,
    ORGANIZATION,
    TENANT
}

data class DirectoryEntityOption(
    val id: String,
    val label: String,
    val subtitle: String? = null,
    val hasChildren: Boolean = false,
    val avatarUrl: String? = null
)

object IdentityDirectoryCodec {
    private val codec = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    fun kindForComponent(componentType: String): IdentityDirectoryKind? = when (componentType) {
        "field.user" -> IdentityDirectoryKind.USER
        "field.role" -> IdentityDirectoryKind.ROLE
        "field.organization" -> IdentityDirectoryKind.ORGANIZATION
        "field.tenant" -> IdentityDirectoryKind.TENANT
        else -> null
    }

    fun isMultiple(field: ApplicationFormRuntimeFieldDefinition, component: FormComponentDefinition?): Boolean {
        if (component?.componentType == "field.organization") return false
        return component?.properties?.get("multiple")?.value?.equals("true", ignoreCase = true) == true ||
            (field.type == FormFieldType.JSON && component?.componentType in setOf("field.user", "field.role", "field.tenant") &&
                component?.properties?.get("multiple")?.value != "false")
    }

    fun parseIds(raw: JsonElement?, multiple: Boolean): List<String> {
        return when (raw) {
            null, is JsonNull -> emptyList()
            is JsonArray -> raw.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { s -> s.isNotEmpty() && !s.all { c -> c == '*' } } }.distinct()
            is JsonPrimitive -> {
                val text = raw.content.trim()
                if (text.isEmpty() || text.all { it == '*' }) return emptyList()
                if (multiple || text.startsWith("[")) {
                    if (text.startsWith("[")) {
                        runCatching {
                            codec.decodeFromString(ListSerializer(String.serializer()), text)
                                .map { it.trim() }
                                .filter { it.isNotEmpty() && !it.all { c -> c == '*' } }
                                .distinct()
                        }.getOrElse { listOf(text) }
                    } else {
                        listOf(text)
                    }
                } else {
                    listOf(text)
                }
            }
            else -> emptyList()
        }
    }

    fun encodeIds(ids: List<String>, multiple: Boolean): JsonElement? {
        val cleaned = ids.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleaned.isEmpty()) return null
        return if (multiple) {
            JsonPrimitive(codec.encodeToString(ListSerializer(String.serializer()), cleaned))
        } else {
            JsonPrimitive(cleaned.first())
        }
    }
}

/** Typed conversion helpers aligned with Web `FormRuntime/choiceValues.ts` and `liveReferenceValues.ts`. */
object FormValueCodec {
    fun typedChoiceElement(type: FormFieldType, choiceValue: String): JsonElement = when (type) {
        FormFieldType.BOOLEAN -> JsonPrimitive(choiceValue.equals("true", ignoreCase = true))
        FormFieldType.INT32 -> choiceValue.toIntOrNull()?.let { JsonPrimitive(it) } ?: JsonPrimitive(choiceValue)
        else -> JsonPrimitive(choiceValue)
    }

    fun toJsonElement(field: ApplicationFormRuntimeFieldDefinition, value: FormValue?): JsonElement? {
        if (value == null || value.kind == FormValueKind.NULL || value.value == null) return null
        return when (field.type) {
            FormFieldType.BOOLEAN -> JsonPrimitive(value.value.equals("true", ignoreCase = true))
            FormFieldType.INT32 -> value.value.toIntOrNull()?.let { JsonPrimitive(it) } ?: JsonPrimitive(value.value)
            else -> JsonPrimitive(value.value)
        }
    }

    fun toTypedFormLiteral(type: FormFieldType, raw: JsonElement?): FormValue? {
        if (raw == null || raw is JsonNull) return null
        val prim = raw as? JsonPrimitive ?: return null
        val text = prim.content
        if (text.isEmpty() || text == "***" || text.length > 2000) return null
        return when (type) {
            FormFieldType.STRING, FormFieldType.TEXT -> FormValue(FormValueKind.STRING, text)
            FormFieldType.BOOLEAN -> {
                val b = prim.booleanOrNull ?: text.lowercase().toBooleanStrictOrNull() ?: return null
                FormValue(FormValueKind.BOOLEAN, b.toString())
            }
            FormFieldType.INT32, FormFieldType.INT64 -> {
                if (!Regex("^-?\\d+$").matches(text)) return null
                FormValue(FormValueKind.INTEGER, text)
            }
            FormFieldType.DECIMAL -> {
                if (ExactDecimal.parseOrNull(text) == null) return null
                FormValue(FormValueKind.DECIMAL, text)
            }
            FormFieldType.DATE -> FormValue(FormValueKind.DATE, text)
            FormFieldType.TIME -> FormValue(FormValueKind.TIME, text)
            FormFieldType.DATETIME -> FormValue(FormValueKind.DATETIME, text)
            FormFieldType.UUID -> FormValue(FormValueKind.UUID, text)
            FormFieldType.JSON -> null
        }
    }

    /** Matches Web `writePolicy.ts` `fieldWriteAllowed(field, currentState)`. */
    fun isFieldWriteAllowed(
        field: ApplicationFormRuntimeFieldDefinition,
        currentState: FormRecordState?
    ): Boolean {
        if (field.calculated == true ||
            field.generatedSerialNumber == true ||
            field.referenceValueMode == "SERVER_SNAPSHOT" ||
            field.referenceValueMode == "LIVE"
        ) {
            return false
        }
        val access = field.access
        if (access != null && !access.allowsWrite(currentState)) return false
        return field.effectiveWritePolicy.allows(currentState)
    }

    /** Matches Web `writePolicy.ts` `fieldOperationHidden(field, state)`. */
    fun isFieldOperationHidden(
        field: ApplicationFormRuntimeFieldDefinition,
        currentState: FormRecordState?
    ): Boolean {
        val access = field.access ?: return false
        return !access.isVisible(currentState)
    }

    /** Matches Web `FormRuntime/calculationPreview.ts` `hasPreviewFields(document)`. */
    fun hasPreviewFields(document: ApplicationFormRuntimeDocument): Boolean =
        document.fields.any { it.calculated == true || it.referenceValueMode == "SERVER_SNAPSHOT" } ||
            document.details.any { d -> d.fields.any { it.calculated == true || it.referenceValueMode == "SERVER_SNAPSHOT" } }
}
