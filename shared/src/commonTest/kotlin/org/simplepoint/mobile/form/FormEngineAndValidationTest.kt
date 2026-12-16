package org.simplepoint.mobile.form

import kotlinx.serialization.json.JsonPrimitive
import org.simplepoint.mobile.core.auth.SecureStringVault
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FormEngineAndValidationTest {

    @Test
    fun exactDecimalPreservesArbitraryPrecisionWithoutFloatDrift() {
        val a = ExactDecimal.parseOrNull("0.1")!!
        val b = ExactDecimal.parseOrNull("0.2")!!
        val c = ExactDecimal.parseOrNull("0.3")!!
        assertEquals(0, (a + b).compareTo(c))

        val huge1 = ExactDecimal.parseOrNull("99999999999999999999999999999.123456")!!
        val huge2 = ExactDecimal.parseOrNull("0.876544")!!
        assertEquals("100000000000000000000000000000", (huge1 + huge2).toString())

        val neg = ExactDecimal.parseOrNull("-12.50")!!
        val pos = ExactDecimal.parseOrNull("5.25")!!
        assertEquals("-7.25", (neg + pos).toString())
        assertTrue(neg < pos)
    }

    @Test
    fun conditionEngineSupportsAll13OperatorsAndFieldToFieldComparison() {
        val values = mapOf(
            "status" to JsonPrimitive("URGENT"),
            "onHandQty" to JsonPrimitive("10"),
            "safetyStock" to JsonPrimitive("15"),
            "emptyNote" to JsonPrimitive("   "),
            "approved" to JsonPrimitive(true)
        )
        val fields = mapOf(
            "onHandQty" to ApplicationFormRuntimeFieldDefinition("onHandQty", "库存", FormFieldType.DECIMAL),
            "safetyStock" to ApplicationFormRuntimeFieldDefinition("safetyStock", "安全库存", FormFieldType.DECIMAL)
        )

        assertTrue(FormConditionEngine.matches(FormCondition(FormConditionOperator.EQUALS, "status", listOf(FormValue(FormValueKind.STRING, "URGENT"))), values, fields))
        assertTrue(FormConditionEngine.matches(FormCondition(FormConditionOperator.NOT_EQUALS, "status", listOf(FormValue(FormValueKind.STRING, "NORMAL"))), values, fields))
        assertTrue(FormConditionEngine.matches(FormCondition(FormConditionOperator.IN, "status", listOf(FormValue(FormValueKind.STRING, "HIGH"), FormValue(FormValueKind.STRING, "URGENT"))), values, fields))
        assertTrue(FormConditionEngine.matches(FormCondition(FormConditionOperator.NOT_IN, "status", listOf(FormValue(FormValueKind.STRING, "LOW"))), values, fields))
        assertTrue(FormConditionEngine.matches(FormCondition(FormConditionOperator.GREATER_THAN, "safetyStock", listOf(FormValue(FormValueKind.DECIMAL, "10.5"))), values, fields))
        assertTrue(FormConditionEngine.matches(FormCondition(FormConditionOperator.GREATER_THAN_OR_EQUAL, "safetyStock", listOf(FormValue(FormValueKind.DECIMAL, "15.00"))), values, fields))
        assertTrue(FormConditionEngine.matches(FormCondition(FormConditionOperator.LESS_THAN, "onHandQty", listOf(FormValue(FormValueKind.DECIMAL, "12"))), values, fields))
        assertTrue(FormConditionEngine.matches(FormCondition(FormConditionOperator.LESS_THAN_OR_EQUAL, "onHandQty", compareFieldId = "safetyStock"), values, fields))
        assertTrue(FormConditionEngine.matches(FormCondition(FormConditionOperator.IS_EMPTY, "emptyNote"), values, fields))
        assertTrue(FormConditionEngine.matches(FormCondition(FormConditionOperator.IS_NOT_EMPTY, "status"), values, fields))

        val compound = FormCondition(
            operator = FormConditionOperator.AND,
            children = listOf(
                FormCondition(
                    operator = FormConditionOperator.OR,
                    children = listOf(
                        FormCondition(FormConditionOperator.EQUALS, "status", listOf(FormValue(FormValueKind.STRING, "LOW"))),
                        FormCondition(FormConditionOperator.EQUALS, "approved", listOf(FormValue(FormValueKind.BOOLEAN, "true")))
                    )
                ),
                FormCondition(
                    operator = FormConditionOperator.NOT,
                    children = listOf(FormCondition(FormConditionOperator.IS_EMPTY, "status"))
                )
            )
        )
        assertTrue(FormConditionEngine.matches(compound, values, fields))
    }

    @Test
    fun writePolicyAndFieldAccessIntersectCorrectlyAcrossLifecycleStates() {
        val untilSubmittedField = ApplicationFormRuntimeFieldDefinition(
            fieldId = "amount",
            label = "金额",
            type = FormFieldType.DECIMAL,
            writePolicy = FormFieldWritePolicy.UNTIL_SUBMITTED
        )
        val createOnlyField = ApplicationFormRuntimeFieldDefinition(
            fieldId = "code",
            label = "单据编码",
            type = FormFieldType.STRING,
            writePolicy = FormFieldWritePolicy.CREATE_ONLY
        )
        val hiddenEditField = ApplicationFormRuntimeFieldDefinition(
            fieldId = "secret",
            label = "内部成本",
            type = FormFieldType.DECIMAL,
            access = FormFieldAccess(readOnly = false, create = FormFieldAccess.CreateMode.WRITE, edit = FormFieldAccess.EditMode.HIDDEN)
        )

        assertTrue(FormConditionEngine.resolveFieldPolicy(untilSubmittedField, false, ComponentRuleState(), FormRecordState.DRAFT, true).writable)
        assertFalse(FormConditionEngine.resolveFieldPolicy(untilSubmittedField, false, ComponentRuleState(), FormRecordState.SUBMITTED, true).writable)

        assertTrue(FormConditionEngine.resolveFieldPolicy(createOnlyField, false, ComponentRuleState(), null, true).writable)
        assertFalse(FormConditionEngine.resolveFieldPolicy(createOnlyField, false, ComponentRuleState(), FormRecordState.DRAFT, true).writable)

        val secretOnEdit = FormConditionEngine.resolveFieldPolicy(hiddenEditField, false, ComponentRuleState(), FormRecordState.DRAFT, true)
        assertFalse(secretOnEdit.visible)
        assertFalse(secretOnEdit.writable)
    }

    @Test
    fun validationCountsUnicodeCodePointsGuardsRe2AndChecksAggregateConstraints() {
        // Surrogate-pair emojis count as 2 code points, not 4 UTF-16 code units
        assertEquals(2, FormValidationEngine.countUnicodeCodePoints("😀👍"))
        assertEquals(4, FormValidationEngine.countUnicodeCodePoints("审批😀👍"))

        // Backtracking / non-RE2 patterns are rejected by bounded guard
        assertFalse(FormValidationEngine.isSafeBoundedPattern("(a+)+$"))
        assertFalse(FormValidationEngine.isSafeBoundedPattern("""(\w+)\1"""))
        assertFalse(FormValidationEngine.isSafeBoundedPattern("(?=abc)abc"))
        assertTrue(FormValidationEngine.isSafeBoundedPattern("^[A-Z]{2}-[0-9]{4}$"))

        val doc = ApplicationFormRuntimeDocument(
            fields = listOf(
                ApplicationFormRuntimeFieldDefinition(
                    fieldId = "code",
                    label = "编码",
                    type = FormFieldType.STRING,
                    submitRequired = true,
                    validation = FormFieldValidation(minLength = 2, maxLength = 8, pattern = "^[A-Z]{2}-[0-9]{4}$", patternMessage = "编码格式须为 XX-0000")
                ),
                ApplicationFormRuntimeFieldDefinition("startDate", "开始日期", FormFieldType.DATE),
                ApplicationFormRuntimeFieldDefinition("endDate", "结束日期", FormFieldType.DATE),
                ApplicationFormRuntimeFieldDefinition("totalAmount", "总金额", FormFieldType.DECIMAL)
            ),
            details = listOf(
                ApplicationFormRuntimeDetailDefinition(
                    detailId = "items",
                    label = "费用明细",
                    fields = listOf(
                        ApplicationFormRuntimeFieldDefinition("lineAmount", "行金额", FormFieldType.DECIMAL, submitRequired = true)
                    )
                )
            ),
            constraints = listOf(
                FormValidationConstraint("c-after", FormValidationConstraint.Kind.AFTER, fieldId = "endDate", otherFieldId = "startDate", message = "结束日期必须晚于开始日期"),
                FormValidationConstraint("c-count", FormValidationConstraint.Kind.DETAIL_COUNT, detailId = "items", minimum = "1", maximum = "10", message = "至少填写一条明细"),
                FormValidationConstraint("c-sum", FormValidationConstraint.Kind.DETAIL_SUM, fieldId = "totalAmount", detailId = "items", detailFieldId = "lineAmount", message = "总金额必须等于明细之和")
            )
        )

        val badIssues = FormValidationEngine.validateRecord(
            document = doc,
            values = mapOf(
                "code" to JsonPrimitive("bad"),
                "startDate" to JsonPrimitive("2026-05-10"),
                "endDate" to JsonPrimitive("2026-05-09"),
                "totalAmount" to JsonPrimitive("100.00")
            ),
            detailRows = mapOf(
                "items" to listOf(mapOf("lineAmount" to JsonPrimitive("60.00")))
            )
        )
        assertTrue(badIssues.any { it.targetId == "code" && it.message.contains("XX-0000") })
        assertTrue(badIssues.any { it.constraintId == "c-after" })
        assertTrue(badIssues.any { it.constraintId == "c-sum" })

        val okIssues = FormValidationEngine.validateRecord(
            document = doc,
            values = mapOf(
                "code" to JsonPrimitive("PO-2026"),
                "startDate" to JsonPrimitive("2026-05-10"),
                "endDate" to JsonPrimitive("2026-05-12"),
                "totalAmount" to JsonPrimitive("100.00")
            ),
            detailRows = mapOf(
                "items" to listOf(
                    mapOf("lineAmount" to JsonPrimitive("60.25")),
                    mapOf("lineAmount" to JsonPrimitive("39.75"))
                )
            )
        )
        assertTrue(okIssues.isEmpty(), "Expected no validation issues, got: $okIssues")
    }

    @Test
    fun flattenerMarkdownSanitizerQueryBuilderAndEncryptedDraftStoreEnforceSecurityInvariants() {
        // Safe Markdown & URL sanitization
        val md = SafeMarkdownSanitizer.sanitizeMarkdown("<script>alert(1)</script>[click](javascript:evil())正常文本")
        assertFalse(md.contains("<script>"))
        assertFalse(md.contains("javascript:"))
        assertTrue(md.contains("正常文本"))
        assertEquals("", SafeMarkdownSanitizer.sanitizeDisplayUrl("javascript:alert(1)"))
        assertEquals("/common/object-storage/images/1?w=256", SafeMarkdownSanitizer.sanitizeDisplayUrl("/common/object-storage/images/1?w=256"))

        // Flattening unknown future component produces safe fallback without crashing
        val doc = ApplicationFormRuntimeDocument(
            fields = listOf(
                ApplicationFormRuntimeFieldDefinition("title", "标题", FormFieldType.STRING),
                ApplicationFormRuntimeFieldDefinition(
                    "hiddenSecret",
                    "隐藏薪资",
                    FormFieldType.DECIMAL,
                    access = FormFieldAccess(create = FormFieldAccess.CreateMode.HIDDEN, edit = FormFieldAccess.EditMode.HIDDEN)
                ),
                ApplicationFormRuntimeFieldDefinition("futureField", "3D模型", FormFieldType.STRING)
            ),
            scenes = listOf(
                FormSceneDefinition(
                    sceneId = "main",
                    root = FormComponentDefinition(
                        componentId = "root",
                        componentType = "layout.form",
                        children = listOf(
                            FormComponentDefinition(
                                componentId = "grid-1",
                                componentType = "layout.grid",
                                children = listOf(
                                    FormComponentDefinition("c-title", "field.text", "1", fieldId = "title", label = "标题"),
                                    FormComponentDefinition("c-future", "field.future_3d", "9", fieldId = "futureField", label = "3D模型")
                                )
                            )
                        )
                    )
                )
            ),
            presentation = FormPresentation(listFieldOrder = listOf("hiddenSecret", "title"))
        )

        val cardConfig = MobileFormLayoutFlattener.deriveRecordCardConfig(doc)
        assertEquals("title", cardConfig.titleFieldId)
        assertFalse(cardConfig.summaryFieldIds.contains("hiddenSecret"))

        val items = MobileFormLayoutFlattener.flatten(doc, emptyMap(), null, canWriteRecord = true)
        assertEquals(2, items.size)
        assertIs<MobileRenderItem.FieldItem>(items[0])
        assertIs<MobileRenderItem.UnsupportedFallback>(items[1])

        // Query builder enforces standard page size 50, uses empty fieldIds (server projects authorized persistent columns), and excludes hidden fields
        val query = FormQueryBuilder.buildListQuery(doc, page = 0, size = 17, keyword = "采购")
        assertEquals(50, query.size)
        assertTrue(query.fieldIds.isEmpty())
        assertNotNull(query.filter)

        // EncryptedDraftStore NEVER stores HIDDEN or MASKED fields and clears on scope switch
        val vaultMap = mutableMapOf<String, String>()
        val vault = object : SecureStringVault {
            override fun readString(key: String): String? = vaultMap[key]
            override fun writeString(key: String, value: String) { vaultMap[key] = value }
            override fun deleteKey(key: String) { vaultMap.remove(key) }
        }
        val draftStore = EncryptedDraftStore(vault = vault)
        val saved = draftStore.saveDraft(
            serverId = "sp-1",
            tenantId = "t-1",
            applicationId = "app-1",
            pageId = "page-1",
            recordId = null,
            document = doc,
            formVersion = 1,
            rawValues = mapOf(
                "title" to JsonPrimitive("差旅报销"),
                "hiddenSecret" to JsonPrimitive("99999"),
                "futureField" to JsonPrimitive("masked-value")
            ),
            maskedFieldIds = setOf("futureField")
        )
        assertEquals(setOf("title"), saved.values.keys)
        assertNotNull(draftStore.loadDraft("sp-1", "t-1", "page-1", null))

        // Tenant switch purges encrypted drafts
        draftStore.clearScope(serverId = "sp-1", tenantId = "t-1")
        assertNull(draftStore.loadDraft("sp-1", "t-1", "page-1", null))
        assertTrue(vaultMap.isEmpty())
    }

    @Test
    fun pcParityCoversShowHideRulesMatrixCascaderTransferAttachmentsScheduleAndFormatting() {
        // 1. SHOW rule hides target when condition is FALSE, shows when TRUE (matching Web model.ts)
        val doc = ApplicationFormRuntimeDocument(
            fields = listOf(
                ApplicationFormRuntimeFieldDefinition("kind", "单据类型", FormFieldType.STRING),
                ApplicationFormRuntimeFieldDefinition("reason", "加急原因", FormFieldType.STRING),
                ApplicationFormRuntimeFieldDefinition("region", "所在地区", FormFieldType.JSON),
                ApplicationFormRuntimeFieldDefinition("tags", "标签", FormFieldType.JSON),
                ApplicationFormRuntimeFieldDefinition("files", "附件", FormFieldType.JSON),
                ApplicationFormRuntimeFieldDefinition("schedule", "调度规则", FormFieldType.JSON),
                ApplicationFormRuntimeFieldDefinition("supplierId", "供应商", FormFieldType.UUID, reference = FormRuntimeReference("rel-sup", allowDrillThrough = true)),
                ApplicationFormRuntimeFieldDefinition("ownerId", "负责人", FormFieldType.STRING),
                ApplicationFormRuntimeFieldDefinition("total", "总计", FormFieldType.DECIMAL)
            ),
            details = listOf(
                ApplicationFormRuntimeDetailDefinition(
                    detailId = "lines",
                    label = "明细",
                    fields = listOf(ApplicationFormRuntimeFieldDefinition("amt", "金额", FormFieldType.DECIMAL))
                )
            ),
            scenes = listOf(
                FormSceneDefinition(
                    sceneId = "main",
                    root = FormComponentDefinition(
                        componentId = "root",
                        componentType = "layout.form",
                        children = listOf(
                            FormComponentDefinition("c-kind", "field.text", "1", fieldId = "kind"),
                            FormComponentDefinition("c-reason", "field.text", "1", fieldId = "reason"),
                            FormComponentDefinition(
                                componentId = "m-1",
                                componentType = "layout.matrix",
                                properties = mapOf("rows" to FormValue(FormValueKind.INTEGER, "1"), "columns" to FormValue(FormValueKind.INTEGER, "2")),
                                children = listOf(
                                    FormComponentDefinition(
                                        componentId = "cell-1",
                                        componentType = "layout.cell",
                                        children = listOf(
                                            FormComponentDefinition(
                                                componentId = "c-region",
                                                componentType = "field.cascader",
                                                fieldId = "region",
                                                properties = mapOf(
                                                    "options" to FormValue(
                                                        FormValueKind.STRING,
                                                        """[{"value":"cn","label":"中国","children":[{"value":"zj","label":"浙江","children":[{"value":"hz","label":"杭州"}]}]}]"""
                                                    )
                                                )
                                            )
                                        )
                                    ),
                                    FormComponentDefinition(
                                        componentId = "cell-2",
                                        componentType = "layout.cell",
                                        children = listOf(
                                            FormComponentDefinition(
                                                componentId = "c-tags",
                                                componentType = "field.transfer",
                                                fieldId = "tags",
                                                properties = mapOf(
                                                    "options" to FormValue(
                                                        FormValueKind.STRING,
                                                        """[{"value":"vip","label":"重点客户"},{"value":"rush","label":"加急"}]"""
                                                    )
                                                )
                                            )
                                        )
                                    )
                                )
                            ),
                            FormComponentDefinition("c-files", "field.attachment", "1", fieldId = "files"),
                            FormComponentDefinition("c-schedule", "field.schedule-rule", "1", fieldId = "schedule"),
                            FormComponentDefinition("c-owner", "field.user", "1", fieldId = "ownerId"),
                            FormComponentDefinition("c-total", "field.number", "1", fieldId = "total")
                        )
                    )
                )
            ),
            rules = listOf(
                FormRuleDefinition(
                    ruleId = "r-show-reason",
                    targetComponentId = "c-reason",
                    effect = FormRuleEffect.SHOW,
                    condition = FormCondition(FormConditionOperator.EQUALS, "kind", listOf(FormValue(FormValueKind.STRING, "URGENT")))
                )
            ),
            constraints = listOf(
                FormValidationConstraint("c-sum", FormValidationConstraint.Kind.DETAIL_SUM, fieldId = "total", detailId = "lines", detailFieldId = "amt", message = "总计不一致")
            )
        )

        val hiddenItems = MobileFormLayoutFlattener.flatten(doc, mapOf("kind" to JsonPrimitive("NORMAL")), null, true)
        assertFalse(hiddenItems.any { it is MobileRenderItem.FieldItem && it.field.fieldId == "reason" })
        assertTrue(hiddenItems.any { it is MobileRenderItem.MatrixContainer && it.columns == 2 && it.cells.size == 2 })
        // DETAIL_SUM target field is automatically read-only locked
        val totalItem = hiddenItems.filterIsInstance<MobileRenderItem.FieldItem>().first { it.field.fieldId == "total" }
        assertFalse(totalItem.policy.writable)

        val shownItems = MobileFormLayoutFlattener.flatten(doc, mapOf("kind" to JsonPrimitive("URGENT")), null, true)
        assertTrue(shownItems.any { it is MobileRenderItem.FieldItem && it.field.fieldId == "reason" })

        // 2. Cascader, Transfer, Attachment, ScheduleRule, ReferenceSnapshot & Identity formatting (zero raw JSON/UUIDs!)
        val record = ApplicationFormRecordView(
            id = "rec-99",
            version = 1,
            state = FormRecordState.SUBMITTED,
            values = kotlinx.serialization.json.JsonObject(
                mapOf(
                    "region" to JsonPrimitive("""["cn","zj","hz"]"""),
                    "tags" to JsonPrimitive("""["vip","rush"]"""),
                    "files" to JsonPrimitive("""[{"id":"f-1","name":"合同.pdf","size":2048},{"id":"f-2","name":"发票.png","size":4096}]"""),
                    "schedule" to JsonPrimitive("""{"mode":"INTERVAL","intervalSeconds":900,"timeZone":"Asia/Shanghai","holidayPolicy":"RUN"}"""),
                    "supplierId" to JsonPrimitive("sup-uuid-1"),
                    "ownerId" to JsonPrimitive("user-uuid-1")
                )
            ),
            referenceSnapshots = listOf(
                FormReferenceSnapshot(relationId = "rel-sup", targetRecordId = "sup-uuid-1", label = "星辰科技有限公司")
            )
        )
        assertEquals("中国 / 浙江 / 杭州", MobileFormLayoutFlattener.formatRecordFieldDisplay(record, doc.fieldById("region")!!, "zh-CN", doc))
        assertEquals("重点客户、加急", MobileFormLayoutFlattener.formatRecordFieldDisplay(record, doc.fieldById("tags")!!, "zh-CN", doc))
        assertEquals("合同.pdf 等 2 个附件", MobileFormLayoutFlattener.formatRecordFieldDisplay(record, doc.fieldById("files")!!, "zh-CN", doc))
        assertEquals("每 15 分钟", MobileFormLayoutFlattener.formatRecordFieldDisplay(record, doc.fieldById("schedule")!!, "zh-CN", doc))
        assertEquals("星辰科技有限公司", MobileFormLayoutFlattener.formatRecordFieldDisplay(record, doc.fieldById("supplierId")!!, "zh-CN", doc))
        assertEquals(
            "张三",
            MobileFormLayoutFlattener.formatRecordFieldDisplay(
                record = record,
                field = doc.fieldById("ownerId")!!,
                locale = "zh-CN",
                document = doc,
                resolvedIdentityLabels = mapOf("USER:user-uuid-1" to "张三")
            )
        )

        // 3. deriveFormTotals computes exact DETAIL_SUM automatically on detail envelopes
        val derived = FormValidationEngine.deriveFormTotals(
            doc,
            emptyMap(),
            mapOf(
                "lines" to listOf(
                    FormDetailRow(id = "r1", version = 1, values = mapOf("amt" to JsonPrimitive("12.34"))),
                    FormDetailRow(id = null, version = null, values = mapOf("amt" to JsonPrimitive("87.66")))
                )
            )
        )
        assertEquals(0, ExactDecimal.parseOrNull((derived["total"] as? JsonPrimitive)?.content)!!.compareTo(ExactDecimal.parseOrNull("100.00")!!))
    }

    @Test
    fun queryBuilderExcludesTransientLiveFieldsAndJsonCodecCoercesJacksonNulls() {
        val doc = ApplicationFormRuntimeDocument(
            fields = listOf(
                ApplicationFormRuntimeFieldDefinition("title", "会议主题", FormFieldType.STRING),
                ApplicationFormRuntimeFieldDefinition(
                    fieldId = "roomId",
                    label = "预定会议室",
                    type = FormFieldType.UUID,
                    reference = FormRuntimeReference(
                        relationId = "rel_book_room",
                        mappings = listOf(FormRuntimeReference.Mapping("m1", "roomLocation", "LIVE"))
                    )
                ),
                ApplicationFormRuntimeFieldDefinition(
                    fieldId = "roomLocation",
                    label = "会议室位置",
                    type = FormFieldType.STRING,
                    referenceValueMode = "LIVE"
                ),
                ApplicationFormRuntimeFieldDefinition("organizerId", "预定人", FormFieldType.STRING)
            ),
            scenes = listOf(
                FormSceneDefinition(
                    sceneId = "main",
                    root = FormComponentDefinition(
                        componentId = "root",
                        componentType = "layout.form",
                        children = listOf(
                            FormComponentDefinition("c1", "field.text", "1", fieldId = "title"),
                            FormComponentDefinition("c2", "field.reference", "1", fieldId = "roomId"),
                            FormComponentDefinition("c3", "field.text", "1", fieldId = "roomLocation"),
                            FormComponentDefinition("c4", "field.user", "1", fieldId = "organizerId")
                        )
                    )
                )
            )
        )

        val query = FormQueryBuilder.buildListQuery(doc, page = 0, size = 50, keyword = "评审")
        assertTrue(query.fieldIds.isEmpty())
        assertEquals("title", query.filter?.fieldId)

        // JsonNull must NEVER turn into literal string "null" in condition engine
        assertNull(FormConditionEngine.primitiveString(kotlinx.serialization.json.JsonNull))

        // Jackson explicit nulls coerce cleanly to Kotlin defaults
        val decodedOpt = org.simplepoint.mobile.core.network.defaultSimplePointJson.decodeFromString(
            FormReferenceOption.serializer(),
            """{"id":"11111111-1111-1111-1111-111111111111","version":1,"label":null,"values":{}}"""
        )
        assertEquals("", decodedOpt.label)

        val decodedConstraint = org.simplepoint.mobile.core.network.defaultSimplePointJson.decodeFromString(
            FormValidationConstraint.serializer(),
            """{"constraintId":"c1","kind":"NO_OVERLAP","message":"冲突","scopeFieldIds":null,"excludeValues":null}"""
        )
        assertTrue(decodedConstraint.scopeFieldIds.isEmpty())
        assertTrue(decodedConstraint.excludeValues.isEmpty())
    }
}
