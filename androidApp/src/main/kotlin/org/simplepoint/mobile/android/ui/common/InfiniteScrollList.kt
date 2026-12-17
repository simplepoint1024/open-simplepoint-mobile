package org.simplepoint.mobile.android.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import org.simplepoint.mobile.android.i18n.LocalMobileStrings
import org.simplepoint.mobile.android.theme.LocalSimplePointTheme

/**
 * Triggers [onLoadMore] automatically as the user scrolls within [prefetchDistance] items of the
 * bottom of a [LazyListState], without duplicate firing or infinite retry loops on error.
 */
@Composable
fun InfiniteScrollEffect(
    listState: LazyListState,
    hasMore: Boolean,
    isLoading: Boolean,
    hasError: Boolean = false,
    prefetchDistance: Int = 4,
    onLoadMore: () -> Unit
) {
    val currentHasMore by rememberUpdatedState(hasMore)
    val currentLoading by rememberUpdatedState(isLoading)
    val currentHasError by rememberUpdatedState(hasError)
    val currentOnLoadMore by rememberUpdatedState(onLoadMore)

    LaunchedEffect(listState, hasMore, isLoading, hasError) {
        if (!hasMore || isLoading || hasError) return@LaunchedEffect
        snapshotFlow {
            val layout = listState.layoutInfo
            val total = layout.totalItemsCount
            val lastVisible = layout.visibleItemsInfo.lastOrNull()?.index ?: -1
            if (total == 0 || lastVisible < 0) false
            else lastVisible >= (total - 1 - prefetchDistance).coerceAtLeast(0)
        }
            .distinctUntilChanged()
            .filter { it }
            .collect {
                if (currentHasMore && !currentLoading && !currentHasError) {
                    currentOnLoadMore()
                }
            }
    }
}

/**
 * Unified mobile pagination footer displaying automatic loading progress, inline error retry,
 * manual fallback trigger, or subtle end-of-list summary.
 */
@Composable
fun PaginationListFooter(
    loadedCount: Int,
    totalCount: Long? = null,
    hasMore: Boolean,
    loadingMore: Boolean,
    errorMessage: String? = null,
    onLoadMore: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val isEn = tr.locale.startsWith("en", ignoreCase = true)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        when {
            loadingMore -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(vertical = 4.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = sp.primaryColor
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isEn) "Loading more..." else "正在加载更多…",
                        style = MaterialTheme.typography.labelMedium,
                        color = sp.onSurfaceVariantColor
                    )
                }
            }
            !errorMessage.isNullOrBlank() && hasMore -> {
                TextButton(onClick = onLoadMore) {
                    Text(
                        text = if (isEn) "Failed to load more, tap to retry" else "加载更多失败，点击重试",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(sp.colors.error)
                    )
                }
            }
            hasMore -> {
                TextButton(onClick = onLoadMore) {
                    val progress = if (totalCount != null && totalCount > 0) " ($loadedCount/$totalCount)" else ""
                    Text(
                        text = "${tr.loadMore}$progress",
                        style = MaterialTheme.typography.labelMedium,
                        color = sp.primaryColor
                    )
                }
            }
            loadedCount > 0 -> {
                val displayTotal = totalCount?.takeIf { it > 0 } ?: loadedCount.toLong()
                Text(
                    text = if (isEn) "All $displayTotal items loaded" else "已加载全部 $displayTotal 条",
                    style = MaterialTheme.typography.labelSmall,
                    color = sp.onSurfaceVariantColor,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }
        }
    }
}
