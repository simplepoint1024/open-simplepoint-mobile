package org.simplepoint.mobile.feature.profile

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
import org.simplepoint.mobile.core.i18n.MessageCatalog
import org.simplepoint.mobile.core.network.ApiScopeRules
import org.simplepoint.mobile.core.network.SimplePointHttpClient
import org.simplepoint.mobile.core.server.MobileDiscoveryDocument
import org.simplepoint.mobile.core.server.MobileEndpointCatalog
import org.simplepoint.mobile.core.server.MobileOAuthMetadata
import org.simplepoint.mobile.core.server.MobileServerCapabilities
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UserProfileStoreTest {

    private val discovery = MobileDiscoveryDocument(
        schemaVersion = "1",
        serverId = "srv-prof",
        serverName = "Acme",
        deploymentMode = "standalone",
        apiBaseUrl = "https://acme.example.test",
        oauth = MobileOAuthMetadata(
            issuer = "https://acme.example.test",
            authorizationEndpoint = "https://acme.example.test/oauth2/authorize",
            tokenEndpoint = "https://acme.example.test/oauth2/token",
            revocationEndpoint = "https://acme.example.test/oauth2/revoke",
            userInfoEndpoint = "https://acme.example.test/userinfo",
            jwksUri = "https://acme.example.test/oauth2/jwks",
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
        serverId = "srv-prof",
        userId = "u-1",
        scopeType = WorkspaceScopeType.TENANT,
        tenantId = "t-acme",
        roleId = "r-dev"
    )

    @Test
    fun apiScopeRulesSeparateGlobalProfileFromTenantAccessRoutes() {
        assertFalse(ApiScopeRules.requiresTenantContext("/common/users/me"))
        assertFalse(ApiScopeRules.requiresTenantContext("/common/users/me/picture"))
        assertFalse(ApiScopeRules.requiresTenantContext("/common/users/change-password"))
        assertTrue(ApiScopeRules.requiresTenantContext("/common/users/me/organization"))
        assertTrue(ApiScopeRules.requiresTenantContext("/common/users/me/access/resources"))
        assertTrue(ApiScopeRules.requiresTenantContext("/common/users/me/access/page-detail"))
    }

    @Test
    fun loadsProfileUpdatesAvatarChangesPasswordAndExploresPermissions() = runTest {
        var uploadedPicturePath: String? = null
        var receivedRoleIdQuery: String? = null
        var passwordChangedCalled = false

        val mockEngine = MockEngine { request ->
            val path = request.url.encodedPath
            val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            when {
                path == "/common/tenants/authorization-context-id" -> respond(
                    content = "\"ctx-acme\"",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                path == "/common/users/me" && request.method == HttpMethod.Get -> respond(
                    content = """{"id":"u-1","name":"张小明","nickname":"小明","email":"xm@acme.test","phoneNumber":"13800001111","twoFactorEnabled":true,"createdAt":"2026-01-01T00:00:00Z"}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                path == "/common/users/me" && request.method == HttpMethod.Put -> respond(
                    content = """{"id":"u-1","name":"张小明","nickname":"小明同学","email":"xm@acme.test","phoneNumber":"13800001111","profile":"移动端负责人","twoFactorEnabled":true}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                path == "/common/object-storage/upload" && request.method == HttpMethod.Post -> respond(
                    content = """{"id":"obj-avatar-99"}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                path == "/common/users/me/picture" && request.method == HttpMethod.Put -> {
                    uploadedPicturePath = "/common/object-storage/images/obj-avatar-99"
                    respond(
                        content = """{"id":"u-1","name":"张小明","nickname":"小明同学","picture":"/common/object-storage/images/obj-avatar-99"}""",
                        status = HttpStatusCode.OK,
                        headers = jsonHeaders
                    )
                }
                path == "/common/users/change-password" && request.method == HttpMethod.Post -> {
                    passwordChangedCalled = true
                    respond(content = "", status = HttpStatusCode.OK, headers = jsonHeaders)
                }
                path == "/common/users/me/organization" -> respond(
                    content = """{"id":"dept-mob","name":"移动研发组","path":["集团总部","技术中心","移动研发组"]}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                path == "/common/users/me/access/resources" -> {
                    receivedRoleIdQuery = request.url.parameters["roleId"]
                    respond(
                        content = """
                        {
                          "content": [
                            {
                              "code": "app.purchase.list",
                              "label": "采购申请",
                              "type": "PAGE",
                              "path": "/app/runtime/app-1/page-1",
                              "icon": "ShoppingCartOutlined",
                              "effective": true,
                              "available": true,
                              "directory": ["业务中心", "采购管理"]
                            }
                          ],
                          "page": {"size": 24, "number": 0, "totalElements": 1, "totalPages": 1}
                        }
                        """.trimIndent(),
                        status = HttpStatusCode.OK,
                        headers = jsonHeaders
                    )
                }
                path == "/common/users/me/access/page-detail" -> respond(
                    content = """
                    {
                      "page": {
                        "code": "app.purchase.list",
                        "label": "采购申请",
                        "type": "PAGE",
                        "effective": true,
                        "available": true,
                        "directory": ["业务中心", "采购管理"]
                      },
                      "operations": [
                        {"code": "app.purchase.create", "label": "新建申请", "type": "ACTION", "effective": true, "available": true},
                        {"code": "app.purchase.export", "label": "导出数据", "type": "ACTION", "effective": false, "available": true}
                      ],
                      "dataPermissionSupported": true,
                      "fieldPermissionSupported": true
                    }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                else -> respond("{}", HttpStatusCode.NotFound, jsonHeaders)
            }
        }

        val tokenStore = InMemorySecureTokenStore()
        tokenStore.write(
            AuthSessionTokens(
                serverId = discovery.serverId,
                accessToken = "at-prof",
                refreshToken = "rt-prof",
                idToken = null,
                expiresAtEpochMs = Long.MAX_VALUE / 2
            )
        )
        val http = HttpClient(mockEngine)
        val auth = OAuth2PkceCoordinator(http, tokenStore)
        auth.restoreSession(discovery.serverId)
        val api = SimplePointHttpClient(http, auth)
        val store = UserProfileStore(api)

        assertTrue(store.loadProfile(discovery, workspace).isSuccess)
        assertEquals("小明", store.state.value.profile?.nickname)
        assertTrue(store.state.value.profile?.twoFactorEnabled == true)

        assertTrue(
            store.updateProfile(
                discovery,
                workspace,
                UserProfileUpdateRequest(nickname = "小明同学", profile = "移动端负责人")
            ).isSuccess
        )
        assertEquals("小明同学", store.state.value.profile?.nickname)
        assertEquals("profile_saved", store.state.value.statusMessage)

        assertTrue(
            store.uploadAndSaveAvatar(
                discovery,
                workspace,
                "avatar.jpg",
                "image/jpeg",
                byteArrayOf(1, 2, 3, 4)
            ).isSuccess
        )
        assertEquals("/common/object-storage/images/obj-avatar-99", uploadedPicturePath)
        assertEquals("/common/object-storage/images/obj-avatar-99", store.state.value.profile?.picture)

        assertTrue(store.changePassword(discovery, workspace, "old123", "new45678", "new45678").isSuccess)
        assertTrue(passwordChangedCalled)
        assertEquals("password_changed", store.state.value.statusMessage)

        assertTrue(store.loadOrganization(discovery, workspace).isSuccess)
        assertEquals(listOf("集团总部", "技术中心", "移动研发组"), store.state.value.organization?.path)

        assertTrue(store.loadAccessResources(discovery, workspace, roleId = "r-dev", keyword = "采购").isSuccess)
        assertEquals("r-dev", receivedRoleIdQuery)
        assertEquals(1, store.state.value.accessItems.size)
        assertEquals(1L, store.state.value.accessTotal)

        assertTrue(store.openPageAccessDetail(discovery, workspace, "app.purchase.list").isSuccess)
        val detail = store.state.value.selectedPageDetail
        assertNotNull(detail)
        assertEquals(2, detail.operations.size)
        assertTrue(detail.dataPermissionSupported)
        assertTrue(detail.fieldPermissionSupported)

        // Tenant switch clears org & access state while preserving global user profile
        store.clearForTenantChange()
        assertNotNull(store.state.value.profile)
        assertNull(store.state.value.organization)
        assertTrue(store.state.value.accessItems.isEmpty())

        // Logout / server switch clears everything
        store.clearAll()
        assertNull(store.state.value.profile)
    }

    @Test
    fun accessResourcesAndPageDetailHydrateServerI18nNamespacesAndResolveAllLabels() = runTest {
        val requestedNamespaces = mutableSetOf<String>()
        val mockEngine = MockEngine { request ->
            val path = request.url.encodedPath
            val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            when {
                path == "/common/tenants/authorization-context-id" ->
                    respond("\"ctx-acme\"", HttpStatusCode.OK, jsonHeaders)
                path == "/common/i18n/messages/mapping" -> {
                    val ns = request.url.parameters["ns"]
                    if (ns.isNullOrBlank()) {
                        respond("""{"common.ok":"确定"}""", HttpStatusCode.OK, jsonHeaders)
                    } else {
                        val nsSet = ns.split(",").map { it.trim() }.toSet()
                        requestedNamespaces.addAll(nsSet)
                        val entries = linkedMapOf<String, String>()
                        if ("menu" in nsSet) {
                            entries["menu.system"] = "系统管理"
                            entries["menu.rbac"] = "权限中心"
                            entries["menu.system.users"] = "用户管理"
                        }
                        if ("table" in nsSet) {
                            entries["table.button.create"] = "新增"
                            entries["table.button.edit"] = "编辑"
                        }
                        if ("app-workbench" in nsSet) {
                            entries["app.application.create"] = "新建应用"
                        }
                        if ("workflow" in nsSet) {
                            entries["menu.workflow.tasks"] = "我的待办"
                        }
                        if ("work-calendars" in nsSet) {
                            entries["workCalendars.button.configDays"] = "配置工作日"
                        }
                        val body = entries.entries.joinToString(",", "{", "}") { (k, v) -> "\"$k\":\"$v\"" }
                        respond(body, HttpStatusCode.OK, jsonHeaders)
                    }
                }
                path == "/common/users/me/access/resources" -> respond(
                    content = """
                    {
                      "content": [
                        {
                          "code": "users.view",
                          "label": "i18n:menu.system.users",
                          "type": "PAGE",
                          "path": "/system/users",
                          "effective": true,
                          "available": true,
                          "directory": ["i18n:menu.system", "i18n:menu.rbac"]
                        },
                        {
                          "code": "workflow.tasks.view",
                          "label": "i18n:menu.workflow.tasks",
                          "type": "PAGE",
                          "path": "/workflow/tasks",
                          "effective": true,
                          "available": true,
                          "directory": ["i18n:permissions.unavailable"]
                        }
                      ],
                      "page": {"size": 24, "number": 0, "totalElements": 2, "totalPages": 1}
                    }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                path == "/common/users/me/access/page-detail" -> respond(
                    content = """
                    {
                      "page": {
                        "code": "users.view",
                        "label": "i18n:menu.system.users",
                        "type": "PAGE",
                        "effective": true,
                        "available": true,
                        "directory": ["i18n:menu.system", "i18n:menu.rbac"]
                      },
                      "operations": [
                        {"code": "users.create", "label": "i18n:table.button.create", "type": "ACTION", "effective": true, "available": true},
                        {"code": "app.application.create", "label": "i18n:app.application.create", "type": "ACTION", "effective": true, "available": true},
                        {"code": "work-calendars.days", "label": "i18n:workCalendars.button.configDays", "type": "ACTION", "effective": true, "available": true}
                      ],
                      "dataPermissionSupported": true,
                      "fieldPermissionSupported": true
                    }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                else -> respond("{}", HttpStatusCode.NotFound, jsonHeaders)
            }
        }

        val tokenStore = InMemorySecureTokenStore()
        tokenStore.write(
            AuthSessionTokens(
                serverId = discovery.serverId,
                accessToken = "at-i18n",
                refreshToken = "rt-i18n",
                idToken = null,
                expiresAtEpochMs = Long.MAX_VALUE / 2
            )
        )
        val catalog = MessageCatalog("zh-CN")
        val http = HttpClient(mockEngine)
        val auth = OAuth2PkceCoordinator(http, tokenStore)
        auth.restoreSession(discovery.serverId)
        val api = SimplePointHttpClient(http, auth, messageCatalog = catalog)
        val store = UserProfileStore(api)

        assertTrue(store.loadAccessResources(discovery, workspace).isSuccess)
        assertTrue(catalog.version.value > 0L)
        assertTrue("menu" in requestedNamespaces)
        assertTrue("workflow" in requestedNamespaces)
        assertEquals("用户管理", catalog.resolveResourceLabel("i18n:menu.system.users", "users.view"))
        assertEquals("系统管理", catalog.resolveResourceLabel("i18n:menu.system", ""))
        assertEquals("权限中心", catalog.resolveResourceLabel("i18n:menu.rbac", ""))
        assertEquals("我的待办", catalog.resolveResourceLabel("i18n:menu.workflow.tasks", ""))
        assertEquals("名称暂不可用", catalog.resolveResourceLabel("i18n:permissions.unavailable", ""))

        assertTrue(store.openPageAccessDetail(discovery, workspace, "users.view").isSuccess)
        assertTrue("table" in requestedNamespaces)
        assertTrue("app-workbench" in requestedNamespaces)
        assertTrue("work-calendars" in requestedNamespaces)
        assertEquals("新增", catalog.resolveResourceLabel("i18n:table.button.create", ""))
        assertEquals("新建应用", catalog.resolveResourceLabel("i18n:app.application.create", ""))
        assertEquals("配置工作日", catalog.resolveResourceLabel("i18n:workCalendars.button.configDays", ""))
        // Plain Chinese business names remain untouched; unknown i18n keys never leak raw "i18n:" prefix
        assertEquals("请假申请", catalog.resolveResourceLabel("请假申请", "fallback"))
        assertEquals("名称暂不可用", catalog.resolveResourceLabel("i18n:nonexistent.key", "名称暂不可用"))

        // Namespace inference covers multi-segment, camelCase, and menu.* aliases
        val inferred = MessageCatalog.inferNamespaces(
            listOf(
                "i18n:external-idp.button.test",
                "i18n:menu.dna.runtime.models",
                "i18n:dna.federation.sql-console.execute",
                "i18n:ai.providers.button.test"
            )
        )
        assertTrue("external-identity-providers" in inferred)
        assertTrue("dna-runtime" in inferred)
        assertTrue("dna-federation-sql-console" in inferred)
        assertTrue("ai-providers" in inferred)
    }
}
