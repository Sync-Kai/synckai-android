package app.synckai.android.data

import app.synckai.android.core.matching.pick
import app.synckai.android.core.matching.EntryAnswer
import app.synckai.android.core.matching.EntryChoice
import app.synckai.android.core.matching.of
import app.synckai.android.core.matching.with
import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Platform
import app.synckai.android.core.tracking.Confidence
import app.synckai.android.core.tracking.Watched
import app.synckai.android.service.AutoCopyState
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.SerialKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupTest {
    private fun choice(id: Int, progress: Int?) = EntryChoice(id, "Fiche $id", "TV", 12, 2024, progress)
    private fun answer(id: Int, season: Int?, number: Int, byUser: Boolean = true, progress: Int? = number) = EntryAnswer(Platform.DISNEY, "Série", season, number, choice(id, progress), emptyList(), byUser)
    private fun entries(vararg answers: EntryAnswer) = answers.fold(emptyMap<String, EntryAnswer>()) { all, one -> all.with(one) }
    private val seen = Watched(Platform.DISNEY, "Série", Episode(1, 3, null), Confidence.SURE, 5_000)
    private val animes = emptyMap<String, AnimeAnswer>().with(AnimeAnswer(Platform.DISNEY, "The Boys", anime = false, byUser = true)).with(AnimeAnswer(Platform.DISNEY, "Vu par SyncKai", anime = false, byUser = false))
    private fun found(text: String) = (readBackup(text) as BackupReading.Found).backup
    private fun error(text: String) = (readBackup(text) as BackupReading.Failed).error

    @Test fun whatIsExportedComesBack() {
        val settings = Settings(thresholdPercent = 90, excluded = mapOf(1 to "Exclue"), ignored = setOf(Platform.NETFLIX), platformDelays = mapOf(Platform.ADN to 15))
        val text = backupOf(settings, animes, entries(answer(7, 1, 3), answer(8, 2, 1, byUser = false)), listOf(seen), "0.32.0", 1_000)
        val backup = found(text)
        assertEquals(settings, backup.settings)
        assertEquals("les choix de la personne seulement", listOf("The Boys") to listOf(7), backup.animes.values.map { it.series } to backup.entries.values.map { it.entry?.id })
        assertEquals(listOf(seen), backup.history)
        assertEquals(1_000L to "0.32.0", backup.exportedAt to backup.app)
    }

    /** Tous les champs possibles, vides ou non : un champ ajouté plus tard est vu aussi. Les valeurs d'une énumération n'en sont pas : `Reason.SESSION`. */
    private fun fields(of: SerialDescriptor, seen: MutableSet<String> = mutableSetOf()): Set<String> {
        if (seen.add(of.serialName) && of.kind != SerialKind.ENUM) for (index in 0 until of.elementsCount) fields(of.getElementDescriptor(index), seen).let { seen += "." + of.getElementName(index) }
        return seen
    }

    /** Ni compte, ni jeton, ni dossier de la copie automatique : la copie peut être rangée n'importe où. */
    @Test fun neverASignInNorTheChosenFolder() {
        val copied = Backup.serializer().descriptor
        assertEquals(listOf("format", "version", "exportedAt", "appVersion", "settings", "animes", "entries", "history"), List(copied.elementsCount, copied::getElementName))
        val fields = fields(copied)
        assertTrue("les réglages sont bien parcourus", ".thresholdPercent" in fields)
        assertEquals("champs d'un compte ou de la copie automatique", emptySet<String>(), fields intersect (fields(Account.serializer().descriptor) + fields(AutoCopyState.serializer().descriptor)).filter { it.startsWith(".") && it != ".0" }.toSet())
        assertEquals(emptyList<String>(), fields.filter { name -> listOf("token", "account", "session", "password", "folder", "uri").any { name.contains(it, ignoreCase = true) } })
    }

    @Test fun anythingElseIsRefused() {
        val text = backupOf(Settings(), emptyMap(), emptyMap(), emptyList(), "0.32.0", 1_000)
        assertEquals(BackupError.INVALID, error("pas du JSON"))
        assertEquals("un tableau", BackupError.OTHER_FILE, error("[]"))
        assertEquals("celle de l'extension", BackupError.OTHER_FILE, error("""{"format":"synckai-backup","version":1}"""))
        assertEquals(BackupError.VERSION, error(text.replace("\"version\":1", "\"version\":2")))
        assertEquals(BackupError.CORRUPTED, error("""{"format":"synckai-android-backup","version":1}"""))
        assertEquals(BackupError.CORRUPTED, error(text.replace("\"history\":[]", "\"history\":[{\"platform\":\"AUTRE\"}]")))
        assertEquals(BackupError.TOO_LARGE, error(" ".repeat(BACKUP_MAX_BYTES + 1)))
    }

    @Test fun addsWithoutOverwriting() {
        val file = entries(answer(70, 1, 5), answer(71, 2, 1), answer(-1, 3, 1), answer(72, 4, 1, progress = null))
        val merged = entries(answer(7, 1, 3)).withChoicesOf(file)
        fun entryOf(season: Int, number: Int) = merged.of(Platform.DISNEY, "Série", Episode(season, number, null))?.entry?.id
        assertEquals("le choix d'ici reste", 7, entryOf(1, 5))
        assertEquals(71, entryOf(2, 1))
        assertEquals("fiches impossibles", listOf(null, null), listOf(entryOf(3, 1), entryOf(4, 1)))
        val here = emptyMap<String, AnimeAnswer>().with(AnimeAnswer(Platform.DISNEY, "The Boys", anime = true, byUser = true))
        assertTrue(here.restoredFrom(animes).values.single().anime)
    }

    /** Une règle suit la sauvegarde avec la première fiche de la saison. */
    @Test fun aRuleComesBack() {
        val rule = EntryAnswer(Platform.DISNEY, "Série", 1, 15, null, emptyList()).pick(choice(8, 3))
        val file = found(backupOf(Settings(), emptyMap(), entries(answer(7, 1, 3), rule), emptyList(), "0.78.0", 1_000)).entries
        val restored = emptyMap<String, EntryAnswer>().withChoicesOf(file)
        assertEquals(listOf(7 to 12, 8 to 1, 8 to 12), listOf(12, 13, 24).map { number -> restored.of(Platform.DISNEY, "Série", Episode(1, number, null))?.entry?.let { it.id to it.progress } })
    }

    @Test fun importedEpisodesNeverLeave() {
        val merged = listOf(seen).restoredFrom(listOf(seen, seen.copy(at = 9_000, confirmedAt = 9_500)))
        assertEquals("le plus récent d'abord, sans doublon", listOf(9_000L, 5_000L), merged.map { it.at })
        assertEquals("celui d'ici ne change pas", listOf(true, false), merged.map { it.ignored })
        assertEquals(null, merged.first().confirmedAt)
    }

    @Test fun settingsStayCautious() {
        val here = Settings(welcomed = true, excluded = mapOf(1 to "Ici"), delays = mapOf(1 to 30)).withAutoSync(false, 0)
        val restored = here.restoredFrom(Settings(thresholdPercent = 5, excluded = mapOf(1 to "Fichier", 2 to "Autre"), delays = mapOf(1 to 60, 2 to 99_999), dormantDays = 30))
        assertEquals(mapOf(1 to "Ici", 2 to "Autre"), restored.excluded)
        assertEquals(mapOf(1 to 30, 2 to 10_080), restored.delays)
        assertEquals(listOf(true, false, 70, 30), listOf(restored.welcomed, restored.autoSync, restored.thresholdPercent, restored.dormantDays))
    }
}
