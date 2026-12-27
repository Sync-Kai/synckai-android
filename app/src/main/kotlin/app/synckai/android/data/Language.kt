package app.synckai.android.data

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.icu.text.DisplayContext
import android.icu.text.LocaleDisplayNames
import android.icu.util.ULocale
import android.os.Build
import android.os.LocaleList
import androidx.core.content.edit
import java.text.Collator
import java.text.Normalizer
import java.util.Locale

/** Les langues traduites (`values` et `values-*`). */
private val TAGS = listOf("en", "fr", "de", "es", "es-419", "it", "pt-BR", "ja", "pl")
private const val STORE = "language"
private const val TAG = "tag"
private val ACCENTS = Regex("\\p{M}")

/** `translated` : nom dans la langue affichée, `null` s'il est le même. */
data class Language(val tag: String, val name: String, val translated: String?)

/** Triées par leur propre nom : même ordre quelle que soit la langue affichée. */
fun languages(display: Locale): List<Language> = TAGS.map { tag ->
    val name = languageName(tag)
    Language(tag, name, languageName(tag, display).takeIf { it != name })
}.sortedWith(compareBy(Collator.getInstance(Locale.ENGLISH), Language::name))

fun List<Language>.matching(query: String): List<Language> = query.folded().let { text ->
    filter { language -> listOfNotNull(language.name, language.translated, language.tag).any { text in it.folded() } }
}

private fun String.folded() = Normalizer.normalize(trim(), Normalizer.Form.NFD).replace(ACCENTS, "").lowercase(Locale.ROOT)

fun languageName(tag: String, display: Locale = Locale.forLanguageTag(tag)): String =
    LocaleDisplayNames.getInstance(ULocale.forLocale(display), DisplayContext.DIALECT_NAMES)
        // Espagnol d'Espagne, face à celui d'Amérique latine
        .localeDisplayName(if (tag == "es") "es-ES" else tag)
        .replaceFirstChar { it.titlecase(display) }

/** Traduction qu'Android affiche pour `locale`. */
fun languageOf(locale: Locale): String? = when (locale.language) {
    "es" -> if (locale.country in setOf("", "ES")) "es" else "es-419"
    else -> TAGS.find { Locale.forLanguageTag(it).language == locale.language }
}

/**
 * Langue choisie dans SyncKai, `null` pour suivre le téléphone. Android 13 et plus la garde lui-même, et la montre aussi dans ses réglages.
 * shortcut: un choix fait sur Android 12 est perdu en passant à Android 13, à recopier si des personnes s'en plaignent.
 */
var Context.language: String?
    get() = if (Build.VERSION.SDK_INT >= 33) getSystemService(LocaleManager::class.java).applicationLocales.takeUnless { it.isEmpty }?.let { languageOf(it[0]) }
    else getSharedPreferences(STORE, Context.MODE_PRIVATE).getString(TAG, null)
    set(tag) {
        if (Build.VERSION.SDK_INT >= 33) getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags(tag.orEmpty())
        else getSharedPreferences(STORE, Context.MODE_PRIVATE).edit { putString(TAG, tag) }
    }

/** Langue que donne « Automatique ». */
val Context.phoneLanguage: String
    get() = phoneLocales.let { all -> (0 until all.size()).firstNotNullOfOrNull { languageOf(all[it]) } } ?: "en"

private val Context.phoneLocales: LocaleList
    get() = if (Build.VERSION.SDK_INT >= 33) getSystemService(LocaleManager::class.java).systemLocales else Resources.getSystem().configuration.locales

/** Avant Android 13, rien n'applique la langue choisie à notre place, ni aux écrans ni aux notifications. */
fun Context.inLanguage(): Context {
    if (Build.VERSION.SDK_INT >= 33) return this
    val tag = language
    // Pour les nombres, écrits dans la langue par défaut
    Locale.setDefault(tag?.let(Locale::forLanguageTag) ?: phoneLocales[0])
    if (tag == null) return this
    return createConfigurationContext(
        Configuration().apply {
            // 0 : garde la taille de texte du téléphone
            fontScale = 0f
            setLocale(Locale.forLanguageTag(tag))
        },
    )
}
