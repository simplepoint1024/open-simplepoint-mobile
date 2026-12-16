package org.simplepoint.mobile.form

import kotlinx.datetime.Instant
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.simplepoint.mobile.core.location.GeoCoordinateMath

/** One validation failure keyed by stable field/constraint identity. */
data class FormValidationIssue(
    val targetId: String,
    val message: String,
    val constraintId: String? = null
)

/**
 * Client-side pre-flight validation engine mirroring SimplePoint platform standards:
 * - Text lengths strictly count Unicode code points (handles emoji / CJK surrogate pairs).
 * - User regex patterns enforce bounded RE2-safe subset guards before execution (never backtracking ReDoS).
 * - Evaluates client-local aggregate constraints (`RANGE`, `AFTER`, `COMPARE`, `DETAIL_COUNT`,
 *   `DETAIL_RANGE`, `DETAIL_SUM`); cross-record constraints (`NO_OVERLAP`, `RELATION_LIMIT`) remain
 *   server-enforced on submit.
 */
object FormValidationEngine {

    private const val MAX_PATTERN_LENGTH = 512
    private const val MAX_INPUT_FOR_REGEX = 4096

    /** Counts Unicode scalar code points accurately across UTF-16 surrogate pairs. */
    fun countUnicodeCodePoints(text: String): Int {
        var count = 0
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            if (ch.isHighSurrogate() && i + 1 < text.length && text[i + 1].isLowSurrogate()) {
                i += 2
            } else {
                i += 1
            }
            count++
        }
        return count
    }

    /**
     * Rejects non-RE2 features (backreferences, lookarounds) and obvious nested-quantifier ReDoS
     * constructs before running a bounded pattern check on the client.
     */
    fun isSafeBoundedPattern(pattern: String): Boolean {
        if (pattern.length > MAX_PATTERN_LENGTH) return false
        // Disallow backreferences (\1..\9) and lookarounds ((?= (?! (?<= (?<!) not supported by RE2
        if (Regex("""\\[1-9]""").containsMatchIn(pattern)) return false
        if (pattern.contains("(?=") || pattern.contains("(?!") ||
            pattern.contains("(?<=") || pattern.contains("(?<!")
        ) return false
        // Guard against classic nested quantifier backtracking like (a+)+, (a*)*, (.+)+
        if (Regex("""\([^)]*[+*?][^)]*\)[+*{]""").containsMatchIn(pattern)) return false
        return runCatching { Regex(pattern) }.isSuccess
    }

    fun matchesBoundedPattern(pattern: String, input: String): Boolean {
        if (input.length > MAX_INPUT_FOR_REGEX) return false
        if (!isSafeBoundedPattern(pattern)) return true // defer unsafe/unsupported pattern to server RE2
        val regex = Regex(pattern)
        return regex.containsMatchIn(input)
    }

    /**
     * Derives client-side display totals for non-calculated `DETAIL_SUM` parent fields,
     * mirroring Web `FormRuntime/aggregateValidation.ts:deriveFormTotals`.
     */
    fun deriveFormTotals(
        document: ApplicationFormRuntimeDocument,
        values: Map<String, JsonElement?>,
        detailRows: Map<String, List<FormDetailRow>>
    ): Map<String, JsonElement?> {
        val sumRules = document.constraints.filter { it.kind == FormValidationConstraint.Kind.DETAIL_SUM }
        if (sumRules.isEmpty()) return values
        val fieldsById = document.fields.associateBy { it.fieldId }
        val result = values.toMutableMap()
        for (rule in sumRules) {
            val parentId = rule.fieldId ?: continue
            val detailId = rule.detailId ?: continue
            val colId = rule.detailFieldId ?: continue
            if (fieldsById[parentId]?.calculated == true) continue
            val rows = detailRows[detailId] ?: extractDetailRowsFromValues(values[detailId])
            var total = ExactDecimal.ZERO
            var valid = true
            for (row in rows) {
                val cell = row.values[colId]
                if (FormConditionEngine.isEmptyValue(cell)) continue
                val parsed = ExactDecimal.parseOrNull(FormConditionEngine.primitiveString(cell))
                if (parsed == null) {
                    valid = false
                    break
                }
                total += parsed
            }
            result[parentId] = if (valid) JsonPrimitive(total.toString()) else null
        }
        return result
    }

    /** Validates parent fields, owned detail rows (legacy flat-map overload), and aggregate constraints. */
    fun validateRecord(
        document: ApplicationFormRuntimeDocument,
        values: Map<String, JsonElement?>,
        detailRows: Map<String, List<Map<String, JsonElement?>>> = emptyMap(),
        currentRecordState: FormRecordState? = null,
        targetState: FormRecordState = FormRecordState.SUBMITTED,
        canWriteRecord: Boolean = true,
        locale: String = "zh-CN"
    ): List<FormValidationIssue> = validateRecordWithEnvelopes(
        document = document,
        values = values,
        detailRows = detailRows.mapValues { (_, list) -> list.map { FormDetailRow(values = it) } },
        currentRecordState = currentRecordState,
        targetState = targetState,
        canWriteRecord = canWriteRecord,
        locale = locale
    )

    /** Validates parent fields, owned detail-row envelopes, and all client-evaluable aggregate constraints. */
    fun validateRecordWithEnvelopes(
        document: ApplicationFormRuntimeDocument,
        values: Map<String, JsonElement?>,
        detailRows: Map<String, List<FormDetailRow>> = emptyMap(),
        currentRecordState: FormRecordState? = null,
        targetState: FormRecordState = FormRecordState.SUBMITTED,
        canWriteRecord: Boolean = true,
        locale: String = "zh-CN"
    ): List<FormValidationIssue> {
        val issues = mutableListOf<FormValidationIssue>()
        val ruleStates = FormConditionEngine.evaluateRules(document, values)
        val fieldToComponent = mapAllSceneFieldComponents(document)
        val detailSumTargets = document.constraints
            .filter { it.kind == FormValidationConstraint.Kind.DETAIL_SUM }
            .mapNotNull { it.fieldId }
            .toSet()

        // 1. Field-level required, Unicode code point length, and bounded pattern checks
        for (field in document.fields) {
            val comp = fieldToComponent[field.fieldId]
            val ruleState = comp?.let { ruleStates[it.componentId] } ?: ComponentRuleState()
            val policy = FormConditionEngine.resolveFieldPolicy(
                field = field,
                componentReadOnly = comp?.readOnly == true,
                ruleState = ruleState,
                currentRecordState = currentRecordState,
                canWriteRecord = canWriteRecord,
                isDetailSumTarget = field.fieldId in detailSumTargets
            )
            if (!policy.visible) continue
            val value = values[field.fieldId]
            val empty = FormConditionEngine.isEmptyValue(value, field.type)

            if (targetState == FormRecordState.SUBMITTED && policy.required && empty) {
                issues.add(
                    FormValidationIssue(
                        targetId = field.fieldId,
                        message = "请填写${field.localizedLabel(locale)}"
                    )
                )
                continue
            }
            if (empty) continue

            val text = FormConditionEngine.primitiveString(value)
            if (text != null && (field.type == FormFieldType.STRING || field.type == FormFieldType.TEXT)) {
                val cpLen = countUnicodeCodePoints(text)
                field.validation?.minLength?.let { min ->
                    if (cpLen < min) {
                        issues.add(FormValidationIssue(field.fieldId, "${field.localizedLabel(locale)}长度不能少于 $min 个字符"))
                    }
                }
                val effectiveMax = listOfNotNull(field.validation?.maxLength, field.length).minOrNull()
                if (effectiveMax != null && cpLen > effectiveMax) {
                    issues.add(FormValidationIssue(field.fieldId, "${field.localizedLabel(locale)}长度不能超过 $effectiveMax 个字符"))
                }
                field.validation?.pattern?.takeIf { it.isNotBlank() }?.let { pat ->
                    if (!matchesBoundedPattern(pat, text)) {
                        val msg = field.validation.patternMessage?.takeIf { it.isNotBlank() }
                            ?: "${field.localizedLabel(locale)}格式不符合要求"
                        issues.add(FormValidationIssue(field.fieldId, msg))
                    }
                }
            }

            if (comp?.componentType == "field.location") {
                validateLocationValue(field, comp, value, locale, issues)
            }
        }

        // 2. Owned detail-table field checks
        for (detail in document.details) {
            val rows = detailRows[detail.detailId] ?: extractDetailRowsFromValues(values[detail.detailId])
            rows.forEachIndexed { rowIdx, row ->
                val rowState = if (row.id == null) null else currentRecordState
                for (df in detail.fields) {
                    if (df.fieldId in detail.readOnlyFieldIds) continue
                    if (!FormValueCodec.isFieldWriteAllowed(df, rowState)) continue
                    val v = row.values[df.fieldId]
                    val empty = FormConditionEngine.isEmptyValue(v, df.type)
                    if (targetState == FormRecordState.SUBMITTED && df.submitRequired && empty) {
                        issues.add(
                            FormValidationIssue(
                                targetId = "${detail.detailId}[$rowIdx].${df.fieldId}",
                                message = "${detail.localizedLabel(locale)}第 ${rowIdx + 1} 行缺少${df.localizedLabel(locale)}"
                            )
                        )
                    }
                }
            }
        }

        // 3. Aggregate constraints (evaluate all 6 client-local kinds; skip server-only NO_OVERLAP/RELATION_LIMIT
        // and skip constraints referencing calculated fields per Web aggregateValidation.ts)
        if (targetState == FormRecordState.SUBMITTED) {
            val fieldsById = document.fields.associateBy { it.fieldId }
            val detailsById = document.details.associateBy { it.detailId }
            for (c in document.constraints) {
                if (c.condition != null && !FormConditionEngine.matches(c.condition, values, fieldsById)) {
                    continue
                }
                val isCalculated = fieldsById[c.fieldId]?.calculated == true ||
                    fieldsById[c.otherFieldId]?.calculated == true ||
                    detailsById[c.detailId]?.fields?.any { it.fieldId == c.detailFieldId && it.calculated == true } == true
                if (isCalculated) continue
                when (c.kind) {
                    FormValidationConstraint.Kind.RANGE -> validateRange(c, values, issues)
                    FormValidationConstraint.Kind.AFTER -> validateAfter(c, values, fieldsById, issues)
                    FormValidationConstraint.Kind.COMPARE -> validateCompare(c, values, fieldsById, issues)
                    FormValidationConstraint.Kind.DETAIL_COUNT -> validateDetailCount(c, values, detailRows, issues)
                    FormValidationConstraint.Kind.DETAIL_RANGE -> validateDetailRange(c, values, detailRows, issues)
                    FormValidationConstraint.Kind.DETAIL_SUM -> validateDetailSum(c, values, detailRows, issues)
                    FormValidationConstraint.Kind.NO_OVERLAP,
                    FormValidationConstraint.Kind.RELATION_LIMIT -> Unit // Server authoritative across persisted rows
                }
            }
        }

        return issues
    }

    private fun validateRange(
        c: FormValidationConstraint,
        values: Map<String, JsonElement?>,
        issues: MutableList<FormValidationIssue>
    ) {
        val fid = c.fieldId ?: return
        val num = ExactDecimal.parseOrNull(FormConditionEngine.primitiveString(values[fid])) ?: return
        val min = ExactDecimal.parseOrNull(c.minimum)
        val max = ExactDecimal.parseOrNull(c.maximum)
        if ((min != null && num < min) || (max != null && num > max)) {
            issues.add(FormValidationIssue(fid, c.message, c.constraintId))
        }
    }

    private fun validateAfter(
        c: FormValidationConstraint,
        values: Map<String, JsonElement?>,
        fieldsById: Map<String, ApplicationFormRuntimeFieldDefinition>,
        issues: MutableList<FormValidationIssue>
    ) {
        val leftId = c.fieldId ?: return
        val rightId = c.otherFieldId ?: return
        val leftStr = FormConditionEngine.primitiveString(values[leftId]) ?: return
        val rightStr = FormConditionEngine.primitiveString(values[rightId]) ?: return
        val type = fieldsById[leftId]?.type
        val cmp = if (type == FormFieldType.DATETIME) {
            val l = runCatching { Instant.parse(leftStr) }.getOrNull() ?: return
            val r = runCatching { Instant.parse(rightStr) }.getOrNull() ?: return
            l.compareTo(r)
        } else {
            leftStr.compareTo(rightStr)
        }
        if (cmp <= 0) {
            issues.add(FormValidationIssue(leftId, c.message, c.constraintId))
        }
    }

    private fun validateCompare(
        c: FormValidationConstraint,
        values: Map<String, JsonElement?>,
        fieldsById: Map<String, ApplicationFormRuntimeFieldDefinition>,
        issues: MutableList<FormValidationIssue>
    ) {
        val leftId = c.fieldId ?: return
        val rightId = c.otherFieldId ?: return
        val leftStr = FormConditionEngine.primitiveString(values[leftId])?.trim()?.takeIf { it.isNotEmpty() } ?: return
        val rightStr = FormConditionEngine.primitiveString(values[rightId])?.trim()?.takeIf { it.isNotEmpty() } ?: return
        val op = c.operator?.uppercase() ?: return
        val type = fieldsById[leftId]?.type
        val ok = when (type) {
            FormFieldType.DATETIME -> {
                val l = runCatching { Instant.parse(leftStr) }.getOrNull() ?: return
                val r = runCatching { Instant.parse(rightStr) }.getOrNull() ?: return
                compareOrdered(l.compareTo(r), op)
            }
            FormFieldType.DATE, FormFieldType.TIME -> {
                compareOrdered(leftStr.compareTo(rightStr), op)
            }
            FormFieldType.STRING, FormFieldType.TEXT, FormFieldType.UUID -> {
                val eq = leftStr == rightStr
                when (op) {
                    "EQ" -> eq
                    "NE" -> !eq
                    else -> {
                        val lNum = ExactDecimal.parseOrNull(leftStr)
                        val rNum = ExactDecimal.parseOrNull(rightStr)
                        if (lNum != null && rNum != null) compareOrdered(lNum.compareTo(rNum), op) else true
                    }
                }
            }
            else -> {
                val left = ExactDecimal.parseOrNull(leftStr) ?: return
                val right = ExactDecimal.parseOrNull(rightStr) ?: return
                compareOrdered(left.compareTo(right), op)
            }
        }
        if (!ok) {
            issues.add(FormValidationIssue(leftId, c.message, c.constraintId))
        }
    }

    private fun compareOrdered(cmp: Int, op: String): Boolean = when (op) {
        "LT" -> cmp < 0
        "LE" -> cmp <= 0
        "GT" -> cmp > 0
        "GE" -> cmp >= 0
        "EQ" -> cmp == 0
        "NE" -> cmp != 0
        else -> true
    }

    private fun validateDetailCount(
        c: FormValidationConstraint,
        values: Map<String, JsonElement?>,
        detailRows: Map<String, List<FormDetailRow>>,
        issues: MutableList<FormValidationIssue>
    ) {
        val detailId = c.detailId ?: return
        val rows = detailRows[detailId] ?: extractDetailRowsFromValues(values[detailId])
        val count = ExactDecimal.parseOrNull(rows.size.toString()) ?: return
        val min = ExactDecimal.parseOrNull(c.minimum)
        val max = ExactDecimal.parseOrNull(c.maximum)
        if ((min != null && count < min) || (max != null && count > max)) {
            issues.add(FormValidationIssue(detailId, c.message, c.constraintId))
        }
    }

    private fun validateDetailRange(
        c: FormValidationConstraint,
        values: Map<String, JsonElement?>,
        detailRows: Map<String, List<FormDetailRow>>,
        issues: MutableList<FormValidationIssue>
    ) {
        val detailId = c.detailId ?: return
        val colId = c.detailFieldId ?: return
        val rows = detailRows[detailId] ?: extractDetailRowsFromValues(values[detailId])
        val min = ExactDecimal.parseOrNull(c.minimum)
        val max = ExactDecimal.parseOrNull(c.maximum)
        rows.forEachIndexed { idx, row ->
            val num = ExactDecimal.parseOrNull(FormConditionEngine.primitiveString(row.values[colId])) ?: return@forEachIndexed
            if ((min != null && num < min) || (max != null && num > max)) {
                issues.add(FormValidationIssue("$detailId[$idx].$colId", c.message, c.constraintId))
            }
        }
    }

    private fun validateDetailSum(
        c: FormValidationConstraint,
        values: Map<String, JsonElement?>,
        detailRows: Map<String, List<FormDetailRow>>,
        issues: MutableList<FormValidationIssue>
    ) {
        val detailId = c.detailId ?: return
        val colId = c.detailFieldId ?: return
        val parentFieldId = c.fieldId ?: return
        val parentVal = ExactDecimal.parseOrNull(FormConditionEngine.primitiveString(values[parentFieldId])) ?: return
        val rows = detailRows[detailId] ?: extractDetailRowsFromValues(values[detailId])
        var sum = ExactDecimal.ZERO
        for (row in rows) {
            val v = ExactDecimal.parseOrNull(FormConditionEngine.primitiveString(row.values[colId])) ?: continue
            sum += v
        }
        if (sum.compareTo(parentVal) != 0) {
            issues.add(FormValidationIssue(parentFieldId, c.message, c.constraintId))
        }
    }

    private fun extractDetailRowsFromValues(raw: JsonElement?): List<FormDetailRow> {
        val arr = raw as? JsonArray ?: return emptyList()
        return arr.mapNotNull { el -> (el as? JsonObject)?.let { FormDetailRow.fromJsonObject(it) } }
    }

    private fun validateLocationValue(
        field: ApplicationFormRuntimeFieldDefinition,
        comp: FormComponentDefinition,
        value: JsonElement?,
        locale: String,
        issues: MutableList<FormValidationIssue>
    ) {
        val fix = GeoCoordinateMath.parseFieldLocationJson(value)
        if (fix == null || fix.latitude !in -90.0..90.0 || fix.longitude !in -180.0..180.0) {
            issues.add(FormValidationIssue(field.fieldId, "${field.localizedLabel(locale)}包含无效的定位坐标"))
            return
        }
        val rejectMock = comp.properties["rejectMockLocation"]?.value?.lowercase() != "false"
        if (rejectMock && fix.isMockDetected) {
            issues.add(FormValidationIssue(field.fieldId, "${field.localizedLabel(locale)}检测到模拟定位，请关闭模拟位置后重新定位"))
        }
        val maxAccuracy = comp.properties["requireAccuracyMeters"]?.value?.toFloatOrNull()
        if (maxAccuracy != null && maxAccuracy > 0f && fix.accuracyMeters > maxAccuracy) {
            issues.add(
                FormValidationIssue(
                    field.fieldId,
                    "${field.localizedLabel(locale)}定位精度 ${fix.accuracyMeters.toInt()}m 未达到要求（≤ ${maxAccuracy.toInt()}m）"
                )
            )
        }
    }

    private fun mapAllSceneFieldComponents(document: ApplicationFormRuntimeDocument): Map<String, FormComponentDefinition> {
        val map = linkedMapOf<String, FormComponentDefinition>()
        fun walk(node: FormComponentDefinition) {
            node.fieldId?.takeIf { it.isNotBlank() }?.let { if (it !in map) map[it] = node }
            node.children.forEach(::walk)
        }
        document.mainScene()?.root?.let(::walk)
        document.scenes.forEach { scene -> scene.root?.let(::walk) }
        return map
    }
}
