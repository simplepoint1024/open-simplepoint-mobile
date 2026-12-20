package org.simplepoint.mobile.feature.ai

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonElement
import org.simplepoint.mobile.core.auth.TenantWorkspaceContext
import org.simplepoint.mobile.core.network.MobileErrorContext
import org.simplepoint.mobile.core.network.SimplePointHttpClient
import org.simplepoint.mobile.core.server.MobileDiscoveryDocument

@Serializable
data class AiAgentModelOption(
    val id: String,
    val modelId: String = "",
    val displayName: String = "",
    val modelType: String = "CHAT",
    val scopeType: String = "TENANT"
)

@Serializable
data class AiAgentItem(
    val id: String,
    val scopeType: String = "TENANT",
    val tenantId: String? = null,
    val code: String = "",
    val name: String = "",
    val avatarIcon: String? = null,
    @SerialName("description")
    val summaryText: String? = null,
    val category: String = "GENERAL",
    val defaultModelId: String? = null,
    val defaultModelName: String? = null,
    val allowedModelIds: List<String> = emptyList(),
    val availableModels: List<AiAgentModelOption> = emptyList(),
    val allowUserModelSwitch: Boolean = true,
    val defaultThinkingEffort: String = "MEDIUM",
    val allowedThinkingEfforts: List<String> = listOf("LOW", "MEDIUM", "HIGH"),
    val allowUserThinkingSwitch: Boolean = true,
    val welcomeMessage: String? = null,
    val suggestedPrompts: List<String> = emptyList(),
    val publishToGlobalCopilot: Boolean = true,
    val publishToPortalWidget: Boolean = true,
    val status: String = "PUBLISHED",
    val enabled: Boolean = true,
    val builtin: Boolean = false
)

@Serializable
data class AiPageContext(
    val domain: String? = null,
    val route: String? = null,
    val title: String? = null,
    val entityType: String? = null,
    val entityId: String? = null,
    val applicationId: String? = null,
    val pageId: String? = null
)

@Serializable
data class AiChatAttachmentPayload(
    val objectId: String? = null,
    val fileName: String? = null,
    val mimeType: String? = null,
    val size: Long? = null,
    val kind: String? = null,
    val base64Data: String? = null
)

@Serializable
data class AiMessageAttachmentMeta(
    val objectId: String? = null,
    val fileName: String = "",
    val mimeType: String? = null,
    val size: Long? = null,
    val kind: String = "DOCUMENT"
)

@Serializable
data class AiToolTraceItem(
    val toolCode: String = "",
    val toolName: String = "",
    val riskLevel: String = "READ",
    val status: String = "SUCCESS",
    val argumentsJson: String = "",
    val resultPreview: String? = null,
    val durationMillis: Long = 0L
)

@Serializable
data class AiCitationItem(
    val sourceType: String = "",
    val title: String = "",
    val snippet: String? = null,
    val linkUrl: String? = null
)

@Serializable
data class AiClientActionItem(
    val actionType: String = "",
    val label: String = "",
    val payload: Map<String, JsonElement> = emptyMap()
)

@Serializable
data class AiPendingToolActionItem(
    val id: String,
    val conversationId: String = "",
    val toolCode: String = "",
    val toolName: String = "",
    val riskLevel: String = "WRITE",
    val argumentsJson: String = "",
    val previewSummary: String? = null,
    val status: String = "PENDING",
    val resultJson: String? = null,
    val createdAt: String? = null,
    val decidedAt: String? = null
)

@Serializable
data class AiConversationMessageItem(
    val id: String,
    val conversationId: String = "",
    val role: String = "ASSISTANT",
    val content: String? = null,
    val reasoningContent: String? = null,
    val modelId: String? = null,
    val thinkingEffort: String? = null,
    val toolTraces: List<AiToolTraceItem> = emptyList(),
    val citations: List<AiCitationItem> = emptyList(),
    val clientActions: List<AiClientActionItem> = emptyList(),
    val pendingAction: AiPendingToolActionItem? = null,
    val inputTokens: Int? = null,
    val outputTokens: Int? = null,
    val durationMillis: Long? = null,
    val createdAt: String? = null,
    val attachments: List<AiMessageAttachmentMeta> = emptyList()
)

