package app.synckai.android.service

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

private const val WEEK = 7 * 86_400_000L

class AutoCopyTest {
    /** Dossiers en mémoire : nom et contenu de chaque fichier. */
    private class FakeFolders : CopyFolders {
        val files = mutableMapOf("photo" to ("Vacances.jpg" to ""), "autre" to ("synckai-auto-2020-01-01-000000.json" to "d'un autre téléphone"))
        val access = mutableListOf<String>()
        var lost = false
        var full = false
        private var number = 0

        override fun keepAccess(folder: String) { access += folder }
        override fun release(folder: String) { access -= folder }
        override fun create(folder: String, name: String) = if (lost) null else "n${++number}".also { files[it] = name to "" }
        override fun write(folder: String, file: String, text: String) = !full && true.also { files[file] = files.getValue(file).first to text }
        override fun names(folder: String) = files.mapValues { it.value.first }
        override fun delete(folder: String, file: String) = files.remove(file) != null
    }

    private val folders = FakeFolders()
    private val store = MemoryStore(AutoCopyState())
    private val start = 1_798_340_000_000L
    private val copier = AutoCopy(CoroutineScope(Dispatchers.Unconfined), store, folders) { "copie" }
    private val ours get() = folders.files.keys - setOf("photo", "autre")

    @Test fun offUntilAFolderIsChosen() = runBlocking {
        copier.copyIfDue(start)
        assertEquals(emptySet<String>(), ours)
        copier.choose("A", start).join()
        assertEquals("la première part tout de suite", "copie", folders.files.getValue("n1").second)
        assertEquals(AutoCopyState(on = true, folder = "A", last = start, written = listOf("n1")), store.data.value)
        copier.copyIfDue(start + WEEK - 1)
        assertEquals(setOf("n1"), ours)
        copier.copyIfDue(start + WEEK)
        assertEquals(setOf("n1", "n2"), ours)
        copier.stop().join()
        copier.copyIfDue(start + 5 * WEEK)
        assertEquals("éteinte", setOf("n1", "n2") to emptyList<String>(), ours to folders.access)
    }

    @Test fun keepsFourAndNothingElseLeaves() = runBlocking {
        copier.choose("A", start).join()
        repeat(6) { copier.copyIfDue(start + (it + 1) * WEEK) }
        assertEquals(setOf("n4", "n5", "n6", "n7"), ours)
        assertEquals(listOf("n4", "n5", "n6", "n7"), store.data.value.written)
        assertEquals(setOf("photo", "autre"), folders.files.keys - ours)
        // Éteinte puis rallumée sur le même dossier : ses copies sont toujours reconnues
        copier.stop().join()
        copier.choose("A", start + 7 * WEEK).join()
        assertEquals(setOf("n5", "n6", "n7", "n8"), ours)
        copier.choose("B", start + 8 * WEEK).join()
        assertEquals("celles de l'ancien dossier restent", listOf("n9") to setOf("n5", "n6", "n7", "n8", "n9"), store.data.value.written to ours)
        assertEquals(listOf("B"), folders.access)
    }

    @Test fun aLostFolderThenAFullOne() = runBlocking {
        copier.choose("A", start).join()
        folders.lost = true
        copier.copyIfDue(start + WEEK)
        assertEquals("la date reste celle de la dernière vraie copie", CopyProblem.LOST to start, store.data.value.let { it.problem to it.last })
        folders.lost = false
        folders.full = true
        copier.copyIfDue(start + WEEK + 1)
        assertEquals(CopyProblem.FAILED to setOf("n1"), store.data.value.problem to ours)
        folders.full = false
        copier.copyIfDue(start + WEEK + 2)
        assertEquals(null to start + WEEK + 2, store.data.value.let { it.problem to it.last })
        assertEquals(2, ours.size)
    }
}
