package app.synckai.android.data

import app.synckai.android.core.list.AiringStatus
import app.synckai.android.core.list.AnimePage
import app.synckai.android.core.list.AnimeSeason
import app.synckai.android.core.list.NextEpisode
import app.synckai.android.core.list.plainSynopsis
import app.synckai.android.core.sync.ListEntry
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/** Publique ; `mediaListEntry` reste vide sans compte. */
internal const val ANIME_PAGE = "query(\$id:Int!){Media(id:\$id,type:ANIME){id idMal title{userPreferred english}coverImage{extraLarge color}bannerImage format season seasonYear startDate{year}" +
    "episodes duration averageScore genres status description(asHtml:false)nextAiringEpisode{episode airingAt}studios(isMain:true){nodes{name}}externalLinks{url}mediaListEntry{status progress repeat}}}"

internal fun parseAnimePage(data: JsonObject): AnimePage? = data.read("Media", PageMedia.serializer())?.toPage()

private fun String?.image() = this?.takeIf { it.startsWith("https://") }

@Serializable private data class PageTitle(val userPreferred: String? = null, val english: String? = null)
@Serializable private data class PageCover(val extraLarge: String? = null, val color: String? = null)
@Serializable private data class PageDate(val year: Int? = null)
@Serializable private data class PageAiring(val episode: Int, val airingAt: Long)
@Serializable private data class PageStudios(val nodes: List<PageStudio> = emptyList())
@Serializable private data class PageStudio(val name: String? = null)
@Serializable private data class PageLink(val url: String? = null)

@Serializable
private data class PageMedia(
    val id: Int,
    val idMal: Int? = null,
    val title: PageTitle = PageTitle(),
    val coverImage: PageCover = PageCover(),
    val bannerImage: String? = null,
    val format: String? = null,
    val season: AnimeSeason? = null,
    val seasonYear: Int? = null,
    val startDate: PageDate = PageDate(),
    val episodes: Int? = null,
    val duration: Int? = null,
    val averageScore: Int? = null,
    val genres: List<String> = emptyList(),
    val status: AiringStatus? = null,
    val description: String? = null,
    val nextAiringEpisode: PageAiring? = null,
    val studios: PageStudios = PageStudios(),
    val externalLinks: List<PageLink> = emptyList(),
    val mediaListEntry: ListEntry? = null,
) {
    fun toPage(): AnimePage {
        val name = title.userPreferred ?: title.english ?: "#$id"
        return AnimePage(
            id, name, title.english?.takeUnless { it.equals(name, ignoreCase = true) }, coverImage.extraLarge.image(), bannerImage.image(), coverImage.color, format,
            season.takeIf { seasonYear != null }, seasonYear ?: startDate.year, episodes, duration, averageScore, studios.nodes.firstNotNullOfOrNull { it.name }, genres,
            plainSynopsis(description), status, nextAiringEpisode?.let { NextEpisode(it.episode, it.airingAt * 1000) }, externalLinks.map { it.url }.toPlatformLinks(), idMal, mediaListEntry,
        )
    }
}
