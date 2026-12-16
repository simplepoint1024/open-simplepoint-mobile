package org.simplepoint.mobile.feature.workflow

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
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
import org.simplepoint.mobile.feature.app.AppFormRuntimeStore
import org.simplepoint.mobile.feature.personal.PersonalHomeStore
import org.simplepoint.mobile.feature.personal.PersonalItemCreateInput
import org.simplepoint.mobile.form.EncryptedDraftStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class WorkflowAndPersonalPcParityTest {

    private val discovery = MobileDiscoveryDocument(
        schemaVersion = "1",
        serverId = "srv-1",
        serverName = "Acme",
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
            attendance = "/common/attendance",
            contacts = "/common/contacts",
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
            attendance = true,
            contacts = true
        ),
        minSupportedAppVersion = "1.0.0"
    )

    private val workspace = TenantWorkspaceContext(
        serverId = "srv-1",
        userId = "u-1",
        scopeType = WorkspaceScopeType.TENANT,
        tenantId = "t-org",
        contextId = "ctx-1"
    )

    private val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())

    private suspend fun buildApi(engine: MockEngine): SimplePointHttpClient {
        val http = HttpClient(engine)
        val tokens = InMemorySecureTokenStore()
        tokens.write(
            AuthSessionTokens(
                serverId = "srv-1",
                accessToken = "tok-1",
                refreshToken = "ref-1",
                idToken = null,
                tokenType = "Bearer",
                expiresAtEpochMs = Long.MAX_VALUE / 2,
                scope = "openid profile"
            )
        )
        val auth = OAuth2PkceCoordinator(http, tokens)
        auth.restoreSession("srv-1")
        return SimplePointHttpClient(http, auth)
    }

    @Test
    fun completedTaskOpensInstanceBusinessFormWithLiveOrgLabelDiagramAndNodeHistory() = runTest {
        val empId = "11111111-1111-1111-1111-111111111111"
        val deptId = "22222222-2222-2222-2222-222222222222"
        val seenPaths = mutableListOf<String>()
        val engine = MockEngine { request ->
            val path = request.url.encodedPath
            seenPaths.add("${request.method.value} $path")
            when {
                path == "/workflow/runtime/permissions" -> respond(
                    """{"canClaim":true,"canComplete":true,"canCancelInstances":true,"canStartInstances":true}""",
                    HttpStatusCode.OK, jsonHeaders
                )
                path == "/workflow/inbox/completed" -> respond(
                    """{"content":[{"id":"inbox-9","taskId":"task-9","processInstanceId":"inst-9","title":"张三的转正申请","definitionName":"员工转正审批","taskName":"部门主管审批","starterName":"张三","actorName":"李四","outcome":"APPROVED","instanceStatus":"RUNNING","handledAt":"2026-12-14T10:00:00Z","actionable":false,"claimable":false}],"page":0,"size":20,"totalElements":1}""",
                    HttpStatusCode.OK, jsonHeaders
                )
                path == "/workflow/tasks/task-9/form" -> respond(
                    """{"code":"NOT_FOUND","message":"Task already completed"}""",
                    HttpStatusCode.NotFound, jsonHeaders
                )
                path == "/workflow/instances/inst-9/progress" -> respond(
                    """{
                      "matter":{"id":"inst-9","title":"张三的转正申请","definitionName":"员工转正审批","definitionVersion":2,"businessKey":"app-form:sub-9","starterName":"张三","status":"RUNNING","canWithdraw":false,"canCancel":true,"canResubmit":false,"previousInstanceId":"inst-8"},
                      "diagram":{
                        "bpmnXml":"<definitions xmlns=\"http://www.omg.org/spec/BPMN/20100524/MODEL\"><process id=\"p\"><startEvent id=\"start\" name=\"提交\"/><userTask id=\"mgr\" name=\"部门主管审批\"/><userTask id=\"hr\" name=\"HR审批\"/><sequenceFlow id=\"f1\" sourceRef=\"start\" targetRef=\"mgr\"/><sequenceFlow id=\"f2\" sourceRef=\"mgr\" targetRef=\"hr\"/></process></definitions>",
                        "activities":[
                          {"activityId":"start","activityName":"提交","activityType":"startEvent","status":"COMPLETED"},
                          {"activityId":"mgr","activityName":"部门主管审批","activityType":"userTask","status":"COMPLETED"},
                          {"activityId":"hr","activityName":"HR审批","activityType":"userTask","status":"ACTIVE"}
                        ],
                        "activeActivityIds":["hr"],
                        "totalActivities":3,
                        "historyTruncated":false
                      }
                    }""",
                    HttpStatusCode.OK, jsonHeaders
                )
                path == "/workflow/instances/inst-9/actions" -> respond(
                    """{"events":{"content":[{"id":"act-1","actionType":"APPROVE","actorName":"李四","activityId":"mgr","activityName":"部门主管审批","comment":"表现优秀，同意转正","occurredAt":"2026-12-14T10:00:00Z"}],"page":0,"size":50,"totalElements":1},"recordedFromStart":true}""",
                    HttpStatusCode.OK, jsonHeaders
                )
                path == "/app/workflow/instances/inst-9/business-form" -> respond(
                    """{
                      "form":{
                        "applicationId":"app-hr","pageId":"page-reg","formId":"form-reg","formVersion":1,"formName":"转正申请","pageName":"转正申请",
                        "document":{
                          "fields":[
                            {"fieldId":"employee","label":"员工","type":"UUID","reference":{"relationId":"rel-emp","allowDrillThrough":true,"mappings":[{"mappingId":"m1","destinationFieldId":"originDepartmentId","mode":"LIVE"}]}},
                            {"fieldId":"originDepartmentId","label":"所属部门","type":"STRING","referenceValueMode":"LIVE"}
                          ],
                          "scenes":[{"sceneId":"s1","name":"默认","type":"MAIN","root":{"componentId":"r1","componentType":"layout.form","children":[
                            {"componentId":"c1","componentType":"field.reference","fieldId":"employee","label":"员工"},
                            {"componentId":"c2","componentType":"field.organization","fieldId":"originDepartmentId","label":"所属部门"}
                          ]}}]
                        }
                      },
                      "record":{
                        "id":"rec-9","version":1,"state":"SUBMITTED",
                        "values":{"employee":"$empId"},
                        "referenceSnapshots":[{"relationId":"rel-emp","targetRecordId":"$empId","label":"张三"}]
                      }
                    }""",
                    HttpStatusCode.OK, jsonHeaders
                )
                path == "/app/runtime/applications/app-hr/pages/page-reg/references/rel-emp/live/resolve" -> respond(
                    """[{"targetRecordId":"$empId","values":{"originDepartmentId":{"kind":"UUID","value":"$deptId"}},"valueLabels":{"originDepartmentId":{"id":"$deptId","label":"研发一部"}}}]""",
                    HttpStatusCode.OK, jsonHeaders
                )
                path == "/workflow/instances/inst-9/nodes/hr" -> respond(
                    """{"content":[{"id":"exec-hr","activityId":"hr","activityName":"HR审批","status":"ACTIVE","assigned":false,"candidateRoles":[{"name":"HRBP"}],"startedAt":"2026-12-14T10:01:00Z"}],"page":0,"size":20,"totalElements":1}""",
                    HttpStatusCode.OK, jsonHeaders
                )
                path == "/workflow/instances/inst-9/nodes/mgr" -> respond(
                    """{"content":[{"id":"exec-mgr","activityId":"mgr","activityName":"部门主管审批","status":"COMPLETED","assigned":true,"assigneeName":"李四","actorName":"李四","outcome":"APPROVED","comment":"表现优秀，同意转正"}],"page":0,"size":20,"totalElements":1}""",
                    HttpStatusCode.OK, jsonHeaders
                )
                request.method == HttpMethod.Put && path == "/workflow/inbox/completed/archived" -> respond("", HttpStatusCode.NoContent)
                request.method == HttpMethod.Post && path == "/workflow/instances/inst-9/cancel" -> respond(
                    """{"id":"inst-9","status":"CANCELED"}""",
                    HttpStatusCode.OK, jsonHeaders
                )
                else -> respond("{}", HttpStatusCode.OK, jsonHeaders)
            }
        }

        val store = WorkflowStore(buildApi(engine))
        store.loadTab(discovery, workspace, WorkflowListTab.COMPLETED)
        assertEquals(1, store.state.value.tasks.size)
        val completedTask = store.state.value.tasks.first()
        assertEquals("inbox-9", completedTask.inboxRowId)
        assertEquals("APPROVED", completedTask.outcome)

        // Open completed task -> must fall back to /app/workflow/instances/inst-9/business-form AND resolve LIVE org label!
        store.openTaskDetail(discovery, workspace, completedTask, locale = "zh-CN")
        val detail = store.state.value.detail
        assertNotNull(detail)
        assertNotNull(detail.businessForm)
        val deptRow = detail.businessForm!!.fields.first { it.fieldId == "originDepartmentId" }
        assertEquals("研发一部", deptRow.value)
        assertTrue(deptRow.isLive)

        val empRow = detail.businessForm!!.fields.first { it.fieldId == "employee" }
        assertEquals("张三", empRow.value)
        assertEquals("rel-emp", empRow.drillThroughRelationId)
        assertEquals(empId, empRow.drillThroughTargetId)

        // Diagram parsed & initial active node ("hr") automatically selected and queried
        assertNotNull(detail.parsedDiagram)
        assertEquals("hr", detail.selectedNodeId)
        assertEquals(1, detail.nodeHistory.size)
        assertFalse(detail.nodeHistory.first().assigned)
        assertEquals("HRBP", detail.nodeHistory.first().candidateRoles.first().name)

        // Tap completed node ("mgr") -> loads manager execution & comment
        store.selectDiagramNode(discovery, workspace, "mgr", activeOnly = false, page = 0)
        assertEquals("mgr", store.state.value.detail?.selectedNodeId)
        assertEquals("李四", store.state.value.detail?.nodeHistory?.firstOrNull()?.actorName)
        assertEquals("表现优秀，同意转正", store.state.value.detail?.nodeHistory?.firstOrNull()?.comment)

        // Archive & Cancel work against exact PC endpoints
        assertTrue(store.toggleArchiveItems(discovery, workspace, listOf("inbox-9"), currentlyArchived = false).isSuccess)
        assertTrue(seenPaths.contains("PUT /workflow/inbox/completed/archived"))
        assertTrue(store.cancelInstance(discovery, workspace, "inst-9", "重复提交").isSuccess)
        assertTrue(seenPaths.contains("POST /workflow/instances/inst-9/cancel"))
    }

    @Test
    fun startAndResubmitProcessUseStartableAndResubmissionContracts() = runTest {
        val seen = mutableListOf<String>()
        val engine = MockEngine { request ->
            val path = request.url.encodedPath
            seen.add("${request.method.value} $path")
            when {
                path == "/workflow/matters/startable" -> respond(
                    """{"content":[{"id":"def-1","name":"费用报销","category":"财务","latestVersion":3}],"page":0,"size":50,"totalElements":1}""",
                    HttpStatusCode.OK, jsonHeaders
                )
                path == "/workflow/definitions/def-1/start-form" -> {
                    assertEquals("3", request.url.parameters["version"])
                    respond(
                        """{"definitionVersion":3,"formContract":{"variables":[{"name":"amount","label":"报销金额","type":"NUMBER","scope":"START","required":true}]},"values":{}}""",
                        HttpStatusCode.OK, jsonHeaders
                    )
                }
                request.method == HttpMethod.Post && path == "/workflow/definitions/def-1/instances" -> respond(
                    """{"id":"inst-new","title":"差旅报销","status":"RUNNING"}""",
                    HttpStatusCode.OK, jsonHeaders
                )
                path == "/workflow/instances/inst-old/resubmission-form" -> respond(
                    """{"source":{"id":"inst-old","definitionId":"def-1","title":"差旅报销","definitionName":"费用报销","definitionVersion":3,"businessKey":"EXP-01"},"form":{"definitionVersion":3,"values":{"amount":500}},"ccUserIds":["u-cc"]}""",
                    HttpStatusCode.OK, jsonHeaders
                )
                request.method == HttpMethod.Post && path == "/workflow/instances/inst-old/resubmit" -> respond(
                    """{"id":"inst-resub","title":"差旅报销(重提)","status":"RUNNING"}""",
                    HttpStatusCode.OK, jsonHeaders
                )
                path == "/workflow/runtime/permissions" -> respond("""{"canStartInstances":true}""", HttpStatusCode.OK, jsonHeaders)
                path == "/workflow/matters/started" -> respond("""{"content":[],"page":0,"size":20,"totalElements":0}""", HttpStatusCode.OK, jsonHeaders)
                else -> respond("{}", HttpStatusCode.OK, jsonHeaders)
            }
        }
        val store = WorkflowStore(buildApi(engine))
        store.openStartProcessSheet(discovery, workspace)
        val opt = store.state.value.startSheet?.startableOptions?.single()
        assertNotNull(opt)
        assertEquals(3, opt.latestVersion)

        store.selectStartProcessDefinition(discovery, workspace, opt)
        assertEquals(1, store.state.value.startSheet?.runtimeForm?.formContract?.variables?.size)
        val started = store.submitStartOrResubmitProcess(
            discovery, workspace, "差旅报销", "EXP-01", mapOf("amount" to JsonPrimitive(880))
        )
        assertTrue(started.isSuccess)
        assertTrue(seen.contains("POST /workflow/definitions/def-1/instances"))

        store.openResubmitProcessSheet(discovery, workspace, "inst-old")
        assertEquals(listOf("u-cc"), store.state.value.startSheet?.initialCcUserIds)
        val resubmitted = store.submitStartOrResubmitProcess(
            discovery, workspace, "差旅报销(重提)", "EXP-01", mapOf("amount" to JsonPrimitive(650)), listOf("u-cc")
        )
        assertTrue(resubmitted.isSuccess)
        assertTrue(seen.contains("POST /workflow/instances/inst-old/resubmit"))
    }

    @Test
    fun personalWorkbenchLoadsWorkflowOverviewPersonalItemsAndUnreadNotifications() = runTest {
        val engine = MockEngine { request ->
            val path = request.url.encodedPath
            when {
                path == "/common/personal/overview" -> respond(
                    """{"activeItems":2,"overdueItems":1,"pendingTodos":3,"unreadMessages":4,"items":[],"todos":[],"messages":[]}""",
                    HttpStatusCode.OK, jsonHeaders
                )
                path == "/workflow/overview" -> respond(
                    """{"tenantWorkspace":true,"canViewTodos":true,"canViewMatters":true,"pendingTodos":2,"activeMatters":1,"todos":[{"id":"in-1","taskId":"tk-1","processInstanceId":"pi-1","title":"采购审批"}],"matters":[{"id":"pi-2","title":"我的请假","status":"RUNNING"}]}""",
                    HttpStatusCode.OK, jsonHeaders
                )
                path == "/common/notifications/unread-count" -> respond("""{"count":4}""", HttpStatusCode.OK, jsonHeaders)
                path == "/common/notifications/inbox" -> respond(
                    """{"content":[{"id":"n-1","title":"审批提醒","read":false}],"totalElements":1}""",
                    HttpStatusCode.OK, jsonHeaders
                )
                path == "/common/notifications/devices" -> respond("""[]""", HttpStatusCode.OK, jsonHeaders)
                request.method == HttpMethod.Get && path == "/common/personal/items" -> respond(
                    """{"content":[{"id":"it-1","version":1,"title":"跟进合同","status":"IN_PROGRESS","priority":2}],"totalElements":1}""",
                    HttpStatusCode.OK, jsonHeaders
                )
                request.method == HttpMethod.Post && path == "/common/personal/items" -> respond(
                    """{"id":"it-2","version":1,"title":"准备汇报","status":"PENDING","priority":1}""",
                    HttpStatusCode.OK, jsonHeaders
                )
                request.method == HttpMethod.Post && path == "/common/personal/items/it-2/actions" -> respond(
                    """{"id":"it-2","version":2,"title":"准备汇报","status":"COMPLETED","priority":1}""",
                    HttpStatusCode.OK, jsonHeaders
                )
                else -> respond("{}", HttpStatusCode.OK, jsonHeaders)
            }
        }
        val personal = PersonalHomeStore(buildApi(engine))
        assertTrue(personal.refresh(discovery, workspace))
        assertEquals(2L, personal.state.value.workflowOverview?.pendingTodos)
        assertEquals("采购审批", personal.state.value.workflowOverview?.todos?.firstOrNull()?.title)
        assertEquals("我的请假", personal.state.value.workflowOverview?.matters?.firstOrNull()?.title)

        personal.loadPersonalItems(discovery, workspace, view = "ACTIVE", keyword = "", resetPage = true)
        assertEquals(1, personal.state.value.itemsList.size)

        val created = personal.createPersonalItem(discovery, workspace, PersonalItemCreateInput(title = "准备汇报"))
        assertTrue(created.isSuccess)
        val completed = personal.performItemAction(discovery, workspace, "it-2", 1L, "COMPLETE")
        assertTrue(completed.isSuccess)
        assertEquals("COMPLETED", completed.getOrThrow().status)

        personal.loadNotificationsPage(discovery, workspace, unreadOnly = true, resetPage = true)
        assertEquals(1, personal.state.value.notifications.size)
        assertTrue(personal.state.value.notificationsUnreadOnly)
    }

    @Test
    fun appRecordOpenLoadsSubmissionsAndRetriesFailedSubmission() = runTest {
        val seen = mutableListOf<String>()
        val engine = MockEngine { request ->
            val path = request.url.encodedPath
            seen.add("${request.method.value} $path")
            when {
                path == "/app/runtime/applications/app-1/pages/page-1" -> respond(
                    """{"applicationId":"app-1","pageId":"page-1","formId":"f-1","formVersion":1,"formName":"采购申请","pageName":"采购申请","capabilities":{"canCreate":true,"canEdit":true,"canStartProcess":true},"document":{"fields":[{"fieldId":"title","label":"标题","type":"STRING"}],"scenes":[{"sceneId":"s1","name":"默认","type":"MAIN","root":{"componentId":"r1","componentType":"layout.form","children":[{"componentId":"c1","componentType":"field.text","fieldId":"title","label":"标题"}]}}]}}""",
                    HttpStatusCode.OK, jsonHeaders
                )
                path == "/app/runtime/applications/app-1/pages/page-1/records/query" -> respond(
                    """{"records":[],"total":0,"page":0,"size":20}""",
                    HttpStatusCode.OK, jsonHeaders
                )
                path == "/app/runtime/applications/app-1/pages/page-1/records/rec-1" -> respond(
                    """{"id":"rec-1","version":2,"state":"SUBMITTED","values":{"title":"笔记本采购"}}""",
                    HttpStatusCode.OK, jsonHeaders
                )
                path == "/app/runtime/applications/app-1/pages/page-1/records/rec-1/submissions" -> respond(
                    """{"content":[{"id":"sub-1","title":"笔记本采购审批","status":"FAILED","processStatus":"RUNNING","processInstanceId":"pi-99","canProgress":true,"canRetry":true}],"totalElements":1}""",
                    HttpStatusCode.OK, jsonHeaders
                )
                request.method == HttpMethod.Post && path == "/app/runtime/applications/app-1/pages/page-1/submissions/sub-1/retry" -> respond(
                    """{"id":"sub-1","status":"ACCEPTED"}""",
                    HttpStatusCode.OK, jsonHeaders
                )
                else -> respond("{}", HttpStatusCode.OK, jsonHeaders)
            }
        }
        val appStore = AppFormRuntimeStore(buildApi(engine), EncryptedDraftStore(null))
        appStore.openPage(discovery, workspace, "app-1", "page-1")
        appStore.openRecord(discovery, workspace, "rec-1", readOnly = true)
        assertEquals(1, appStore.state.value.editor?.submissions?.size)
        assertEquals("pi-99", appStore.state.value.editor?.submissions?.firstOrNull()?.processInstanceId)
        assertTrue(appStore.retryRecordSubmission(discovery, workspace, "sub-1").isSuccess)
        assertTrue(seen.contains("POST /app/runtime/applications/app-1/pages/page-1/submissions/sub-1/retry"))
    }
}
