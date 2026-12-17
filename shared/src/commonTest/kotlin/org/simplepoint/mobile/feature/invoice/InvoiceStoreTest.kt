package org.simplepoint.mobile.feature.invoice

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import org.simplepoint.mobile.SimplePointMobileRuntime
import org.simplepoint.mobile.core.auth.AuthSessionTokens
import org.simplepoint.mobile.core.auth.InMemorySecureTokenStore
import org.simplepoint.mobile.core.auth.OAuth2PkceCoordinator
import org.simplepoint.mobile.core.auth.TenantWorkspaceContext
import org.simplepoint.mobile.core.auth.WorkspaceScopeType
import org.simplepoint.mobile.core.network.SimplePointHttpClient
import org.simplepoint.mobile.core.server.MobileDiscoveryDocument
import org.simplepoint.mobile.core.server.MobileEndpointCatalog
import org.simplepoint.mobile.core.server.MobileOAuthMetadata
import org.simplepoint.mobile.core.server.MobileServerCapabilities
import org.simplepoint.mobile.feature.app.AppFormRuntimeStore
import org.simplepoint.mobile.form.ApplicationFormRuntimeCapabilities
import org.simplepoint.mobile.form.ApplicationFormRuntimeDocument
import org.simplepoint.mobile.form.ApplicationFormRuntimeFieldDefinition
import org.simplepoint.mobile.form.ApplicationFormRuntimeView
import org.simplepoint.mobile.form.FormComponentDefinition
import org.simplepoint.mobile.form.FormFieldType
import org.simplepoint.mobile.form.FormSceneDefinition
import org.simplepoint.mobile.form.FormSceneType
import org.simplepoint.mobile.form.FormValue
import org.simplepoint.mobile.form.FormValueKind
import org.simplepoint.mobile.form.MobileFormLayoutFlattener
import org.simplepoint.mobile.form.MobileRenderItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class InvoiceStoreTest {

    private val discovery = MobileDiscoveryDocument(
        schemaVersion = "1",
        serverId = "srv-inv-1",
        serverName = "Acme ERP",
        deploymentMode = "standalone",
        apiBaseUrl = "https://acme.example.com",
        oauth = MobileOAuthMetadata(
            issuer = "https://acme.example.com",
            authorizationEndpoint = "https://acme.example.com/oauth2/authorize",
            tokenEndpoint = "https://acme.example.com/oauth2/token",
            revocationEndpoint = "https://acme.example.com/oauth2/revoke",
            userInfoEndpoint = "https://acme.example.com/userinfo",
            jwksUri = "https://acme.example.com/oauth2/jwks",
            clientId = "simplepoint-mobile",
            redirectUri = "simplepoint://oauth/callback",
            postLogoutRedirectUri = "simplepoint://oauth/logout",
            scopes = listOf("openid", "profile"),
            pkceRequired = true,
            pkceCodeChallengeMethod = "S256",
            refreshTokenRotation = true
        ),
        endpoints = MobileEndpointCatalog(
            serviceRoutes = "/common/resources/service-routes",
            personalOverview = "/common/personal/overview",
            notificationsInbox = "/common/notifications/inbox",
            notificationsStream = "/common/notifications/stream",
            mobileDevices = "/common/notifications/devices",
            invoice = "/common/invoice",
            workflowPending = "/workflow/tasks/pending",
            workflowCompleted = "/workflow/tasks/completed",
            analytics = "/app/analytics"
        ),
        capabilities = MobileServerCapabilities(
            bearerApi = true,
            workflow = true,
            lowcodeForms = true,
            analytics = true,
            notifications = true,
            mobilePush = true,
            attendance = false,
            invoice = true
        ),
        minSupportedAppVersion = "1.0.0"
    )

    private val workspace = TenantWorkspaceContext(
        serverId = "srv-inv-1",
        userId = "u-zhangsan",
        scopeType = WorkspaceScopeType.TENANT,
        tenantId = "t-acme",
        contextId = "ctx-acme"
    )

    private val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())

    private fun sampleInvoiceJson(
        id: String,
        invoiceNo: String = "24442000000012345678",
        total: String = "1060.00",
        avail: String = "1060.00",
        verifyStatus: String = "SANDBOX_VERIFIED"
    ): String = """
        {
          "id": "$id",
          "tenantId": "t-acme",
          "invoiceCategory": "DIGITAL_VAT_SPECIAL",
          "invoiceNo": "$invoiceNo",
          "issueDate": "2026-12-15",
          "buyerName": "北京简单点科技有限公司",
          "sellerName": "深圳某某大酒店有限公司",
          "totalAmount": $total,
          "amountExclTax": 1000.00,
          "taxAmount": 60.00,
          "availableGross": $avail,
          "availableNet": 1000.00,
          "availableTax": 60.00,
          "usageStatus": "UNUSED",
          "verifyStatus": "$verifyStatus",
          "ownershipScope": "PRIVATE",
          "canEdit": true,
          "canShare": true,
          "activeShareCount": 0,
          "activeAllocationCount": 0,
          "lines": [
            {
              "id": "line-1",
              "invoiceId": "$id",
              "lineNo": 1,
              "goodsName": "*住宿服务*标准间住宿费",
              "taxRate": 0.06,
              "deductibleDefault": true,
              "lineNet": 600.00,
              "lineTax": 36.00,
              "lineGross": 636.00,
              "availableGross": 636.00,
              "availableNet": 600.00,
              "availableTax": 36.00
            },
            {
              "id": "line-2",
              "invoiceId": "$id",
              "lineNo": 2,
              "goodsName": "*餐饮服务*商务晚餐",
              "taxRate": 0.06,
              "deductibleDefault": false,
              "lineNet": 400.00,
              "lineTax": 24.00,
              "lineGross": 424.00,
              "availableGross": 424.00,
              "availableNet": 400.00,
              "availableTax": 24.00
            }
          ],
          "complianceReport": {
            "overallLevel": "PASS",
            "items": [
              {"ruleCode": "BUYER_MATCH", "level": "PASS", "message": "购方抬头与税号一致"}
            ]
          }
        }
    """.trimIndent()

    @Test
    fun walletPaginationSummaryAndLoadMoreErrorRecoveryWorkWithWrappedAndDirectEnvelopes() = runTest {
        var failSecondPage = true
        val seenQueries = mutableListOf<String>()

        val engine = MockEngine { req ->
            val path = req.url.encodedPath
            when {
                path == "/common/invoice/wallet/summary" -> respond(
                    // Wrapped {data: ...} with alias fields
                    content = """{"code":200,"data":{"unusedCount":4,"partiallyUsedCount":1,"sharedWithMeCount":2,"totalAvailableGross":1696.50,"openRiskCount":1}}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                path == "/common/invoice/wallet" -> {
                    val page = req.url.parameters["page"]?.toIntOrNull() ?: 0
                    val size = req.url.parameters["size"]?.toIntOrNull() ?: 20
                    seenQueries.add("scope=${req.url.parameters["scope"]}&page=$page&size=$size")
                    when {
                        page == 0 -> respond(
                            content = """{"content":[${sampleInvoiceJson("inv-1")}],"page":0,"size":20,"totalElements":2,"totalPages":2}""",
                            status = HttpStatusCode.OK,
                            headers = jsonHeaders
                        )
                        page == 1 && failSecondPage -> respond(
                            content = """{"code":"ERR","message":"网络超时"}""",
                            status = HttpStatusCode.ServiceUnavailable,
                            headers = jsonHeaders
                        )
                        else -> respond(
                            // Spring Page `number` field wrapped in `{data:...}`
                            content = """{"data":{"content":[${sampleInvoiceJson("inv-2", invoiceNo = "24442000000088889999")}],"number":1,"size":20,"totalElements":2}}""",
                            status = HttpStatusCode.OK,
                            headers = jsonHeaders
                        )
                    }
                }
                else -> respond("""{"message":"unexpected $path"}""", HttpStatusCode.NotFound, jsonHeaders)
            }
        }

        val store = createStore(engine)
        val summary = store.loadSummary(discovery, workspace).getOrThrow()
        assertEquals(5L, summary.availableCount)
        assertEquals(1696.50, summary.totalAvailableGross)
        assertEquals(2L, summary.sharedWithMeCount)
        assertEquals(1L, summary.openRiskCount)

        store.loadWallet(discovery, workspace, scope = InvoiceWalletScope.MINE)
        assertEquals(1, store.state.value.items.size)
        assertEquals(2L, store.state.value.totalElements)
        assertTrue(store.state.value.hasMore)
        assertEquals("scope=MINE&page=0&size=20", seenQueries.first())

        // Page 1 fails -> records loadMoreError while keeping page 0 items intact
        store.loadMoreWallet(discovery, workspace)
        assertEquals(1, store.state.value.items.size)
        assertNotNull(store.state.value.loadMoreError)
        assertTrue(store.state.value.hasMore)

        // Retry page 1 succeeds -> appends & clears loadMoreError
        failSecondPage = false
        store.loadMoreWallet(discovery, workspace)
        assertEquals(2, store.state.value.items.size)
        assertNull(store.state.value.loadMoreError)
        assertFalse(store.state.value.hasMore)
        assertEquals(listOf("inv-1", "inv-2"), store.state.value.items.map { it.id })
    }

    @Test
    fun duplicateReusableUploadAndVerifyAndManualCreationUpdateStoreCleanly() = runTest {
        val engine = MockEngine { req ->
            val path = req.url.encodedPath
            when {
                path == "/common/invoice/wallet/upload" && req.method == HttpMethod.Post -> respond(
                    content = """
                        {
                          "duplicateReusable": true,
                          "existingInvoiceId": "inv-dup-1",
                          "existingAvailableGross": 424.00,
                          "existingInvoice": ${sampleInvoiceJson("inv-dup-1", avail = "424.00", verifyStatus = "UNVERIFIED")},
                          "savedInvoices": [],
                          "warnings": ["发票已存在，可直接复用剩余额度"]
                        }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                path == "/common/invoice/wallet/summary" -> respond(
                    content = """{"totalOwnCount":1,"unusedCount":0,"partiallyUsedCount":1,"ownAvailableGross":424.00,"sharedWithMeCount":0,"openRiskAlertCount":0}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                path == "/common/invoice/inv-dup-1/verify" && req.method == HttpMethod.Post -> respond(
                    content = """{"id":"ver-1","invoiceId":"inv-dup-1","verifyStage":"MANUAL","verifyStatus":"VERIFIED","message":"税局核验通过","verifiedAt":"2026-12-17T08:00:00Z"}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                path == "/common/invoice/wallet/manual" && req.method == HttpMethod.Post -> respond(
                    content = sampleInvoiceJson("inv-manual-1", invoiceNo = "24442000000055556666", total = "200.00", avail = "200.00"),
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                else -> respond("""{"message":"unexpected $path"}""", HttpStatusCode.NotFound, jsonHeaders)
            }
        }

        val store = createStore(engine)
        val upload = store.uploadInvoiceFile(
            discovery = discovery,
            workspace = workspace,
            bytes = "<EInvoice/>".encodeToByteArray(),
            filename = "hotel.xml",
            contentType = "application/xml"
        ).getOrThrow()

        assertTrue(upload.duplicateReusable)
        assertEquals("inv-dup-1", upload.existingInvoiceId)
        assertEquals(424.00, upload.existingAvailableGross)
        assertTrue(store.state.value.statusMessage.orEmpty().contains("424.00"))
        assertEquals(1, store.state.value.items.size)
        assertEquals(InvoiceVerifyStatus.UNVERIFIED, store.state.value.items.first().verifyStatus)

        // Manual verification updates cached verify status immediately
        val verified = store.verifyInvoice(discovery, workspace, "inv-dup-1").getOrThrow()
        assertEquals(InvoiceVerifyStatus.VERIFIED, verified.verifyStatus)
        assertEquals(InvoiceVerifyStatus.VERIFIED, store.state.value.items.first().verifyStatus)

        // Manual invoice creation prepends into wallet
        val created = store.createManualInvoice(
            discovery,
            workspace,
            CreateManualInvoiceCommand(
                invoiceCategory = InvoiceCategory.RAIL,
                invoiceNo = "24442000000055556666",
                sellerName = "中国铁路",
                totalAmount = 200.0
            )
        ).getOrThrow()
        assertEquals("inv-manual-1", created.id)
        assertEquals(2, store.state.value.items.size)
    }

    @Test
    fun sharingPreviewTraceabilityAndScopeClearingWorkEndToEnd() = runTest {
        val engine = MockEngine { req ->
            val path = req.url.encodedPath
            when {
                path == "/common/invoice/inv-1/shares" && req.method == HttpMethod.Get -> respond(
                    content = """[{"id":"g-1","invoiceId":"inv-1","grantTargetType":"USER","grantTargetId":"u-lisi","grantTargetName":"李四","maxShareGross":424.00,"grantStatus":"ACTIVE"}]""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                path == "/common/invoice/inv-1/shares" && req.method == HttpMethod.Post -> respond(
                    content = """{"id":"g-2","invoiceId":"inv-1","grantTargetType":"DEPARTMENT","grantTargetId":"dept-fin","grantTargetName":"财务部","grantStatus":"ACTIVE"}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                path == "/common/invoice/inv-1/shares/g-1" && req.method == HttpMethod.Delete -> respond(
                    content = "",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                path == "/common/invoice/allocations/preview" && req.method == HttpMethod.Post -> respond(
                    content = """
                        {
                          "items": [
                            {
                              "invoiceId": "inv-1",
                              "invoiceLineId": "line-1",
                              "splitMode": "BY_LINE",
                              "allocatedGross": 636.00,
                              "allocatedNet": 600.00,
                              "allocatedTax": 36.00,
                              "taxDeductible": true,
                              "deductibleTaxAmount": 36.00,
                              "budgetBasis": "EXCL_DEDUCTIBLE_TAX",
                              "expenseBookAmount": 600.00,
                              "tailAdjusted": false
                            }
                          ],
                          "grossTotal": 636.00,
                          "netTotal": 600.00,
                          "taxTotal": 36.00,
                          "deductibleTaxTotal": 36.00,
                          "expenseBookTotal": 600.00,
                          "complianceReport": {"overallLevel": "PASS", "items": []},
                          "blocked": false
                        }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                path == "/common/invoice/allocations/trace/invoice/inv-1" && req.method == HttpMethod.Get -> respond(
                    content = """
                        {
                          "invoice": ${sampleInvoiceJson("inv-1", avail = "424.00")},
                          "allocations": [
                            {
                              "id": "alloc-1",
                              "invoiceId": "inv-1",
                              "invoiceLineId": "line-1",
                              "splitMode": "BY_LINE",
                              "sourceRecordId": "EXP-2026-001",
                              "claimantUserId": "u-zhangsan",
                              "allocatedGross": 636.00,
                              "allocatedNet": 600.00,
                              "allocatedTax": 36.00,
                              "taxDeductible": true,
                              "deductibleTaxAmount": 36.00,
                              "budgetBasis": "EXCL_DEDUCTIBLE_TAX",
                              "expenseBookAmount": 600.00,
                              "allocationStatus": "RESERVED"
                            }
                          ],
                          "events": [
                            {"id": "ev-1", "allocationId": "alloc-1", "invoiceId": "inv-1", "eventType": "RESERVE", "deltaGross": 636.00, "afterStatus": "RESERVED", "reason": "差旅报销预占"}
                          ],
                          "reservedTotal": 636.00,
                          "consumedTotal": 0.00,
                          "releasedTotal": 0.00,
                          "availableTotal": 424.00,
                          "balanced": true,
                          "balanceSummary": "账目守恒：已核销 ¥0.00 + 预占 ¥636.00 + 剩余 ¥424.00 = 票面 ¥1060.00"
                        }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                else -> respond("""{"message":"unexpected $path"}""", HttpStatusCode.NotFound, jsonHeaders)
            }
        }

        val store = createStore(engine)

        // Shares load, create & revoke
        val shares = store.loadShares(discovery, workspace, "inv-1").getOrThrow()
        assertEquals(1, shares.size)
        assertEquals("李四", shares.first().grantTargetName)

        val granted = store.shareInvoice(
            discovery, workspace, "inv-1", ShareTargetType.DEPARTMENT, "dept-fin", "财务部", null
        ).getOrThrow()
        assertEquals("g-2", granted.id)
        assertEquals(2, store.state.value.shares.size)

        store.revokeShare(discovery, workspace, "inv-1", "g-1").getOrThrow()
        assertFalse(store.state.value.shares.first { it.id == "g-1" }.isActive)

        // Split preview + canonical field.invoice@1 JSON encoding & human-readable summary
        val preview = store.previewSplit(
            discovery,
            workspace,
            items = listOf(
                InvoiceAllocationPreviewItem(
                    invoiceId = "inv-1",
                    invoiceLineId = "line-1",
                    splitMode = SplitMode.BY_LINE,
                    requestedGross = 636.00
                )
            ),
            budgetBasisOverride = BudgetBasis.EXCL_DEDUCTIBLE_TAX
        ).getOrThrow()
        assertEquals(636.00, preview.grossTotal)
        assertEquals(600.00, preview.expenseBookTotal)
        assertEquals(36.00, preview.deductibleTaxTotal)
        assertFalse(preview.blocked)

        val trace = store.loadTraceability(discovery, workspace, "inv-1").getOrThrow()
        assertTrue(trace.balanced)
        assertEquals(424.00, trace.availableTotal)
        assertEquals(1, trace.allocations.size)
        assertEquals(1, trace.events.size)

        val payload = InvoiceFieldValueCodec.buildFromPreview(preview, mapOf("inv-1" to trace.invoice!!))
        val encoded: JsonObject = InvoiceFieldValueCodec.encode(payload)
        assertEquals("数电专票 · ¥636.00 (剩余可复用)", InvoiceFieldValueCodec.formatSummary(encoded, "zh-CN"))

        // Scope change MUST immediately clear all cached items, shares, preview, and trace
        store.clearForScopeChange()
        assertTrue(store.state.value.items.isEmpty())
        assertTrue(store.state.value.shares.isEmpty())
        assertNull(store.state.value.lastPreview)
        assertNull(store.state.value.activeTrace)
        assertNull(store.state.value.summary)
    }

    @Test
    fun fieldInvoiceRendersInFormFlattenerAndAutoFillsLinkedNumericFields() = runTest {
        val invoiceComponent = FormComponentDefinition(
            componentId = "comp-inv",
            componentType = "field.invoice",
            componentVersion = "1",
            fieldId = "invoiceBinding",
            label = "报销发票",
            properties = mapOf(
                "allowPartialSplit" to FormValue(FormValueKind.BOOLEAN, "true"),
                "grossTargetFieldId" to FormValue(FormValueKind.STRING, "grossAmount"),
                "expenseBookTargetFieldId" to FormValue(FormValueKind.STRING, "budgetAmount"),
                "deductibleTaxTargetFieldId" to FormValue(FormValueKind.STRING, "taxAmount")
            )
        )
        val doc = ApplicationFormRuntimeDocument(
            fields = listOf(
                ApplicationFormRuntimeFieldDefinition(fieldId = "invoiceBinding", label = "报销发票", type = FormFieldType.JSON),
                ApplicationFormRuntimeFieldDefinition(fieldId = "grossAmount", label = "报销总额", type = FormFieldType.DECIMAL),
                ApplicationFormRuntimeFieldDefinition(fieldId = "budgetAmount", label = "预算核算额", type = FormFieldType.DECIMAL),
                ApplicationFormRuntimeFieldDefinition(fieldId = "taxAmount", label = "可抵扣进项税", type = FormFieldType.DECIMAL)
            ),
            scenes = listOf(
                FormSceneDefinition(
                    sceneId = "main",
                    name = "报销单",
                    type = FormSceneType.MAIN,
                    root = FormComponentDefinition(
                        componentId = "root",
                        componentType = "layout.form",
                        children = listOf(
                            invoiceComponent,
                            FormComponentDefinition(componentId = "c-g", componentType = "field.number", fieldId = "grossAmount", label = "报销总额"),
                            FormComponentDefinition(componentId = "c-b", componentType = "field.number", fieldId = "budgetAmount", label = "预算核算额"),
                            FormComponentDefinition(componentId = "c-t", componentType = "field.number", fieldId = "taxAmount", label = "可抵扣进项税")
                        )
                    )
                )
            )
        )

        val flattened = MobileFormLayoutFlattener.flatten(doc, emptyMap(), null, canWriteRecord = true)
        val firstField = assertIs<MobileRenderItem.FieldItem>(flattened.first())
        assertEquals("field.invoice", firstField.component.componentType)

        val payload = InvoiceFieldSelectionPayload(
            schemaVersion = 1,
            allocations = listOf(
                InvoiceFieldAllocationEntry(
                    invoiceId = "inv-1",
                    invoiceLineId = "line-1",
                    splitMode = "BY_LINE",
                    allocatedGross = "636.00",
                    allocatedNet = "600.00",
                    allocatedTax = "36.00",
                    taxDeductible = true,
                    deductibleTaxAmount = "36.00",
                    budgetBasis = "EXCL_DEDUCTIBLE_TAX",
                    expenseBookAmount = "600.00",
                    snapshot = InvoiceFieldAllocationSnapshot(
                        invoiceNo = "24442000000012345678",
                        invoiceCategory = "DIGITAL_VAT_SPECIAL",
                        sellerName = "深圳某某大酒店有限公司",
                        totalAmount = "1060.00",
                        sharedMultiClaim = true
                    )
                )
            ),
            totals = InvoiceFieldTotals(
                count = 1,
                grossTotal = "636.00",
                netTotal = "600.00",
                taxTotal = "36.00",
                deductibleTaxTotal = "36.00",
                expenseBookTotal = "600.00"
            )
        )
        val encoded = InvoiceFieldValueCodec.encode(payload)
        assertEquals(
            "数电专票 · ¥636.00 (剩余可复用)",
            MobileFormLayoutFlattener.formatFieldValueForDisplay(
                field = doc.fields.first(),
                raw = encoded,
                component = invoiceComponent,
                locale = "zh-CN"
            )
        )

        // Verify AppFormRuntimeStore.applyInvoiceFieldSelection writes JSON & auto-fills linked numeric fields
        val mockEngine = MockEngine { req ->
            when (req.url.encodedPath) {
                "/app/runtime/applications/app-fin/pages/page-exp" -> respond(
                    content = """
                        {
                          "applicationId": "app-fin",
                          "pageId": "page-exp",
                          "pageName": "费用报销单",
                          "formId": "form-exp",
                          "formName": "费用报销单",
                          "formVersion": 1,
                          "capabilities": {"canView": true, "canCreate": true, "canEdit": true},
                          "document": {
                            "fields": [
                              {"fieldId":"invoiceBinding","label":"报销发票","type":"JSON"},
                              {"fieldId":"grossAmount","label":"报销总额","type":"DECIMAL"},
                              {"fieldId":"budgetAmount","label":"预算核算额","type":"DECIMAL"},
                              {"fieldId":"taxAmount","label":"可抵扣进项税","type":"DECIMAL"}
                            ],
                            "scenes": [
                              {
                                "sceneId":"main","name":"报销单","type":"MAIN",
                                "root": {
                                  "componentId":"root","componentType":"layout.form",
                                  "children":[
                                    {
                                      "componentId":"comp-inv","componentType":"field.invoice","componentVersion":"1","fieldId":"invoiceBinding","label":"报销发票",
                                      "properties":{
                                        "grossTargetFieldId":{"kind":"STRING","value":"grossAmount"},
                                        "expenseBookTargetFieldId":{"kind":"STRING","value":"budgetAmount"},
                                        "deductibleTaxTargetFieldId":{"kind":"STRING","value":"taxAmount"}
                                      }
                                    },
                                    {"componentId":"c-g","componentType":"field.number","fieldId":"grossAmount","label":"报销总额"},
                                    {"componentId":"c-b","componentType":"field.number","fieldId":"budgetAmount","label":"预算核算额"},
                                    {"componentId":"c-t","componentType":"field.number","fieldId":"taxAmount","label":"可抵扣进项税"}
                                  ]
                                }
                              }
                            ]
                          }
                        }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                "/app/runtime/applications/app-fin/pages/page-exp/records/query" -> respond(
                    content = """{"records":[],"page":0,"size":20,"total":0}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                else -> respond("""{"message":"unexpected ${req.url.encodedPath}"}""", HttpStatusCode.NotFound, jsonHeaders)
            }
        }
        val appStore = AppFormRuntimeStore(createApiClient(mockEngine))
        appStore.openPage(discovery, workspace, "app-fin", "page-exp")
        appStore.openNewRecord(workspace, locale = "zh-CN")
        appStore.applyInvoiceFieldSelection(workspace, "invoiceBinding", payload, component = invoiceComponent)

        val editor = appStore.state.value.editor!!
        assertEquals("636.00", (editor.values["grossAmount"] as? JsonPrimitive)?.contentOrNull)
        assertEquals("600.00", (editor.values["budgetAmount"] as? JsonPrimitive)?.contentOrNull)
        assertEquals("36.00", (editor.values["taxAmount"] as? JsonPrimitive)?.contentOrNull)
        assertEquals("数电专票 · ¥636.00 (剩余可复用)", editor.valueLabels["invoiceBinding"])
    }

    @Test
    fun runtimeClearsInvoiceStoreOnTenantAndServerSwitch() = runTest {
        val engine = MockEngine { req ->
            when (req.url.encodedPath) {
                "/.well-known/simplepoint-mobile" -> respond(
                    content = """
                        {
                          "schemaVersion":"1","serverId":"srv-inv-1","serverName":"Acme","deploymentMode":"standalone","apiBaseUrl":"https://acme.example.com",
                          "oauth":{"issuer":"https://acme.example.com","authorizationEndpoint":"https://acme.example.com/oauth2/authorize","tokenEndpoint":"https://acme.example.com/oauth2/token","revocationEndpoint":"https://acme.example.com/oauth2/revoke","userInfoEndpoint":"https://acme.example.com/userinfo","jwksUri":"https://acme.example.com/oauth2/jwks","clientId":"simplepoint-mobile","redirectUri":"simplepoint://oauth/callback","postLogoutRedirectUri":"simplepoint://oauth/logout","scopes":["openid"],"pkceRequired":true,"pkceCodeChallengeMethod":"S256","refreshTokenRotation":true},
                          "endpoints":{"serviceRoutes":"/common/resources/service-routes","personalOverview":"/common/personal/overview","notificationsInbox":"/common/notifications/inbox","notificationsStream":"/common/notifications/stream","mobileDevices":"/common/notifications/devices","invoice":"/common/invoice","workflowPending":"/workflow/tasks/pending","workflowCompleted":"/workflow/tasks/completed","analytics":"/app/analytics"},
                          "capabilities":{"bearerApi":true,"workflow":false,"lowcodeForms":true,"analytics":false,"notifications":false,"mobilePush":false,"attendance":false,"invoice":true},
                          "minSupportedAppVersion":"1.0.0"
                        }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                "/userinfo" -> respond("""{"sub":"u-zhangsan","name":"张三"}""", HttpStatusCode.OK, jsonHeaders)
                "/common/users/preferences" -> respond("null", HttpStatusCode.OK, jsonHeaders)
                "/common/tenants/current" -> respond(
                    """[{"tenantId":"t-a","tenantName":"租户A","tenantType":"ORGANIZATION"},{"tenantId":"t-b","tenantName":"租户B","tenantType":"ORGANIZATION"}]""",
                    HttpStatusCode.OK,
                    jsonHeaders
                )
                "/common/tenants/current-roles" -> respond("""[{"roleId":"r-1","roleName":"员工"}]""", HttpStatusCode.OK, jsonHeaders)
                "/common/tenants/authorization-context-id" -> respond("\"ctx-1\"", HttpStatusCode.OK, jsonHeaders)
                "/common/resources/service-routes" -> respond("""{"routes":[]}""", HttpStatusCode.OK, jsonHeaders)
                "/common/personal/overview" -> respond("""{"activeItems":0,"overdueItems":0,"pendingTodos":0,"unreadMessages":0,"todos":[]}""", HttpStatusCode.OK, jsonHeaders)
                "/common/invoice/wallet" -> respond(
                    """{"content":[${sampleInvoiceJson("inv-ta-1")}],"page":0,"size":20,"totalElements":1,"totalPages":1}""",
                    HttpStatusCode.OK,
                    jsonHeaders
                )
                else -> respond("{}", HttpStatusCode.NotFound, jsonHeaders)
            }
        }
        val tokenStore = InMemorySecureTokenStore()
        tokenStore.write(
            AuthSessionTokens(
                serverId = "srv-inv-1",
                accessToken = "tok-1",
                refreshToken = "ref-1",
                idToken = null,
                expiresAtEpochMs = Long.MAX_VALUE
            )
        )
        val runtime = SimplePointMobileRuntime(httpClient = HttpClient(engine), tokenStore = tokenStore)
        runtime.connectServer("https://acme.example.com")
        val d = runtime.serverProfiles.state.value.activeDiscovery!!
        val ctx = runtime.workspace.state.value.workspaceContext!!
        runtime.invoice.loadWallet(d, ctx)
        assertEquals(1, runtime.invoice.state.value.items.size)

        // Switch tenant -> runtime MUST immediately clear previous tenant's invoice cache
        val tenantB = runtime.workspace.state.value.tenants.first { it.tenantId == "t-b" }
        runtime.switchTenant(tenantB)
        assertTrue(runtime.invoice.state.value.items.isEmpty())
    }

    private suspend fun createApiClient(engine: MockEngine): SimplePointHttpClient {
        val http = HttpClient(engine)
        val tokenStore = InMemorySecureTokenStore()
        tokenStore.write(
            AuthSessionTokens(
                serverId = "srv-inv-1",
                accessToken = "tok-inv-1",
                refreshToken = "ref-inv-1",
                idToken = null,
                expiresAtEpochMs = Long.MAX_VALUE
            )
        )
        val auth = OAuth2PkceCoordinator(httpClient = http, tokenStore = tokenStore)
        auth.restoreSession("srv-inv-1")
        return SimplePointHttpClient(httpClient = http, authCoordinator = auth)
    }

    private suspend fun createStore(engine: MockEngine): InvoiceStore = InvoiceStore(createApiClient(engine))
}
