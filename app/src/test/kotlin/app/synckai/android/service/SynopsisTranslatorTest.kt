package app.synckai.android.service

import kotlinx.coroutines.runBlocking
import androidx.test.core.app.ApplicationProvider
import app.synckai.android.data.Journal
import app.synckai.android.data.SynopsisEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SynopsisTranslatorTest {
    private var here = false
    private var offline = false
    private val calls = mutableListOf<String>()
    private val engine = object : SynopsisEngine {
        override suspend fun ready(language: String) = here
        override suspend fun download(language: String) {
            if (offline) throw IOException()
            calls += "télécharger"
            here = true
        }
        override suspend fun translate(text: String, language: String): String {
            calls += "traduire"
            return "$language : $text"
        }
        override suspend fun languages(): List<String> = if (offline) throw IOException() else if (here) listOf("fr") else emptyList()
        override suspend fun remove(language: String) {
            calls += "retirer"
            here = false
        }
    }
    private val translator = SynopsisTranslator(CoroutineScope(Dispatchers.Unconfined), engine, Journal(ApplicationProvider.getApplicationContext()) { false })
    private val step get() = translator.state.value?.step

    @Test fun nothingIsDownloadedWithoutAsking() {
        translator.translate("1", "Story", "fr")
        assertEquals(TranslationStep.ASKING, step)
        translator.close()
        assertNull(translator.state.value)
        assertEquals(emptyList<String>(), calls)
        translator.translate("1", "Story", "fr", accepted = true)
        assertEquals(SynopsisTranslation("1", "fr", TranslationStep.DONE, "fr : Story"), translator.state.value)
        // La langue est là : plus de question, et une fiche déjà traduite ne l'est pas deux fois
        translator.translate("2", "Other", "fr")
        translator.translate("1", "Story", "fr")
        assertEquals("fr : Story", translator.state.value?.text)
        assertEquals(listOf("télécharger", "traduire", "traduire"), calls)
    }

    @Test fun aRemovedLanguageIsAskedForAgain() = runBlocking {
        translator.translate("1", "Story", "fr", accepted = true)
        assertEquals(listOf("fr"), translator.languages())
        assertEquals(emptyList<String>(), translator.remove("fr"))
        translator.translate("2", "Other", "fr")
        assertEquals(TranslationStep.ASKING, step)
        offline = true
        assertEquals("ML Kit ne répond pas", emptyList<String>(), translator.languages())
    }

    @Test fun offline() {
        offline = true
        translator.translate("1", "Story", "fr", accepted = true)
        assertEquals(TranslationStep.FAILED, step)
        // Réessayer redemande l'accord : la langue n'est toujours pas là
        translator.translate("1", "Story", "fr")
        assertEquals(TranslationStep.ASKING, step)
    }
}
