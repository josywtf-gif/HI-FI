package com.josywtf.hifi

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File

/** One updater state, retained while navigating between library tabs. */
@Composable
fun UpdateControl(visible: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf("") }
    var release by remember { mutableStateOf<Release?>(null) }
    var apk by remember { mutableStateOf<File?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }

    fun openInstaller() {
        val file = apk ?: return
        try {
            val uri = FileProvider.getUriForFile(context, context.packageName + ".updates", file)
            context.startActivity(Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            })
            status = "Подтвердите установку в Android. Если отменили, можно повторить."
        } catch (_: Exception) { status = "Не удалось открыть установщик Android" }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (context.packageManager.canRequestPackageInstalls()) openInstaller()
        else status = "Разрешите установку приложений из HI-FI и повторите."
    }
    fun install() {
        if (context.packageManager.canRequestPackageInstalls()) openInstaller()
        else {
            try {
                permissionLauncher.launch(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + context.packageName)))
            } catch (_: Exception) { status = "Разрешите установку из HI-FI в настройках Android." }
        }
    }
    fun checkRelease() {
        if (checking || downloading) return
        checking = true
        release = null
        apk = null
        status = "Проверка обновлений…"
        job = scope.launch {
            try {
                val latest = latestRelease()
                if (latest == null) status = "Релизы пока не опубликованы"
                else if (isNewerVersion(latest.version, BuildConfig.VERSION_NAME)) {
                    release = latest
                    status = "Доступна версия " + latest.version
                } else status = "Установлена актуальная версия"
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { status = "Не удалось проверить обновления. Повторите попытку." }
            finally { checking = false }
        }
    }
    fun download() {
        val item = release ?: return
        if (downloading || checking) return
        downloading = true
        progress = 0
        status = "Загрузка обновления"
        job = scope.launch {
            try {
                apk = downloadRelease(context, item) { progress = it }
                status = "APK проверен и готов к установке"
            } catch (e: CancellationException) {
                status = "Загрузка отменена"
                throw e
            } catch (_: Exception) {
                status = "Не удалось загрузить или проверить APK. Повторите попытку."
            } finally { downloading = false }
        }
    }
    if (visible) {
        Button(onClick = {
            open = true
            if (!checking && !downloading && release == null) checkRelease()
        }, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth().heightIn(min = 48.dp),
            shape = PlayerShape) {
            Text(if (downloading) "Загрузка · " + progress + "%" else "Обновления")
        }
    }
    if (open) AlertDialog(
        onDismissRequest = { if (!downloading && !checking) open = false },
        title = { Text("Обновления HI-FI") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Установлена версия " + BuildConfig.VERSION_NAME, color = HifiColors.Secondary)
                Text(status)
                if (checking) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                if (downloading) {
                    LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
                    Text(if (progress == 100) "Проверка APK…" else progress.toString() + "%")
                }
            }
        },
        confirmButton = {
            when {
                downloading || checking -> {}
                apk != null -> TextButton(onClick = { install() }) { Text("Установить") }
                release != null -> TextButton(onClick = { download() }) { Text("Скачать") }
                else -> TextButton(onClick = { checkRelease() }) { Text("Проверить") }
            }
        },
        dismissButton = {
            TextButton(onClick = {
                if (downloading || checking) {
                    job?.cancel()
                    status = "Отменено"
                } else open = false
            }) { Text(if (downloading || checking) "Отмена" else "Закрыть") }
        },
        containerColor = HifiColors.Panel,
        titleContentColor = HifiColors.Text,
        textContentColor = HifiColors.Text
    )
}
