package com.vanta.live.streaming

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class StreamingSession(
    private val config: StreamingConfig,
    private val engineFactory: StreamingEngineFactory,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {

    private val engine = engineFactory.create()
    private val _health = MutableStateFlow(StreamHealth.Empty)
    val health: StateFlow<StreamHealth> = _health

    private var sessionJob: Job? = null

    suspend fun start(): Result<Unit> = scope.coroutineContext.runBlocking {
        val result = engine.start(config)
        if (result.isSuccess) {
            sessionJob = scope.launch { healthPoller() }
        }
        result
    }

    suspend fun stop(): Result<Unit> {
        sessionJob?.cancel()
        return engine.stop()
    }

    suspend fun sendVideo(data: ByteArray, ptsUs: Long, isKeyframe: Boolean): Result<Unit> =
        engine.sendVideo(data, ptsUs, isKeyframe)

    suspend fun sendAudio(data: ByteArray, ptsUs: Long): Result<Unit> =
        engine.sendAudio(data, ptsUs)

    fun requestKeyframe() = engine.requestKeyframe()

    private suspend fun healthPoller() {
        while (scope.coroutineContext[Job]?.isActive == true) {
            _health.value = engine.health.value
            kotlinx.coroutines.delay(500)
        }
    }

    fun shutdown() {
        scope.cancel()
    }
}