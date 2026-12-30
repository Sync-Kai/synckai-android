package app.synckai.android.core.update

private val VERSION = Regex("""v?(\d{1,3})\.(\d{1,3})\.(\d{1,3})""")

/** « v0.89.1 » → 89001, pour comparer deux versions ; `null` si ce n'en est pas une (une version de test, « 0.89.1-debug », n'est jamais remplacée). */
fun versionNumber(name: String): Int? = VERSION.matchEntire(name)?.destructured?.let { (major, minor, patch) -> (major.toInt() * 1_000 + minor.toInt()) * 1_000 + patch.toInt() }
