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
                MusicTab.entries.forEach { tab ->
                    val checked = tab in prefs.tabs
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(tab.label, modifier = Modifier.weight(1f))
                        Switch(checked = checked, colors = preferenceSwitchColors(), enabled = !checked || prefs.tabs.size > 1, onCheckedChange = { enabled ->
                            onChange(prefs.copy(tabs = if (enabled) prefs.tabs + tab else prefs.tabs - tab))
                        })
                    }
                }
            }
        }
        item {
            SettingsTile("Папки с музыкой", expanded == "folders", { toggle("folders") }) {
                Text("Сканируются только выбранные папки и их вложенные каталоги.", color = HifiColors.Secondary)
                if (prefs.folders.isEmpty()) Text("Папки не выбраны")
                prefs.folders.sortedBy { it.toString() }.forEach { uri ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(folderLabel(uri), Modifier.weight(1f))
                        TextButton(onClick = {
                            // Keep the read grant so the currently playing queue is not interrupted.
                            onChange(prefs.copy(folders = prefs.folders - uri))
                        }) { Text("Убрать") }
                    }
                }
                Button(onClick = { picker.launch(null) }, modifier = Modifier.fillMaxWidth()) { Text("Добавить папку") }
                OutlinedButton(onClick = onRefresh, enabled = prefs.folders.isNotEmpty(), modifier = Modifier.fillMaxWidth()) { Text("Обновить медиатеку") }
                if (folderError.isNotEmpty()) Text(folderError)
            }
        }
        item {
            SettingsTile("Оформление", expanded == "theme", { toggle("theme") }) {
                ThemeChoice.entries.forEach { choice ->
                    val p = paletteFor(choice)
                    Row(Modifier.fillMaxWidth().selectable(selected = prefs.theme == choice, role = Role.RadioButton,
                        onClick = { onChange(prefs.copy(theme = choice, animated = store.animationFor(choice))) }).padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(30.dp).background(p.base, CircleShape), contentAlignment = Alignment.Center) {
                            Box(Modifier.size(16.dp).background(p.accent, CircleShape))
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(choice.label, Modifier.weight(1f))
                        RadioButton(selected = prefs.theme == choice, onClick = null)
                    }
                }
                HorizontalDivider()
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Анимированный фон", Modifier.weight(1f))
                    Switch(checked = prefs.animated, colors = preferenceSwitchColors(), onCheckedChange = { onChange(prefs.copy(animated = it)) })
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Матовое стекло", Modifier.weight(1f))
                    Switch(checked = prefs.glass, colors = preferenceSwitchColors(), onCheckedChange = { onChange(prefs.copy(glass = it)) })
                }
                Text("Полупрозрачные поверхности и мягкие отражения.", color = HifiColors.Secondary,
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

@Composable
private fun preferenceSwitchColors(): SwitchColors = SwitchDefaults.colors(
    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
    checkedTrackColor = HifiColors.Accent,
    uncheckedThumbColor = HifiColors.Muted,
    uncheckedTrackColor = HifiColors.Artwork,
    uncheckedBorderColor = HifiColors.Muted
)
