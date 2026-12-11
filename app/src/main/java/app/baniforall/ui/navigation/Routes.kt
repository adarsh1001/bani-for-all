package app.baniforall.ui.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

// One key per screen. A screen's arguments are the key's fields. Keys are
// @Serializable so the back stack survives the app being killed in the background.

@Serializable
data object HomeRoute : NavKey

@Serializable
data object SearchRoute : NavKey

@Serializable
data object SettingsRoute : NavKey

@Serializable
data class BaniRoute(val baniId: String) : NavKey

@Serializable
data class ShabadRoute(val shabadId: String, val highlightLineId: String? = null) : NavKey
