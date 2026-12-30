package app.synckai.android.core.list

import app.synckai.android.core.profile.ProfileStats
import app.synckai.android.core.sync.ListStatus

/** Ce qui a une fiche sur AniList, à part les animes. `path` : son adresse, aussi le nom de sa page dans SyncKai. */
enum class PersonKind(val path: String) { CHARACTER("character"), STAFF("staff"), STUDIO("studio"), MEMBER("user") }

/** Renvoi vers une autre fiche. */
data class PersonLink(val kind: PersonKind, val id: Int, val name: String, val picture: String? = null)

/** Anime où figure la personne. `main` : rôle du personnage ; `job` : en anglais, comme AniList l'écrit ; `link` : la voix d'un personnage, ou le personnage doublé. */
data class PersonRole(val anime: Int, val title: String, val cover: String? = null, val year: Int? = null, val main: Boolean? = null, val job: String? = null, val link: PersonLink? = null)

/** Personnage, membre d'une équipe, studio ou membre d'AniList. Une liste vide n'est pas affichée. */
data class Person(
    val kind: PersonKind,
    val id: Int,
    val name: String,
    /** Sa page sur AniList. */
    val page: String,
    val native: String? = null,
    val otherNames: List<String> = emptyList(),
    val picture: String? = null,
    val favourites: Int? = null,
    /** Dans les favoris de la personne ; `false` aussi sans compte. */
    val loved: Boolean = false,
    val birthday: Birthday? = null,
    val age: String? = null,
    /** En anglais, comme AniList les écrit. */
    val jobs: List<String> = emptyList(),
    /** Sans les révélations. */
    val about: String? = null,
    /** Personnage : ses animes ; doubleur : ses personnages. */
    val roles: List<PersonRole> = emptyList(),
    /** Studio et équipe : ce qu'ils ont fait ; membre : ses animes favoris. */
    val works: List<PersonRole> = emptyList(),
    /** Personnages favoris d'un membre. */
    val characters: List<PersonLink> = emptyList(),
    /** Personnes et studios favoris d'un membre. */
    val people: List<PersonLink> = emptyList(),
    val studios: List<PersonLink> = emptyList(),
    val stats: ProfileStats? = null,
    /** Membre d'AniList. */
    val banner: String? = null,
)

data class Birthday(val month: Int, val day: Int, val year: Int? = null)

/** Rôle entendu dans une série de la personne. `progress` : épisodes qu'elle a vus. */
data class HeardRole(val role: PersonRole, val status: ListStatus, val progress: Int)

/** Ce que la personne a déjà entendu d'un doubleur. `more` : il y en a d'autres, pas comptés. */
data class Voice(val actor: PersonLink, val roles: List<HeardRole>, val more: Boolean = false) {
    /** Pas en épisodes : la voix n'est pas dans tous. */
    val series get() = roles.distinctBy { it.role.anime }.size
}
