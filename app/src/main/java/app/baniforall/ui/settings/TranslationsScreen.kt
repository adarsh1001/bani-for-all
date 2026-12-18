package app.baniforall.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.baniforall.data.Translation
import app.baniforall.data.TranslationException
import app.baniforall.data.fileSize
import app.baniforall.ui.components.PageScaffold
import app.baniforall.ui.components.toast
import app.baniforall.ui.components.translationsRepository
import app.baniforall.ui.theme.GurmukhiFont
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/*
 * Settings > Translations (our spec, Dec 2026): the teekas and translations
 * that can be added, by script ("Gurmukhi" for now), and the ones on this
 * phone. The app has no internet access, so each is a file: Download opens
 * our release in the browser, and Import (Android's file picker, no
 * permission) brings it in. Opening the downloaded file with the app does the
 * same at once. Only our exact released files are accepted: see
 * TranslationsRepository. Showing them in the reader comes later.
 */

/**
 * [openedFile]: a translation file opened with the app from elsewhere (the
 * browser's downloads), imported straight away; [onOpenedFileDone] is called
 * once that's over.
 */
@Composable
fun TranslationsScreen(onBack: () -> Unit, openedFile: Uri? = null, onOpenedFileDone: () -> Unit = {}) {
    val translations = translationsRepository()
    val installed by translations.installed.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    var importing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<Translation?>(null) }

    suspend fun import(file: Uri) {
        importing = true
        try {
            val added = context.contentResolver.openInputStream(file)!!.use { translations.import(it) }
            toast(context, "“${added.nameEn}” added")
        } catch (e: CancellationException) {
            throw e // the page was closed: nothing went wrong
        } catch (e: TranslationException) {
            error = e.message
        } catch (e: Exception) {
            error = "Couldn’t read that file."
        } finally {
            importing = false
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch { import(uri) }
    }
    // Any type: phones label downloaded files differently; the file is checked anyway.
    val pick = { if (!importing) picker.launch(arrayOf("*/*")) }
    // Opening the file with our app is the go-ahead: imported at once.
    LaunchedEffect(openedFile) {
        if (openedFile == null) return@LaunchedEffect
        import(openedFile)
        onOpenedFileDone()
    }

    PageScaffold("Translations", onBack) {
        Text(
            "Read gurbani with a teeka or translation. Bani For All never goes online, so each one comes as a " +
                "file: download it in your browser, then come back to this page and import it.",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        val added = translations.catalog.filter { it.id in installed }
        if (added.isNotEmpty()) {
            SectionLabel("On this phone")
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                added.forEachIndexed { i, t ->
                    InstalledRow(t, installed.getValue(t.id), rowShape(i, added.size)) { deleting = t }
                }
            }
        }

        translations.catalog.groupBy { it.script }.forEach { (script, list) ->
            SectionLabel(script)
            list.forEach { t ->
                TranslationCard(
                    translation = t,
                    isInstalled = t.id in installed,
                    importing = importing,
                    onDownload = {
                        // With no browser installed, openUri throws.
                        if (runCatching { uriHandler.openUri(t.downloadUrl) }.isFailure) {
                            toast(context, "No browser found to download the file")
                        }
                    },
                    onImport = pick,
                )
            }
        }
    }

    error?.let { message ->
        AlertDialog(
            onDismissRequest = { error = null },
            title = { Text("Can’t import") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { error = null }) { Text("OK") } },
        )
    }
    deleting?.let { t ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete ${t.nameEn}?") },
            text = { Text("It’s removed from this phone. You can download and import it again at any time.") },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    scope.launch {
                        translations.delete(t)
                        toast(context, "“${t.nameEn}” deleted")
                    }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        )
    }
}

/** One group's corners: round outside, tight where rows meet (as the settings menu). */
private fun rowShape(index: Int, size: Int) = RoundedCornerShape(
    topStart = if (index == 0) 16.dp else 4.dp,
    topEnd = if (index == 0) 16.dp else 4.dp,
    bottomStart = if (index == size - 1) 16.dp else 4.dp,
    bottomEnd = if (index == size - 1) 16.dp else 4.dp,
)

/** A translation on this phone: its names, file size and Delete. */
@Composable
private fun InstalledRow(t: Translation, bytes: Long, shape: RoundedCornerShape, onDelete: () -> Unit) {
    Surface(shape = shape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            IconBadge(Icons.Outlined.CheckCircle, 40.dp)
            Column(Modifier.weight(1f)) {
                Text(t.namePa, style = MaterialTheme.typography.bodyLarge.copy(fontFamily = GurmukhiFont))
                Text(
                    "${t.nameEn} · ${fileSize(bytes)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.Delete, contentDescription = "Delete ${t.nameEn}")
            }
        }
    }
}

/** A translation that can be added: what it is, then Download and Import (or that it's added). */
@Composable
private fun TranslationCard(
    translation: Translation,
    isInstalled: Boolean,
    importing: Boolean,
    onDownload: () -> Unit,
    onImport: () -> Unit,
) {
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconBadge(Icons.AutoMirrored.Outlined.MenuBook, 36.dp)
                Column {
                    Text(
                        translation.namePa,
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = GurmukhiFont),
                    )
                    Text(
                        translation.nameEn,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                translation.about,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (isInstalled) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        "Added to this phone",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            } else {
                Step(1, "Download the file (${fileSize(translation.bytes)}). It opens in your browser.")
                FilledTonalButton(onClick = onDownload, modifier = Modifier.fillMaxWidth()) {
                    Text("Download")
                    Icon(
                        Icons.AutoMirrored.Outlined.OpenInNew,
                        contentDescription = "Opens in your browser",
                        modifier = Modifier.padding(start = 8.dp).size(18.dp),
                    )
                }
                Step(2, "Come back here and import the downloaded file.")
                Button(onClick = onImport, enabled = !importing, modifier = Modifier.fillMaxWidth()) {
                    if (importing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = LocalContentColor.current,
                        )
                        Text("Importing…", Modifier.padding(start = 8.dp))
                    } else {
                        Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Import", Modifier.padding(start = 8.dp))
                    }
                }
            }
        }
    }
}

/** "1  Download the file…": a numbered step, its number in the accent color. */
@Composable
private fun Step(number: Int, text: String) {
    Row(Modifier.padding(top = 4.dp)) {
        Text(
            "$number",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.width(20.dp),
        )
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}
