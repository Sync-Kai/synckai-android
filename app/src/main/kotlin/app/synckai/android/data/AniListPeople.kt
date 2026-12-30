package app.synckai.android.data

import app.synckai.android.core.sync.ListEntry
import app.synckai.android.core.list.Voice
import app.synckai.android.core.list.HeardRole
import app.synckai.android.core.list.Birthday
import app.synckai.android.core.list.Person
import app.synckai.android.core.list.PersonKind
import app.synckai.android.core.list.PersonLink
import app.synckai.android.core.list.PersonRole
import app.synckai.android.core.list.plainSynopsis
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

private const val PERSON = "id siteUrl name{full native alternative}image{large}favourites isFavourite description(asHtml:false)age dateOfBirth{year month day}"
private const val ANIME = "node{id isAdult title{userPreferred}coverImage{medium}seasonYear}"

/** Fiches publiques, lues sans le compte. Les noms qui révèlent l'histoire (`alternativeSpoiler`) ne sont pas demandés. */
internal fun personQuery(kind: PersonKind): String = when (kind) {
    PersonKind.CHARACTER -> "query(\$id:Int){Character(id:\$id){$PERSON media(sort:POPULARITY_DESC,type:ANIME,perPage:25){edges{characterRole voiceActors(language:JAPANESE,sort:[RELEVANCE,ID]){id name{full}image{medium}}$ANIME}}}}"
    PersonKind.STAFF -> "query(\$id:Int){Staff(id:\$id){$PERSON primaryOccupations characterMedia(sort:POPULARITY_DESC,perPage:25){edges{characterRole characters{id name{full}image{medium}}$ANIME}}" +
        "staffMedia(sort:POPULARITY_DESC,type:ANIME,perPage:25){edges{staffRole $ANIME}}}}"
    PersonKind.STUDIO -> "query(\$id:Int){Studio(id:\$id){id siteUrl name favourites isFavourite media(sort:POPULARITY_DESC,isMain:true,perPage:25){edges{$ANIME}}}}"
    PersonKind.MEMBER -> MEMBER
}

/** Rôles d'un doubleur dans la liste de la personne. */
internal const val VOICE = "query(\$id:Int){Staff(id:\$id){id name{full}image{medium}characterMedia(onList:true,sort:POPULARITY_DESC,perPage:25){pageInfo{hasNextPage}" +
    "edges{characterRole characters{id name{full}image{medium}}node{id isAdult title{userPreferred}coverImage{medium}seasonYear mediaListEntry{status progress}}}}}}"

/** Seulement ce qu'elle a commencé à regarder. */
internal fun parseVoice(data: JsonObject): Voice? = data.read("Staff", RawStaffRoles.serializer())?.run {
    val heard = characterMedia.edges.mapNotNull { edge ->
        val entry = edge.node?.mediaListEntry?.takeIf { it.progress > 0 } ?: return@mapNotNull null
        edge.toRole()?.let { HeardRole(it, entry.status, entry.progress) }
    }
    RolePerson(id, name, image).toLink(PersonKind.STAFF)?.let { Voice(it, heard, characterMedia.pageInfo.hasNextPage) }
}

/** `null` si la réponse n'a pas la forme attendue. */
internal fun parsePerson(kind: PersonKind, data: JsonObject): Person? = when (kind) {
    PersonKind.CHARACTER -> data.read("Character", RawPerson.serializer())?.toPerson(kind)
    PersonKind.STAFF -> data.read("Staff", RawPerson.serializer())?.toPerson(kind)
    PersonKind.STUDIO -> data.read("Studio", RawStudioPage.serializer())?.run {
        Person(kind, id, name, siteUrl.aniListPage(kind, id), favourites = favourites?.takeIf { it > 0 }, loved = isFavourite == true, works = media.edges.mapNotNull { it.node?.toRole() }.distinctBy { it.anime })
    }
    PersonKind.MEMBER -> parseMember(data)
}

private fun String?.aniListPage(kind: PersonKind, id: Int) = this?.takeIf { it.startsWith("https://anilist.co/") } ?: "https://anilist.co/${kind.path}/$id"

