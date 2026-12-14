package app.baniforall.ui.settings

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.baniforall.data.Backup
import app.baniforall.data.BackupException
import app.baniforall.data.BackupRepository
import app.baniforall.ui.components.PageScaffold
import app.baniforall.ui.components.backupRepository
import app.baniforall.ui.components.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/*
 * Settings > Backup (our spec, Dec 2026): export everything the person has
 * made or chosen to one JSON file, or import one. Files go through Android's
 * own file picker ("Save to…", "Open…"), which needs no permission: the app
 * touches only the file picked. See BackupRepository for the format and rules.
 */

/** A backup is a few KB; anything far bigger isn't ours. */
private const val MAX_FILE_BYTES = 4 * 1024 * 1024

@Composable
fun BackupScreen(onBack: () -> Unit) {
    val backup = backupRepository()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<Backup?>(null) } // checked, awaiting confirmation
    var error by remember { mutableStateOf<String?>(null) }

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult // picker closed
        scope.launch {
            val saved = runCatching {
                withContext(Dispatchers.IO) { write(context, uri, backup.export()) }
            }
            toast(context, if (saved.isSuccess) "Backup saved" else "Couldn’t save the backup")
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val text = withContext(Dispatchers.IO) { read(context, uri) }
                pending = backup.parse(text)
            } catch (e: BackupException) {
                error = e.message
            } catch (e: Exception) {
                error = "Couldn’t read that file."
            }
        }
    }

    PageScaffold("Backup", onBack) {
        Text(
            "Keep a copy of your bookmarks, trackers, recent searches and settings, or move them to another phone.",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            SettingsLink(
                icon = Icons.Outlined.FileUpload,
                title = "Export",
                summary = "Save everything to a file",
                shape = RoundedCornerShape(16.dp, 16.dp, 4.dp, 4.dp),
                onClick = { exporter.launch(BackupRepository.fileName()) },
            )
            SettingsLink(
                icon = Icons.Outlined.FileDownload,
                title = "Import",
                summary = "Replace with a saved backup",
                shape = RoundedCornerShape(4.dp, 4.dp, 16.dp, 16.dp),
                // Any type: phones and cloud drives label .json files differently; the file is checked anyway.
                onClick = { importer.launch(arrayOf("*/*")) },
            )
        }
        Text(
            "The file is plain text: anyone who has it can read your bookmarks and trackers. It holds no gurbani, only " +
                "references to it, so it works with any version of the app’s gurbani data.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }

    pending?.let { found ->
        val (replaced, kept) = found.summary()
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("Import this backup?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    found.exportedAt?.let { savedOn(it) }?.let { Text("Saved on $it.") }
                    Text("This replaces what’s on this phone:")
                    replaced.forEach { Text("•  $it") }
                    if (kept.isNotEmpty()) Text("The file has no ${kept.joinToString(", ")}: those stay as they are.")
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    pending = null
                    scope.launch {
                        val done = runCatching { backup.import(found) }
                        toast(context, if (done.isSuccess) "Backup imported" else "Couldn’t import the backup")
                    }
                }) { Text("Import") }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("Cancel") } },
        )
    }
    error?.let { message ->
        AlertDialog(
            onDismissRequest = { error = null },
            title = { Text("Can’t import") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { error = null }) { Text("OK") } },
        )
    }
}

/** "14 Dec 2026", in the phone's own date style, or null if unreadable. */
private fun savedOn(exportedAt: String): String? = runCatching {
    Instant.parse(exportedAt).atZone(ZoneId.systemDefault()).toLocalDate()
        .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
}.getOrNull()

private fun write(context: Context, uri: Uri, text: String) {
    // "wt": replace the file if the person picked an existing one.
    context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) }
}

private fun read(context: Context, uri: Uri): String {
    val out = ByteArrayOutputStream()
    context.contentResolver.openInputStream(uri)!!.use { input ->
        val buffer = ByteArray(8192)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            out.write(buffer, 0, n)
            if (out.size() > MAX_FILE_BYTES) throw BackupException("This file is too big to be a Bani For All backup.")
        }
    }
    return out.toString(Charsets.UTF_8.name())
}
