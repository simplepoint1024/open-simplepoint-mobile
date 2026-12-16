package org.simplepoint.mobile.relay

import java.util.ArrayDeque
import java.util.concurrent.ConcurrentHashMap

/**
 * Bounded per-serverId sliding-window rate limiter held purely in memory (zero persistence).
 */
class SlidingWindowRateLimiter(
    private val maxRequestsPerWindow: Int = 120,
    private val windowMillis: Long = 60_000L,
    private val nowMillis: () -> Long = System::currentTimeMillis
) {
    private val buckets = ConcurrentHashMap<String, ArrayDeque<Long>>()

    fun tryAcquire(serverId: String): Boolean {
        val now = nowMillis()
        val cutoff = now - windowMillis
        val queue = buckets.computeIfAbsent(serverId) { ArrayDeque() }
        synchronized(queue) {
            while (queue.isNotEmpty() && queue.peekFirst() <= cutoff) {
                queue.removeFirst()
            }
            if (queue.size >= maxRequestsPerWindow) {
                return false
            }
            queue.addLast(now)
            return true
        }
    }
}
