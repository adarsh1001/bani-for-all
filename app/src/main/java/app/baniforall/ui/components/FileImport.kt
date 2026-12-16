package app.baniforall.ui.components

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import app.baniforall.data.BackupException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/** Our files are a few KB; anything far bigger isn't ours. */
private const val MAX_FILE_BYTES = 4 * 1024 * 1024

/**
 * [pick] opens Android's file picker. [open] reads a file we were given instead
 * (tapped in a chat, say) and passes its text on, reporting problems the same way.
 */
class FileImporter(val pick: () -> Unit, val open: suspend (file: Uri, onText: suspend (String) -> Unit) -> Unit)

/**
 * Importing one of our files (a backup, or a shared bookmark folder), with
 * Android's file picker, which needs no permission. The picked file's text
 * goes to [onText]; if that throws a [BackupException], or the file can't be
 * read, a dialog drawn here says why.
 */
@Composable
fun fileImporter(onText: suspend (String) -> Unit): FileImporter {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }
    val open: suspend (Uri, suspend (String) -> Unit) -> Unit = { uri, use ->
        try {
            use(withContext(Dispatchers.IO) { read(context, uri) })
        } catch (e: CancellationException) {
            throw e // the page was closed: nothing went wrong
        } catch (e: BackupException) {
            error = e.message
        } catch (e: Exception) {
            error = "Couldn’t read that file."
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult // picker closed
        scope.launch { open(uri, onText) }
    }
    error?.let { message ->
        AlertDialog(
            onDismissRequest = { error = null },
            title = { Text("Can’t import") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { error = null }) { Text("OK") } },
        )
    }
    // Any type: phones and cloud drives label .json files differently; the file is checked anyway.
    return FileImporter(pick = { picker.launch(arrayOf("*/*")) }, open = open)
}

private fun read(context: Context, uri: Uri): String {
    val out = ByteArrayOutputStream()
    context.contentResolver.openInputStream(uri)!!.use { input ->
        val buffer = ByteArray(8192)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            out.write(buffer, 0, n)
            if (out.size() > MAX_FILE_BYTES) throw BackupException("This file is too big to be from Bani For All.")
        }
    }
    return out.toString(Charsets.UTF_8.name())
}