@Serializable
data class AiConversationSummaryItem(
    val id: String,
    val title: String = "",
    val agentId: String = "",
    val agentCode: String = "",
    val agentName: String = "",
    val modelId: String? = null,
    val modelName: String? = null,
    val thinkingEffort: String? = null,
    val messageCount: Int = 0,
    val lastMessagePreview: String? = null,
    val lastMessageAt: String? = null,
    val createdAt: String? = null
)

@Serializable
data class AiConversationDetailItem(
    val conversation: AiConversationSummaryItem,
    val messages: List<AiConversationMessageItem> = emptyList()
)

@Serializable
data class AiAssistantChatRequest(
    val conversationId: String? = null,
    val agentCode: String? = null,
    val modelDefinitionId: String? = null,
    val thinkingEffort: String? = null,
    val message: String,
    val pageContext: AiPageContext? = null,
    val extraKnowledgeBaseIds: List<String>? = null,
    val attachments: List<AiChatAttachmentPayload>? = null
)

@Serializable
data class AiAssistantTurnResult(
    val conversation: AiConversationSummaryItem,
    val assistantMessage: AiConversationMessageItem
)

@Serializable
data class AiPendingActionDecisionRequest(
    val decision: String,
    val modifiedArgumentsJson: String? = null
)

@Serializable
data class AiConversationPageDto(
    val content: List<AiConversationSummaryItem> = emptyList(),
    val number: Int = 0,
    val size: Int = 30,
    val totalElements: Long = 0L,
    val totalPages: Int = 0
)

data class AiAssistantUiState(
    val loading: Boolean = false,
    val sending: Boolean = false,
    val decidingActionId: String? = null,
    val agents: List<AiAgentItem> = emptyList(),
    val globalModels: List<AiAgentModelOption> = emptyList(),
    val conversations: List<AiConversationSummaryItem> = emptyList(),
    val activeConversationId: String? = null,
    val activeAgentCode: String? = null,
    val selectedModelId: String? = null,
    val selectedThinkingEffort: String = "MEDIUM",
    val messages: List<AiConversationMessageItem> = emptyList(),
    val draftAttachments: List<AiChatAttachmentPayload> = emptyList(),
    val pendingInputPrefill: String? = null,
    val errorMessage: String? = null
) {
    val activeAgent: AiAgentItem?
        get() = agents.firstOrNull { it.code == activeAgentCode } ?: agents.firstOrNull()

    val effectiveModelOptions: List<AiAgentModelOption>
        get() {
            val agentModels = activeAgent?.availableModels.orEmpty()
            return if (agentModels.isNotEmpty()) agentModels else globalModels
        }

    val effectiveThinkingEfforts: List<String>
        get() {
            val list = activeAgent?.allowedThinkingEfforts.orEmpty()
            return if (list.isNotEmpty()) list else listOf("LOW", "MEDIUM", "HIGH")
        }
}

/**
 * KMP store powering the native Global AI Assistant across Android & iOS:
 * agent selection, model & thinking-effort switching, multimodal document/image attachments,
 * tool trace inspection, grounding citations, and human-in-the-loop pending action decisions.
 */
