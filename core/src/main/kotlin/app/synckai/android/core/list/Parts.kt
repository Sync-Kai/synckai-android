package app.synckai.android.core.list

/** Partie d'une longue page affichée sous la barre du haut. `tops` : où chacune commence, dans l'ordre ; `edge` : le bas de la barre. `atEnd` : la page est tout en bas, où la dernière partie ne remonte pas toujours jusqu'à la barre. */
fun <T> partAt(tops: List<Pair<T, Int>>, edge: Int, atEnd: Boolean): T? =
    (if (atEnd) tops.lastOrNull() else tops.lastOrNull { it.second <= edge } ?: tops.firstOrNull())?.first
