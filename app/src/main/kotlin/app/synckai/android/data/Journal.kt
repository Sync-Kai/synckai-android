package app.synckai.android.data

import android.content.Context
import android.util.Log
import java.io.File
import java.io.IOException
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private const val MAX_BYTES = 500_000L
private val STAMP = DateTimeFormatter.ofPattern("dd/MM HH:mm:ss")

/** Journal de diagnostic, dans un fichier privé, seulement si la personne l'a activé. N'écrit que les changements. */
class Journal(context: Context, private val enabled: () -> Boolean) {
    private val file = File(context.filesDir, "journal.txt")
    private val lastLines = HashMap<String, String>()

    fun log(source: String, line: String) {
        if (!enabled() || lastLines.put(source, line) == line) return
        try {
            // Plein : la moitié la plus ancienne est abandonnée
            if (file.length() > MAX_BYTES) file.writeText(file.readText().takeLast((MAX_BYTES / 2).toInt()).substringAfter('\n'))
            file.appendText("${LocalDateTime.now().format(STAMP)}  $line\n")
        } catch (e: IOException) {
            Log.e("SyncKai", "Journal non écrit", e)
        }
    }

    fun read(): String = try { file.readText() } catch (_: IOException) { "" }

    fun clear() {
        file.delete()
        lastLines.clear()
    }
}
