# SimplePoint Mobile Repository Guidelines

## Architecture & Scope Boundaries
- `open-simplepoint-mobile` is a dedicated native iOS + Android client built with **Kotlin Multiplatform (`shared`) + Jetpack Compose (`androidApp`) + SwiftUI (`iosApp`)**.
- **No PC governance or designers on mobile**: never port RBAC/tenant/storage/DNA/audit admin consoles, form designers, or BPMN modelers into the mobile app. Only expose capabilities authorized by the server and supported by mobile.
- **Single source of domain logic**: keep multi-server discovery, OAuth 2.1 PKCE + rotating refresh-token orchestration, `$query` AST construction, 41-component form runtime contracts/conditions/validations, and attendance state machines inside `shared` (`commonMain`). Platform apps (`androidApp`, `iosApp`) stay thin UI + native hardware/SDK adapters.

## Security & Multi-Server Isolation Invariants
- Always enforce the 3-layer isolation hierarchy: `ServerProfile -> AuthSession -> TenantWorkspace`.
- Switching server profiles, switching tenants (`X-Tenant-Id` / `X-Role-Id` / `X-Context-Id`), or logging out MUST immediately clear in-memory state, query caches, and unencrypted session artifacts for the previous scope.
- Store OAuth access/refresh tokens exclusively in **iOS Keychain** (`kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`) and **Android Keystore-backed encrypted storage**; never write tokens into plaintext preferences, SQLite, or logs.
- Authenticate exclusively through system browser sessions (`ASWebAuthenticationSession` / Chrome Custom Tabs) using **OAuth 2.1 Authorization Code + PKCE (S256)** with **single-use rotating refresh tokens**. On logout, revoke tokens via `/oauth2/revoke` and unregister push device bindings via `DELETE /common/notifications/devices/{deviceId}`.
- Never persist `HIDDEN` or `MASKED` field values into local caches, search histories, crash logs, or local notifications.
- Attachments and images must reuse SimplePoint's authenticated proxy endpoints (`/common/object-storage/images/{id}?w=...`) with `Authorization` + `X-Tenant-Id` headers; never require public presigned URLs.

## Push Notification & Vendor Channel Standards
- Outbound push payloads are **sanitized wakeup envelopes only** (`serverId`, `tenantId`, `routePath`, sanitized title). Never expect or rely on sensitive business field contents inside push notifications; always fetch authorized detail data from the target server after routing.
- Android vendor push integrations (HMS, Xiaomi, OPPO, vivo, Honor, FCM) must implement `VendorPushAdapter` behind one unified registration flow (`PUT /common/notifications/devices`) and never commit signing keys or vendor config secrets (`agconnect-services.json`, `google-services.json`, `.p8`, `.jks`).

## Location, Attendance & Store Privacy Compliance
- Never trust device wall-clock time for attendance check-ins; server time is authoritative.
- Request location permission strictly at point of use (**When In Use** by default). Never request background location on app launch or without explicit user opt-in and clear in-app disclosure.
- Preserve coordinate system metadata (`GCJ02` vs `WGS84`), accuracy, and mock-location signals (`isSimulatedBySoftware` / `isMock`) on every location payload sent to the server.

## Cross-Platform Contract Verification
- Every change to form conditions, write policies, RE2 patterns, aggregate constraints, or discovery/push payloads must be covered by JSON fixtures under `contracts/golden/` aligned with `open-simplepoint-dashboard`.
