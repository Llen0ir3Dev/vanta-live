package com.vanta.live.auth

import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.supervisorScope

/**
 * Loads dashboard history and stats concurrently while keeping the last good
 * data when one request fails transiently.
 */
class YouTubeRepository(private val service: YouTubeService) {

    private val _dashboard = MutableStateFlow(DashboardState())
    val dashboard: StateFlow<DashboardState> = _dashboard.asStateFlow()

    private val refreshing = AtomicBoolean(false)
    private val generation = AtomicInteger(0)

    fun clear() {
        generation.incrementAndGet()
        _dashboard.value = DashboardState()
    }

    fun setError(message: String) {
        _dashboard.update { it.copy(loading = false, error = message) }
    }

    suspend fun refresh() {
        if (!refreshing.compareAndSet(false, true)) return
        val requestGeneration = generation.get()
        try {
            _dashboard.update { it.copy(loading = true, error = null) }
            supervisorScope {
                val history = async { service.recentBroadcasts() }
                val stats = async { service.livestreamStats() }
                val historyResult = history.await()
                val statsResult = stats.await()
                if (requestGeneration != generation.get()) return@supervisorScope

                val current = _dashboard.value
                val errors = mutableListOf<String>()
                val nextHistory = when (historyResult) {
                    is ApiResult.Success -> historyResult.value
                    is ApiResult.Failure -> {
                        errors += historyResult.message
                        current.history
                    }
                }
                val nextStats = when (statsResult) {
                    is ApiResult.Success -> statsResult.value
                    is ApiResult.Failure -> {
                        errors += statsResult.message
                        current.stats
                    }
                }
                _dashboard.value = current.copy(
                    stats = nextStats,
                    history = nextHistory,
                    loading = false,
                    error = errors.firstOrNull(),
                )
            }
        } catch (e: CancellationException) {
            if (requestGeneration == generation.get()) {
                _dashboard.update { it.copy(loading = false) }
            }
            throw e
        } catch (_: Exception) {
            if (requestGeneration == generation.get()) {
                _dashboard.update {
                    it.copy(
                        loading = false,
                        error = "Could not load your YouTube dashboard. Try again.",
                    )
                }
            }
        } finally {
            refreshing.set(false)
        }
    }
}
