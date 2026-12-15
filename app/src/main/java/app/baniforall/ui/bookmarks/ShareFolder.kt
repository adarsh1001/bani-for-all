package app.baniforall.ui.bookmarks

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import app.baniforall.data.BackupRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Opens Android's share sheet with a folder's file ([json], from
 * [BackupRepository.exportFolder]), named after the folder. The app picked
 * there may read that one file and nothing else (a FileProvider, so no
 * permission is needed).
 */
suspend fun shareFolder(context: Context, folderName: String, json: String) {
    val uri = withContext(Dispatchers.IO) {
        // The folder in res/xml/shared_files.xml. Only the latest shared file is kept.
        val dir = File(context.cacheDir, "shared")
        dir.deleteRecursively()
        dir.mkdirs()
        val file = File(dir, BackupRepository.folderFileName(folderName))
        file.writeText(json)
        FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    }
    val send = Intent(Intent.ACTION_SEND)
        .setType("application/json")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    // The share sheet itself also reads the file's name, through the clip.
    send.clipData = ClipData.newRawUri(null, uri)
    context.startActivity(Intent.createChooser(send, null))
}
