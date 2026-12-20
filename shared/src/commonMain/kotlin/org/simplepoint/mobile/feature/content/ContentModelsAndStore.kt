package org.simplepoint.mobile.feature.content

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import org.simplepoint.mobile.core.auth.TenantWorkspaceContext
import org.simplepoint.mobile.core.network.MobileErrorContext
import org.simplepoint.mobile.core.network.SimplePointHttpClient
import org.simplepoint.mobile.core.server.MobileDiscoveryDocument

enum class ContentKind(val pathSegment: String, val feedSegment: String) {
    ANNOUNCEMENT("announcements", "announcements"),
    POLICY("policies", "policies"),
    NEWS("news", "news");

    companion object {
        fun fromWire(raw: String?): ContentKind = when (raw?.trim()?.uppercase()) {
            "POLICY", "POLICIES" -> POLICY
            "NEWS", "NEWS_FEED" -> NEWS
            else -> ANNOUNCEMENT
        }
    }
}

@Serializable
data class ContentAttachmentItem(
    val objectId: String? = null,
    val fileName: String = "",
    val contentType: String? = null,
    val sizeBytes: Long? = null
)

@Serializable
data class ContentAnnouncementItem(
    val id: String,
    val scopeType: String = "TENANT",
    val tenantId: String? = null,
    val code: String = "",
    val title: String = "",
    val summary: String? = null,
    val contentMarkdown: String = "",
    val category: String = "GENERAL",
    val priority: String = "NORMAL",
    val status: String = "PUBLISHED",
    val pinned: Boolean = false,
    val popupOnLogin: Boolean = false,
    val requireAck: Boolean = false,
    val ackProgressLabel: String = "",
    val attachments: List<ContentAttachmentItem> = emptyList(),
    val publishedByName: String? = null,
    val publishAt: String? = null,
    val expireAt: String? = null,
    val viewCount: Long = 0L,
    val readCount: Long = 0L,
    val ackCount: Long = 0L,
    val targetUserCount: Long = 0L,
    val currentUserRead: Boolean = false,
    val currentUserAcknowledged: Boolean = false,
    val currentUserAcknowledgedAt: String? = null,
    val createdByName: String? = null,
    val createdAt: String? = null
)

@Serializable
data class ContentPolicyItem(
    val id: String,
    val scopeType: String = "TENANT",
    val tenantId: String? = null,
    val documentNumber: String = "",
    val title: String = "",
    val category: String = "GENERAL",
    val versionLabel: String = "v1.0",
    val versionNumber: Int = 1,
    val status: String = "EFFECTIVE",
    val issuingDepartmentName: String? = null,
    val summary: String? = null,
    val contentMarkdown: String = "",
    val changeNotes: String? = null,
    val effectiveDate: String? = null,
    val reviewDate: String? = null,
    val requireAck: Boolean = false,
    val aiKnowledgeSyncStatus: String = "NOT_SYNCED",
    val attachments: List<ContentAttachmentItem> = emptyList(),
    val publishedByName: String? = null,
    val publishedAt: String? = null,
    val viewCount: Long = 0L,
    val ackCount: Long = 0L,
    val targetUserCount: Long = 0L,
    val currentUserAcknowledged: Boolean = false,
    val currentUserAcknowledgedAt: String? = null,
    val createdByName: String? = null,
    val createdAt: String? = null
)

@Serializable
data class ContentNewsItem(
    val id: String,
    val scopeType: String = "TENANT",
    val tenantId: String? = null,
    val title: String = "",
    val channel: String = "COMPANY",
    val tags: List<String> = emptyList(),
    val summary: String? = null,
    val contentMarkdown: String = "",
    val coverImageUrl: String? = null,
    val attachments: List<ContentAttachmentItem> = emptyList(),
    val status: String = "PUBLISHED",
    val headline: Boolean = false,
    val carouselFeatured: Boolean = false,
    val allowComments: Boolean = true,
    val authorName: String? = null,
    val sourceDepartmentName: String? = null,
    val viewCount: Long = 0L,
    val likeCount: Long = 0L,
    val commentCount: Long = 0L,
    val currentUserLiked: Boolean = false,
    val publishAt: String? = null,
    val publishedByName: String? = null,
    val createdAt: String? = null
)

