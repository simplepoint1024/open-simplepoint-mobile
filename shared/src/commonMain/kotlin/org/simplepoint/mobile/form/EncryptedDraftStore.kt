package org.simplepoint.mobile.form

import kotlinx.datetime.Clock
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import org.simplepoint.mobile.core.auth.SecureStringVault

/**
 * Local encrypted offline draft envelope strictly isolated by {@code serverId + tenantId + pageId}.
 * Security invariant: {@code HIDDEN} and {@code MASKED} fields are stripped before persistence and
 * all drafts for a scope are purged immediately on tenant switch, server switch, or logout.
 */
@Serializable
data class LocalFormDraft(
    val serverId: String,
    val tenantId: String,
    val applicationId: String,
    val pageId: String,
    val recordId: String? = null,
    val formVersion: Int,
    val values: Map<String, JsonElement> = emptyMap(),
    val updatedAtEpochMs: Long
)

class EncryptedDraftStore(
    private val vault: SecureStringVault? = null,
    private val clock: Clock = Clock.System,
    private val json: Json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
) {
    private val memory = linkedMapOf<String, LocalFormDraft>()

    /** Saves editable, non-hidden, non-masked draft values only. */
    fun saveDraft(
        serverId: String,
        tenantId: String,
        applicationId: String,
        pageId: String,
        recordId: String?,
        document: ApplicationFormRuntimeDocument,
        formVersion: Int,
        rawValues: Map<String, JsonElement?>,
        maskedFieldIds: Set<String> = emptySet(),
        currentRecordState: FormRecordState? = null
    ): LocalFormDraft {
        val allowedFieldIds = document.fields
            .filter { field ->
                val visible = field.access?.isVisible(currentRecordState) ?: true
                val writable = field.access?.allowsWrite(currentRecordState) ?: true
                visible && writable && field.fieldId !in maskedFieldIds
            }
            .map { it.fieldId }
            .toSet()
        val detailIds = document.details.map { it.detailId }.toSet()

        val safeValues = linkedMapOf<String, JsonElement>()
        rawValues.forEach { (key, value) ->
            if (value != null && (key in allowedFieldIds || key in detailIds)) {
                safeValues[key] = value
            }
        }

        val draft = LocalFormDraft(
            serverId = serverId,
            tenantId = tenantId,
            applicationId = applicationId,
            pageId = pageId,
            recordId = recordId,
            formVersion = formVersion,
            values = safeValues,
            updatedAtEpochMs = clock.now().toEpochMilliseconds()
        )
        val key = draftKey(serverId, tenantId, pageId, recordId)
        memory[key] = draft
        persistIndex()
        return draft
    }

    fun loadDraft(
        serverId: String,
        tenantId: String,
        pageId: String,
        recordId: String?
    ): LocalFormDraft? {
        hydrateIfNeeded()
        return memory[draftKey(serverId, tenantId, pageId, recordId)]
    }

    fun deleteDraft(serverId: String, tenantId: String, pageId: String, recordId: String?) {
        hydrateIfNeeded()
        memory.remove(draftKey(serverId, tenantId, pageId, recordId))
        persistIndex()
    }

    /** Mandatory purge on tenant switch, server switch, or logout to prevent cross-scope leakage. */
    fun clearScope(serverId: String? = null, tenantId: String? = null) {
        hydrateIfNeeded()
        val iterator = memory.entries.iterator()
        while (iterator.hasNext()) {
            val draft = iterator.next().value
            val matchServer = serverId == null || draft.serverId == serverId
            val matchTenant = tenantId == null || draft.tenantId == tenantId
            if (matchServer && matchTenant) {
                iterator.remove()
            }
        }
        persistIndex()
    }

    private var hydrated = false

    private fun hydrateIfNeeded() {
        if (hydrated || vault == null) return
        hydrated = true
        val raw = vault.readString(VAULT_KEY) ?: return
        runCatching {
            json.decodeFromString(ListSerializer(LocalFormDraft.serializer()), raw)
        }.getOrDefault(emptyList()).forEach { draft ->
            memory[draftKey(draft.serverId, draft.tenantId, draft.pageId, draft.recordId)] = draft
        }
    }

    private fun persistIndex() {
        if (vault == null) return
        if (memory.isEmpty()) {
            vault.deleteKey(VAULT_KEY)
        } else {
            vault.writeString(
                VAULT_KEY,
                json.encodeToString(ListSerializer(LocalFormDraft.serializer()), memory.values.toList())
            )
        }
    }

    private fun draftKey(serverId: String, tenantId: String, pageId: String, recordId: String?): String =
        "$serverId|$tenantId|$pageId|${recordId ?: "__new__"}"

    companion object {
        private const val VAULT_KEY = "sp_encrypted_form_drafts_v1"
    }
}
