package org.simplepoint.mobile.feature.search

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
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
import org.simplepoint.mobile.feature.personal.PersonalHomeStore
import org.simplepoint.mobile.feature.personal.PersonalTodoCreateInput
import org.simplepoint.mobile.feature.personal.PersonalTodoView
import org.simplepoint.mobile.feature.workflow.WorkflowStore
import org.simplepoint.mobile.feature.workspace.MobileAppEntry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PersonalTodoBatchAndSearchTest {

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
    fun personalTodoCreateCompleteReopenAndDeleteWorkEndToEnd() = runTest {
        val seenCalls = mutableListOf<String>()
        val engine = MockEngine { request ->
            val path = request.url.encodedPath
            seenCalls.add("${request.method.value} $path")
            when {
                request.method == HttpMethod.Post && path == "/common/personal/todos" -> respond(
                    content = """{"id":"td-1","version":1,"title":"Prepare Q3 Review","priority":2,"status":"PENDING","source":"MANUAL"}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                request.method == HttpMethod.Post && path == "/common/personal/todos/td-1/actions" -> respond(
                    content = """{"id":"td-1","version":2,"title":"Prepare Q3 Review","priority":2,"status":"DONE","source":"MANUAL"}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                request.method == HttpMethod.Delete && path == "/common/personal/todos/td-1" -> {
                    assertEquals("2", request.url.parameters["expectedVersion"])
                    respond(content = "", status = HttpStatusCode.NoContent)
                }
                path == "/common/personal/overview" -> respond(
                    content = """{"activeItems":0,"overdueItems":0,"pendingTodos":1,"unreadMessages":0,"items":[],"todos":[],"messages":[]}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                path == "/common/notifications/unread-count" -> respond(
                    content = """{"count":0}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                path == "/common/notifications/inbox" -> respond(
                    content = """{"content":[],"totalElements":0}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                path == "/common/notifications/devices" -> respond(
                    content = """[]""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                else -> respond(content = "{}", status = HttpStatusCode.OK)
            }
        }
        val store = PersonalHomeStore(buildApi(engine))
        val created = store.createTodo(discovery, workspace, PersonalTodoCreateInput("Prepare Q3 Review", priority = 2))
        assertTrue(created.isSuccess)
        assertEquals("td-1", created.getOrThrow().id)

        val completed = store.performTodoAction(discovery, workspace, "td-1", 1L, "COMPLETE")
        assertTrue(completed.isSuccess)
        assertEquals("DONE", completed.getOrThrow().status)

        val deleted = store.deleteTodo(discovery, workspace, "td-1", 2L)
        assertTrue(deleted.isSuccess)
        assertTrue(seenCalls.contains("DELETE /common/personal/todos/td-1"))
    }

    @Test
    fun workflowBatchApproveReportsPartialSuccessCleanly() = runTest {
        val engine = MockEngine { request ->
            val path = request.url.encodedPath
            when {
                path == "/workflow/tasks/task-ok/complete" -> respond(
                    content = """{"id":"inst-1","status":"COMPLETED"}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                path == "/workflow/tasks/task-fail/complete" -> respond(
                    content = """{"code":"CONFLICT","message":"Already completed"}""",
                    status = HttpStatusCode.Conflict,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                path == "/workflow/runtime/permissions" -> respond(
                    content = """{"canComplete":true}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                path == "/workflow/tasks/pending" -> respond(
                    content = """{"content":[],"totalElements":0}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                else -> respond(content = "{}", status = HttpStatusCode.OK)
            }
        }
        val wf = WorkflowStore(buildApi(engine))
        val result = wf.batchApproveTasks(discovery, workspace, listOf("task-ok", "task-fail"), "同意")
        assertEquals(listOf("task-ok"), result.succeededIds)
        assertEquals(1, result.failedErrors.size)
        assertTrue(result.failedErrors.containsKey("task-fail"))
    }

    @Test
    fun globalSearchAggregatesAppsTodosContactsAndWorkflows() = runTest {
        val engine = MockEngine { request ->
            val path = request.url.encodedPath
            when (path) {
                "/common/contacts/members" -> respond(
                    content = """{"content":[{"userId":"u-9","name":"Zhang Wei","orgName":"R&D"}],"totalElements":1}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                "/common/contacts/external" -> respond(
                    content = """{"content":[],"totalElements":0}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                "/workflow/tasks/pending" -> respond(
                    content = """{"content":[{"id":"t-1","processInstanceId":"i-1","name":"Approve Zhang Travel"}],"totalElements":1}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                "/workflow/instances/started" -> respond(
                    content = """{"content":[],"totalElements":0}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                else -> respond(content = "{}", status = HttpStatusCode.OK)
            }
        }
        val search = GlobalSearchEngine(buildApi(engine))
        search.search(
            query = "Zhang",
            discovery = discovery,
            workspace = workspace,
            localApps = listOf(
                MobileAppEntry(id = "a1", title = "Zhang Asset Form", path = "/app/runtime/a/1", icon = null, groupTitle = "Ops")
            ),
            localTodos = listOf(
                PersonalTodoView(id = "td1", title = "Call Zhang", status = "PENDING", source = "MANUAL")
            )
        )
        val state = search.state.value
        assertEquals(1, state.apps.size)
        assertEquals(1, state.todos.size)
        assertEquals(1, state.members.size)
        assertEquals(1, state.workflowTasks.size)
        assertEquals(4, state.totalHitCount)
    }
}