@Serializable
data class ContentNewsCommentItem(
    val id: String,
    val newsId: String = "",
    val userName: String = "",
    val body: String = "",
    val status: String = "VISIBLE",
    val canDelete: Boolean = false,
    val createdAt: String? = null
)

@Serializable
data class PortalBannerFeedItem(
    val id: String,
    val sourceType: String = "NEWS",
    val title: String = "",
    val subtitle: String? = null,
    val imageUrl: String? = null,
    val linkUrl: String = "",
    val tone: String = "PRIMARY",
    val publishAt: String? = null
)

@Serializable
data class ContentPageDto<T>(
    val content: List<T> = emptyList(),
    val number: Int = 0,
    val size: Int = 20,
    val totalElements: Long = 0L,
    val totalPages: Int = 0
)

@Serializable
data class ContentAckCommand(
    val remark: String? = null
)

@Serializable
data class ContentNewsCommentCommand(
    val body: String
)

/** Unified read model passed to mobile list/detail renderers across all 3 content domains. */
data class UnifiedContentItem(
    val id: String,
    val kind: ContentKind,
    val code: String = "",
    val title: String = "",
    val summary: String? = null,
    val contentMarkdown: String = "",
    val categoryOrChannel: String = "",
    val priority: String? = null,
    val versionLabel: String? = null,
    val status: String = "",
    val pinnedOrHeadline: Boolean = false,
    val requireAck: Boolean = false,
    val acknowledged: Boolean = false,
    val acknowledgedAt: String? = null,
    val ackProgressLabel: String = "",
    val publisherName: String? = null,
    val departmentName: String? = null,
    val publishTime: String? = null,
    val effectiveDate: String? = null,
    val coverImageUrl: String? = null,
    val tags: List<String> = emptyList(),
    val attachments: List<ContentAttachmentItem> = emptyList(),
    val viewCount: Long = 0L,
    val likeCount: Long = 0L,
    val commentCount: Long = 0L,
    val currentUserLiked: Boolean = false,
    val allowComments: Boolean = false
) {
    companion object {
        fun fromAnnouncement(item: ContentAnnouncementItem): UnifiedContentItem = item.toUnified()
        fun fromPolicy(item: ContentPolicyItem): UnifiedContentItem = item.toUnified()
        fun fromNews(item: ContentNewsItem): UnifiedContentItem = item.toUnified()
    }
}

fun ContentAnnouncementItem.toUnified(): UnifiedContentItem = UnifiedContentItem(
    id = id,
    kind = ContentKind.ANNOUNCEMENT,
    code = code,
    title = title,
    summary = summary,
    contentMarkdown = contentMarkdown,
    categoryOrChannel = category,
    priority = priority,
    status = status,
    pinnedOrHeadline = pinned,
    requireAck = requireAck,
    acknowledged = currentUserAcknowledged,
    acknowledgedAt = currentUserAcknowledgedAt,
    ackProgressLabel = ackProgressLabel,
    publisherName = publishedByName ?: createdByName,
    publishTime = publishAt ?: createdAt,
    attachments = attachments,
    viewCount = viewCount
)

fun ContentPolicyItem.toUnified(): UnifiedContentItem = UnifiedContentItem(
    id = id,
    kind = ContentKind.POLICY,
    code = documentNumber,
    title = title,
    summary = summary,
    contentMarkdown = contentMarkdown,
    categoryOrChannel = category,
    versionLabel = versionLabel,
    status = status,
    requireAck = requireAck,
    acknowledged = currentUserAcknowledged,
    acknowledgedAt = currentUserAcknowledgedAt,
    publisherName = publishedByName ?: createdByName,
    departmentName = issuingDepartmentName,
    publishTime = publishedAt ?: createdAt,
    effectiveDate = effectiveDate,
    attachments = attachments,
    viewCount = viewCount
)

