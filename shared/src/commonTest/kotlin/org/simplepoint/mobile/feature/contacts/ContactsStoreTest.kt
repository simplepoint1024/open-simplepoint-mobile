package org.simplepoint.mobile.feature.contacts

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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ContactsStoreTest {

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

    private val orgWorkspace = TenantWorkspaceContext(
        serverId = "srv-1",
        userId = "u-1",
        scopeType = WorkspaceScopeType.TENANT,
        tenantId = "t-org"
    )

    private val personalWorkspace = TenantWorkspaceContext(
        serverId = "srv-1",
        userId = "u-1",
        scopeType = WorkspaceScopeType.PERSONAL,
        tenantId = "t-personal"
    )

    @Test
    fun loadsOrganizationDirectoryDrillsIntoOrgUpdatesPrivacyAndClearsOnScopeChange() = runTest {
        val mockEngine = MockEngine { request ->
            val path = request.url.encodedPath
            val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            when {
                path == "/common/tenants/context-id" -> respond(
                    content = """{"contextId":"ctx-org-1"}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                path == "/common/contacts/capabilities" -> respond(
                    content = """{"scopeType":"TENANT","tenantId":"t-org","tenantName":"Acme","tenantType":"ORGANIZATION","organizationDirectoryEnabled":true,"externalContactsEnabled":true,"sharedExternalContactsEnabled":true,"canManageMemberProfiles":false,"allowExportToDeviceContacts":true,"currentUserId":"u-1","currentUserOrgId":"org-rd"}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                path == "/common/contacts/tree" -> respond(
                    content = """{"content":[{"id":"org-rd","name":"研发中心","code":"RD","directMemberCount":2,"totalMemberCount":5,"hasChildren":false}],"page":0,"size":200,"totalElements":1,"totalPages":1,"hasNext":false}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                path == "/common/contacts/members" -> respond(
                    content = """{"content":[{"userId":"u-bob","name":"Bob","orgId":"org-rd","orgName":"研发中心","departmentLeader":true,"jobTitle":"架构师","phone":null,"phoneVisibility":"HIDDEN","phoneVisible":false,"email":"b***@acme.com","emailVisibility":"MASKED","emailVisible":false,"self":false,"favorite":false}],"page":0,"size":50,"totalElements":1,"totalPages":1,"hasNext":false}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                path == "/common/contacts/favorites/MEMBER/u-bob" && request.method == HttpMethod.Put -> respond(
                    content = "",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                path == "/common/contacts/me/profile" && request.method == HttpMethod.Put -> respond(
                    content = """{"userId":"u-1","name":"Alice","jobTitle":"产品负责人","phoneVisibility":"HIDDEN","emailVisibility":"VISIBLE"}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                else -> respond(content = """{"message":"unexpected $path"}""", status = HttpStatusCode.NotFound, headers = jsonHeaders)
            }
        }

        val store = createStore(mockEngine)
        store.loadInitial(discovery, orgWorkspace)
        assertEquals(ContactsTabSection.ORGANIZATION, store.state.value.activeSection)
        assertEquals(1, store.state.value.childOrgs.size)
        assertEquals(1, store.state.value.members.size)
        assertFalse(store.state.value.members.first().phoneVisible)
        assertNull(store.state.value.members.first().phone)

        // Toggle favorite optimistically updates member state
        store.toggleFavorite(discovery, orgWorkspace, FavoriteTargetType.MEMBER, "u-bob", currentlyFavorite = false)
        assertTrue(store.state.value.members.first().favorite)

        // Drill into org updates breadcrumb
        store.drillIntoOrg(discovery, orgWorkspace, store.state.value.childOrgs.first())
        assertEquals(listOf(OrgPathItem("org-rd", "研发中心")), store.state.value.orgBreadcrumb)

        // Update self profile & privacy
        val saved = store.updateMyProfile(
            discovery,
            orgWorkspace,
            ContactProfileUpdateCommand(
                jobTitle = "产品负责人",
                phoneVisibility = FieldVisibility.HIDDEN,
                emailVisibility = FieldVisibility.VISIBLE
            )
        )
        assertTrue(saved)
        assertEquals(FieldVisibility.HIDDEN, store.state.value.myProfile?.phoneVisibility)

        // Switching scope clears all cached data cleanly
        store.clearForScopeChange()
        assertTrue(store.state.value.members.isEmpty())
        assertTrue(store.state.value.orgBreadcrumb.isEmpty())
        assertNull(store.state.value.capabilities)
    }

    @Test
    fun personalWorkspaceDefaultsDirectlyToExternalContactsAndSupportsCrud() = runTest {
        val mockEngine = MockEngine { request ->
            val path = request.url.encodedPath
            val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            when {
                path == "/common/tenants/context-id" -> respond(
                    content = """{"contextId":"ctx-p-1"}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                path == "/common/contacts/capabilities" -> respond(
                    content = """{"scopeType":"PERSONAL","tenantId":"t-personal","tenantName":"个人空间","tenantType":"PERSONAL","organizationDirectoryEnabled":false,"externalContactsEnabled":true,"sharedExternalContactsEnabled":false,"canManageMemberProfiles":false,"allowExportToDeviceContacts":true,"currentUserId":"u-1"}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                path == "/common/contacts/external" && request.method == HttpMethod.Get -> respond(
                    content = """{"content":[{"id":"ext-1","scopeType":"PERSONAL","ownerUserId":"u-1","name":"王伙伴","company":"伙伴科技","phone":"13900001234","groupName":"客户","favorite":false,"editable":true}],"page":0,"size":50,"totalElements":1,"totalPages":1,"hasNext":false}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                path == "/common/contacts/external/groups" -> respond(
                    content = """["客户","供应商"]""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                path == "/common/contacts/external" && request.method == HttpMethod.Post -> respond(
                    content = """{"id":"ext-2","scopeType":"PERSONAL","ownerUserId":"u-1","name":"李顾问","phone":"13700002222","favorite":false,"editable":true}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                else -> respond(content = """{"message":"unexpected $path"}""", status = HttpStatusCode.NotFound, headers = jsonHeaders)
            }
        }

        val store = createStore(mockEngine)
        store.loadInitial(discovery, personalWorkspace)
        assertEquals(ContactsTabSection.EXTERNAL, store.state.value.activeSection)
        assertFalse(store.state.value.capabilities!!.organizationDirectoryEnabled)
        assertEquals(1, store.state.value.externalContacts.size)
        assertEquals(listOf("客户", "供应商"), store.state.value.externalGroups)

        val created = store.saveExternalContact(
            discovery,
            personalWorkspace,
            editingId = null,
            input = ExternalContactInput(name = "李顾问", phone = "13700002222")
        )
        assertTrue(created)
    }

    private suspend fun createStore(engine: MockEngine): ContactsStore {
        val http = HttpClient(engine)
        val tokenStore = InMemorySecureTokenStore()
        tokenStore.write(
            AuthSessionTokens(
                serverId = "srv-1",
                accessToken = "tok-1",
                refreshToken = "ref-1",
                idToken = null,
                expiresAtEpochMs = Long.MAX_VALUE
            )
        )
        val auth = OAuth2PkceCoordinator(httpClient = http, tokenStore = tokenStore)
        auth.restoreSession("srv-1")
        val client = SimplePointHttpClient(httpClient = http, authCoordinator = auth)
        return ContactsStore(client)
    }
}
