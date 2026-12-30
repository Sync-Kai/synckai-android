package app.synckai.android.core.kai

import app.synckai.android.core.list.AnimeTag
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.MonthDay

/** Fêtes où Kai se déguise. */
enum class Holiday { NEW_YEAR, KINGS, VALENTINE, CARNIVAL, APRIL_FOOLS, EASTER, HANAMI, TANABATA, SUMMER, HALLOWEEN, CHRISTMAS }

/** La fête du jour, la plus courte d'abord quand deux se croisent. */
fun holidayOn(date: LocalDate): Holiday? {
    val easter = easter(date.year)
    return when (MonthDay.from(date)) {
        MonthDay.of(12, 31), MonthDay.of(1, 1) -> Holiday.NEW_YEAR
        MonthDay.of(1, 6) -> Holiday.KINGS
        MonthDay.of(2, 14) -> Holiday.VALENTINE
        MonthDay.of(4, 1) -> Holiday.APRIL_FOOLS
        MonthDay.of(7, 7) -> Holiday.TANABATA
        MonthDay.of(10, 31) -> Holiday.HALLOWEEN
        else -> when {
            // Dimanche et lundi de Pâques ; du dimanche au mardi gras
            date in easter..easter.plusDays(1) -> Holiday.EASTER
            date in easter.minusDays(49)..easter.minusDays(47) -> Holiday.CARNIVAL
            date.month == Month.APRIL && date.dayOfMonth <= 10 -> Holiday.HANAMI
            date.month == Month.JULY || date.month == Month.AUGUST -> Holiday.SUMMER
            date.month == Month.DECEMBER -> Holiday.CHRISTMAS
            else -> null
        }
    }
}

/** Dimanche de Pâques du calendrier grégorien (algorithme de Meeus). */
internal fun easter(year: Int): LocalDate {
    val a = year % 19
    val b = year / 100
    val c = year % 100
    val h = (19 * a + b - b / 4 - (b - (b + 8) / 25 + 1) / 3 + 15) % 30
    val l = (32 + 2 * (b % 4) + 2 * (c / 4) - h - c % 4) % 7
    val m = (a + 11 * h + 22 * l) / 451
    val n = h + l - 7 * m + 114
    return LocalDate.of(year, n / 31, n % 31 + 1).also { check(it.dayOfWeek == DayOfWeek.SUNDAY) }
}

/** Costume de chaque genre d'AniList (`genre`), du plus parlant au plus courant : une série de robots géants est presque toujours aussi « Action ». */
enum class Costume(val genre: String) {
    MAGICAL("Mahou Shoujo"), MECHA("Mecha"), MUSIC("Music"), SPORTS("Sports"), COOKING("Food"), HORROR("Horror"), MYSTERY("Mystery"),
    THRILLER("Thriller"), PSYCHOLOGICAL("Psychological"), SCI_FI("Sci-Fi"), SUPERNATURAL("Supernatural"), ROMANCE("Romance"),
    DAILY("Slice of Life"), FANTASY("Fantasy"), ADVENTURE("Adventure"), ACTION("Action"), DRAMA("Drama"), COMEDY("Comedy")
}

/** En dessous, la cuisine n'est qu'un détail de la série. */
private const val MAIN_TAG = 70

/** La cuisine n'est pas un genre chez AniList, seulement un mot-clé. `null` : aucun genre connu. */
fun costumeOf(genres: List<String>, tags: List<AnimeTag> = emptyList()): Costume? =
    Costume.entries.find { costume -> costume.genre in genres || costume == Costume.COOKING && tags.any { it.name == costume.genre && it.percent >= MAIN_TAG } }
