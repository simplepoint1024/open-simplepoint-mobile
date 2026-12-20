package org.simplepoint.mobile

import kotlinx.datetime.Clock
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import org.simplepoint.mobile.core.auth.SecureStringVault
import org.simplepoint.mobile.core.auth.TenantWorkspaceContext
import org.simplepoint.mobile.core.auth.VaultBackedSecureTokenStore
import org.simplepoint.mobile.core.i18n.MessageCatalog
import org.simplepoint.mobile.core.location.GeoCoordinateMath
import org.simplepoint.mobile.core.location.LocationFix
import org.simplepoint.mobile.core.network.MobileErrorContext
import org.simplepoint.mobile.core.network.createPlatformHttpClient
import org.simplepoint.mobile.core.network.createPlatformStreamHttpClient
import org.simplepoint.mobile.core.network.defaultSimplePointJson
import org.simplepoint.mobile.core.server.MobileAppReleaseMetadata
import org.simplepoint.mobile.core.server.PlainStringPreferences
import org.simplepoint.mobile.core.server.PreferencesServerProfileStore
import org.simplepoint.mobile.feature.ai.AiAgentItem
import org.simplepoint.mobile.feature.ai.AiChatAttachmentPayload
import org.simplepoint.mobile.feature.ai.AiPageContext
import org.simplepoint.mobile.feature.analytics.AnalyticsWidgetResult
import org.simplepoint.mobile.feature.app.AppFormRuntimeStore
import org.simplepoint.mobile.feature.app.AppFormRuntimeUiState
import org.simplepoint.mobile.feature.app.AppRecordEditorState
import org.simplepoint.mobile.feature.contacts.ContactMemberView
import org.simplepoint.mobile.feature.contacts.ContactOrgNodeView
import org.simplepoint.mobile.feature.content.ContentKind
import org.simplepoint.mobile.feature.invoice.OwnershipScope
import org.simplepoint.mobile.feature.portal.PortalWidgetInstance
import org.simplepoint.mobile.feature.workflow.WorkflowRuntimeForm
import org.simplepoint.mobile.feature.workspace.MobileAppEntry
import org.simplepoint.mobile.form.ApplicationFormRecordView
import org.simplepoint.mobile.form.ApplicationFormRuntimeDetailDefinition
import org.simplepoint.mobile.form.ApplicationFormRuntimeDocument
import org.simplepoint.mobile.form.ApplicationFormRuntimeFieldDefinition
import org.simplepoint.mobile.form.FormDetailRow
import org.simplepoint.mobile.form.FormReferenceOption
import org.simplepoint.mobile.form.MobileFormLayoutFlattener
import org.simplepoint.mobile.form.MobileRenderItem

/** Plain key-value pair for SwiftUI consumption without exposing kotlinx.serialization JSON types. */
data class IosKeyValueEntry(
    val key: String,
    val value: String
)

/** Plain boolean wrapper for suspend results so Swift always receives native `Bool`. */
data class IosRestoreResult(
    val restored: Boolean
)

/** Plain parsed `(applicationId, pageId)` pair avoiding ObjC `KotlinPair<NSString, NSString>` casts. */
data class IosAppPageIds(
    val applicationId: String,
    val pageId: String
)

/**
 * Typed iOS Swift-to-Kotlin interop helpers keeping Swift completely free of
 * unexported `kotlinx.serialization.json` / `kotlinx.datetime` / Ktor types,
 * ObjC selector collisions, and Kotlin primitive `StateFlow` boxing nuances.
 */
object IosRuntimeBridge {

    fun createRuntime(
        vault: SecureStringVault,
        prefs: PlainStringPreferences,
        appVersion: String,
        appBuildNumber: Long,
        deviceName: String?,
        systemLocale: String
    ): SimplePointMobileRuntime = SimplePointMobileRuntime(
        httpClient = createPlatformHttpClient(),
        tokenStore = VaultBackedSecureTokenStore(
            vault = vault,
            json = defaultSimplePointJson
        ),
        serverProfileStore = PreferencesServerProfileStore(
            prefs = prefs,
            json = defaultSimplePointJson
        ),
        draftVault = vault,
        messageCatalog = MessageCatalog(initialLocale = "zh-CN"),
        platformTag = "ios",
        appVersion = appVersion,
        appBuildNumber = appBuildNumber,
        deviceName = deviceName,
        allowInsecureHttp = false,
        systemLocale = systemLocale,
        clock = Clock.System,
        streamHttpClient = createPlatformStreamHttpClient()
    )

