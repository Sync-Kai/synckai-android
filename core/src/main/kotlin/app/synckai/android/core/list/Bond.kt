package app.synckai.android.core.list

/** Lien entre la personne et un membre d'AniList. `requested` : le membre valide lui-même ses abonnés, la demande attend sa réponse. */
data class Bond(val following: Boolean, val follower: Boolean = false, val requested: Boolean = false)
