package com.vanta.live.model

import kotlinx.serialization.json.Json

/** JSON codec for the on-device project file. */
object ProjectCodec {

    private val json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
        coerceInputValues = true
        prettyPrint = false
    }

    fun encode(project: StudioProject): String =
        json.encodeToString(StudioProject.serializer(), ProjectEditor.normalize(project))

    fun decodeOrNull(text: String): StudioProject? = runCatching {
        ProjectEditor.normalize(json.decodeFromString(StudioProject.serializer(), text))
    }.getOrNull()
}
