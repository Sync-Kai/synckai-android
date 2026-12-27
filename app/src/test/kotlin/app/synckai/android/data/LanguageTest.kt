package app.synckai.android.data

import androidx.test.core.app.ApplicationProvider
import app.synckai.android.R
import app.synckai.android.SyncKaiApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.text.NumberFormat
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr")
class LanguageTest {
    private val inFrench = languages(Locale.FRENCH)

    @Test fun names() {
        assertEquals(
            listOf("Deutsch", "English", "Español de España", "Español latinoamericano", "Français", "Italiano", "Polski", "Português (Brasil)", "日本語"),
            inFrench.map { it.name.replace("Português brasileiro", "Português (Brasil)") },
        )
        assertEquals("Allemand", inFrench.first().translated)
        assertNull(inFrench.single { it.tag == "fr" }.translated)
    }

    @Test fun search() {
        fun found(query: String) = inFrench.matching(query).map { it.tag }
        assertEquals(9, found(" ").size)
        assertEquals(listOf("es", "es-419"), found("ESPAGNOL"))
        assertEquals(listOf("fr"), found("francais"))
        assertEquals(listOf("ja"), found("japonais"))
        assertEquals(emptyList<String>(), found("klingon"))
    }

    /** Les réglages d'Android ajoutent la région : « fr-BE ». */
    @Test fun regions() {
        assertEquals(listOf("fr", "es", "es-419", "pt-BR", null), listOf("fr-BE", "es-ES", "es-MX", "pt-PT", "nl").map { languageOf(Locale.forLanguageTag(it)) })
    }

    @Test @Config(sdk = [31]) fun beforeAndroid13() {
        val before = Locale.getDefault()
        val app = ApplicationProvider.getApplicationContext<SyncKaiApp>()
        try {
            app.language = "de"
            assertEquals("de", app.language)
            assertEquals("Sprache", app.inLanguage().getString(R.string.settings_language))
            assertEquals("7,5", NumberFormat.getInstance().format(7.5))
            app.language = null
            assertEquals("Langue", app.inLanguage().getString(R.string.settings_language))
        } finally {
            Locale.setDefault(before)
        }
    }
}
