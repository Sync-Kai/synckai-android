package app.synckai.android.core.list

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/** Ce que dit une notification du service. `REPLY_TOO` : une activité que la personne a commentée ; `RELATED` : fiche liée à sa liste ; `OTHER` : à lire sur le site. */
enum class BellKind { EPISODE, SEQUEL, RELATED, CHANGED, REMOVED, FOLLOW, FOLLOW_REQUEST, FOLLOW_ACCEPTED, MESSAGE, MENTION, REPLY, REPLY_TOO, LIKE, REPLY_LIKE, FORUM_REPLY, FORUM_LIKE, OTHER }

/** `at` : en millisecondes. `anime` : fiche à ouvrir, `null` pour un manga ; `page` : sa page sur le site, quand rien ne l'ouvre ici ; `talk` : l'activité à ouvrir avec ses commentaires. */
@Serializable
data class BellItem(
    val id: Int,
    val kind: BellKind,
    val at: Long,
    @Transient val member: PersonLink? = null,
    val anime: Int? = null,
    val title: String? = null,
    val cover: String? = null,
    val episode: Int? = null,
    val page: String? = null,
    @Transient val talk: FeedItem? = null,
)

/** `more` : il y en a d'autres. */
data class BellPage(val items: List<BellItem>, val more: Boolean = false)
