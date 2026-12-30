package app.synckai.android.data

import app.synckai.android.core.list.Like
import app.synckai.android.core.sync.ListStatus
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/** Par adresse de fiche : le type d'AniList, et le nom de ses favoris. */
private val LOVABLE = mapOf("anime" to ("Media" to "anime"), "character" to ("Character" to "characters"), "staff" to ("Staff" to "staff"), "studio" to ("Studio" to "studios"))

internal fun lovedQuery(kind: String) = "query(\$id:Int){it:${LOVABLE.getValue(kind).first}(id:\$id){isFavourite favourites}}"

/** Bascule : AniList ne sait qu'inverser. */
internal fun toggleLovedQuery(kind: String) = "mutation(\$id:Int){ToggleFavourite(${kind}Id:\$id){${LOVABLE.getValue(kind).second}(perPage:1){pageInfo{total}}}}"

internal fun parseLoved(data: JsonObject): Like? = data.read("it", RawLoved.serializer())?.let { Like(it.favourites, it.isFavourite) }

internal const val ORIGIN_ENTRY = "query(\$id:Int){Media(id:\$id,type:MANGA){id mediaListEntry{id status progress}}}"
internal const val PLAN_ORIGIN = "mutation(\$id:Int){SaveMediaListEntry(mediaId:\$id,status:PLANNING){id status progress}}"

/** L'œuvre d'origine dans la liste de la personne. */
@Serializable data class OriginEntry(val id: Int, val status: ListStatus? = null, val progress: Int = 0)

/** `null` : pas de réponse. `entry` : `null` quand elle n'est pas dans la liste. */
class OriginRead(val entry: OriginEntry?)

internal fun parseOriginEntry(data: JsonObject): OriginRead? = data.read("Media", RawOrigin.serializer())?.let { OriginRead(it.mediaListEntry) }

internal fun parseOriginPlanned(data: JsonObject): OriginEntry? = data.read("SaveMediaListEntry", OriginEntry.serializer())

@Serializable private data class RawLoved(val isFavourite: Boolean, val favourites: Int = 0)
@Serializable private data class RawOrigin(val id: Int, val mediaListEntry: OriginEntry? = null)
