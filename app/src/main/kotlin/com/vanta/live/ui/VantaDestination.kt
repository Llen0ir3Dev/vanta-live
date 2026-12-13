package com.vanta.live.ui

/** Top-level destinations in the livestreaming shell, in mockup order. */
enum class VantaDestination(val label: String, val icon: com.vanta.live.ui.components.Glyph) {
    SETTINGS("Settings", com.vanta.live.ui.components.Glyph.SETTINGS),
    PROFILE("Profile", com.vanta.live.ui.components.Glyph.STUDIO),
    SCENES("Scenes", com.vanta.live.ui.components.Glyph.SCENES),
    STUDIO("Studio", com.vanta.live.ui.components.Glyph.SIGNAL),
    ;

    companion object {
        val default: VantaDestination = PROFILE
        fun fromRoute(route: String?): VantaDestination =
            entries.firstOrNull { it.name.equals(route, ignoreCase = true) } ?: default
    }
}
