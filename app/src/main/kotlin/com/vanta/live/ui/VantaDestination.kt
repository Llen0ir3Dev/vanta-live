package com.vanta.live.ui

/** Top-level destinations in the livestreaming shell, in mockup order. */
enum class VantaDestination(val label: String) {
    SETTINGS("Settings"),
    PROFILE("Profile"),
    SCENES("Scenes"),
    ;

    companion object {
        val default: VantaDestination = PROFILE
        fun fromRoute(route: String?): VantaDestination =
            entries.firstOrNull { it.name.equals(route, ignoreCase = true) } ?: default
    }
}
