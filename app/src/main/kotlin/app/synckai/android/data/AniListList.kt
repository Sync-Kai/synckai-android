package app.synckai.android.data

import app.synckai.android.core.sync.ListEntry
import app.synckai.android.core.sync.ListUpdate
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.put

private const val ENTRY = "query(\$id:Int!){Media(id:\$id,type:ANIME){episodes mediaListEntry{status progress repeat}}}"
private const val SAVE = "mutation(\$id:Int!,\$progress:Int!,\$status:MediaListStatus!,\$repeat:Int){" +
    "SaveMediaListEntry(mediaId:\$id,progress:\$progress,status:\$status,repeat:\$repeat){status progress repeat}}"

/** Fiche et entrée de liste de la personne, lues juste avant d'écrire. */
@Serializable
data class ListMedia(val episodes: Int? = null, val mediaListEntry: ListEntry? = null)

/** Liste AniList de la personne connectée. */
class AniListList(private val api: AniListApi) {
    suspend fun read(token: String, mediaId: Int): ApiReply = api.query(ENTRY, token) { put("id", mediaId) }

    suspend fun save(token: String, mediaId: Int, update: ListUpdate.Write): ApiReply = api.query(SAVE, token) {
        put("id", mediaId)
        put("progress", update.progress)
        put("status", update.status.name)
        // Absent : le nombre de revisionnages reste inchangé
        update.repeat?.let { put("repeat", it) }
    }
}

/** `null` si la réponse n'a pas la forme attendue : dans le doute, rien n'est écrit. */
internal fun parseListMedia(data: JsonObject): ListMedia? = try {
    data["Media"]?.let { apiJson.decodeFromJsonElement(ListMedia.serializer(), it) }
} catch (_: SerializationException) {
    null
}