class AiAssistantStore(
    private val api: SimplePointHttpClient
) {
    private val _state = MutableStateFlow(AiAssistantUiState())
    val state: StateFlow<AiAssistantUiState> = _state.asStateFlow()

    private var scopeGeneration: Long = 0L

    fun clearForScopeChange() {
        scopeGeneration += 1L
        _state.value = AiAssistantUiState()
    }

    fun clearError() {
        _state.value = _state.value.copy(errorMessage = null)
    }

    fun setPendingInputPrefill(prompt: String?) {
        _state.value = _state.value.copy(pendingInputPrefill = prompt?.trim()?.takeIf { it.isNotEmpty() })
    }

    fun consumePendingInputPrefill(): String? {
        val current = _state.value.pendingInputPrefill
        if (current != null) {
            _state.value = _state.value.copy(pendingInputPrefill = null)
        }
        return current
    }

    fun selectAgent(agentCode: String) {
        val cur = _state.value
        val target = cur.agents.firstOrNull { it.code == agentCode } ?: return
        val nextModelId = target.defaultModelId
            ?: target.availableModels.firstOrNull()?.id
            ?: cur.selectedModelId
        val nextEffort = target.defaultThinkingEffort.ifBlank { "MEDIUM" }
        _state.value = cur.copy(
            activeAgentCode = target.code,
            selectedModelId = nextModelId,
            selectedThinkingEffort = nextEffort,
            errorMessage = null
        )
    }

    fun selectModel(modelId: String?) {
        _state.value = _state.value.copy(selectedModelId = modelId?.trim()?.takeIf { it.isNotEmpty() })
    }

    fun selectThinkingEffort(effort: String) {
        _state.value = _state.value.copy(selectedThinkingEffort = effort.trim().uppercase().ifBlank { "MEDIUM" })
    }

    fun startNewConversation(agentCode: String? = null) {
        val cur = _state.value
        val nextAgent = agentCode?.let { code -> cur.agents.firstOrNull { it.code == code } } ?: cur.activeAgent
        _state.value = cur.copy(
            activeConversationId = null,
            activeAgentCode = nextAgent?.code ?: cur.activeAgentCode,
            selectedModelId = nextAgent?.defaultModelId
                ?: nextAgent?.availableModels?.firstOrNull()?.id
                ?: cur.selectedModelId,
            selectedThinkingEffort = nextAgent?.defaultThinkingEffort?.ifBlank { "MEDIUM" }
                ?: cur.selectedThinkingEffort,
            messages = emptyList(),
            draftAttachments = emptyList(),
            errorMessage = null
        )
    }

    fun addDraftAttachment(attachment: AiChatAttachmentPayload): String? {
        val cur = _state.value
        if (cur.draftAttachments.size >= MAX_ATTACHMENTS) {
            return "单次最多上传 $MAX_ATTACHMENTS 个附件"
        }
        val size = attachment.size ?: 0L
        if (size > MAX_ATTACHMENT_BYTES) {
            return "单个附件大小不能超过 5 MB"
        }
        _state.value = cur.copy(
            draftAttachments = cur.draftAttachments + attachment,
            errorMessage = null
        )
        return null
    }

    fun removeDraftAttachment(index: Int) {
        val cur = _state.value
        if (index !in cur.draftAttachments.indices) return
        _state.value = cur.copy(
            draftAttachments = cur.draftAttachments.filterIndexed { i, _ -> i != index }
        )
    }

    suspend fun loadBootstrap(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        preferredAgentCode: String? = null
    ) {
        val gen = scopeGeneration
        _state.value = _state.value.copy(loading = true, errorMessage = null)
        val base = assistantBase(discovery)
        val (agentsRes, modelsRes, convsRes) = coroutineScope {
            val agentsDef = async {
                runCatching {
                    api.get(
                        discovery = discovery,
                        path = "$base/agents",
                        deserializer = ListSerializer(AiAgentItem.serializer()),
                        workspace = workspace
                    )
                }
            }
            val modelsDef = async {
                runCatching {
                    api.get(
                        discovery = discovery,
                        path = "$base/models",
                        deserializer = ListSerializer(AiAgentModelOption.serializer()),
                        workspace = workspace
                    )
                }
            }
            val convsDef = async {
                runCatching {
                    api.get(
                        discovery = discovery,
                        path = "$base/conversations",
                        deserializer = AiConversationPageDto.serializer(),
                        workspace = workspace,
                        queryParams = mapOf("page" to "0", "size" to "30")
                    ).content
                }
            }
            Triple(agentsDef.await(), modelsDef.await(), convsDef.await())
        }
        if (gen != scopeGeneration) return

        val agents = agentsRes.getOrDefault(emptyList()).filter { it.enabled }
        val models = modelsRes.getOrDefault(emptyList())
        val convs = convsRes.getOrDefault(emptyList())
        val cur = _state.value
        val chosenAgent = preferredAgentCode?.let { code -> agents.firstOrNull { it.code == code } }
            ?: cur.activeAgentCode?.let { code -> agents.firstOrNull { it.code == code } }
            ?: agents.firstOrNull { it.publishToGlobalCopilot }
            ?: agents.firstOrNull()
        val chosenModel = cur.selectedModelId?.takeIf { id ->
            (chosenAgent?.availableModels.orEmpty() + models).any { it.id == id }
        } ?: chosenAgent?.defaultModelId
            ?: chosenAgent?.availableModels?.firstOrNull()?.id
            ?: models.firstOrNull()?.id
        val err = agentsRes.exceptionOrNull()?.takeIf { agents.isEmpty() }?.let {
            api.formatError(it, MobileErrorContext.LOAD)
        }
        _state.value = cur.copy(
            loading = false,
            agents = agents,
            globalModels = models,
            conversations = convs,
            activeAgentCode = chosenAgent?.code,
            selectedModelId = chosenModel,
            selectedThinkingEffort = chosenAgent?.defaultThinkingEffort?.ifBlank { "MEDIUM" }
                ?: cur.selectedThinkingEffort,
            errorMessage = err
        )
    }

    suspend fun openConversation(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        conversationId: String
    ): Result<AiConversationDetailItem> {
        val gen = scopeGeneration
        _state.value = _state.value.copy(loading = true, errorMessage = null)
        val base = assistantBase(discovery)
        val result = runCatching {
            api.get(
                discovery = discovery,
                path = "$base/conversations/$conversationId",
                deserializer = AiConversationDetailItem.serializer(),
                workspace = workspace
            )
        }
        if (gen != scopeGeneration) return Result.failure(IllegalStateException("Workspace changed"))
        result.onSuccess { detail ->
            val cur = _state.value
            val conv = detail.conversation
            _state.value = cur.copy(
                loading = false,
                activeConversationId = conv.id,
                activeAgentCode = conv.agentCode.ifBlank { cur.activeAgentCode },
                selectedModelId = conv.modelId ?: cur.selectedModelId,
                selectedThinkingEffort = conv.thinkingEffort?.ifBlank { cur.selectedThinkingEffort }
                    ?: cur.selectedThinkingEffort,
                messages = detail.messages
            )
        }.onFailure { err ->
            _state.value = _state.value.copy(
                loading = false,
                errorMessage = api.formatError(err, MobileErrorContext.LOAD)
            )
        }
        return result
    }

    suspend fun deleteConversation(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        conversationId: String
    ): Result<Unit> {
        val gen = scopeGeneration
        val base = assistantBase(discovery)
        val result = runCatching {
            api.delete(
                discovery = discovery,
                path = "$base/conversations/$conversationId",
                workspace = workspace
            )
        }
        if (gen != scopeGeneration) return Result.failure(IllegalStateException("Workspace changed"))
        result.onSuccess {
            val cur = _state.value
            val remaining = cur.conversations.filterNot { it.id == conversationId }
            val wasActive = cur.activeConversationId == conversationId
            _state.value = cur.copy(
                conversations = remaining,
                activeConversationId = if (wasActive) null else cur.activeConversationId,
                messages = if (wasActive) emptyList() else cur.messages
            )
        }.onFailure { err ->
            _state.value = _state.value.copy(
                errorMessage = api.formatError(err, MobileErrorContext.SUBMIT)
            )
        }
        return result
    }

    suspend fun sendMessage(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        text: String,
        pageContext: AiPageContext? = null
    ): Result<AiAssistantTurnResult> {
        val trimmed = text.trim()
        val cur = _state.value
        val attachments = cur.draftAttachments
        if (trimmed.isEmpty() && attachments.isEmpty()) {
            return Result.failure(IllegalArgumentException("Message cannot be empty"))
        }
        val gen = scopeGeneration
        val optimisticId = "local-user-${cur.messages.size + 1}"
        val optimisticUserMsg = AiConversationMessageItem(
            id = optimisticId,
            conversationId = cur.activeConversationId.orEmpty(),
            role = "USER",
            content = trimmed.ifEmpty { "请分析我上传的附件" },
            attachments = attachments.map {
                AiMessageAttachmentMeta(
                    objectId = it.objectId,
                    fileName = it.fileName.orEmpty(),
                    mimeType = it.mimeType,
                    size = it.size,
                    kind = it.kind ?: "DOCUMENT"
                )
            }
        )
        _state.value = cur.copy(
            sending = true,
            messages = cur.messages + optimisticUserMsg,
            draftAttachments = emptyList(),
            errorMessage = null
        )

        val request = AiAssistantChatRequest(
            conversationId = cur.activeConversationId,
            agentCode = cur.activeAgentCode,
            modelDefinitionId = cur.selectedModelId,
            thinkingEffort = cur.selectedThinkingEffort.lowercase(),
            message = trimmed.ifEmpty { "请分析我上传的附件" },
            pageContext = pageContext,
            attachments = attachments.takeIf { it.isNotEmpty() }
        )
        val base = assistantBase(discovery)
        val result = runCatching {
            api.post(
                discovery = discovery,
                path = "$base/chat",
                body = request,
                serializer = AiAssistantChatRequest.serializer(),
                deserializer = AiAssistantTurnResult.serializer(),
                workspace = workspace,
                idempotent = false
            )
        }
        if (gen != scopeGeneration) return Result.failure(IllegalStateException("Workspace changed"))

        result.onSuccess { turn ->
            val updatedCur = _state.value
            val conv = turn.conversation
            val nextConvs = listOf(conv) + updatedCur.conversations.filterNot { it.id == conv.id }
            _state.value = updatedCur.copy(
                sending = false,
                activeConversationId = conv.id,
                conversations = nextConvs,
                messages = updatedCur.messages + turn.assistantMessage
            )
        }.onFailure { err ->
            val updatedCur = _state.value
            _state.value = updatedCur.copy(
                sending = false,
                messages = updatedCur.messages.filterNot { it.id == optimisticId },
                draftAttachments = attachments,
                errorMessage = api.formatError(err, MobileErrorContext.SUBMIT)
            )
        }
        return result
    }

    suspend fun decidePendingAction(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        actionId: String,
        approve: Boolean
    ): Result<AiAssistantTurnResult> {
        val gen = scopeGeneration
        _state.value = _state.value.copy(decidingActionId = actionId, errorMessage = null)
        val base = assistantBase(discovery)
        val decision = if (approve) "APPROVE" else "REJECT"
        val result = runCatching {
            api.post(
                discovery = discovery,
                path = "$base/actions/$actionId/decision",
                body = AiPendingActionDecisionRequest(decision = decision),
                serializer = AiPendingActionDecisionRequest.serializer(),
                deserializer = AiAssistantTurnResult.serializer(),
                workspace = workspace,
                idempotent = false
            )
        }
        if (gen != scopeGeneration) return Result.failure(IllegalStateException("Workspace changed"))

        result.onSuccess { turn ->
            val cur = _state.value
            val nextMessages = cur.messages.map { msg ->
                if (msg.pendingAction?.id == actionId) {
                    msg.copy(
                        pendingAction = msg.pendingAction.copy(
                            status = if (approve) "APPROVED" else "REJECTED"
                        )
                    )
                } else {
                    msg
                }
            } + turn.assistantMessage
            _state.value = cur.copy(
                decidingActionId = null,
                messages = nextMessages
            )
        }.onFailure { err ->
            _state.value = _state.value.copy(
                decidingActionId = null,
                errorMessage = api.formatError(err, MobileErrorContext.SUBMIT)
            )
        }
        return result
    }

    private fun assistantBase(discovery: MobileDiscoveryDocument): String =
        discovery.endpoints.aiAssistant.trimEnd('/').ifBlank { "/ai/assistant" }

    companion object {
        const val MAX_ATTACHMENTS: Int = 5
        const val MAX_ATTACHMENT_BYTES: Long = 5L * 1024L * 1024L
    }
}
