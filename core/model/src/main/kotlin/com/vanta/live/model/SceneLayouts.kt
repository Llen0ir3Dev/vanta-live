package com.vanta.live.model

/** Real, deterministic arrangements that can be applied to an existing scene. */
enum class SceneLayoutPreset(val label: String) {
    RESET("Default layout"),
    CAMERA_PIP("Camera + title"),
    LOWER_THIRD("Lower-third title"),
}

/**
 * Applies a preset to one orientation without touching the other orientation.
 * Locked layers are deliberately preserved: a layout action must never move a
 * layer the user explicitly protected. No sources are added, removed or hidden.
 */
fun Scene.applyLayoutPreset(preset: SceneLayoutPreset, portrait: Boolean): Scene {
    val updated = sources.map { source ->
        if (source.type.isCanvas || source.locked) return@map source
        val target = when (preset) {
            SceneLayoutPreset.RESET -> SourceFactory.defaultTransformFor(source.type, portrait)

            SceneLayoutPreset.CAMERA_PIP -> when (source.type) {
                SourceType.CAMERA, SourceType.REMOTE_CAMERA -> if (portrait) {
                    SourceTransform(x = 0.08f, y = 0.06f, width = 0.84f, height = 0.24f)
                } else {
                    SourceTransform(x = 0.66f, y = 0.58f, width = 0.3f, height = 0.34f)
                }

                SourceType.TEXT -> lowerThirdTransform(portrait)
                else -> return@map source
            }

            SceneLayoutPreset.LOWER_THIRD -> when (source.type) {
                SourceType.TEXT -> lowerThirdTransform(portrait)
                else -> return@map source
            }
        }
        // Presets position/size layers but keep user opacity, crop and rotation.
        source.updateTransformFor(portrait) { current ->
            target.copy(
                rotationDeg = current.rotationDeg,
                opacity = current.opacity,
                cropLeft = current.cropLeft,
                cropTop = current.cropTop,
                cropRight = current.cropRight,
                cropBottom = current.cropBottom,
            ).sanitized()
        }
    }
    return copy(sources = updated).normalized()
}

private fun lowerThirdTransform(portrait: Boolean): SourceTransform = if (portrait) {
    SourceTransform(x = 0.06f, y = 0.76f, width = 0.88f, height = 0.12f)
} else {
    SourceTransform(x = 0.06f, y = 0.74f, width = 0.62f, height = 0.16f)
}
