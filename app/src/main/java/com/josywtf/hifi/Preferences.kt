package com.josywtf.hifi

import android.content.Context
import android.net.Uri

enum class MusicTab(val label: String) {
    TRACKS("Треки"), ALBUMS("Альбомы"), ARTISTS("Артисты"), FOLDERS("Папки"), GENRES("Жанры")
}

enum class ThemeChoice(val label: String) {
    SAGE("Шалфей"), DARK("Тёмная"), LIGHT("Светлая"), RED("Красная"), PURPLE("Фиолетовая")
}

data class LibraryPreferences(
    val tabs: Set<MusicTab>,
    val folders: Set<Uri>,
    val theme: ThemeChoice,
    val animated: Boolean,
    val glass: Boolean
)

class PreferenceStore(context: Context) {
    private val prefs = context.getSharedPreferences("hifi_preferences", Context.MODE_PRIVATE)
    fun read(): LibraryPreferences {
        val tabs = prefs.getStringSet("tabs", setOf("TRACKS", "ALBUMS", "ARTISTS")).orEmpty()
        val enabled = MusicTab.entries.filter { it.name in tabs }.toSet().ifEmpty { setOf(MusicTab.TRACKS) }
        val theme = ThemeChoice.entries.firstOrNull { it.name == prefs.getString("theme", null) } ?: ThemeChoice.SAGE
        return LibraryPreferences(enabled, prefs.getStringSet("folders", emptySet()).orEmpty().map(Uri::parse).toSet(),
            theme, prefs.getBoolean("animated_" + theme.name, theme == ThemeChoice.SAGE),
            prefs.getBoolean("glass", true))
    }
    fun write(value: LibraryPreferences) {
        prefs.edit().putStringSet("tabs", value.tabs.map { it.name }.toSet())
            .putStringSet("folders", value.folders.map { it.toString() }.toSet())
            .putString("theme", value.theme.name)
            .putBoolean("animated_" + value.theme.name, value.animated)
            .putBoolean("glass", value.glass).apply()
    }
    fun animationFor(theme: ThemeChoice): Boolean = prefs.getBoolean("animated_" + theme.name, theme == ThemeChoice.SAGE)
}
