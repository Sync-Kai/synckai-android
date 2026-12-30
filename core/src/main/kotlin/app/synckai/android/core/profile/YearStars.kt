package app.synckai.android.core.profile

/** Un personnage et sa voix japonaise. */
data class VoicedRole(val voice: Int, val name: String, val picture: String?, val character: String, val characterPicture: String?)

/** Les voix d'un anime, du rôle le plus important au moins important, et son studio d'animation. */
data class AnimeCast(val anime: Int, val roles: List<VoicedRole>, val studio: String?)

/** Un personnage de la voix de l'année. */
data class YearRole(val character: String, val picture: String?, val title: String)

/** `series` : celles où on l'entend. `roles` : ses personnages, une fois chacun même avec des suites, les mieux notés d'abord. `next` : les suivantes, et leur nombre de séries. */
data class YearVoice(val name: String, val picture: String?, val series: Int, val roles: List<YearRole>, val next: List<Pair<String, Int>>)

/** `mean` et `others` : la moyenne de ses séries et des autres, `null` sans note. */
data class YearStudio(val name: String, val series: List<YearEntry>, val mean: Double?, val others: Double?)

/** Séries dont on lit les voix : les mieux notées. shortcut: au-delà, elles ne comptent pas ; à relever si quelqu'un en termine plus en un an. */
const val MOST_CAST = 150

private const val NEXT_VOICES = 2

/** Une seule série ne fait pas la voix, ni le studio, d'une année. */
private const val ENOUGH = 2

/** La voix entendue dans le plus de séries terminées ; à égalité, avec le plus de personnages, puis dans les mieux notées. */
fun YearReview.voice(casts: List<AnimeCast>): YearVoice? {
    val heard = casts.associateBy { it.anime }.let { byId -> best.mapNotNull { entry -> byId[entry.id]?.let { entry to it } } }
        .flatMap { (entry, cast) -> cast.roles.distinctBy { it.voice }.map { entry to it } }
        .groupBy { (_, role) -> role.voice }.values
        .filter { it.size >= ENOUGH }
        .sortedWith(compareByDescending<List<Pair<YearEntry, VoicedRole>>> { it.size }.thenByDescending { of -> of.distinctBy { it.second.character }.size }.thenByDescending { of -> of.sumOf { it.first.score } }.thenBy { it.first().second.name })
    val first = heard.firstOrNull() ?: return null
    val someone = first.first().second
    val roles = first.distinctBy { it.second.character }
    return YearVoice(someone.name, someone.picture, first.size, roles.map { (entry, role) -> YearRole(role.character, role.characterPicture, entry.title) }, heard.drop(1).take(NEXT_VOICES).map { it.first().second.name to it.size })
}

/** Le studio qui a fait le plus de séries terminées ; à égalité, les mieux notées. */
fun YearReview.studio(casts: List<AnimeCast>): YearStudio? {
    val studios = casts.mapNotNull { cast -> cast.studio?.let { cast.anime to it } }.toMap()
    val (name, series) = best.filter { it.id in studios }.groupBy { studios.getValue(it.id) }.entries.filter { it.value.size >= ENOUGH }
        .sortedWith(compareByDescending<Map.Entry<String, List<YearEntry>>> { it.value.size }.thenByDescending { of -> of.value.sumOf { it.score } }.thenBy { it.key }).firstOrNull() ?: return null
    fun List<YearEntry>.mean() = map { it.score }.filter { it > 0 }.takeIf { it.isNotEmpty() }?.average()
    return YearStudio(name, series, series.mean(), best.filter { studios[it.id] != name }.mean())
}
