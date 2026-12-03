package com.josywtf.hifi

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun PreferencesPage(prefs: LibraryPreferences, store: PreferenceStore, onChange: (LibraryPreferences) -> Unit,
    topSpace: Dp, bottomSpace: Dp, onRefresh: () -> Unit) {
    val context = LocalContext.current
    var expanded by remember { mutableStateOf<String?>(null) }
    var folderError by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                onChange(prefs.copy(folders = prefs.folders + uri))
                folderError = ""
            } catch (_: Exception) { folderError = "Не удалось сохранить доступ к папке." }
        }
    }
    fun toggle(key: String) { expanded = if (expanded == key) null else key }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, topSpace, 16.dp, bottomSpace),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            SettingsTile("Вкладки", expanded == "tabs", { toggle("tabs") }) {
                Text("Выберите разделы медиатеки. Хотя бы один должен оставаться включённым.", color = HifiColors.Secondary)
                PreferenceGroup {
                    MusicTab.entries.forEachIndexed { index, tab ->
                        if (index > 0) PreferenceDivider()
                        val checked = tab in prefs.tabs
                        PreferenceSwitchRow(tab.label, checked, enabled = !checked || prefs.tabs.size > 1) { enabled ->
                            onChange(prefs.copy(tabs = if (enabled) prefs.tabs + tab else prefs.tabs - tab))
                        }
                    }
                }
            }
        }
        item {
            SettingsTile("Папки с музыкой", expanded == "folders", { toggle("folders") }) {
                Text("Сканируются только выбранные папки и их вложенные каталоги.", color = HifiColors.Secondary)
                if (prefs.folders.isEmpty()) Text("Папки не выбраны")
                if (prefs.folders.isNotEmpty()) PreferenceGroup {
                prefs.folders.sortedBy { it.toString() }.forEachIndexed { index, uri ->
                    if (index > 0) PreferenceDivider()
                    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(folderLabel(uri), Modifier.weight(1f))
                        TextButton(onClick = {
                            // Keep the read grant so the currently playing queue is not interrupted.
                            onChange(prefs.copy(folders = prefs.folders - uri))
                        }) { Text("Убрать") }
                    }
                }
                }
                Button(onClick = { picker.launch(null) }, modifier = Modifier.fillMaxWidth()) { Text("Добавить папку") }
                OutlinedButton(onClick = onRefresh, enabled = prefs.folders.isNotEmpty(), modifier = Modifier.fillMaxWidth()) { Text("Обновить медиатеку") }
                if (folderError.isNotEmpty()) Text(folderError)
            }
        }
        item {
            SettingsTile("Оформление", expanded == "theme", { toggle("theme") }) {
                PreferenceGroup {
                ThemeChoice.entries.forEachIndexed { index, choice ->
                    if (index > 0) PreferenceDivider()
                    val p = paletteFor(choice)
                    Row(Modifier.fillMaxWidth().selectable(selected = prefs.theme == choice, role = Role.RadioButton,
                        onClick = { onChange(prefs.copy(theme = choice, animated = store.animationFor(choice))) }).heightIn(min = 52.dp).padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(30.dp).background(p.base, CircleShape), contentAlignment = Alignment.Center) {
                            Box(Modifier.size(16.dp).background(p.accent, CircleShape))
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(choice.label, Modifier.weight(1f))
                        RadioButton(selected = prefs.theme == choice, onClick = null)
                    }
                }
                }
                Spacer(Modifier.height(4.dp))
                PreferenceGroup {
                    PreferenceSwitchRow("Анимированный фон", prefs.animated) { onChange(prefs.copy(animated = it)) }
                    PreferenceDivider()
                    PreferenceSwitchRow("Матовое стекло", prefs.glass) { onChange(prefs.copy(glass = it)) }
                }
                Text("Полупрозрачные поверхности и мягкие отражения при прокрутке.", color = HifiColors.Secondary,
                    style = MaterialTheme.typography.bodySmall)
            }
        }
        item {
            SettingsTile("О программе", expanded == "about", { toggle("about") }) {
                Text("HI-FI · " + BuildConfig.VERSION_NAME)
                Text("Разработчик: josywtf", color = HifiColors.Secondary)
                Text("Локальная музыка · Android Media3", color = HifiColors.Secondary)
                TextButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/josywtf-gif/HI-FI"))) } }) { Text("GitHub") }
            }
        }
    }
}

