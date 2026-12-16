package org.simplepoint.mobile.form

import kotlinx.datetime.Instant
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull

/** Evaluated dynamic state of one form component after applying declarative rules. */
data class ComponentRuleState(
    val visible: Boolean = true,
    val enabled: Boolean = true,
    val required: Boolean = false
)

/**
 * Intersected effective field policy combining server-projected {@link FormFieldWritePolicy},
 * {@link FormFieldAccess}, calculated/serial-number flags, and dynamic rule state.
 */
data class EffectiveFieldPolicy(
    val visible: Boolean,
    val writable: Boolean,
    val required: Boolean
)

/**
 * Cross-platform evaluator for SimplePoint's 13 declarative {@link FormConditionOperator}s,
 * rule effects, and write-policy intersections — aligned 1:1 with backend Java and Web `conditions.ts`.
 */
object FormConditionEngine {

    /** Evaluates one bounded condition tree against current form values (with optional field types). */
    fun matches(
        condition: FormCondition,
        values: Map<String, JsonElement?>,
        fields: Map<String, ApplicationFormRuntimeFieldDefinition> = emptyMap(),
        depth: Int = 0
    ): Boolean {
        if (depth > 16) return false
        return when (condition.operator) {
            FormConditionOperator.AND ->
                condition.children.all { matches(it, values, fields, depth + 1) }
            FormConditionOperator.OR ->
                condition.children.any { matches(it, values, fields, depth + 1) }
            FormConditionOperator.NOT ->
                condition.children.firstOrNull()?.let { !matches(it, values, fields, depth + 1) } ?: false
            else -> evaluateLeaf(condition, values, fields)
        }
    }

    /** Evaluates all document rules into per-component dynamic visibility/enabled/required state, matching Web `model.ts`. */
    fun evaluateRules(
        document: ApplicationFormRuntimeDocument,
        values: Map<String, JsonElement?>
    ): Map<String, ComponentRuleState> {
        val fieldsById = document.fields.associateBy { it.fieldId }
        val result = linkedMapOf<String, ComponentRuleState>()
        for (rule in document.rules) {
            val matched = matches(rule.condition, values, fieldsById)
            val current = result[rule.targetComponentId] ?: ComponentRuleState()
            result[rule.targetComponentId] = when (rule.effect) {
                FormRuleEffect.SHOW -> current.copy(visible = matched)
                FormRuleEffect.HIDE -> current.copy(visible = !matched)
                FormRuleEffect.ENABLE -> current.copy(enabled = matched)
                FormRuleEffect.DISABLE -> current.copy(enabled = !matched)
                FormRuleEffect.REQUIRE -> current.copy(required = matched)
                FormRuleEffect.OPTIONAL -> current.copy(required = !matched)
            }
        }
        return result
    }

    /**
     * Intersects {@link FormFieldWritePolicy}, {@link FormFieldAccess}, component readOnly flag,
     * calculated/serial-number/reference-mapping/DETAIL_SUM locks, role-projected writability, and dynamic rules.
     */
    fun resolveFieldPolicy(
        field: ApplicationFormRuntimeFieldDefinition,
        componentReadOnly: Boolean,
        ruleState: ComponentRuleState,
        currentRecordState: FormRecordState?,
        canWriteRecord: Boolean,
        roleWritable: Boolean = true,
        isDetailSumTarget: Boolean = false,
        readOnlyView: Boolean = false
    ): EffectiveFieldPolicy {
        val accessVisible = if (readOnlyView) true else (field.access?.isVisible(currentRecordState) ?: true)
        val visible = accessVisible && ruleState.visible
        val accessWritable = field.access?.allowsWrite(currentRecordState) ?: true
        val policyWritable = field.effectiveWritePolicy.allows(currentRecordState)
        val systemLocked = field.calculated == true ||
            field.generatedSerialNumber == true ||
            field.referenceValueMode == "SERVER_SNAPSHOT" ||
            field.referenceValueMode == "LIVE" ||
            isDetailSumTarget
        val writable = visible &&
            !readOnlyView &&
            canWriteRecord &&
            roleWritable &&
            !componentReadOnly &&
            !systemLocked &&
            accessWritable &&
            policyWritable &&
            ruleState.enabled
        val requiredOnCreate = currentRecordState == null &&
            !FormValueCodec.isFieldWriteAllowed(field, FormRecordState.DRAFT) &&
            (field.submitRequired || (ruleState.required && visible))
        val required = visible && writable && (requiredOnCreate || field.submitRequired || ruleState.required)
        return EffectiveFieldPolicy(visible = visible, writable = writable, required = required)
    }

    fun isEmptyValue(value: JsonElement?, type: FormFieldType? = null): Boolean {
        if (value == null || value is JsonNull) return true
        return when (value) {
            is JsonPrimitive -> {
                if (value.isString) value.content.trim().isEmpty() else false
            }
            is JsonArray -> value.isEmpty()
            is JsonObject -> value.isEmpty()
        }
    }

