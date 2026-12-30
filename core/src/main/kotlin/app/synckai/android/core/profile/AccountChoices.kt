package app.synckai.android.core.profile

import app.synckai.android.core.sync.ListStatus

/** Les notifications d'AniList, par famille. Les demandes d'abonnement et les nouveaux épisodes ne sont pas proposés : ils se règlent ailleurs. */
enum class NoticeGroup(val types: Set<String>) {
    TALK(setOf("ACTIVITY_MESSAGE", "ACTIVITY_REPLY", "ACTIVITY_REPLY_SUBSCRIBED", "ACTIVITY_MENTION", "THREAD_COMMENT_MENTION", "THREAD_COMMENT_REPLY", "THREAD_SUBSCRIBED")),
    LIKES(setOf("ACTIVITY_LIKE", "ACTIVITY_REPLY_LIKE", "THREAD_LIKE", "THREAD_COMMENT_LIKE")),
    FOLLOWERS(setOf("FOLLOWING")),
    ANIME(setOf("RELATED_MEDIA_ADDITION", "MEDIA_DATA_CHANGE", "MEDIA_MERGE", "MEDIA_DELETION")),
}

/**
 * Réglages du compte AniList. `silent` : par statut, `true` si AniList ne publie rien ; `notices` : par type de notification.
 * Les deux gardent tout ce qu'AniList a dit, même ce que l'app ne montre pas : une liste partielle pourrait effacer le reste.
 */
data class AccountChoices(val silent: Map<ListStatus, Boolean>, val notices: Map<String, Boolean>, val followedOnly: Boolean) {
    fun publishes(status: ListStatus): Boolean = silent[status] != true

    /** Revoir une série, c'est encore la regarder. */
    fun publishing(status: ListStatus, on: Boolean): AccountChoices = copy(silent = silent + (if (status == ListStatus.CURRENT) listOf(status, ListStatus.REPEATING) else listOf(status)).associateWith { !on })

    fun rings(group: NoticeGroup): Boolean = group.types.any { notices[it] == true }

    fun ringing(group: NoticeGroup, on: Boolean): AccountChoices = copy(notices = notices + group.types.filter { it in notices }.associateWith { on })
}