    fun languagePreference(runtime: SimplePointMobileRuntime): String =
        runtime.languagePreference.value

    fun activeLocale(runtime: SimplePointMobileRuntime): String =
        runtime.activeLocale.value

    fun biometricLockEnabled(runtime: SimplePointMobileRuntime): Boolean =
        runtime.biometricLockEnabled.value

    fun biometricLockTimeoutMinutes(runtime: SimplePointMobileRuntime): Int =
        runtime.biometricLockTimeoutMinutes.value

    fun pinnedAppPaths(runtime: SimplePointMobileRuntime): List<String> =
        runtime.pinnedAppPaths.value

    fun isNetworkOnline(runtime: SimplePointMobileRuntime): Boolean =
        runtime.isNetworkOnline.value

    fun checkingAppUpdate(runtime: SimplePointMobileRuntime): Boolean =
        runtime.checkingAppUpdate.value

    fun appUpdateFeedback(runtime: SimplePointMobileRuntime): String? =
        runtime.appUpdateFeedback.value

    fun showAppUpdatePrompt(runtime: SimplePointMobileRuntime): Boolean =
        runtime.showAppUpdatePrompt.value

    fun availableAppUpdate(runtime: SimplePointMobileRuntime): MobileAppReleaseMetadata? =
        runtime.availableAppUpdate.value

    fun formatRawErrorMessage(
        runtime: SimplePointMobileRuntime,
        rawMessage: String?,
        contextName: String = "GENERAL"
    ): String {
        val ctx = MobileErrorContext.entries.firstOrNull { it.name.equals(contextName.trim(), ignoreCase = true) }
            ?: MobileErrorContext.GENERAL
        return runtime.formatRawError(rawMessage, ctx)
    }

    suspend fun restoreLocalSession(runtime: SimplePointMobileRuntime): IosRestoreResult =
        IosRestoreResult(restored = runtime.restoreLocalSessionOnLaunch())

    fun parseAppAndPageIds(entry: MobileAppEntry): IosAppPageIds? =
        entry.parseAppAndPageIds()?.let { (appId, pageId) ->
            IosAppPageIds(applicationId = appId, pageId = pageId)
        }

    fun updatePublishedFieldText(
        store: AppFormRuntimeStore,
        workspace: TenantWorkspaceContext?,
        fieldId: String,
        value: String,
        isBoolean: Boolean,
        locale: String
    ) {
        val element = if (isBoolean) {
            JsonPrimitive(value.equals("true", ignoreCase = true))
        } else {
            JsonPrimitive(value)
        }
        store.updateFieldValue(
            workspace = workspace,
            fieldId = fieldId,
            value = element,
            displayLabel = null,
            locale = locale
        )
    }

    fun updatePublishedFieldLocation(
        store: AppFormRuntimeStore,
        workspace: TenantWorkspaceContext?,
        fieldId: String,
        fix: LocationFix,
        displayLabel: String,
        locale: String
    ) {
        store.updateFieldValue(
            workspace = workspace,
            fieldId = fieldId,
            value = GeoCoordinateMath.toFieldLocationJson(fix),
            displayLabel = displayLabel,
            locale = locale
        )
    }

    fun createFormReferenceOption(id: String, label: String): FormReferenceOption =
        FormReferenceOption(
            id = id,
            version = 0L,
            label = label,
            values = JsonObject(emptyMap()),
            canDrillThrough = false
        )

    fun createOrgNode(id: String, name: String): ContactOrgNodeView =
        ContactOrgNodeView(
            id = id,
            name = name
        )

    fun isSelfContactMember(member: ContactMemberView): Boolean = member.self

    fun privateOwnershipScope(): OwnershipScope = OwnershipScope.PRIVATE