fun ContentNewsItem.toUnified(): UnifiedContentItem = UnifiedContentItem(
    id = id,
    kind = ContentKind.NEWS,
    title = title,
    summary = summary,
    contentMarkdown = contentMarkdown,
    categoryOrChannel = channel,
    status = status,
    pinnedOrHeadline = headline,
    publisherName = authorName ?: publishedByName,
    departmentName = sourceDepartmentName,
    publishTime = publishAt ?: createdAt,
    coverImageUrl = coverImageUrl,
    tags = tags,
    attachments = attachments,
    viewCount = viewCount,
    likeCount = likeCount,
    commentCount = commentCount,
    currentUserLiked = currentUserLiked,
    allowComments = allowComments
)

data class ContentUiState(
    val activeKind: ContentKind = ContentKind.ANNOUNCEMENT,
    val searchQuery: String = "",
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val announcements: List<UnifiedContentItem> = emptyList(),
    val policies: List<UnifiedContentItem> = emptyList(),
    val news: List<UnifiedContentItem> = emptyList(),
    val hasMoreAnnouncements: Boolean = false,
    val hasMorePolicies: Boolean = false,
    val hasMoreNews: Boolean = false,
    val detailLoading: Boolean = false,
    val selectedItem: UnifiedContentItem? = null,
    val selectedComments: List<ContentNewsCommentItem> = emptyList(),
    val actionBusy: Boolean = false,
    val feedbackMessage: String? = null,
    val errorMessage: String? = null
) {
    fun itemsFor(kind: ContentKind): List<UnifiedContentItem> = when (kind) {
        ContentKind.ANNOUNCEMENT -> announcements
        ContentKind.POLICY -> policies
        ContentKind.NEWS -> news
    }

    fun hasMoreFor(kind: ContentKind): Boolean = when (kind) {
        ContentKind.ANNOUNCEMENT -> hasMoreAnnouncements
        ContentKind.POLICY -> hasMorePolicies
        ContentKind.NEWS -> hasMoreNews
    }
}

/**
 * KMP store powering Enterprise Content Center (Announcements, Policies & Rules, Company News)
 * including server-bounded pagination, Markdown detail reads, mandatory ack receipts, likes, and comments.
 */
