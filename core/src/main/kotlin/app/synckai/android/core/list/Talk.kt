package app.synckai.android.core.list

/** « J'aime » d'une activité ou d'un commentaire. */
data class Like(val count: Int = 0, val mine: Boolean = false) {
    fun toggled() = Like((count + if (mine) -1 else 1).coerceAtLeast(0), !mine)
}

/** Commentaire d'une activité. `text` : tel qu'écrit, avec la mise en forme d'AniList. */
data class Reply(val id: Int, val at: Long, val member: PersonLink, val text: String, val like: Like = Like(), val mine: Boolean = false)

/** Commentaires d'une activité, du plus ancien au plus récent. `more` : il y en a d'autres. */
data class ReplyPage(val items: List<Reply>, val more: Boolean = false)

/** Membres qui aiment. `more` : il y en a d'autres. */
data class LikerPage(val items: List<PersonLink>, val more: Boolean = false)

private val SPOILER = Regex("~!(.*?)!~", RegexOption.DOT_MATCHES_ALL)
private val IMAGE = Regex("""!?\[[^\[\]]*]\(\s*https?://[^\s)]+\.(?:png|jpe?g|gif|webp)\s*\)|img\d*%?\([^)]*\)|<img\b[^>]*>""", RegexOption.IGNORE_CASE)
private val VIDEO = Regex("""(?:youtube|webm)\([^)]*\)""", RegexOption.IGNORE_CASE)
private val LINK = Regex("""\[([^\[\]]*)]\([^)]*\)""")
private val BREAK = Regex("<br\\s*/?>", RegexOption.IGNORE_CASE)
private val TAG = Regex("</?[a-zA-Z][^>]*>")
private val MARKS = Regex("""~~~|~~|\*\*|__|^>*\s*#{1,6}\s+|^>*\s*#{2,6}""", RegexOption.MULTILINE)

/** « _mot_ » ou « *mot* », pas « nom_avec_traits » ni « 5 * 3 * 2 ». */
private val ITALICS = Regex("""(?<![\p{L}\p{N}_*])([_*])(?=\S)([^_*\n]+)(?<=\S)\1(?![\p{L}\p{N}_*])""")
private val BLANKS = Regex("\n{3,}")

fun hasSpoiler(text: String): Boolean = SPOILER.containsMatchIn(text)

/** Commentaire en texte simple. Un spoiler reste caché tant que `spoilers` est faux ; une image ou une vidéo laisse un repère. */
fun readableReply(text: String, spoilers: Boolean = false): String = text
    .replace(SPOILER) { if (spoilers) it.groupValues[1] else "█████" }
    .replace(IMAGE, "🖼").replace(VIDEO, "🎬")
    .replace(LINK) { it.groupValues[1] }
    .replace(BREAK, "\n").replace(TAG, "")
    .replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#039;", "'").replace("&nbsp;", " ").replace("&amp;", "&")
    .replace(MARKS, "").replace(ITALICS) { it.groupValues[2] }
    .replace(BLANKS, "\n\n").trim()

/** Un commentaire avec un passage caché a deux textes : sans lui, et avec. */
private fun Reply.versions() = (if (hasSpoiler(text)) listOf(false, true) else listOf(false)).map { it to readableReply(text, it) }

/** Tous les commentaires en un texte, à traduire ligne par ligne. */
fun List<Reply>.together(): String = flatMap { it.versions() }.joinToString("\n") { it.second }

/** Rend à chaque commentaire ses lignes de `translated`, par numéro et selon que son passage caché est montré. Vide si le compte n'y est pas. */
fun List<Reply>.apart(translated: String): Map<Pair<Int, Boolean>, String> {
    val lines = translated.lines()
    if (lines.size != together().lines().size) return emptyMap()
    var at = 0
    return flatMap { reply -> reply.versions().map { (shown, text) ->
        val end = at + text.lines().size
        ((reply.id to shown) to lines.subList(at, end).joinToString("\n")).also { at = end }
    } }.toMap()
}