    fun workflowFormDisplayEntries(form: WorkflowRuntimeForm?): List<IosKeyValueEntry> {
        if (form == null) return emptyList()
        val protectedKeys = form.protectedVariables
        return form.values.entries.map { (key, value) ->
            val display = when {
                key in protectedKeys -> "••• (字段受权限保护)"
                value is JsonNull -> "—"
                value is JsonPrimitive -> value.contentOrNull ?: value.toString().trim('"')
                else -> value.toString().trim('"')
            }
            IosKeyValueEntry(key = key, value = display)
        }
    }

    fun analyticsWidgetAlertRows(widget: AnalyticsWidgetResult): List<List<IosKeyValueEntry>> =
        widget.rows.map { row ->
            widget.columns.map { col ->
                IosKeyValueEntry(
                    key = col.label,
                    value = widget.cellText(row = row, fieldId = col.fieldId, columnType = col.type)
                )
            }
        }

    fun formatRecordFieldDisplay(
        state: AppFormRuntimeUiState,
        record: ApplicationFormRecordView,
        field: ApplicationFormRuntimeFieldDefinition,
        document: ApplicationFormRuntimeDocument,
        locale: String
    ): String = MobileFormLayoutFlattener.formatRecordFieldDisplay(
        record = record,
        field = field,
        locale = locale,
        document = document,
        resolvedReferenceLabels = state.resolvedReferenceLabels,
        resolvedIdentityLabels = state.resolvedIdentityLabels,
        resolvedLiveValues = state.resolvedLiveValues
    )

    fun formatDetailRowSummary(
        state: AppFormRuntimeUiState,
        detail: ApplicationFormRuntimeDetailDefinition,
        row: FormDetailRow,
        locale: String
    ): String = detail.fields.take(3).joinToString(" · ") { col ->
        val formatted = MobileFormLayoutFlattener.formatFieldValueForDisplay(
            field = col,
            raw = row.values[col.fieldId],
            component = null,
            valueLabel = null,
            resolvedReferenceLabels = state.resolvedReferenceLabels,
            resolvedIdentityLabels = state.resolvedIdentityLabels,
            locale = locale
        )
        "${col.localizedLabel(locale)}:$formatted"
    }

    fun formatEditorFieldDisplay(
        state: AppFormRuntimeUiState,
        editor: AppRecordEditorState,
        fieldItem: MobileRenderItem.FieldItem,
        locale: String
    ): String {
        val fid = fieldItem.field.fieldId
        val displayValues = editor.displayValues()
        return MobileFormLayoutFlattener.formatFieldValueForDisplay(
            field = fieldItem.field,
            raw = displayValues[fid],
            component = fieldItem.component,
            valueLabel = editor.valueLabels[fid],
            resolvedReferenceLabels = state.resolvedReferenceLabels,
            resolvedIdentityLabels = state.resolvedIdentityLabels,
            locale = locale
        )
    }

    fun contentKindFromWire(raw: String?): ContentKind = ContentKind.fromWire(raw)

    fun widgetConfigString(widget: PortalWidgetInstance, key: String): String? =
        widget.configString(key)

    fun widgetConfigInt(widget: PortalWidgetInstance, key: String, defaultValue: Int): Int =
        widget.configInt(key, defaultValue)

    fun widgetConfigBoolean(widget: PortalWidgetInstance, key: String, defaultValue: Boolean): Boolean =
        widget.configBoolean(key, defaultValue)

    fun widgetPresetPrompts(widget: PortalWidgetInstance): List<String> =
        widget.presetPrompts()

    fun createAiAttachmentPayload(
        fileName: String,
        mimeType: String,
        base64Data: String,
        size: Long,
        kind: String
    ): AiChatAttachmentPayload = AiChatAttachmentPayload(
        fileName = fileName,
        mimeType = mimeType,
        base64Data = base64Data,
        size = size,
        kind = kind
    )

    fun createAiPageContext(
        route: String?,
        title: String?
    ): AiPageContext = AiPageContext(
        route = route,
        title = title
    )

    fun findPortalAgent(
        agents: List<AiAgentItem>,
        preferredCode: String?
    ): AiAgentItem? = preferredCode?.let { code ->
        agents.firstOrNull { it.code.equals(code, ignoreCase = true) }
    } ?: agents.firstOrNull { it.publishToGlobalCopilot } ?: agents.firstOrNull()
}
