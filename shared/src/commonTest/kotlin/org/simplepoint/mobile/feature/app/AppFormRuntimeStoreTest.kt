package org.simplepoint.mobile.feature.app

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.JsonPrimitive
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
import org.simplepoint.mobile.form.EncryptedDraftStore
import org.simplepoint.mobile.form.FormRecordState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppFormRuntimeStoreTest {

    private val fixedClock = object : Clock {
        override fun now(): Instant = Instant.fromEpochMilliseconds(1_700_000_000_000L)
    }

    private fun sampleDiscovery(): MobileDiscoveryDocument = MobileDiscoveryDocument(
        schemaVersion = "1",
        serverId = "sp-1",
        serverName = "SimplePoint",
        deploymentMode = "gateway",
        apiBaseUrl = "https://erp.example.com",
        oauth = MobileOAuthMetadata(
            issuer = "https://erp.example.com",
            authorizationEndpoint = "https://erp.example.com/oauth2/authorize",
            tokenEndpoint = "https://erp.example.com/oauth2/token",
            revocationEndpoint = "https://erp.example.com/oauth2/revoke",
            userInfoEndpoint = "https://erp.example.com/userinfo",
            jwksUri = "https://erp.example.com/oauth2/jwks",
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
            workflowPending = "/workflow/tasks/pending",
            workflowCompleted = "/workflow/tasks/completed",
            analytics = "/app/analytics"
        ),
        capabilities = MobileServerCapabilities(true, true, true, true, true, true, false),
        minSupportedAppVersion = "1.0.0"
    )

    @Test
    fun fullLowCodeRuntimeFlowCoversListReferencePreviewDetailSubmitAndDraftCleanup() = runTest {
        val tokenStore = InMemorySecureTokenStore()
        val discovery = sampleDiscovery()
        tokenStore.write(
            AuthSessionTokens(
                serverId = discovery.serverId,
                accessToken = "AT_OK",
                refreshToken = "RT_OK",
                idToken = null,
                expiresAtEpochMs = fixedClock.now().toEpochMilliseconds() + 3_600_000L
            )
        )

        var createCount = 0
        val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
        val mockHttp = HttpClient(MockEngine { req ->
            when {
                req.url.encodedPath == "/common/tenants/authorization-context-id" ->
                    respond("\"ctx-1\"", HttpStatusCode.OK, jsonHeaders)
                req.url.encodedPath == "/app/runtime/applications/app-erp/pages/page-po" && req.method == HttpMethod.Get ->
                    respond(
                        """{
                            "applicationId":"app-erp",
                            "pageId":"page-po",
                            "pageName":"采购申请",
                            "formId":"form-po",
                            "formName":"采购申请单",
                            "formVersion":3,
                            "capabilities":{"canCreate":true,"canEdit":true,"canDelete":true,"canStartProcess":true},
                            "document":{
                                "contractVersion":"1",
                                "fields":[
                                    {"fieldId":"title","label":"采购主题","type":"STRING","submitRequired":true},
                                    {"fieldId":"supplierId","label":"供应商","type":"UUID","reference":{"relationId":"rel-supplier","allowDrillThrough":false}},
                                    {"fieldId":"totalAmount","label":"合计金额","type":"DECIMAL","calculated":true}
                                ],
                                "details":[
                                    {"detailId":"lines","label":"采购明细","fields":[{"fieldId":"item","label":"物料","type":"STRING","submitRequired":true},{"fieldId":"amount","label":"金额","type":"DECIMAL","submitRequired":true}]}
                                ],
                                "scenes":[],
                                "rules":[],
                                "constraints":[
                                    {"constraintId":"sum-check","kind":"DETAIL_SUM","fieldId":"totalAmount","detailId":"lines","detailFieldId":"amount","message":"总金额必须等于明细之和"}
                                ],
                                "presentation":{"listFieldOrder":["title","totalAmount"]}
                            }
                        }""",
                        HttpStatusCode.OK,
                        jsonHeaders
                    )
                req.url.encodedPath == "/app/runtime/applications/app-erp/pages/page-po/records/query" ->
                    respond(
                        """{"page":0,"size":50,"total":1,"records":[{"id":"rec-1","version":2,"state":"SUBMITTED","values":{"title":"服务器采购","totalAmount":"50000.00"}}]}""",
                        HttpStatusCode.OK,
                        jsonHeaders
                    )
                req.url.encodedPath == "/app/runtime/applications/app-erp/pages/page-po/references/rel-supplier" ->
                    respond(
                        """{"page":0,"size":50,"total":1,"records":[{"id":"sup-1","version":1,"label":"华东科技供应"}]}""",
                        HttpStatusCode.OK,
                        jsonHeaders
                    )
                req.url.encodedPath == "/app/runtime/applications/app-erp/pages/page-po/records/preview" ->
                    respond(
                        """{"runtime":{"formId":"form-po","formVersion":3},"values":{"totalAmount":"1250.50"},"details":{}}""",
                        HttpStatusCode.OK,
                        jsonHeaders
                    )
                req.url.encodedPath == "/app/runtime/applications/app-erp/pages/page-po/records" && req.method == HttpMethod.Post -> {
                    createCount++
                    respond("""{"recordId":"rec-new-2","version":1,"state":"SUBMITTED","currentRecord":null}""", HttpStatusCode.OK, jsonHeaders)
                }
                else -> respond("{}", HttpStatusCode.NotFound, jsonHeaders)
            }
        })

        val auth = OAuth2PkceCoordinator(mockHttp, tokenStore, fixedClock)
        val api = SimplePointHttpClient(mockHttp, auth)
        val drafts = EncryptedDraftStore(clock = fixedClock)
        val store = AppFormRuntimeStore(api, drafts)
        val workspace = TenantWorkspaceContext("sp-1", "u-1", WorkspaceScopeType.TENANT, "tenant-a", "role-1")

        // 1. Open published page -> loads descriptor + first record page
        store.openPage(discovery, workspace, "app-erp", "page-po")
        assertEquals("采购申请", store.state.value.descriptor?.pageName)
        assertEquals(1, store.state.value.records.size)
        assertEquals("title", store.state.value.cardConfig.titleFieldId)

        // 2. Create new record, add detail row on single owning buffer, search reference, preview formula
        store.openNewRecord(workspace)
        assertNotNull(store.state.value.editor)
        store.updateFieldValue(workspace, "title", JsonPrimitive("办公设备采购"))
        store.upsertDetailRow(workspace, "lines", null, mapOf("item" to JsonPrimitive("显示器"), "amount" to JsonPrimitive("1250.50")))
        assertNotNull(drafts.loadDraft("sp-1", "tenant-a", "page-po", null))

        store.searchReferences(discovery, workspace, "rel-supplier", "supplierId", "华东")
        assertEquals(1, store.state.value.referencePicker?.options?.size)
        store.updateFieldValue(workspace, "supplierId", JsonPrimitive("sup-1"), "华东科技供应")

        store.previewCalculations(discovery, workspace)
        assertEquals("1250.50", (store.state.value.editor?.values?.get("totalAmount") as? JsonPrimitive)?.content)

        // 3. Submit passes aggregate DETAIL_SUM validation, posts idempotent create, and deletes offline draft
        val submitted = store.saveOrSubmit(discovery, workspace, FormRecordState.SUBMITTED)
        assertTrue(submitted.isSuccess)
        assertEquals("rec-new-2", submitted.getOrNull()?.effectiveRecordId)
        assertEquals(1, createCount)
        assertNull(store.state.value.editor)
        assertNull(drafts.loadDraft("sp-1", "tenant-a", "page-po", null))
    }

    @Test
    fun pcParityCoversDetailEnvelopeRoundTripReferenceHydrationMappingDrillThroughIdentityAttachmentAndApproval() = runTest {
        val tokenStore = InMemorySecureTokenStore()
        val discovery = sampleDiscovery()
        tokenStore.write(
            AuthSessionTokens(
                serverId = discovery.serverId,
                accessToken = "AT_OK",
                refreshToken = "RT_OK",
                idToken = null,
                expiresAtEpochMs = fixedClock.now().toEpochMilliseconds() + 3_600_000L
            )
        )

        var lastUpdateBody = ""
        var resolvedBatchCalled = false
        var mappingObserved = false
        var drillThroughCalled = false
        var uploadCalled = false
        var approvalSubmitted = false
        val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())

        val mockHttp = HttpClient(MockEngine { req ->
            val path = req.url.encodedPath
            when {
                path == "/common/tenants/authorization-context-id" ->
                    respond("\"ctx-1\"", HttpStatusCode.OK, jsonHeaders)
                path == "/app/runtime/applications/app-erp/pages/page-ord" && req.method == HttpMethod.Get ->
                    respond(
                        """{
                            "applicationId":"app-erp","pageId":"page-ord","pageName":"销售订单",
                            "formId":"form-ord","formName":"销售订单","formVersion":2,
                            "capabilities":{"canCreate":true,"canEdit":true,"canDelete":true,"canStartProcess":true},
                            "document":{
                                "contractVersion":"1",
                                "fields":[
                                    {"fieldId":"title","label":"订单名称","type":"STRING","submitRequired":true},
                                    {"fieldId":"customerId","label":"客户","type":"UUID","reference":{
                                        "relationId":"rel-cust","allowDrillThrough":true,"mappingWritable":true,
                                        "mappings":[{"mappingId":"m-city","destinationFieldId":"city","mode":"EDITABLE_DEFAULT"}]
                                    }},
                                    {"fieldId":"city","label":"客户城市","type":"STRING"},
                                    {"fieldId":"ownerId","label":"负责人","type":"STRING"}
                                ],
                                "details":[
                                    {"detailId":"items","label":"订单明细","readOnlyFieldIds":["skuCode"],"fields":[
                                        {"fieldId":"productId","label":"商品","type":"UUID","reference":{"relationId":"rel-prod","allowDrillThrough":true}},
                                        {"fieldId":"skuCode","label":"SKU编码","type":"STRING"},
                                        {"fieldId":"qty","label":"数量","type":"INT32"}
                                    ]}
                                ],
                                "scenes":[
                                    {"sceneId":"main","type":"MAIN","name":"主页面","root":{
                                        "componentId":"root","componentType":"layout.form","children":[
                                            {"componentId":"f-title","componentType":"field.text","fieldId":"title"},
                                            {"componentId":"f-cust","componentType":"field.reference","fieldId":"customerId"},
                                            {"componentId":"f-city","componentType":"field.text","fieldId":"city"},
                                            {"componentId":"f-owner","componentType":"field.user","fieldId":"ownerId"},
                                            {"componentId":"d-items","componentType":"data.detail","properties":{"detailId":{"kind":"STRING","value":"items"}}}
                                        ]
                                    }},
                                    {"sceneId":"dlg-extra","type":"DIALOG","name":"补充信息","root":{
                                        "componentId":"dlg-root","componentType":"layout.form","children":[
                                            {"componentId":"dlg-city","componentType":"field.text","fieldId":"city"}
                                        ]
                                    }}
                                ],
                                "rules":[],"constraints":[]
                            }
                        }""",
                        HttpStatusCode.OK, jsonHeaders
                    )
                path == "/app/runtime/applications/app-erp/pages/page-ord/records/query" ->
                    respond(
                        """{"page":0,"size":50,"total":1,"records":[{
                            "id":"ord-1","version":4,"state":"DRAFT",
                            "values":{"title":"年度合同","customerId":"11111111-1111-1111-1111-111111111111","ownerId":"u-42"}
                        }]}""",
                        HttpStatusCode.OK, jsonHeaders
                    )
                path == "/app/runtime/applications/app-erp/pages/page-ord/records/ord-1" && req.method == HttpMethod.Get ->
                    respond(
                        """{
                            "id":"ord-1","version":4,"state":"DRAFT",
                            "values":{
                                "title":"年度合同",
                                "customerId":"11111111-1111-1111-1111-111111111111",
                                "city":"上海",
                                "ownerId":"u-42",
                                "items":[{"id":"row-a","version":2,"values":{"productId":"22222222-2222-2222-2222-222222222222","skuCode":"SKU-99","qty":5}}]
                            }
                        }""",
                        HttpStatusCode.OK, jsonHeaders
                    )
                path == "/app/runtime/applications/app-erp/pages/page-ord/references/rel-cust/resolve" -> {
                    resolvedBatchCalled = true
                    respond("""[{"id":"11111111-1111-1111-1111-111111111111","version":1,"label":"阿里巴巴集团","canDrillThrough":true}]""", HttpStatusCode.OK, jsonHeaders)
                }
                path == "/app/runtime/applications/app-erp/pages/page-ord/references/rel-prod/resolve" ->
                    respond("""[{"id":"22222222-2222-2222-2222-222222222222","version":1,"label":"企业级服务器","canDrillThrough":true}]""", HttpStatusCode.OK, jsonHeaders)
                path == "/common/tenant-directory/users/selected" ->
                    respond("""[{"id":"u-42","value":"u-42","name":"李四"}]""", HttpStatusCode.OK, jsonHeaders)
                path == "/common/tenant-directory/users" ->
                    respond("""{"content":[{"id":"u-42","value":"u-42","name":"李四"}]}""", HttpStatusCode.OK, jsonHeaders)
                path == "/app/runtime/applications/app-erp/pages/page-ord/references/rel-cust/mapping" -> {
                    mappingObserved = true
                    respond(
                        """{
                            "observation":{"revision":"0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef","targetRecordId":"33333333-3333-3333-3333-333333333333","targetVersion":1},
                            "snapshots":{},
                            "defaults":{"city":{"kind":"STRING","value":"杭州"}}
                        }""",
                        HttpStatusCode.OK, jsonHeaders
                    )
                }
                path == "/app/runtime/applications/app-erp/pages/page-ord/references/rel-cust/11111111-1111-1111-1111-111111111111" -> {
                    drillThroughCalled = true
                    respond(
                        """{
                            "form":{"applicationId":"app-crm","pageId":"page-cust","pageName":"客户档案","formId":"form-cust","formName":"客户","formVersion":1,"capabilities":{},"document":{"contractVersion":"1","fields":[{"fieldId":"name","label":"客户名","type":"STRING"}],"scenes":[]}},
                            "record":{"id":"11111111-1111-1111-1111-111111111111","version":1,"state":"SUBMITTED","values":{"name":"阿里巴巴集团"}}
                        }""",
                        HttpStatusCode.OK, jsonHeaders
                    )
                }
                path == "/app/runtime/applications/app-erp/pages/page-ord/records/ord-1" && req.method == HttpMethod.Put -> {
                    lastUpdateBody = req.body.toByteArray().decodeToString()
                    respond("""{"recordId":"ord-1","version":5,"state":"DRAFT","currentRecord":null}""", HttpStatusCode.OK, jsonHeaders)
                }
                path == "/common/object-storage/upload" -> {
                    uploadCalled = true
                    respond("""{"id":"obj-77","originalFileName":"quote.pdf","contentLength":1024}""", HttpStatusCode.OK, jsonHeaders)
                }
                path == "/app/runtime/applications/app-erp/pages/page-ord/submissions/definitions" ->
                    respond("""{"content":[{"id":"wf-ord","version":1,"name":"订单审批流"}],"totalElements":1}""", HttpStatusCode.OK, jsonHeaders)
                path == "/app/runtime/applications/app-erp/pages/page-ord/submissions/preparation" ->
                    respond(
                        """{"definitionId":"wf-ord","definitionVersion":1,"title":"年度合同审批","ccUserIds":[],"values":{},
                            "form":{"applicationId":"app-erp","pageId":"page-ord","formId":"form-ord","formVersion":2,"document":{"contractVersion":"1"}}}""",
                        HttpStatusCode.OK, jsonHeaders
                    )
                path == "/app/runtime/applications/app-erp/pages/page-ord/submissions" -> {
                    approvalSubmitted = true
                    respond("""{"id":"sub-1","status":"PENDING","processInstanceId":"pi-1"}""", HttpStatusCode.OK, jsonHeaders)
                }
                else -> respond("[]", HttpStatusCode.OK, jsonHeaders)
            }
        })

        val auth = OAuth2PkceCoordinator(mockHttp, tokenStore, fixedClock)
        val api = SimplePointHttpClient(mockHttp, auth)
        val store = AppFormRuntimeStore(api, EncryptedDraftStore(clock = fixedClock))
        val workspace = TenantWorkspaceContext("sp-1", "u-1", WorkspaceScopeType.TENANT, "tenant-a", "role-1")

        // 1. Open page -> auto-hydrates reference & user labels on list!
        store.openPage(discovery, workspace, "app-erp", "page-ord")
        assertTrue(resolvedBatchCalled)
        assertEquals("阿里巴巴集团", store.state.value.resolvedReferenceLabels["rel-cust:11111111-1111-1111-1111-111111111111"])
        assertEquals("李四", store.state.value.resolvedIdentityLabels["USER:u-42"])

        // 2. Open record -> unpacks detail envelope `{id, version, values}` & hydrates detail reference!
        store.openRecord(discovery, workspace, "ord-1", readOnly = false)
        val row0 = store.state.value.editor?.detailRows?.get("items")?.firstOrNull()
        assertNotNull(row0)
        assertEquals("row-a", row0.id)
        assertEquals(2L, row0.version)
        assertEquals("5", (row0.values["qty"] as? JsonPrimitive)?.content)
        assertEquals("企业级服务器", store.state.value.resolvedReferenceLabels["rel-prod:22222222-2222-2222-2222-222222222222"])

        // 3. Reference drill-through jump pushes target record onto drillThroughStack
        val drill = store.openReferenceDetail(discovery, workspace, "rel-cust", "11111111-1111-1111-1111-111111111111")
        assertTrue(drill.isSuccess && drillThroughCalled)
        assertEquals(1, store.state.value.drillThroughStack.size)
        assertEquals("阿里巴巴集团", store.state.value.drillThroughStack.first().title)
        store.popDrillThrough()
        assertTrue(store.state.value.drillThroughStack.isEmpty())

        // 4. Selecting mapped reference triggers `/mapping` observation and applies confirmed defaults!
        store.selectReferenceOption(
            discovery, workspace, "rel-cust", "customerId",
            org.simplepoint.mobile.form.FormReferenceOption("33333333-3333-3333-3333-333333333333", 1, "蚂蚁集团", canDrillThrough = true)
        )
        assertTrue(mappingObserved)
        val pending = store.state.value.editor?.pendingMapping
        assertNotNull(pending)
        store.confirmPendingReferenceMapping(discovery, workspace, pending, setOf("m-city"))
        assertEquals("杭州", (store.state.value.editor?.values?.get("city") as? JsonPrimitive)?.content)

        // 5. Secondary scene open & dismiss restores opening snapshot cleanly
        store.openScene("dlg-extra")
        assertEquals(1, store.state.value.editor?.sceneStack?.size)
        store.updateFieldValue(workspace, "city", JsonPrimitive("北京"))
        store.dismissTopScene(workspace)
        assertEquals("杭州", (store.state.value.editor?.values?.get("city") as? JsonPrimitive)?.content)

        // 6. Save preserves detail envelope {id, version, values}, strips readOnlyFieldIds (`skuCode`), and sends referenceMappings!
        val saved = store.saveOrSubmit(discovery, workspace, FormRecordState.DRAFT)
        assertTrue(saved.isSuccess)
        assertTrue(lastUpdateBody.contains(""""id":"row-a""""))
        assertTrue(lastUpdateBody.contains(""""version":2"""))
        assertTrue(!lastUpdateBody.contains("skuCode"))
        assertTrue(lastUpdateBody.contains(""""referenceMappings""""))

        // 7. Attachment multipart upload & workflow submission start
        val uploaded = store.uploadAttachment(discovery, workspace, "files", "quote.pdf", "application/pdf", ByteArray(16) { 1 })
        assertTrue(uploaded.isSuccess && uploadCalled)
        assertEquals("obj-77", uploaded.getOrNull()?.id)

        store.openWorkflowSubmission(discovery, workspace, store.state.value.records.first())
        assertEquals("年度合同审批", store.state.value.submissionSheet?.title)
        val sub = store.submitWorkflowApproval(discovery, workspace)
        assertTrue(sub.isSuccess && approvalSubmitted)
    }

    @Test
    fun transientLiveFieldsAndMixedJsonNullReferenceRecordsLoadAndHydrateWithoutErrors() = runTest {
        val tokenStore = InMemorySecureTokenStore()
        val discovery = sampleDiscovery()
        tokenStore.write(
            AuthSessionTokens(
                serverId = discovery.serverId,
                accessToken = "AT_OK",
                refreshToken = "RT_OK",
                idToken = null,
                expiresAtEpochMs = fixedClock.now().toEpochMilliseconds() + 3_600_000L
            )
        )

        val validRoomId = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"
        val uuidPattern = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")
        var lastQueryBody = ""
        var resolveCallCount = 0
        var liveResolveCallCount = 0
        val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())

        val mockHttp = HttpClient(MockEngine { req ->
            val path = req.url.encodedPath
            when {
                path == "/common/tenants/authorization-context-id" ->
                    respond("\"ctx-1\"", HttpStatusCode.OK, jsonHeaders)
                path == "/app/runtime/applications/app-hr/pages/page-room" && req.method == HttpMethod.Get ->
                    respond(
                        """{
                            "applicationId":"app-hr","pageId":"page-room","pageName":"会议室预定",
                            "formId":"form-room","formName":"会议室预定","formVersion":4,
                            "capabilities":{"canCreate":true,"canEdit":true,"canDelete":true,"canStartProcess":true},
                            "document":{
                                "contractVersion":"1",
                                "fields":[
                                    {"fieldId":"meetingTitle","label":"会议主题","type":"STRING","submitRequired":true},
                                    {"fieldId":"roomId","label":"预定会议室","type":"UUID","reference":{
                                        "relationId":"rel_book_room","allowDrillThrough":true,
                                        "mappings":[
                                            {"mappingId":"m-loc","destinationFieldId":"roomLocation","mode":"LIVE"}
                                        ]
                                    }},
                                    {"fieldId":"roomLocation","label":"会议室位置","type":"STRING","referenceValueMode":"LIVE"}
                                ],
                                "scenes":[
                                    {"sceneId":"main","code":null,"name":"主表单","type":"MAIN","root":{
                                        "componentId":"root","componentType":"layout.form","children":[
                                            {"componentId":"c-t","componentType":"field.text","fieldId":"meetingTitle"},
                                            {"componentId":"c-r","componentType":"field.reference","fieldId":"roomId"},
                                            {"componentId":"c-l","componentType":"field.text","fieldId":"roomLocation"}
                                        ]
                                    }}
                                ],
                                "rules":[],
                                "details":[],
                                "constraints":[],
                                "presentation":{"listFieldOrder":["meetingTitle","roomId","roomLocation"]}
                            }
                        }""",
                        HttpStatusCode.OK, jsonHeaders
                    )
                path == "/app/runtime/applications/app-hr/pages/page-room/records/query" -> {
                    lastQueryBody = req.body.toByteArray().decodeToString()
                    // Mirror real backend FormRecordProjection: rejecting non-persistent LIVE fields in fieldIds or filter
                    if (lastQueryBody.contains("roomLocation")) {
                        respond(
                            """{"code":"RECORD_INVALID","message":"Record query references an unknown form field"}""",
                            HttpStatusCode.BadRequest, jsonHeaders
                        )
                    } else {
                        respond(
                            """{"page":0,"size":50,"total":2,"records":[
                                {"id":"b-1","version":1,"state":"SUBMITTED","values":{"meetingTitle":"架构评审","roomId":"$validRoomId"}},
                                {"id":"b-2","version":1,"state":"DRAFT","values":{"meetingTitle":"待定会议","roomId":null}}
                            ]}""",
                            HttpStatusCode.OK, jsonHeaders
                        )
                    }
                }
                path == "/app/runtime/applications/app-hr/pages/page-room/references/rel_book_room/resolve" -> {
                    resolveCallCount++
                    val bodyText = req.body.toByteArray().decodeToString()
                    val ids = org.simplepoint.mobile.core.network.defaultSimplePointJson.decodeFromString(
                        ListSerializer(String.serializer()),
                        bodyText
                    )
                    // Mirror real backend ApplicationFormReferenceServiceImpl: EVERY ID must be a valid UUID (no "null"!)
                    if (ids.any { !uuidPattern.matches(it) }) {
                        respond("""{"code":"RECORD_INVALID","message":"Reference lookup exceeds its declared query contract"}""", HttpStatusCode.BadRequest, jsonHeaders)
                    } else {
                        respond(
                            """[{"id":"$validRoomId","version":1,"label":"研发大会议室","values":{},"canDrillThrough":true}]""",
                            HttpStatusCode.OK, jsonHeaders
                        )
                    }
                }
                path == "/app/runtime/applications/app-hr/pages/page-room/references/rel_book_room/live/resolve" -> {
                    liveResolveCallCount++
                    respond(
                        """[{"targetRecordId":"$validRoomId","targetVersion":1,"values":{"roomLocation":{"kind":"STRING","value":"3楼A301"}}}]""",
                        HttpStatusCode.OK, jsonHeaders
                    )
                }
                path == "/app/runtime/applications/app-err/pages/page-denied" ->
                    respond("""{"code":"FORBIDDEN","messageKey":"error.forbidden","message":"无权访问"}""", HttpStatusCode.Forbidden, jsonHeaders)
                else -> respond("[]", HttpStatusCode.OK, jsonHeaders)
            }
        })

        val auth = OAuth2PkceCoordinator(mockHttp, tokenStore, fixedClock)
        val api = SimplePointHttpClient(mockHttp, auth)
        val store = AppFormRuntimeStore(api, EncryptedDraftStore(clock = fixedClock))
        val workspace = TenantWorkspaceContext("sp-1", "u-1", WorkspaceScopeType.TENANT, "tenant-a", "role-1")

        // 1. Open page with TRANSIENT/LIVE fields and mixed null/non-null reference rows
        store.openPage(discovery, workspace, "app-hr", "page-room")
        val st = store.state.value
        assertNull(st.errorMessage)
        assertTrue(st.isPageOpen)
        assertEquals(2, st.records.size)
        assertEquals(1, resolveCallCount)
        assertEquals(1, liveResolveCallCount)
        assertTrue(lastQueryBody.contains(""""fieldIds":[]"""))

        // 2. Reference label & LIVE value are BOTH hydrated immediately in list view (before opening any record!)
        val doc = st.descriptor!!.document
        val roomField = doc.fieldById("roomId")!!
        val locField = doc.fieldById("roomLocation")!!
        assertEquals(
            "研发大会议室",
            org.simplepoint.mobile.form.MobileFormLayoutFlattener.formatRecordFieldDisplay(
                record = st.records[0],
                field = roomField,
                document = doc,
                resolvedReferenceLabels = st.resolvedReferenceLabels,
                resolvedIdentityLabels = st.resolvedIdentityLabels,
                resolvedLiveValues = st.resolvedLiveValues
            )
        )
        assertEquals(
            "3楼A301",
            org.simplepoint.mobile.form.MobileFormLayoutFlattener.formatRecordFieldDisplay(
                record = st.records[0],
                field = locField,
                document = doc,
                resolvedReferenceLabels = st.resolvedReferenceLabels,
                resolvedIdentityLabels = st.resolvedIdentityLabels,
                resolvedLiveValues = st.resolvedLiveValues
            )
        )
        // Null reference row displays "—" (never literal "null")
        assertEquals(
            "—",
            org.simplepoint.mobile.form.MobileFormLayoutFlattener.formatRecordFieldDisplay(
                record = st.records[1],
                field = roomField,
                document = doc,
                resolvedReferenceLabels = st.resolvedReferenceLabels,
                resolvedIdentityLabels = st.resolvedIdentityLabels,
                resolvedLiveValues = st.resolvedLiveValues
            )
        )

        // 3. Keyword search never includes LIVE fields in LIKE predicate
        store.loadRecords(discovery, workspace, page = 0, keyword = "评审")
        assertNull(store.state.value.errorMessage)
        assertTrue(!lastQueryBody.contains("roomLocation"))

        // 4. Open-page failure keeps isPageOpen = true so the UI displays the error banner cleanly
        store.openPage(discovery, workspace, "app-err", "page-denied")
        assertTrue(store.state.value.isPageOpen)
        assertNull(store.state.value.descriptor)
        assertNotNull(store.state.value.errorMessage)
    }

    @Test
    fun liveIdentityFieldResolvesOrganizationNameAcrossListEditorDrillThroughAndContactsFallback() = runTest {
        val tokenStore = InMemorySecureTokenStore()
        val discovery = sampleDiscovery()
        tokenStore.write(
            AuthSessionTokens(
                serverId = discovery.serverId,
                accessToken = "AT_OK",
                refreshToken = "RT_OK",
                idToken = null,
                expiresAtEpochMs = fixedClock.now().toEpochMilliseconds() + 3_600_000L
            )
        )

        val empId = "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb"
        val deptId = "cccccccc-cccc-cccc-cccc-cccccccccccc"
        val fallbackDeptId = "dddddddd-dddd-dddd-dddd-dddddddddddd"
        val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())

        val regularizationFormJson = """{
            "applicationId":"app-hr","pageId":"page-reg","pageName":"转正申请",
            "formId":"form-reg","formName":"转正申请","formVersion":2,
            "capabilities":{"canCreate":true,"canEdit":true,"canDelete":false,"canStartProcess":true},
            "document":{
                "contractVersion":"1",
                "fields":[
                    {"fieldId":"employeeId","label":"申请员工","type":"UUID","reference":{
                        "relationId":"rel_reg_emp","allowDrillThrough":true,
                        "mappings":[
                            {"mappingId":"m-dept","destinationFieldId":"originDepartmentId","mode":"LIVE"}
                        ]
                    }},
                    {"fieldId":"originDepartmentId","label":"所属部门","type":"STRING","referenceValueMode":"LIVE"}
                ],
                "scenes":[
                    {"sceneId":"main","name":"主表单","type":"MAIN","root":{
                        "componentId":"root","componentType":"layout.form","children":[
                            {"componentId":"c-emp","componentType":"field.reference","fieldId":"employeeId"},
                            {"componentId":"c-dept","componentType":"field.organization","fieldId":"originDepartmentId"}
                        ]
                    }}
                ],
                "presentation":{"listFieldOrder":["employeeId","originDepartmentId"]}
            }
        }"""

        val mockHttp = HttpClient(MockEngine { req ->
            val path = req.url.encodedPath
            when {
                path == "/common/tenants/authorization-context-id" ->
                    respond("\"ctx-1\"", HttpStatusCode.OK, jsonHeaders)
                path == "/app/runtime/applications/app-hr/pages/page-reg" && req.method == HttpMethod.Get ->
                    respond(regularizationFormJson, HttpStatusCode.OK, jsonHeaders)
                path == "/app/runtime/applications/app-hr/pages/page-reg/records/query" ->
                    respond(
                        """{"page":0,"size":50,"total":1,"records":[
                            {"id":"reg-1","version":1,"state":"SUBMITTED","values":{"employeeId":"$empId"}}
                        ]}""",
                        HttpStatusCode.OK, jsonHeaders
                    )
                path == "/app/runtime/applications/app-hr/pages/page-reg/records/reg-1" ->
                    respond(
                        """{"id":"reg-1","version":1,"state":"SUBMITTED","values":{"employeeId":"$empId"}}""",
                        HttpStatusCode.OK, jsonHeaders
                    )
                path == "/app/runtime/applications/app-hr/pages/page-reg/references/rel_reg_emp/resolve" ->
                    respond(
                        """[{"id":"$empId","version":1,"label":"张三","values":{},"canDrillThrough":true}]""",
                        HttpStatusCode.OK, jsonHeaders
                    )
                path == "/app/runtime/applications/app-hr/pages/page-reg/references/rel_reg_emp/live/resolve" ->
                    respond(
                        """[{
                            "targetRecordId":"$empId",
                            "targetVersion":3,
                            "values":{"originDepartmentId":{"kind":"STRING","value":"$deptId"}},
                            "valueLabels":{"originDepartmentId":{"id":"$deptId","label":"平台部"}}
                        }]""",
                        HttpStatusCode.OK, jsonHeaders
                    )
                path == "/app/runtime/applications/app-hr/pages/page-reg/references/rel_reg_emp/$empId" ->
                    respond(
                        """{
                            "form":$regularizationFormJson,
                            "record":{"id":"reg-drill","version":1,"state":"SUBMITTED","values":{"employeeId":"$empId"}}
                        }""",
                        HttpStatusCode.OK, jsonHeaders
                    )
                // Simulate non-admin user receiving 403 on /common/platform/organizations/options
                // and verify graceful fallback to /common/contacts/tree!
                path == "/common/platform/organizations/options" ->
                    respond("""{"code":"FORBIDDEN","message":"Forbidden"}""", HttpStatusCode.Forbidden, jsonHeaders)
                path == "/common/contacts/tree" ->
                    respond(
                        """{"content":[{"id":"$fallbackDeptId","name":"研发中心","code":"RD","hasChildren":false}]}""",
                        HttpStatusCode.OK, jsonHeaders
                    )
                else -> respond("[]", HttpStatusCode.OK, jsonHeaders)
            }
        })

        val auth = OAuth2PkceCoordinator(mockHttp, tokenStore, fixedClock)
        val api = SimplePointHttpClient(mockHttp, auth)
        val store = AppFormRuntimeStore(api, EncryptedDraftStore(clock = fixedClock))
        val workspace = TenantWorkspaceContext("sp-1", "u-1", WorkspaceScopeType.TENANT, "tenant-a", "role-1")

        // 1. List screen hydrates LIVE organization valueLabel -> "平台部" (NOT deptId UUID!)
        store.openPage(discovery, workspace, "app-hr", "page-reg")
        val st = store.state.value
        val doc = st.descriptor!!.document
        val deptField = doc.fieldById("originDepartmentId")!!
        assertEquals(
            "平台部",
            org.simplepoint.mobile.form.MobileFormLayoutFlattener.formatRecordFieldDisplay(
                record = st.records[0],
                field = deptField,
                document = doc,
                resolvedReferenceLabels = st.resolvedReferenceLabels,
                resolvedIdentityLabels = st.resolvedIdentityLabels,
                resolvedLiveValues = st.resolvedLiveValues
            )
        )

        // 2. Detail/Edit screen hydrates LIVE value & valueLabels -> "平台部"
        store.openRecord(discovery, workspace, "reg-1", readOnly = true)
        val ed = store.state.value.editor!!
        assertEquals(deptId, (ed.values["originDepartmentId"] as? JsonPrimitive)?.content)
        assertEquals("平台部", ed.valueLabels["originDepartmentId"])

        // 3. Drill-through frame also hydrates LIVE valueLabels -> "平台部"
        val drill = store.openReferenceDetail(discovery, workspace, "rel_reg_emp", empId)
        assertTrue(drill.isSuccess)
        assertEquals("平台部", drill.getOrNull()?.valueLabels?.get("originDepartmentId"))

        // 4. Non-admin org picker falls back to /common/contacts/tree when /organizations/options returns 403
        store.searchIdentityDirectory(
            discovery = discovery,
            workspace = workspace,
            kind = org.simplepoint.mobile.form.IdentityDirectoryKind.ORGANIZATION,
            targetFieldId = "originDepartmentId"
        )
        assertEquals("研发中心 (RD)", store.state.value.identityPicker?.options?.firstOrNull()?.label)
    }

    @Test
    fun referenceMappingDialogAndConfirmFormatOrganizationUserAndChoicesInsteadOfRawIds() = runTest {
        val tokenStore = InMemorySecureTokenStore()
        val discovery = sampleDiscovery()
        tokenStore.write(
            AuthSessionTokens(
                serverId = discovery.serverId,
                accessToken = "AT_OK",
                refreshToken = "RT_OK",
                idToken = null,
                expiresAtEpochMs = fixedClock.now().toEpochMilliseconds() + 3_600_000L
            )
        )

        val empId = "11111111-aaaa-bbbb-cccc-111111111111"
        val deptId = "22222222-aaaa-bbbb-cccc-222222222222"
        val userId = "33333333-aaaa-bbbb-cccc-333333333333"
        val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())

        val mockHttp = HttpClient(MockEngine { req ->
            val path = req.url.encodedPath
            when {
                path == "/common/tenants/authorization-context-id" ->
                    respond("\"ctx-1\"", HttpStatusCode.OK, jsonHeaders)
                path == "/app/runtime/applications/app-hr/pages/page-trf" && req.method == HttpMethod.Get ->
                    respond(
                        """{
                            "applicationId":"app-hr","pageId":"page-trf","pageName":"岗位调动",
                            "formId":"form-trf","formName":"岗位调动","formVersion":1,
                            "capabilities":{"canCreate":true,"canEdit":true,"canDelete":false,"canStartProcess":true},
                            "document":{
                                "contractVersion":"1",
                                "fields":[
                                    {"fieldId":"employeeId","label":"调动员工","type":"UUID","reference":{
                                        "relationId":"rel_trf_emp","mappingWritable":true,
                                        "mappings":[
                                            {"mappingId":"m-dept","destinationFieldId":"originDepartmentId","mode":"SERVER_SNAPSHOT"},
                                            {"mappingId":"m-user","destinationFieldId":"employeeUserId","mode":"SERVER_SNAPSHOT"},
                                            {"mappingId":"m-lvl","destinationFieldId":"originJobLevel","mode":"EDITABLE_DEFAULT"}
                                        ]
                                    }},
                                    {"fieldId":"originDepartmentId","label":"原属部门","type":"STRING","referenceValueMode":"SERVER_SNAPSHOT"},
                                    {"fieldId":"employeeUserId","label":"关联账号","type":"STRING","referenceValueMode":"SERVER_SNAPSHOT"},
                                    {"fieldId":"originJobLevel","label":"原职级","type":"STRING","referenceValueMode":"EDITABLE_DEFAULT",
                                     "choices":[{"value":"P7","label":"资深专家"}]}
                                ],
                                "scenes":[
                                    {"sceneId":"main","name":"主表单","type":"MAIN","root":{
                                        "componentId":"root","componentType":"layout.form","children":[
                                            {"componentId":"c-e","componentType":"field.reference","fieldId":"employeeId"},
                                            {"componentId":"c-d","componentType":"field.organization","fieldId":"originDepartmentId"},
                                            {"componentId":"c-u","componentType":"field.user","fieldId":"employeeUserId"},
                                            {"componentId":"c-l","componentType":"field.select","fieldId":"originJobLevel"}
                                        ]
                                    }}
                                ]
                            }
                        }""",
                        HttpStatusCode.OK, jsonHeaders
                    )
                path == "/app/runtime/applications/app-hr/pages/page-trf/records/query" ->
                    respond("""{"page":0,"size":50,"total":0,"records":[]}""", HttpStatusCode.OK, jsonHeaders)
                path == "/app/runtime/applications/app-hr/pages/page-trf/references/rel_trf_emp/mapping" ->
                    respond(
                        """{
                            "observation":{"revision":"0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef","targetRecordId":"$empId","targetVersion":2},
                            "snapshots":{
                                "originDepartmentId":{"kind":"STRING","value":"$deptId"},
                                "employeeUserId":{"kind":"STRING","value":"$userId"}
                            },
                            "defaults":{
                                "originJobLevel":{"kind":"STRING","value":"P7"}
                            },
                            "valueLabels":{
                                "originDepartmentId":{"id":"$deptId","label":"平台部"},
                                "employeeUserId":{"id":"$userId","label":"张三"}
                            }
                        }""",
                        HttpStatusCode.OK, jsonHeaders
                    )
                else -> respond("[]", HttpStatusCode.OK, jsonHeaders)
            }
        })

        val auth = OAuth2PkceCoordinator(mockHttp, tokenStore, fixedClock)
        val api = SimplePointHttpClient(mockHttp, auth)
        val store = AppFormRuntimeStore(api, EncryptedDraftStore(clock = fixedClock))
        val workspace = TenantWorkspaceContext("sp-1", "u-1", WorkspaceScopeType.TENANT, "tenant-a", "role-1")

        store.openPage(discovery, workspace, "app-hr", "page-trf")
        store.openNewRecord(workspace)
        store.selectReferenceOption(
            discovery, workspace, "rel_trf_emp", "employeeId",
            org.simplepoint.mobile.form.FormReferenceOption(empId, 2, "张三")
        )
        val pending = store.state.value.editor?.pendingMapping
        assertNotNull(pending)
        val deptItem = pending.reviewItems.first { it.destinationFieldId == "originDepartmentId" }
        val userItem = pending.reviewItems.first { it.destinationFieldId == "employeeUserId" }
        val lvlItem = pending.reviewItems.first { it.destinationFieldId == "originJobLevel" }
        assertEquals("平台部", deptItem.suggestedDisplay)
        assertEquals("张三", userItem.suggestedDisplay)
        assertEquals("资深专家", lvlItem.suggestedDisplay)

        store.confirmPendingReferenceMapping(discovery, workspace, pending, setOf("m-lvl"))
        val editor = store.state.value.editor!!
        assertEquals("平台部", editor.valueLabels["originDepartmentId"])
        assertEquals("张三", editor.valueLabels["employeeUserId"])
        assertEquals("P7", (editor.values["originJobLevel"] as? JsonPrimitive)?.content)
    }

    @Test
    fun workflowTaskAndInstanceDetailHydrateBusinessFormSnapshotAndLiveOrganizationLabels() = runTest {
        val tokenStore = InMemorySecureTokenStore()
        val discovery = sampleDiscovery()
        tokenStore.write(
            AuthSessionTokens(
                serverId = discovery.serverId,
                accessToken = "AT_OK",
                refreshToken = "RT_OK",
                idToken = null,
                expiresAtEpochMs = fixedClock.now().toEpochMilliseconds() + 3_600_000L
            )
        )

        val empId = "eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee"
        val deptId = "ffffffff-ffff-ffff-ffff-ffffffffffff"
        val bizKey = "app-form:" + "a".repeat(64)
        val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())

        val snapshotJson = """{
            "submission":{"id":"sub-1","status":"RUNNING","processInstanceId":"pi-reg-1"},
            "form":{
                "applicationId":"app-hr","pageId":"page-reg","pageName":"转正申请",
                "formId":"form-reg","formName":"转正申请","formVersion":2,
                "document":{
                    "contractVersion":"1",
                    "fields":[
                        {"fieldId":"employeeId","label":"申请员工","type":"UUID","reference":{
                            "relationId":"rel_reg_emp",
                            "mappings":[{"mappingId":"m-dept","destinationFieldId":"originDepartmentId","mode":"LIVE"}]
                        }},
                        {"fieldId":"originDepartmentId","label":"所属部门","type":"STRING","referenceValueMode":"LIVE"}
                    ],
                    "scenes":[
                        {"sceneId":"main","name":"主表单","type":"MAIN","root":{
                            "componentId":"root","componentType":"layout.form","children":[
                                {"componentId":"c-e","componentType":"field.reference","fieldId":"employeeId"},
                                {"componentId":"c-d","componentType":"field.organization","fieldId":"originDepartmentId"}
                            ]
                        }}
                    ]
                }
            },
            "record":{
                "id":"rec-1","version":1,"state":"SUBMITTED",
                "values":{"employeeId":"$empId"},
                "referenceSnapshots":[
                    {"relationId":"rel_reg_emp","fieldId":"employeeId","targetRecordId":"$empId","label":"张三"}
                ]
            }
        }"""

        val mockHttp = HttpClient(MockEngine { req ->
            val path = req.url.encodedPath
            when {
                path == "/common/tenants/authorization-context-id" ->
                    respond("\"ctx-1\"", HttpStatusCode.OK, jsonHeaders)
                path == "/workflow/tasks/task-1/form" ->
                    respond("""{"definitionVersion":1,"processInstanceId":"pi-reg-1","businessKey":"$bizKey","values":{"employeeId":"$empId"}}""", HttpStatusCode.OK, jsonHeaders)
                path == "/workflow/instances/pi-reg-1/progress" ->
                    respond("""{"matter":{"id":"pi-reg-1","title":"张三转正申请","businessKey":"$bizKey","status":"RUNNING"}}""", HttpStatusCode.OK, jsonHeaders)
                path == "/workflow/instances/pi-reg-1/actions" ->
                    respond("""{"events":{"content":[]}}""", HttpStatusCode.OK, jsonHeaders)
                path == "/app/workflow/tasks/task-1/business-form" || path == "/app/workflow/instances/pi-reg-1/business-form" ->
                    respond(snapshotJson, HttpStatusCode.OK, jsonHeaders)
                path == "/app/runtime/applications/app-hr/pages/page-reg/references/rel_reg_emp/live/resolve" ->
                    respond(
                        """[{
                            "targetRecordId":"$empId","targetVersion":2,
                            "values":{"originDepartmentId":{"kind":"STRING","value":"$deptId"}},
                            "valueLabels":{"originDepartmentId":{"id":"$deptId","label":"平台部"}}
                        }]""",
                        HttpStatusCode.OK, jsonHeaders
                    )
                else -> respond("{}", HttpStatusCode.OK, jsonHeaders)
            }
        })

        val auth = OAuth2PkceCoordinator(mockHttp, tokenStore, fixedClock)
        val api = SimplePointHttpClient(mockHttp, auth)
        val wfStore = org.simplepoint.mobile.feature.workflow.WorkflowStore(api)
        val workspace = TenantWorkspaceContext("sp-1", "u-1", WorkspaceScopeType.TENANT, "tenant-a", "role-1")

        wfStore.openTaskDetail(
            discovery,
            workspace,
            org.simplepoint.mobile.feature.workflow.WorkflowTaskSummary(
                id = "task-1",
                processInstanceId = "pi-reg-1",
                businessKey = bizKey
            )
        )
        val taskBiz = wfStore.state.value.detail?.businessForm
        assertNotNull(taskBiz)
        assertEquals("转正申请", taskBiz.formName)
        assertEquals("张三", taskBiz.fields.first { it.fieldId == "employeeId" }.value)
        assertEquals("平台部", taskBiz.fields.first { it.fieldId == "originDepartmentId" }.value)
        assertEquals("所属部门", taskBiz.fields.first { it.fieldId == "originDepartmentId" }.label)

        wfStore.openInstanceDetail(
            discovery,
            workspace,
            org.simplepoint.mobile.feature.workflow.WorkflowInstanceSummary(
                id = "pi-reg-1",
                businessKey = bizKey
            )
        )
        val instBiz = wfStore.state.value.detail?.businessForm
        assertNotNull(instBiz)
        assertEquals("平台部", instBiz.fields.first { it.fieldId == "originDepartmentId" }.value)
    }

    @Test
    fun readOnlyAutoSelectSingleReferenceFieldPhoneLocationJsonStringAndPayloadSanitizationWorkEndToEnd() = runTest {
        val tokenStore = InMemorySecureTokenStore()
        val discovery = sampleDiscovery().copy(
            capabilities = MobileServerCapabilities(true, true, true, true, true, true, true, contacts = true)
        )
        tokenStore.write(
            AuthSessionTokens(
                serverId = discovery.serverId,
                accessToken = "AT_OK",
                refreshToken = "RT_OK",
                idToken = null,
                expiresAtEpochMs = fixedClock.now().toEpochMilliseconds() + 3_600_000L
            )
        )

        val empId = "11111111-1111-1111-1111-111111111111"
        val deptId = "22222222-2222-2222-2222-222222222222"
        var capturedCreateBody = ""
        var capturedUpdateBody = ""
        val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
        val mockHttp = HttpClient(MockEngine { req ->
            val path = req.url.encodedPath
            when {
                path == "/common/tenants/authorization-context-id" ->
                    respond("\"ctx-1\"", HttpStatusCode.OK, jsonHeaders)
                path == "/app/runtime/applications/app-hr/pages/page-leave" && req.method == HttpMethod.Get ->
                    respond(
                        """{
                            "applicationId":"app-hr","pageId":"page-leave","pageName":"请假申请",
                            "formId":"form-leave","formName":"请假单","formVersion":1,
                            "capabilities":{"canCreate":true,"canEdit":true,"canDelete":false,"canStartProcess":true},
                            "document":{
                                "contractVersion":"1",
                                "fields":[
                                    {"fieldId":"employee_id","label":"请假员工","type":"UUID","submitRequired":true,"access":{"readOnly":true,"create":"WRITE","edit":"READ"},"reference":{"relationId":"rel-emp","allowDrillThrough":false,"contextual":true,"autoSelectSingle":true,"mappings":[{"mappingId":"m-dept","destinationFieldId":"dept_id","mode":"EDITABLE_DEFAULT"},{"mappingId":"m-title","destinationFieldId":"job_title","mode":"EDITABLE_DEFAULT"}]}},
                                    {"fieldId":"dept_id","label":"所属部门","type":"STRING","submitRequired":false},
                                    {"fieldId":"job_title","label":"岗位","type":"STRING","submitRequired":false},
                                    {"fieldId":"phone","label":"联系电话","type":"STRING","submitRequired":true},
                                    {"fieldId":"checkin_loc","label":"位置","type":"JSON","submitRequired":false},
                                    {"fieldId":"optional_date","label":"补充日期","type":"DATE","submitRequired":false},
                                    {"fieldId":"secret_salary","label":"薪资","type":"STRING","submitRequired":false}
                                ],
                                "scenes":[{
                                    "sceneId":"main","code":"main","name":"主表单","type":"MAIN",
                                    "root":{"componentId":"root","componentType":"layout.form","componentVersion":"1","children":[
                                        {"componentId":"c-emp","componentType":"field.reference","componentVersion":"1","fieldId":"employee_id","readOnly":true},
                                        {"componentId":"c-dept","componentType":"field.text","componentVersion":"1","fieldId":"dept_id"},
                                        {"componentId":"c-title","componentType":"field.text","componentVersion":"1","fieldId":"job_title"},
                                        {"componentId":"c-phone","componentType":"field.phone","componentVersion":"1","fieldId":"phone"},
                                        {"componentId":"c-loc","componentType":"field.location","componentVersion":"1","fieldId":"checkin_loc"},
                                        {"componentId":"c-date","componentType":"field.date","componentVersion":"1","fieldId":"optional_date"},
                                        {"componentId":"c-sec","componentType":"field.text","componentVersion":"1","fieldId":"secret_salary"}
                                    ]}
                                }],
                                "rules":[],"details":[],"constraints":[]
                            }
                        }""",
                        HttpStatusCode.OK, jsonHeaders
                    )
                path == "/app/runtime/applications/app-hr/pages/page-leave/records/query" ->
                    respond("""{"page":0,"size":50,"total":0,"records":[]}""", HttpStatusCode.OK, jsonHeaders)
                path == "/app/runtime/applications/app-hr/pages/page-leave/references/rel-emp/search" ->
                    respond("""{"page":0,"size":2,"total":1,"records":[{"id":"$empId","version":1,"label":"张三"}]}""", HttpStatusCode.OK, jsonHeaders)
                path == "/app/runtime/applications/app-hr/pages/page-leave/references/rel-emp/mapping" ->
                    respond(
                        """{
                            "observation":{"revision":"rev-1","targetRecordId":"$empId","targetVersion":1},
                            "snapshots":{},
                            "defaults":{
                                "dept_id":{"kind":"STRING","value":"$deptId"},
                                "job_title":{"kind":"STRING","value":"高级工程师"}
                            },
                            "valueLabels":{}
                        }""",
                        HttpStatusCode.OK, jsonHeaders
                    )
                path == "/app/runtime/applications/app-hr/pages/page-leave/records" && req.method == HttpMethod.Post -> {
                    capturedCreateBody = req.body.toByteArray().decodeToString()
                    respond("""{"recordId":"rec-1","version":1,"state":"SUBMITTED","currentRecord":null}""", HttpStatusCode.OK, jsonHeaders)
                }
                path == "/app/runtime/applications/app-hr/pages/page-leave/records/rec-1" && req.method == HttpMethod.Get ->
                    respond(
                        """{
                            "id":"rec-1","version":1,"state":"DRAFT",
                            "values":{"employee_id":"$empId","dept_id":"$deptId","job_title":"高级工程师","phone":"13800138000","secret_salary":"***"}
                        }""",
                        HttpStatusCode.OK, jsonHeaders
                    )
                path == "/app/runtime/applications/app-hr/pages/page-leave/records/rec-1" && req.method == HttpMethod.Put -> {
                    capturedUpdateBody = req.body.toByteArray().decodeToString()
                    respond("""{"recordId":"rec-1","version":2,"state":"DRAFT","currentRecord":null}""", HttpStatusCode.OK, jsonHeaders)
                }
                path == "/common/tenant-directory/users" ->
                    respond("""{"code":"FORBIDDEN","message":"Access denied"}""", HttpStatusCode.Forbidden, jsonHeaders)
                path == "/common/contacts/members" ->
                    respond(
                        """{"content":[{"userId":"u-emp-2","name":"李四","orgName":"产品部","jobTitle":"产品经理","avatarUrl":"/common/object-storage/images/av-2"}]}""",
                        HttpStatusCode.OK, jsonHeaders
                    )
                path == "/app/runtime/applications/app-hr/pages/page-leave/submissions/definitions" ->
                    respond("""{"content":[{"id":"def-leave","version":1,"name":"请假审批"}],"totalElements":1}""", HttpStatusCode.OK, jsonHeaders)
                path == "/app/runtime/applications/app-hr/pages/page-leave/submissions/preparation" ->
                    respond(
                        """{
                            "definitionId":"def-leave","definitionVersion":1,"title":"请假审批",
                            "form":{"applicationId":"app-hr","pageId":"page-leave","formId":"form-leave","formVersion":1},
                            "variables":[{"name":"urgentReason","label":"加急说明","type":"STRING","required":true}],
                            "values":{},"ccUserIds":[]
                        }""",
                        HttpStatusCode.OK, jsonHeaders
                    )
                path == "/app/runtime/applications/app-hr/pages/page-leave/submissions" && req.method == HttpMethod.Post ->
                    respond("""{"id":"sub-1","status":"ACCEPTED"}""", HttpStatusCode.OK, jsonHeaders)
                else -> respond("{}", HttpStatusCode.OK, jsonHeaders)
            }
        })

        val auth = OAuth2PkceCoordinator(mockHttp, tokenStore, fixedClock)
        val api = SimplePointHttpClient(mockHttp, auth)
        val store = AppFormRuntimeStore(api, EncryptedDraftStore())
        val ctx = TenantWorkspaceContext("sp-1", "u-1", WorkspaceScopeType.TENANT, "t-1", "r-1")

        store.openPage(discovery, ctx, "app-hr", "page-leave")
        store.openNewRecord(ctx)
        // Verify field.phone@1 is recognized (NOT UnsupportedFallback)
        val items = store.state.value.editor!!.renderItems
        assertTrue(items.none { it is org.simplepoint.mobile.form.MobileRenderItem.UnsupportedFallback })

        // Hydrate runs autoSelectSingle for read-only employee_id and silently applies mappings!
        store.hydrateEditorIfNeeded(discovery, ctx)
        val ed = store.state.value.editor!!
        assertEquals(JsonPrimitive(empId), ed.values["employee_id"])
        assertEquals("张三", ed.valueLabels["employee_id"])
        assertEquals(JsonPrimitive(deptId), ed.values["dept_id"])
        assertEquals(JsonPrimitive("高级工程师"), ed.values["job_title"])
        assertNull(ed.pendingMapping, "Silent auto-select must not block user with a modal dialog")

        // User edits ONE editable-default field (job_title) -> reconcileMappings keeps ONLY untouched m-dept!
        store.updateFieldValue(ctx, "job_title", JsonPrimitive("架构师"))
        val keptIds = store.state.value.editor!!.mappingDrafts.single().appliedDefaultMappingIds
        assertEquals(listOf("m-dept"), keptIds)

        // Fill phone, location (JSON string!), blank optional date, and an unknown rogue key
        store.updateFieldValue(ctx, "phone", JsonPrimitive("13800138000"))
        val fix = org.simplepoint.mobile.core.location.LocationFix(
            latitude = 39.99, longitude = 116.48, accuracyMeters = 12f,
            coordinateSystem = org.simplepoint.mobile.core.location.CoordinateSystem.GCJ02,
            poiName = "望京",
            capturedAtEpochMs = 1_700_000_000_000L
        )
        store.updateFieldValue(ctx, "checkin_loc", org.simplepoint.mobile.core.location.GeoCoordinateMath.toFieldLocationJson(fix))
        store.updateFieldValue(ctx, "optional_date", JsonPrimitive(""))
        store.updateFieldValue(ctx, "__unknown_key__", JsonPrimitive("should-strip"))

        val created = store.saveOrSubmit(discovery, ctx, FormRecordState.SUBMITTED)
        assertTrue(created.isSuccess, "Submit failed: ${created.exceptionOrNull()?.message}")
        val createdJson = kotlinx.serialization.json.Json.parseToJsonElement(capturedCreateBody) as kotlinx.serialization.json.JsonObject
        val payloadVals = createdJson["values"] as kotlinx.serialization.json.JsonObject
        // Read-only autoSelectSingle field is omitted so server enforces it; unknown & blank date omitted; location is JSON string!
        assertTrue(!payloadVals.containsKey("employee_id"), "Read-only field must not be sent by client")
        assertTrue(!payloadVals.containsKey("__unknown_key__"), "Unknown key must be stripped")
        assertTrue(!payloadVals.containsKey("optional_date"), "Blank DATE must be omitted on create")
        assertTrue(payloadVals["checkin_loc"] is JsonPrimitive && (payloadVals["checkin_loc"] as JsonPrimitive).isString)

        // Update record: untouched masked "***" field omitted, cleared optional field sends explicit JsonNull!
        store.openRecord(discovery, ctx, "rec-1", readOnly = false)
        store.updateFieldValue(ctx, "job_title", null)
        val updated = store.saveOrSubmit(discovery, ctx, FormRecordState.DRAFT)
        assertTrue(updated.isSuccess)
        val updatedJson = kotlinx.serialization.json.Json.parseToJsonElement(capturedUpdateBody) as kotlinx.serialization.json.JsonObject
        val updateVals = updatedJson["values"] as kotlinx.serialization.json.JsonObject
        assertTrue(!updateVals.containsKey("secret_salary"), "Untouched masked field must not be echoed on update")
        assertEquals(kotlinx.serialization.json.JsonNull, updateVals["job_title"], "Cleared editable field must send JsonNull")

        // USER identity picker falls back cleanly to /common/contacts/members when tenant-directory returns 403
        store.searchIdentityDirectory(discovery, ctx, org.simplepoint.mobile.form.IdentityDirectoryKind.USER, "approver", "李")
        val pickedOpts = store.state.value.identityPicker?.options.orEmpty()
        assertEquals(1, pickedOpts.size)
        assertEquals("u-emp-2", pickedOpts.first().id)
        assertEquals("李四", pickedOpts.first().label)
        assertEquals("/common/object-storage/images/av-2", pickedOpts.first().avatarUrl)

        // Workflow submission validates required start variables & carries CC users
        store.openWorkflowSubmission(discovery, ctx, org.simplepoint.mobile.form.ApplicationFormRecordView(id = "rec-1", version = 2))
        val missingVarRes = store.submitWorkflowApproval(discovery, ctx)
        assertTrue(missingVarRes.isFailure)
        store.updateWorkflowSubmissionVariable("urgentReason", JsonPrimitive("家中急事"))
        store.updateWorkflowSubmissionCcUsers(listOf("u-emp-2"))
        val submittedWf = store.submitWorkflowApproval(discovery, ctx)
        assertTrue(submittedWf.isSuccess)
    }

    @Test
    fun contextualReferenceWithoutRequiredParentInputShowsHintInsteadOfEmptySearch() = runTest {
        val tokenStore = InMemorySecureTokenStore()
        val discovery = sampleDiscovery()
        tokenStore.write(
            AuthSessionTokens(
                serverId = discovery.serverId,
                accessToken = "AT_OK",
                refreshToken = "RT_OK",
                idToken = null,
                expiresAtEpochMs = fixedClock.now().toEpochMilliseconds() + 3_600_000L
            )
        )
        var searchCalled = false
        val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
        val mockHttp = HttpClient(MockEngine { req ->
            when (req.url.encodedPath) {
                "/common/tenants/authorization-context-id" ->
                    respond("\"ctx-1\"", HttpStatusCode.OK, jsonHeaders)
                "/app/runtime/applications/app-hr/pages/page-req" ->
                    respond(
                        """{
                            "applicationId":"app-hr","pageId":"page-req","pageName":"招聘职位需求",
                            "formId":"form-req","formName":"招聘职位需求","formVersion":1,
                            "capabilities":{"canCreate":true,"canEdit":true,"canDelete":false,"canStartProcess":false},
                            "document":{
                                "contractVersion":"1",
                                "fields":[
                                    {"fieldId":"dept_id","label":"需求部门","type":"STRING","submitRequired":true},
                                    {"fieldId":"position_id","label":"标准岗位","type":"UUID","reference":{
                                        "relationId":"rel-pos","contextual":true,
                                        "contextInputs":[{"source":"FORM","fieldId":"dept_id","type":"STRING"}]
                                    }}
                                ],
                                "scenes":[],"rules":[],"details":[],"constraints":[]
                            }
                        }""",
                        HttpStatusCode.OK, jsonHeaders
                    )
                "/app/runtime/applications/app-hr/pages/page-req/records/query" ->
                    respond("""{"page":0,"size":50,"total":0,"records":[]}""", HttpStatusCode.OK, jsonHeaders)
                "/app/runtime/applications/app-hr/pages/page-req/references/rel-pos/search" -> {
                    searchCalled = true
                    respond("""{"page":0,"size":50,"total":1,"records":[{"id":"pos-1","version":1,"label":"高级Java工程师"}]}""", HttpStatusCode.OK, jsonHeaders)
                }
                else -> respond("{}", HttpStatusCode.OK, jsonHeaders)
            }
        })
        val auth = OAuth2PkceCoordinator(mockHttp, tokenStore, fixedClock)
        val api = SimplePointHttpClient(mockHttp, auth)
        val store = AppFormRuntimeStore(api, EncryptedDraftStore())
        val ctx = TenantWorkspaceContext("sp-1", "u-1", WorkspaceScopeType.TENANT, "t-1", "r-1")

        store.openPage(discovery, ctx, "app-hr", "page-req")
        store.openNewRecord(ctx, currentUserDisplayName = "王明")
        assertEquals("王明", store.state.value.resolvedIdentityLabels["USER:u-1"])

        // Without dept_id filled, picker explains missing prerequisite instead of sending doomed empty search
        store.searchReferences(discovery, ctx, "rel-pos", "position_id")
        assertTrue(!searchCalled)
        assertTrue(store.state.value.referencePicker?.errorMessage?.contains("联动条件") == true)

        // Once dept_id is filled, contextual search succeeds
        store.updateFieldValue(ctx, "dept_id", JsonPrimitive("dept-rd"))
        store.searchReferences(discovery, ctx, "rel-pos", "position_id")
        assertTrue(searchCalled)
        assertEquals(1, store.state.value.referencePicker?.options?.size)
        assertEquals("高级Java工程师", store.state.value.referencePicker?.options?.first()?.label)
    }

    @Test
    fun unboundFormSkipsWorkflowHistoryFetchAndBlocksApprovalStart() = runTest {
        val tokenStore = InMemorySecureTokenStore()
        val discovery = sampleDiscovery()
        tokenStore.write(
            AuthSessionTokens(
                serverId = discovery.serverId,
                accessToken = "AT_OK",
                refreshToken = "RT_OK",
                idToken = null,
                expiresAtEpochMs = fixedClock.now().toEpochMilliseconds() + 3_600_000L
            )
        )
        var submissionsFetched = false
        var definitionsFetched = false
        val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
        val mockHttp = HttpClient(MockEngine { req ->
            when (req.url.encodedPath) {
                "/common/tenants/authorization-context-id" ->
                    respond("\"ctx-1\"", HttpStatusCode.OK, jsonHeaders)
                "/app/runtime/applications/app-hr/pages/page-master" ->
                    respond(
                        """{
                            "applicationId":"app-hr","pageId":"page-master","pageName":"员工档案",
                            "formId":"form-emp","formName":"员工档案","formVersion":1,
                            "capabilities":{
                                "canCreate":true,"canEdit":true,"canDelete":true,
                                "canStartProcess":false,"workflowBound":false,"canViewProcessHistory":false
                            },
                            "document":{"contractVersion":"1","fields":[{"fieldId":"name","label":"姓名","type":"STRING"}],"scenes":[],"rules":[],"details":[],"constraints":[]}
                        }""",
                        HttpStatusCode.OK, jsonHeaders
                    )
                "/app/runtime/applications/app-hr/pages/page-master/records/query" ->
                    respond("""{"page":0,"size":50,"total":1,"records":[{"id":"rec-1","version":1,"state":"DRAFT","values":{"name":"张三"}}]}""", HttpStatusCode.OK, jsonHeaders)
                "/app/runtime/applications/app-hr/pages/page-master/records/rec-1" ->
                    respond("""{"id":"rec-1","version":1,"state":"DRAFT","values":{"name":"张三"}}""", HttpStatusCode.OK, jsonHeaders)
                "/app/runtime/applications/app-hr/pages/page-master/records/rec-1/submissions" -> {
                    submissionsFetched = true
                    respond("""{"content":[]}""", HttpStatusCode.OK, jsonHeaders)
                }
                "/app/runtime/applications/app-hr/pages/page-master/submissions/definitions" -> {
                    definitionsFetched = true
                    respond("""{"content":[]}""", HttpStatusCode.OK, jsonHeaders)
                }
                else -> respond("{}", HttpStatusCode.OK, jsonHeaders)
            }
        })
        val auth = OAuth2PkceCoordinator(mockHttp, tokenStore, fixedClock)
        val api = SimplePointHttpClient(mockHttp, auth)
        val store = AppFormRuntimeStore(api, EncryptedDraftStore())
        val ctx = TenantWorkspaceContext("sp-1", "u-1", WorkspaceScopeType.TENANT, "t-1", "r-1")

        store.openPage(discovery, ctx, "app-hr", "page-master")
        assertTrue(!store.state.value.descriptor!!.capabilities.workflowBound)
        assertTrue(!store.state.value.descriptor!!.capabilities.canStartProcess)
        assertTrue(!store.state.value.descriptor!!.capabilities.supportsApprovalHistory)

        store.openRecord(discovery, ctx, "rec-1", readOnly = true)
        assertTrue(!submissionsFetched)

        val record = store.state.value.records.first()
        store.openWorkflowSubmission(discovery, ctx, record)
        assertTrue(!definitionsFetched)
        assertEquals(null, store.state.value.submissionSheet)
    }

    @Test
    fun mobilePaginationUsesCompactPageSizeAppendsSafelyAndRecoversFromLoadMoreErrors() = runTest {
        val tokenStore = InMemorySecureTokenStore()
        val discovery = sampleDiscovery()
        tokenStore.write(
            AuthSessionTokens(
                serverId = discovery.serverId,
                accessToken = "AT_OK",
                refreshToken = "RT_OK",
                idToken = null,
                expiresAtEpochMs = fixedClock.now().toEpochMilliseconds() + 3_600_000L
            )
        )
        val requestedRecordSizes = mutableListOf<Int>()
        val requestedRecordPages = mutableListOf<Int>()
        var failSecondPageOnce = true
        val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())

        fun makeRecordsJson(start: Int, count: Int): String =
            (start until start + count).joinToString(",") { i ->
                """{"id":"rec-$i","version":1,"state":"SUBMITTED","values":{"title":"单据-$i"}}"""
            }

        fun makeRefOptionsJson(start: Int, count: Int): String =
            (start until start + count).joinToString(",") { i ->
                """{"id":"opt-$i","version":1,"label":"供应商-$i"}"""
            }

        val mockHttp = HttpClient(MockEngine { req ->
            when (req.url.encodedPath) {
                "/common/tenants/authorization-context-id" ->
                    respond("\"ctx-1\"", HttpStatusCode.OK, jsonHeaders)
                "/app/runtime/applications/app-fin/pages/page-exp" ->
                    respond(
                        """{
                            "applicationId":"app-fin","pageId":"page-exp","pageName":"费用报销",
                            "formId":"form-exp","formName":"费用报销","formVersion":1,
                            "capabilities":{"canCreate":true,"canEdit":true,"canDelete":false,"canStartProcess":false},
                            "document":{
                                "contractVersion":"1",
                                "fields":[
                                    {"fieldId":"title","label":"标题","type":"STRING"},
                                    {"fieldId":"supplierId","label":"供应商","type":"UUID","reference":{"relationId":"rel-sup"}}
                                ],
                                "scenes":[],"rules":[],"details":[],"constraints":[]
                            }
                        }""",
                        HttpStatusCode.OK, jsonHeaders
                    )
                "/app/runtime/applications/app-fin/pages/page-exp/records/query" -> {
                    val body = kotlinx.serialization.json.Json.parseToJsonElement(
                        req.body.toByteArray().decodeToString()
                    ) as kotlinx.serialization.json.JsonObject
                    val page = (body["page"] as JsonPrimitive).content.toInt()
                    val size = (body["size"] as JsonPrimitive).content.toInt()
                    requestedRecordPages += page
                    requestedRecordSizes += size
                    when (page) {
                        0 -> respond("""{"page":0,"size":$size,"total":45,"records":[${makeRecordsJson(0, 20)}]}""", HttpStatusCode.OK, jsonHeaders)
                        1 -> if (failSecondPageOnce) {
                            failSecondPageOnce = false
                            respond("""{"code":"TEMPORARY","message":"网络抖动"}""", HttpStatusCode.InternalServerError, jsonHeaders)
                        } else {
                            respond("""{"page":1,"size":$size,"total":45,"records":[${makeRecordsJson(19, 21)}]}""", HttpStatusCode.OK, jsonHeaders)
                        }
                        else -> respond("""{"page":2,"size":$size,"total":45,"records":[${makeRecordsJson(40, 5)}]}""", HttpStatusCode.OK, jsonHeaders)
                    }
                }
                "/app/runtime/applications/app-fin/pages/page-exp/references/rel-sup" -> {
                    val page = req.url.parameters["page"]?.toInt() ?: 0
                    val size = req.url.parameters["size"]?.toInt() ?: 20
                    assertEquals(20, size)
                    if (page == 0) {
                        respond("""{"page":0,"size":20,"total":25,"records":[${makeRefOptionsJson(0, 20)}]}""", HttpStatusCode.OK, jsonHeaders)
                    } else {
                        respond("""{"page":1,"size":20,"total":25,"records":[${makeRefOptionsJson(20, 5)}]}""", HttpStatusCode.OK, jsonHeaders)
                    }
                }
                else -> respond("{}", HttpStatusCode.OK, jsonHeaders)
            }
        })

        val auth = OAuth2PkceCoordinator(mockHttp, tokenStore, fixedClock)
        val api = SimplePointHttpClient(mockHttp, auth)
        val store = AppFormRuntimeStore(api, EncryptedDraftStore(clock = fixedClock))
        val ctx = TenantWorkspaceContext("sp-1", "u-1", WorkspaceScopeType.TENANT, "t-1", "r-1")

        // Page 0 loads 20 items (not PC's 50)
        store.openPage(discovery, ctx, "app-fin", "page-exp")
        assertEquals(listOf(20), requestedRecordSizes)
        assertEquals(20, store.state.value.records.size)
        assertEquals(45L, store.state.value.total)
        assertTrue(store.state.value.hasMore)

        // Page 1 transient failure keeps already-loaded 20 records intact and populates loadMoreError
        store.loadMoreRecords(discovery, ctx)
        assertEquals(20, store.state.value.records.size)
        assertNotNull(store.state.value.loadMoreError)
        assertNull(store.state.value.errorMessage)

        // Retry page 1 succeeds, deduplicates overlap (rec-19), clears loadMoreError -> 40 unique records
        store.loadMoreRecords(discovery, ctx)
        assertEquals(40, store.state.value.records.size)
        assertNull(store.state.value.loadMoreError)
        assertTrue(store.state.value.hasMore)

        // Page 2 finishes all 45 records -> hasMore == false; extra loadMore is a no-op
        store.loadMoreRecords(discovery, ctx)
        assertEquals(45, store.state.value.records.size)
        assertTrue(!store.state.value.hasMore)
        val callsBeforeExtra = requestedRecordPages.size
        store.loadMoreRecords(discovery, ctx)
        assertEquals(callsBeforeExtra, requestedRecordPages.size)

        // Reference picker paginates cleanly with size=20
        store.searchReferences(discovery, ctx, "rel-sup", "supplierId")
        assertEquals(20, store.state.value.referencePicker?.options?.size)
        assertTrue(store.state.value.referencePicker?.hasMore == true)
        store.loadMoreReferences(discovery, ctx)
        assertEquals(25, store.state.value.referencePicker?.options?.size)
        assertTrue(store.state.value.referencePicker?.hasMore == false)
    }
}
