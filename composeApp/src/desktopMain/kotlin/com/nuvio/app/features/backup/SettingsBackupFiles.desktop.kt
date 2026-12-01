package com.nuvio.app.features.backup

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import java.awt.FileDialog
import java.awt.Frame
import java.nio.file.Files
import java.nio.file.Path
import javax.swing.SwingUtilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal actual fun rememberSettingsBackupExporter(
    onResult: (Result<Boolean>) -> Unit,
): (fileName: String, content: String) -> Unit {
    val scope = rememberCoroutineScope()
    val latestResult = rememberUpdatedState(onResult)
    return { fileName, content ->
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val target = pickFile(title = "Export settings", mode = FileDialog.SAVE, suggestedName = fileName)
                        ?: return@runCatching false
                    val path = if (target.fileName.toString().endsWith(".json", ignoreCase = true)) {
                        target
                    } else {
                        target.resolveSibling("${target.fileName}.json")
                    }
                    Files.writeString(path, content)
                    true
                }
            }
            latestResult.value(result)
        }
    }
}

@Composable
internal actual fun rememberSettingsBackupImporter(
    onResult: (Result<String?>) -> Unit,
): () -> Unit {
    val scope = rememberCoroutineScope()
    val latestResult = rememberUpdatedState(onResult)
    return {
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val path = pickFile(title = "Import settings", mode = FileDialog.LOAD, suggestedName = null)
                        ?: return@runCatching null
                    require(Files.size(path) <= MAX_SETTINGS_BACKUP_BYTES) { "Backup file is too large" }
                    Files.readString(path)
                }
            }
            latestResult.value(result)
        }
    }
}

/** Shows the native file dialog on the AWT event thread; returns null when cancelled. */
private fun pickFile(title: String, mode: Int, suggestedName: String?): Path? {
    var picked: Path? = null
    SwingUtilities.invokeAndWait {
        val dialog = FileDialog(null as Frame?, title, mode).apply {
            if (suggestedName != null) file = suggestedName
            if (mode == FileDialog.LOAD) setFilenameFilter { _, name -> name.endsWith(".json", ignoreCase = true) }
            isVisible = true
        }
        picked = dialog.file?.let { Path.of(dialog.directory, it) }
    }
    return picked
}
