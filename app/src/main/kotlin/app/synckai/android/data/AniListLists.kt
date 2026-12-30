package app.synckai.android.data

import app.synckai.android.core.list.AnimeList
import app.synckai.android.core.list.ListAnime
import app.synckai.android.core.list.arranged
import app.synckai.android.core.sync.ListStatus
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import java.text.Collator

internal const val OWN_LISTS = "query(\$user:Int!){MediaListCollection(userId:\$user,type:ANIME){user{mediaListOptions{animeList{customLists}}}" +
    "lists{name isCustomList status entries{progress score(format:POINT_10_DECIMAL)createdAt completedAt{year}media{id isAdult episodes duration format averageScore genres startDate{year} title{userPreferred english}coverImage{medium}}}}}}"

/** Listes de la personne, par statut et personnalisées. `null` si la réponse n'a pas la forme attendue. */
internal fun parseOwnLists(data: JsonObject): List<AnimeList>? = data.read("MediaListCollection", OwnCollection.serializer())?.let { all ->
    all.lists.map { group ->
        AnimeList(group.status.takeUnless { group.isCustomList }, group.name.takeIf { group.isCustomList }, group.entries.map { it.toAnime() })
    }.arranged(all.user?.mediaListOptions?.animeList?.customLists.orEmpty(), Collator.getInstance()::compare)
}

/** Ceux dont le titre, affiché ou anglais, contient tous les mots cherchés. */
internal fun List<ListAnime>.matching(query: String): List<ListAnime> = matching(query) { listOfNotNull(it.title, it.english) }

/** Ceux dont un des textes contient tous les mots cherchés, sans tenir compte des accents ni des majuscules. */
internal fun <T> List<T>.matching(query: String, texts: (T) -> List<String>): List<T> {
    val words = query.withoutAccents().split(' ').filter { it.isNotBlank() }
    return if (words.isEmpty()) this else filter { one -> texts(one).any { text -> text.withoutAccents().let { plain -> words.all { plain.contains(it, ignoreCase = true) } } } }
}

/** « { "nom" : true } » : toutes les listes personnalisées, et si l'anime y est. Sans liste, AniList rend un tableau vide. */
internal fun JsonElement?.toCustomLists(): Map<String, Boolean> = (this as? JsonObject)?.mapValues { (_, on) -> (on as? JsonPrimitive)?.booleanOrNull == true }.orEmpty()

@Serializable private data class OwnCollection(val user: OwnUser? = null, val lists: List<OwnGroup> = emptyList())
@Serializable private data class OwnUser(val mediaListOptions: OwnOptions? = null)
@Serializable private data class OwnOptions(val animeList: OwnNames? = null)
@Serializable private data class OwnNames(val customLists: List<String>? = null)
@Serializable private data class OwnGroup(val name: String? = null, val isCustomList: Boolean = false, val status: ListStatus? = null, val entries: List<OwnListed> = emptyList())
@Serializable private data class OwnListed(val progress: Int = 0, val score: Double = 0.0, val createdAt: Long? = null, val completedAt: OwnYear? = null, val media: OwnAnime) {
    fun toAnime() = ListAnime(
        media.id, media.title.userPreferred ?: "#${media.id}", media.coverImage.medium.image(), progress, media.episodes, score, media.title.english,
        media.duration, media.format, media.genres, media.averageScore, (createdAt ?: 0) * 1000, media.startDate?.year, completedAt?.year != null,
    )
}
@Serializable private data class OwnAnime(val id: Int, val episodes: Int? = null, val duration: Int? = null, val format: String? = null, val averageScore: Int? = null, val genres: List<String> = emptyList(), val startDate: OwnYear? = null, val title: OwnTitle = OwnTitle(), val coverImage: OwnCover = OwnCover())
@Serializable private data class OwnYear(val year: Int? = null)
@Serializable private data class OwnTitle(val userPreferred: String? = null, val english: String? = null)
@Serializable private data class OwnCover(val medium: String? = null)
