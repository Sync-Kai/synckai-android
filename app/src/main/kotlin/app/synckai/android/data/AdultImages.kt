package app.synckai.android.data

import android.content.Context
import app.synckai.android.R
import coil3.map.Mapper
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import java.io.File
import java.io.IOException

/** À la place de l'image d'un titre pour adultes. L'adresse ne mène nulle part : `HiddenImage` y met le dessin de SyncKai. */
const val HIDDEN_IMAGE = "https://hidden.invalid/"

val HiddenImage = Mapper<String, Int> { address, _ -> R.drawable.cover_hidden.takeIf { address == HIDDEN_IMAGE } }

private val COVERS = setOf("coverImage", "main_picture", "image")

/** Des personnes, pas des dessins de l'anime : leur portrait reste. */
private val PEOPLE = setOf("voiceActors", "staff", "reviews", "harsh")
private const val ADULT_GENRE = "Hentai"

/**
 * La réponse d'AniList ou de MyAnimeList sans les images des titres pour adultes, ni celles de leurs personnages. Le reste ne change pas : ces titres se suivent comme les autres.
 * Placé à l'arrivée des réponses, il vaut pour tous les écrans ; il faut seulement demander `isAdult` (`nsfw,rating` chez MyAnimeList) à côté de chaque image.
 */
internal fun JsonObject.withoutAdultImages(): JsonObject = cleaned(false)

private fun JsonObject.cleaned(inAdult: Boolean): JsonObject {
    val adult = isForAdults() ?: inAdult
    return JsonObject(
        mapValues { (key, value) ->
            when {
                adult && key in COVERS -> value.masked()
                adult && key == "bannerImage" -> JsonNull
                else -> value.cleaned(adult && key !in PEOPLE)
            }
        },
    )
}

private fun JsonElement.cleaned(inAdult: Boolean): JsonElement = when (this) {
    is JsonObject -> cleaned(inAdult)
    is JsonArray -> JsonArray(map { it.cleaned(inAdult) })
    is JsonPrimitive -> this
}

private fun JsonElement.masked(): JsonElement = if (this is JsonObject) JsonObject(mapValues { (key, value) -> if (key == "color") value else JsonPrimitive(HIDDEN_IMAGE) }) else this

/** `null` : ce n'est pas un titre, ou rien ne le dit. */
private fun JsonObject.isForAdults(): Boolean? {
    if ((this["genres"] as? JsonArray)?.any { (it as? JsonPrimitive)?.contentOrNull == ADULT_GENRE } == true) return true
    val nsfw = text("nsfw")
    val rating = text("rating")
    return (this["isAdult"] as? JsonPrimitive)?.booleanOrNull ?: if (nsfw == null && rating == null) null else nsfw == "black" || rating == "rx"
}

private fun JsonObject.text(key: String) = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

private val KEPT_COVER = Regex(""""cover":"https://[^"]*"""")
/** Lues de temps en temps : sans leur date remise au début, leurs places resteraient vides. */
private val DATED = listOf("series.json", "mal-series.json", "announced.json")
private val KEPT_LISTS = DATED + listOf("bell.json", "entries.json")

/** Seule la date de la lecture change, pas celles des épisodes. Jamais lue, la liste n'en a pas. */
private fun String.readAgain(): String {
    val kept = apiJson.parseToJsonElement(this) as? JsonObject ?: return this
    return if ("at" in kept) JsonObject(kept + ("at" to JsonPrimitive(1))).toString() else this
}

/** Une seule fois : ce que les versions d'avant ont gardé ne dit pas quels titres sont pour adultes. Les images reviennent à la prochaine lecture. À appeler avant d'ouvrir ces fichiers. */
internal fun forgetOldCovers(context: Context) {
    val done = File(context.filesDir, "covers-checked")
    if (done.exists()) return
    try {
        File(context.cacheDir, "anilist").deleteRecursively()
        KEPT_LISTS.map { File(context.filesDir, "datastore/$it") }.filter { it.exists() }.forEach { file ->
            val bare = file.readText().replace(KEPT_COVER, """"cover":null""")
            val draft = File(file.path + ".new")
            draft.writeText(if (file.name in DATED) bare.readAgain() else bare)
            draft.renameTo(file)
        }
        done.createNewFile()
    } catch (_: IOException) {
        // Disque plein : ce sera pour le prochain démarrage
    } catch (_: SerializationException) {
        // Fichier abîmé : `jsonStore` le remplacera
    }
}