    private fun evaluateLeaf(
        condition: FormCondition,
        values: Map<String, JsonElement?>,
        fields: Map<String, ApplicationFormRuntimeFieldDefinition>
    ): Boolean {
        val fieldId = condition.fieldId ?: return false
        val actual = values[fieldId]
        val fieldType = fields[fieldId]?.type

        if (condition.operator == FormConditionOperator.IS_EMPTY) {
            return isEmptyValue(actual, fieldType)
        }
        if (condition.operator == FormConditionOperator.IS_NOT_EMPTY) {
            return !isEmptyValue(actual, fieldType)
        }

        // Field-to-field comparison when compareFieldId is present
        val compareFieldId = condition.compareFieldId?.takeIf { it.isNotBlank() }
        if (compareFieldId != null) {
            val rightActual = values[compareFieldId]
            val cmp = compareElements(actual, rightActual, fieldType) ?: return false
            return applyComparison(condition.operator, cmp)
        }

        return when (condition.operator) {
            FormConditionOperator.EQUALS -> {
                val expected = condition.values.firstOrNull() ?: return false
                compareToLiteral(actual, expected) == 0
            }
            FormConditionOperator.NOT_EQUALS -> {
                val expected = condition.values.firstOrNull() ?: return false
                val cmp = compareToLiteral(actual, expected)
                cmp != 0
            }
            FormConditionOperator.IN ->
                condition.values.any { compareToLiteral(actual, it) == 0 }
            FormConditionOperator.NOT_IN ->
                condition.values.all { compareToLiteral(actual, it) != 0 }
            FormConditionOperator.GREATER_THAN,
            FormConditionOperator.GREATER_THAN_OR_EQUAL,
            FormConditionOperator.LESS_THAN,
            FormConditionOperator.LESS_THAN_OR_EQUAL -> {
                val expected = condition.values.firstOrNull() ?: return false
                val cmp = compareToLiteral(actual, expected) ?: return false
                applyComparison(condition.operator, cmp)
            }
            else -> false
        }
    }

    private fun applyComparison(operator: FormConditionOperator, cmp: Int): Boolean = when (operator) {
        FormConditionOperator.EQUALS -> cmp == 0
        FormConditionOperator.NOT_EQUALS -> cmp != 0
        FormConditionOperator.GREATER_THAN -> cmp > 0
        FormConditionOperator.GREATER_THAN_OR_EQUAL -> cmp >= 0
        FormConditionOperator.LESS_THAN -> cmp < 0
        FormConditionOperator.LESS_THAN_OR_EQUAL -> cmp <= 0
        else -> false
    }

    private fun compareToLiteral(actual: JsonElement?, expected: FormValue): Int? {
        if (actual == null || actual is JsonNull || expected.kind == FormValueKind.NULL) return null
        val text = expected.value ?: return null
        return when (expected.kind) {
            FormValueKind.INTEGER, FormValueKind.DECIMAL -> {
                val a = ExactDecimal.parseOrNull(primitiveString(actual)) ?: return null
                val b = ExactDecimal.parseOrNull(text) ?: return null
                a.compareTo(b)
            }
            FormValueKind.BOOLEAN -> {
                val a = (actual as? JsonPrimitive)?.booleanOrNull
                    ?: primitiveString(actual)?.lowercase()?.toBooleanStrictOrNull()
                    ?: return null
                val b = text.lowercase().toBooleanStrictOrNull() ?: return null
                if (a == b) 0 else null
            }
            FormValueKind.DATE, FormValueKind.TIME -> {
                val a = primitiveString(actual) ?: return null
                a.compareTo(text)
            }
            FormValueKind.DATETIME -> {
                val aRaw = primitiveString(actual) ?: return null
                val aInst = runCatching { Instant.parse(aRaw) }.getOrNull()
                val bInst = runCatching { Instant.parse(text) }.getOrNull()
                if (aInst != null && bInst != null) aInst.compareTo(bInst) else aRaw.compareTo(text)
            }
            FormValueKind.UUID -> {
                val a = primitiveString(actual)?.lowercase() ?: return null
                a.compareTo(text.lowercase())
            }
            FormValueKind.STRING -> {
                val a = primitiveString(actual) ?: return null
                a.compareTo(text)
            }
            FormValueKind.JSON -> {
                if (actual.toString() == text) 0 else null
            }
            FormValueKind.NULL -> null
        }
    }

    internal fun compareElements(
        left: JsonElement?,
        right: JsonElement?,
        type: FormFieldType?
    ): Int? {
        if (left == null || left is JsonNull || right == null || right is JsonNull) return null
        val aStr = primitiveString(left) ?: return null
        val bStr = primitiveString(right) ?: return null

        // Numeric comparison when type is numeric or both parse cleanly as ExactDecimal
        val isNumericType = type == FormFieldType.DECIMAL || type == FormFieldType.INT32 || type == FormFieldType.INT64
        if (isNumericType || type == null) {
            val da = ExactDecimal.parseOrNull(aStr)
            val db = ExactDecimal.parseOrNull(bStr)
            if (da != null && db != null) return da.compareTo(db)
            if (isNumericType) return null
        }
        if (type == FormFieldType.DATETIME) {
            val ia = runCatching { Instant.parse(aStr) }.getOrNull()
            val ib = runCatching { Instant.parse(bStr) }.getOrNull()
            if (ia != null && ib != null) return ia.compareTo(ib)
        }
        if (type == FormFieldType.UUID) {
            return aStr.lowercase().compareTo(bStr.lowercase())
        }
        return aStr.compareTo(bStr)
    }

    internal fun primitiveString(element: JsonElement?): String? = when (element) {
        is JsonPrimitive -> element.contentOrNull
        else -> null
    }
}