@Serializable internal data class RoleTitle(val userPreferred: String? = null)
@Serializable internal data class RoleImage(val medium: String? = null, val large: String? = null)
@Serializable internal data class RoleName(val full: String? = null, val native: String? = null, val alternative: List<String> = emptyList())
@Serializable internal data class RoleMedias(val nodes: List<RoleMedia> = emptyList())
@Serializable internal data class RolePeople(val nodes: List<RolePerson> = emptyList())

@Serializable
internal data class RolePerson(val id: Int, val name: RoleName = RoleName(), val image: RoleImage? = null) {
    fun toLink(kind: PersonKind) = name.full?.let { PersonLink(kind, id, it, image?.medium.image()) }
}

@Serializable
internal data class RoleMedia(val id: Int, val isAdult: Boolean? = null, val title: RoleTitle = RoleTitle(), val coverImage: RoleImage = RoleImage(), val seasonYear: Int? = null, val mediaListEntry: ListEntry? = null) {
    fun toRole(): PersonRole? = if (isAdult == true) null else PersonRole(id, title.userPreferred ?: "#$id", coverImage.medium.image(), seasonYear)
}

@Serializable private data class RoleEdges(val edges: List<RoleEdge> = emptyList(), val pageInfo: RawNext = RawNext())
@Serializable private data class RawStaffRoles(val id: Int, val name: RoleName = RoleName(), val image: RoleImage? = null, val characterMedia: RoleEdges = RoleEdges())
@Serializable
private data class RoleEdge(val characterRole: String? = null, val staffRole: String? = null, val voiceActors: List<RolePerson>? = null, val characters: List<RolePerson?>? = null, val node: RoleMedia? = null) {
    fun toRole(): PersonRole? = node?.toRole()?.copy(
        main = characterRole?.let { it == "MAIN" },
        job = staffRole?.trim(),
        link = voiceActors?.firstOrNull()?.toLink(PersonKind.STAFF) ?: characters?.firstNotNullOfOrNull { it?.toLink(PersonKind.CHARACTER) },
    )
}

@Serializable private data class RawStudioPage(val id: Int, val name: String, val siteUrl: String? = null, val favourites: Int? = null, val isFavourite: Boolean? = null, val media: RoleEdges = RoleEdges())
@Serializable private data class RawBirth(val year: Int? = null, val month: Int? = null, val day: Int? = null)

@Serializable
private data class RawPerson(
    val id: Int,
    val siteUrl: String? = null,
    val name: RoleName = RoleName(),
    val image: RoleImage = RoleImage(),
    val favourites: Int? = null,
    val isFavourite: Boolean? = null,
    val description: String? = null,
    /** Texte pour un personnage, nombre pour une personne. */
    val age: JsonPrimitive? = null,
    val dateOfBirth: RawBirth = RawBirth(),
    val primaryOccupations: List<String> = emptyList(),
    val media: RoleEdges = RoleEdges(),
    val characterMedia: RoleEdges = RoleEdges(),
    val staffMedia: RoleEdges = RoleEdges(),
) {
    fun toPerson(kind: PersonKind) = Person(
        kind,
        id,
        name.full ?: name.native ?: "#$id",
        siteUrl.aniListPage(kind, id),
        name.native?.takeIf { it.isNotBlank() && it != name.full },
        name.alternative.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(MAX_NAMES),
        // Un personnage qui ne vient que de titres pour adultes
        if (media.edges.isNotEmpty() && media.edges.all { it.node?.isAdult == true }) HIDDEN_IMAGE else image.large.image(),
        favourites?.takeIf { it > 0 },
        isFavourite == true,
        dateOfBirth.run { if (month in 1..12 && day in 1..31) Birthday(month!!, day!!, year) else null },
        age?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() },
        primaryOccupations.filter { it.isNotBlank() },
        plainSynopsis(description),
        roles = (media.edges + characterMedia.edges).mapNotNull { it.toRole() },
        // Plusieurs métiers sur le même anime tiennent sur une ligne
        works = staffMedia.edges.mapNotNull { it.toRole() }.groupBy { it.anime }.values.map { same -> same.first().copy(job = same.mapNotNull { it.job }.distinct().joinToString(", ").ifEmpty { null }) },
    )
}

private const val MAX_NAMES = 4