class ContentStore(
    private val api: SimplePointHttpClient
) {
    private val _state = MutableStateFlow(ContentUiState())
    val state: StateFlow<ContentUiState> = _state.asStateFlow()

    private var scopeGeneration: Long = 0L
    private val currentPages = mutableMapOf<ContentKind, Int>()

    fun clearForScopeChange() {
        scopeGeneration += 1L
        currentPages.clear()
        _state.value = ContentUiState()
    }

    fun setActiveKind(kind: ContentKind) {
        _state.value = _state.value.copy(activeKind = kind, errorMessage = null, feedbackMessage = null)
    }

    fun clearDetail() {
        _state.value = _state.value.copy(
            selectedItem = null,
            selectedComments = emptyList(),
            detailLoading = false,
            actionBusy = false,
            feedbackMessage = null
        )
    }

    fun clearFeedback() {
        _state.value = _state.value.copy(feedbackMessage = null, errorMessage = null)
    }

    suspend fun loadList(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        kind: ContentKind = _state.value.activeKind,
        keyword: String = _state.value.searchQuery,
        append: Boolean = false
    ) {
        val gen = scopeGeneration
        val nextPage = if (append) (currentPages[kind] ?: 0) + 1 else 0
        val trimmed = keyword.trim()
        _state.value = _state.value.copy(
            activeKind = kind,
            searchQuery = keyword,
            loading = !append,
            loadingMore = append,
            errorMessage = null
        )
        val base = contentBase(discovery)
        val query = buildMap<String, String> {
            put("page", nextPage.toString())
            put("size", "20")
            if (trimmed.isNotEmpty()) {
                put("title", "like:$trimmed")
            }
        }
        val fetched = runCatching {
            when (kind) {
                ContentKind.ANNOUNCEMENT -> {
                    val page = fetchWithFeedFallback(
                        primary = {
                            api.get(
                                discovery = discovery,
                                path = "$base/announcements",
                                deserializer = ContentPageDto.serializer(ContentAnnouncementItem.serializer()),
                                workspace = workspace,
                                queryParams = query
                            )
                        },
                        fallback = {
                            val feed = api.get(
                                discovery = discovery,
                                path = "$base/portal-feed/announcements",
                                deserializer = ListSerializer(ContentAnnouncementItem.serializer()),
                                workspace = workspace,
                                queryParams = mapOf("limit" to "30")
                            )
                            ContentPageDto(content = feed, number = 0, size = feed.size, totalElements = feed.size.toLong(), totalPages = 1)
                        },
                        allowFallback = !append && trimmed.isEmpty()
                    )
                    Pair(page.content.map { it.toUnified() }, page.number + 1 < page.totalPages)
                }
                ContentKind.POLICY -> {
                    val page = fetchWithFeedFallback(
                        primary = {
                            api.get(
                                discovery = discovery,
                                path = "$base/policies",
                                deserializer = ContentPageDto.serializer(ContentPolicyItem.serializer()),
                                workspace = workspace,
                                queryParams = query
                            )
                        },
                        fallback = {
                            val feed = api.get(
                                discovery = discovery,
                                path = "$base/portal-feed/policies",
                                deserializer = ListSerializer(ContentPolicyItem.serializer()),
                                workspace = workspace,
                                queryParams = mapOf("limit" to "30")
                            )
                            ContentPageDto(content = feed, number = 0, size = feed.size, totalElements = feed.size.toLong(), totalPages = 1)
                        },
                        allowFallback = !append && trimmed.isEmpty()
                    )
                    Pair(page.content.map { it.toUnified() }, page.number + 1 < page.totalPages)
                }
                ContentKind.NEWS -> {
                    val page = fetchWithFeedFallback(
                        primary = {
                            api.get(
                                discovery = discovery,
                                path = "$base/news",
                                deserializer = ContentPageDto.serializer(ContentNewsItem.serializer()),
                                workspace = workspace,
                                queryParams = query
                            )
                        },
                        fallback = {
                            val feed = api.get(
                                discovery = discovery,
                                path = "$base/portal-feed/news",
                                deserializer = ListSerializer(ContentNewsItem.serializer()),
                                workspace = workspace,
                                queryParams = mapOf("limit" to "30")
                            )
                            ContentPageDto(content = feed, number = 0, size = feed.size, totalElements = feed.size.toLong(), totalPages = 1)
                        },
                        allowFallback = !append && trimmed.isEmpty()
                    )
                    Pair(page.content.map { it.toUnified() }, page.number + 1 < page.totalPages)
                }
            }
        }
        if (gen != scopeGeneration) return

        fetched.onSuccess { (items, hasMore) ->
            currentPages[kind] = nextPage
            val cur = _state.value
            val merged = if (append) {
                (cur.itemsFor(kind) + items).distinctBy { it.id }
            } else {
                items
            }
            _state.value = when (kind) {
                ContentKind.ANNOUNCEMENT -> cur.copy(
                    loading = false,
                    loadingMore = false,
                    announcements = merged,
                    hasMoreAnnouncements = hasMore
                )
                ContentKind.POLICY -> cur.copy(
                    loading = false,
                    loadingMore = false,
                    policies = merged,
                    hasMorePolicies = hasMore
                )
                ContentKind.NEWS -> cur.copy(
                    loading = false,
                    loadingMore = false,
                    news = merged,
                    hasMoreNews = hasMore
                )
            }
        }.onFailure { err ->
            _state.value = _state.value.copy(
                loading = false,
                loadingMore = false,
                errorMessage = api.formatError(err, MobileErrorContext.LOAD)
            )
        }
    }

    suspend fun loadDetail(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        kind: ContentKind,
        id: String
    ): Result<UnifiedContentItem> {
        val gen = scopeGeneration
        val cleanId = id.trim()
        if (cleanId.isEmpty()) {
            return Result.failure(IllegalArgumentException("Content ID is required"))
        }
        val existing = _state.value.itemsFor(kind).firstOrNull { it.id == cleanId }
        _state.value = _state.value.copy(
            activeKind = kind,
            detailLoading = true,
            selectedItem = existing ?: _state.value.selectedItem?.takeIf { it.id == cleanId },
            selectedComments = emptyList(),
            errorMessage = null,
            feedbackMessage = null
        )
        val base = contentBase(discovery)
        val result = runCatching {
            when (kind) {
                ContentKind.ANNOUNCEMENT -> api.get(
                    discovery = discovery,
                    path = "$base/announcements/$cleanId",
                    deserializer = ContentAnnouncementItem.serializer(),
                    workspace = workspace
                ).toUnified()
                ContentKind.POLICY -> api.get(
                    discovery = discovery,
                    path = "$base/policies/$cleanId",
                    deserializer = ContentPolicyItem.serializer(),
                    workspace = workspace
                ).toUnified()
                ContentKind.NEWS -> api.get(
                    discovery = discovery,
                    path = "$base/news/$cleanId",
                    deserializer = ContentNewsItem.serializer(),
                    workspace = workspace
                ).toUnified()
            }
        }
        if (gen != scopeGeneration) {
            return Result.failure(IllegalStateException("Workspace changed"))
        }
        result.onSuccess { detail ->
            val comments = if (kind == ContentKind.NEWS && detail.allowComments) {
                runCatching {
                    api.get(
                        discovery = discovery,
                        path = "$base/news/$cleanId/comments",
                        deserializer = ListSerializer(ContentNewsCommentItem.serializer()),
                        workspace = workspace
                    )
                }.getOrDefault(emptyList())
            } else {
                emptyList()
            }
            if (gen != scopeGeneration) return Result.success(detail)
            _state.value = updateItemInState(
                state = _state.value.copy(
                    detailLoading = false,
                    selectedItem = detail,
                    selectedComments = comments
                ),
                updated = detail
            )
        }.onFailure { err ->
            _state.value = _state.value.copy(
                detailLoading = false,
                errorMessage = api.formatError(err, MobileErrorContext.LOAD)
            )
        }
        return result
    }

    suspend fun acknowledge(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        kind: ContentKind,
        id: String,
        remark: String? = null
    ): Result<UnifiedContentItem> {
        if (kind == ContentKind.NEWS) {
            return Result.failure(IllegalArgumentException("News does not require acknowledgement"))
        }
        val gen = scopeGeneration
        _state.value = _state.value.copy(actionBusy = true, errorMessage = null, feedbackMessage = null)
        val base = contentBase(discovery)
        val payload = ContentAckCommand(remark = remark?.trim()?.takeIf { it.isNotEmpty() })
        val result = runCatching {
            when (kind) {
                ContentKind.ANNOUNCEMENT -> api.post(
                    discovery = discovery,
                    path = "$base/announcements/$id/ack",
                    body = payload,
                    serializer = ContentAckCommand.serializer(),
                    deserializer = ContentAnnouncementItem.serializer(),
                    workspace = workspace,
                    idempotent = true
                ).toUnified()
                ContentKind.POLICY -> api.post(
                    discovery = discovery,
                    path = "$base/policies/$id/ack",
                    body = payload,
                    serializer = ContentAckCommand.serializer(),
                    deserializer = ContentPolicyItem.serializer(),
                    workspace = workspace,
                    idempotent = true
                ).toUnified()
                ContentKind.NEWS -> error("unreachable")
            }
        }
        if (gen != scopeGeneration) return Result.failure(IllegalStateException("Workspace changed"))
        result.onSuccess { updated ->
            _state.value = updateItemInState(
                state = _state.value.copy(
                    actionBusy = false,
                    selectedItem = if (_state.value.selectedItem?.id == updated.id) updated else _state.value.selectedItem,
                    feedbackMessage = "已完成必读签收"
                ),
                updated = updated
            )
        }.onFailure { err ->
            _state.value = _state.value.copy(
                actionBusy = false,
                errorMessage = api.formatError(err, MobileErrorContext.SUBMIT)
            )
        }
        return result
    }

    suspend fun toggleNewsLike(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        id: String
    ): Result<UnifiedContentItem> {
        val gen = scopeGeneration
        _state.value = _state.value.copy(actionBusy = true, errorMessage = null)
        val base = contentBase(discovery)
        val result = runCatching {
            api.post(
                discovery = discovery,
                path = "$base/news/$id/like",
                body = ContentAckCommand(),
                serializer = ContentAckCommand.serializer(),
                deserializer = ContentNewsItem.serializer(),
                workspace = workspace,
                idempotent = false
            ).toUnified()
        }
        if (gen != scopeGeneration) return Result.failure(IllegalStateException("Workspace changed"))
        result.onSuccess { updated ->
            _state.value = updateItemInState(
                state = _state.value.copy(
                    actionBusy = false,
                    selectedItem = if (_state.value.selectedItem?.id == updated.id) updated else _state.value.selectedItem
                ),
                updated = updated
            )
        }.onFailure { err ->
            _state.value = _state.value.copy(
                actionBusy = false,
                errorMessage = api.formatError(err, MobileErrorContext.SUBMIT)
            )
        }
        return result
    }

    suspend fun postNewsComment(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        newsId: String,
        body: String
    ): Result<ContentNewsCommentItem> {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Comment body cannot be blank"))
        }
        val gen = scopeGeneration
        _state.value = _state.value.copy(actionBusy = true, errorMessage = null, feedbackMessage = null)
        val base = contentBase(discovery)
        val result = runCatching {
            api.post(
                discovery = discovery,
                path = "$base/news/$newsId/comments",
                body = ContentNewsCommentCommand(body = trimmed),
                serializer = ContentNewsCommentCommand.serializer(),
                deserializer = ContentNewsCommentItem.serializer(),
                workspace = workspace,
                idempotent = false
            )
        }
        if (gen != scopeGeneration) return Result.failure(IllegalStateException("Workspace changed"))
        result.onSuccess { comment ->
            val cur = _state.value
            val updatedComments = listOf(comment) + cur.selectedComments
            val updatedSel = cur.selectedItem?.let { sel ->
                if (sel.id == newsId) sel.copy(commentCount = sel.commentCount + 1L) else sel
            }
            _state.value = cur.copy(
                actionBusy = false,
                selectedItem = updatedSel,
                selectedComments = updatedComments,
                feedbackMessage = "评论已发布"
            )
        }.onFailure { err ->
            _state.value = _state.value.copy(
                actionBusy = false,
                errorMessage = api.formatError(err, MobileErrorContext.SUBMIT)
            )
        }
        return result
    }

    private fun updateItemInState(state: ContentUiState, updated: UnifiedContentItem): ContentUiState =
        when (updated.kind) {
            ContentKind.ANNOUNCEMENT -> state.copy(
                announcements = state.announcements.map { if (it.id == updated.id) updated else it }
            )
            ContentKind.POLICY -> state.copy(
                policies = state.policies.map { if (it.id == updated.id) updated else it }
            )
            ContentKind.NEWS -> state.copy(
                news = state.news.map { if (it.id == updated.id) updated else it }
            )
        }

    private suspend fun <T> fetchWithFeedFallback(
        primary: suspend () -> ContentPageDto<T>,
        fallback: suspend () -> ContentPageDto<T>,
        allowFallback: Boolean
    ): ContentPageDto<T> {
        return try {
            primary()
        } catch (err: Throwable) {
            if (!allowFallback) throw err
            runCatching { fallback() }.getOrElse { throw err }
        }
    }

    private fun contentBase(discovery: MobileDiscoveryDocument): String =
        discovery.endpoints.content.trimEnd('/').ifBlank { "/common/content" }
}
