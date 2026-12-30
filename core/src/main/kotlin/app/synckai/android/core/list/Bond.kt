package app.synckai.android.core.list

/** Lien entre la personne et un membre d'AniList. `requested` : le membre valide lui-même ses abonnés, la demande attend sa réponse. */
data class Bond(val following: Boolean, val follower: Boolean = false, val requested: Boolean = false)

/** Un côté des abonnements : leur nombre, et les premiers membres pour quelques visages. */
data class Crowd(val total: Int, val members: List<PersonLink>)

/** Qui suit la personne, et qui elle suit. */
data class Circle(val followers: Crowd, val following: Crowd) {
    /** Le nombre reste celui d'AniList : seuls les visages masqués partent. */
    fun without(hidden: Set<Int>) = Circle(followers.without(hidden), following.without(hidden))
}

private fun Crowd.without(hidden: Set<Int>) = copy(members = members.filterNot { it.id in hidden })
