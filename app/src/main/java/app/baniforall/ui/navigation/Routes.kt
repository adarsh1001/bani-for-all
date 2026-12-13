package app.baniforall.ui.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

// One key per screen. A screen's arguments are the key's fields. Keys are
// @Serializable so the back stack survives the app being killed in the background.

@Serializable
data object HomeRoute : NavKey

@Serializable
data object SearchRoute : NavKey

/** Nitnem's 8 banis (home page tile). */
@Serializable
data object NitnemRoute : NavKey

/** Every bani not in Nitnem (home page tile). */
@Serializable
data object OtherBanisRoute : NavKey

/** Bookmark folders. */
@Serializable
data object BookmarksRoute : NavKey

/** One bookmark folder's shabads. [name] shows until the folder loads. */
@Serializable
data class FolderRoute(val folderId: Long, val name: String) : NavKey

/** The Track page: daily paaths, sehaj paaths, counters (home page's Track tile). */
@Serializable
data object ProgressRoute : NavKey

/** Daswand, its own page (from the Track page). */
@Serializable
data object DaswandRoute : NavKey

/** Every daswand entry (the Daswand page's "See all history"). */
@Serializable
data object DaswandHistoryRoute : NavKey

/** The simran maala (home page, beside Settings). Full screen. */
@Serializable
data object MaalaRoute : NavKey

@Serializable
data object SettingsRoute : NavKey

@Serializable
data object AppearanceRoute : NavKey

@Serializable
data object AboutRoute : NavKey

@Serializable
data class BaniRoute(val baniId: String) : NavKey

/** One Ang (page) of a source, e.g. ("SGGS", 1). Previous/Next move within the screen. */
@Serializable
data class AngRoute(val sourceId: String, val ang: Int) : NavKey

@Serializable
data class ShabadRoute(val shabadId: String, val highlightLineId: String? = null) : NavKey
