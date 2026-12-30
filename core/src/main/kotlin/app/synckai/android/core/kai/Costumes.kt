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

/**
 * Costume d'un genre d'AniList (`genre`), du plus parlant au plus courant (une série de robots géants est presque toujours aussi « Action »),
 * puis d'un thème, d'après ses mots-clés (`tags`). `broad` : si courant qu'il passe après un thème plus parlant.
 */
enum class Costume(val tags: List<String>, val genre: String? = null, val broad: Boolean = false) {
    MAGICAL("Mahou Shoujo"), MECHA("Mecha"), MUSIC("Music"), SPORTS("Sports"), HORROR("Horror"), MYSTERY("Mystery"),
    THRILLER("Thriller"), PSYCHOLOGICAL("Psychological"), SCI_FI("Sci-Fi"), SUPERNATURAL("Supernatural"), ROMANCE("Romance"),
    DAILY("Slice of Life"), FANTASY("Fantasy"), ADVENTURE("Adventure"), ACTION("Action"), DRAMA("Drama"), COMEDY("Comedy"),

    COOKING(listOf("Food")),
    ACROBATICS(listOf("Acrobatics")), ACTING(listOf("Acting")), AFTERLIFE(listOf("Afterlife")), AIRSOFT(listOf("Airsoft")), ALCHEMY(listOf("Alchemy")),
    ALIENS(listOf("Aliens")), ALTERNATEUNIVERSE(listOf("Alternate Universe"), broad = true), AMERICANFOOTBALL(listOf("American Football")),
    AMNESIA(listOf("Amnesia", "Memory Manipulation")), ANCIENTCHINA(listOf("Ancient China", "Wuxia", "Cultivation")), ANGELS(listOf("Angels")),
    ANIMALS(listOf("Animals", "Primarily Animal Cast", "Anthropomorphism"), broad = true), ANTIHERO(listOf("Anti-Hero"), broad = true), ARCHERY(listOf("Archery")),
    ASSASSINS(listOf("Assassins")), ASTRONOMY(listOf("Astronomy")), ATHLETICS(listOf("Athletics")), AVIATION(listOf("Aviation")), BADMINTON(listOf("Badminton")),
    BALLET(listOf("Ballet")), BAND(listOf("Band", "Rock Music")), BAR(listOf("Bar")), BASEBALL(listOf("Baseball")), BASKETBALL(listOf("Basketball")),
    BOARDGAME(listOf("Board Game")), BODYSWAPPING(listOf("Body Swapping")), BOWLING(listOf("Bowling")), BOXING(listOf("Boxing")), BOYSLOVE(listOf("Boys' Love")),
    BUTLER(listOf("Butler")), CALLIGRAPHY(listOf("Calligraphy")), CAMPING(listOf("Camping", "Outdoor Activities", "Wilderness"), broad = true),
    CARDBATTLE(listOf("Card Battle")), CARS(listOf("Cars")), CENTAUR(listOf("Centaur")), CHEERLEADING(listOf("Cheerleading")), CHIBI(listOf("Chibi"), broad = true),
    CHUUNIBYOU(listOf("Chuunibyou")), CIRCUS(listOf("Circus")), CLASSICALMUSIC(listOf("Classical Music")), CLASSICLIT(listOf("Classic Literature")),
    COASTAL(listOf("Coastal")), COHABITATION(listOf("Cohabitation")), COMINGOFAGE(listOf("Coming of Age"), broad = true), CONSPIRACY(listOf("Conspiracy")),
    COSMICHORROR(listOf("Cosmic Horror")), COSPLAY(listOf("Cosplay")), COWBOYS(listOf("Cowboys")), CRAFTS(listOf("Crafts")), CREATURETAMING(listOf("Creature Taming")),
    CRIME(listOf("Crime", "Criminal Organization", "Gangs", "Mafia", "Triads", "Yakuza", "Noir"), broad = true), CURSES(listOf("Curses")),
    CUTEGROUP(listOf("Cute Girls Doing Cute Things", "Cute Boys Doing Cute Things"), broad = true), CYBERPUNK(listOf("Cyberpunk")), CYCLING(listOf("Cycling")),
    DANCING(listOf("Dancing")), DEATHGAME(listOf("Battle Royale", "Death Game")), DELINQUENTS(listOf("Delinquents")), DEMONS(listOf("Demons", "Succubus")),
    DESERT(listOf("Desert", "Middle East")), DINOSAURS(listOf("Dinosaurs")), DRAGONS(listOf("Dragons")), DRAWING(listOf("Drawing")), DULLAHAN(listOf("Dullahan")),
    DUNGEON(listOf("Dungeon")), DYSTOPIAN(listOf("Dystopian")), ECONOMICS(listOf("Economics")), EDUCATIONAL(listOf("Educational"), broad = true),
    ELDERLY(listOf("Elderly Protagonist"), broad = true), ELF(listOf("Elf")), ENVIRONMENT(listOf("Environmental", "Eco-Horror")), ESPIONAGE(listOf("Espionage")),
    EXORCISM(listOf("Exorcism")), FAIRY(listOf("Fairy")), FAIRYTALE(listOf("Fairy Tale")),
    FAMILY(listOf("Family Life", "Parenthood", "Adoption", "Found Family", "Pregnancy"), broad = true), FASHION(listOf("Fashion", "Modeling")),
    FENCING(listOf("Fencing")), FILMMAKING(listOf("Filmmaking")), FIREFIGHTERS(listOf("Firefighters", "Rescue")), FISHING(listOf("Fishing")), FITNESS(listOf("Fitness")),
    FOOTBALL(listOf("Football")), FOREIGN(listOf("Foreign", "Language Barrier", "Travel"), broad = true), FUGITIVE(listOf("Fugitive")), GHOST(listOf("Ghost")),
    GO(listOf("Go")), GOBLIN(listOf("Goblin")), GODS(listOf("Gods", "Mythology")), GOLF(listOf("Golf")), GUNS(listOf("Guns")), GYARU(listOf("Gyaru")),
    HANDBALL(listOf("Handball")), HAREM(listOf("Female Harem", "Male Harem", "Mixed Gender Harem", "Polyamorous"), broad = true), HENSHIN(listOf("Henshin", "Tokusatsu")),
    HIKIKOMORI(listOf("Hikikomori")), HIPHOP(listOf("Hip-hop Music")), HISTORICAL(listOf("Historical"), broad = true), HORTICULTURE(listOf("Horticulture")),
    ICESPORTS(listOf("Ice Sports")), IDOL(listOf("Idol")), INN(listOf("Inn")), ISEKAI(listOf("Isekai", "Reverse Isekai")), IYASHIKEI(listOf("Iyashikei")),
    JAZZ(listOf("Jazz Music")), JUDO(listOf("Judo")), KABUKI(listOf("Kabuki")), KAIJU(listOf("Kaiju")), KARUTA(listOf("Karuta")), KEMONOMIMI(listOf("Kemonomimi")),
    KIDS(listOf("Kids", "Primarily Child Cast"), broad = true), KONBINI(listOf("Konbini")), KUUDERE(listOf("Kuudere")), LACROSSE(listOf("Lacrosse")),
    LGBTQ(listOf("LGBTQ+ Themes")), LOSTCIVILIZATION(listOf("Lost Civilization")), LOVETRIANGLE(listOf("Love Triangle")), MAGIC(listOf("Magic"), broad = true),
    MAHJONG(listOf("Mahjong")), MAIDS(listOf("Maids")), MAKEUP(listOf("Makeup")), MARRIAGE(listOf("Marriage", "Arranged Marriage", "Matchmaking", "Fake Relationship")),
    MARTIALARTS(listOf("Martial Arts")), MEDICINE(listOf("Medicine", "Pandemic", "Rehabilitation")), MEDIEVAL(listOf("Medieval", "Kingdom Management", "Royal Affairs")),
    MERMAID(listOf("Mermaid")), METAL(listOf("Metal Music")), MILITARY(listOf("Military", "War", "Tanks"), broad = true),
    MONSTERS(listOf("Monster Boy", "Monster Girl", "Chimera", "Interspecies"), broad = true), MOTORCYCLES(listOf("Mopeds", "Motorcycles")),
    MOUNTAINEERING(listOf("Mountaineering")), MUSICALTHEATER(listOf("Musical Theater")), NATURALDISASTER(listOf("Natural Disaster")), NEKOMIMI(listOf("Nekomimi")),
    NINJA(listOf("Ninja")), NUN(listOf("Nun")), OFFICE(listOf("Office Lady", "Office", "Work"), broad = true), OIRAN(listOf("Oiran")),
    OJOUSAMA(listOf("Ojou-sama", "Villainess")), OTAKU(listOf("Otaku Culture")), PARKOUR(listOf("Parkour")), PARODY(listOf("Parody", "Satire", "Meta"), broad = true),
    PHILOSOPHY(listOf("Philosophy"), broad = true), PHOTOGRAPHY(listOf("Photography")), PIRATES(listOf("Pirates")), POKER(listOf("Poker", "Gambling")),
    POLICE(listOf("Police"), broad = true), POLITICS(listOf("Politics", "Class Struggle")), POSTAPOCALYPTIC(listOf("Post-Apocalyptic")), PRISON(listOf("Prison")),
    PROPHECY(listOf("Prophecy")), PROXYBATTLE(listOf("Proxy Battle")), RAKUGO(listOf("Rakugo", "Manzai")), REALROBOT(listOf("Real Robot")),
    REINCARNATION(listOf("Reincarnation")), RELIGION(listOf("Religion", "Cult")), RESTAURANT(listOf("Restaurant")), REVENGE(listOf("Revenge")),
    ROBOTS(listOf("Robots", "Artificial Intelligence", "Cyborg")), RUGBY(listOf("Rugby")), RURAL(listOf("Rural", "Agriculture"), broad = true),
    SAMURAI(listOf("Samurai", "Swordplay")), SCHOOL(listOf("School", "School Club", "Boarding School", "College"), broad = true), SCUBADIVING(listOf("Scuba Diving")),
    SHAPESHIFTING(listOf("Shapeshifting")), SHIPS(listOf("Ships")), SHOGI(listOf("Shogi")), SHRINEMAIDEN(listOf("Shrine Maiden")), SKATEBOARDING(listOf("Skateboarding")),
    SKELETON(listOf("Skeleton", "Necromancy")), SLAPSTICK(listOf("Slapstick"), broad = true), SNOWSCAPE(listOf("Snowscape")), SOFTWARE(listOf("Software Development")),
    SPACE(listOf("Space", "Space Opera")), SPEARPLAY(listOf("Spearplay")), STEAMPUNK(listOf("Steampunk")), SUMO(listOf("Sumo")),
    SUPERHERO(listOf("Super Power", "Superhero"), broad = true), SUPERROBOT(listOf("Super Robot")), SURFING(listOf("Surfing")),
    SURREAL(listOf("Surreal Comedy"), broad = true), SURVIVAL(listOf("Survival"), broad = true), SWIMMING(listOf("Swimming")), TABLETENNIS(listOf("Table Tennis")),
    TEACHER(listOf("Teacher")), TENNIS(listOf("Tennis")),
    TIME(listOf("Time Loop", "Time Manipulation", "Time Skip", "Achronological Order", "Anachronism"), broad = true), TOMBOY(listOf("Tomboy")),
    TRAGEDY(listOf("Tragedy"), broad = true), TRAINS(listOf("Trains")), TSUNDERE(listOf("Tsundere")), TWINS(listOf("Twins", "Clone")),
    UNREQUITED(listOf("Unrequited Love")), URBAN(listOf("Urban"), broad = true), URBANFANTASY(listOf("Urban Fantasy")), VAMPIRE(listOf("Vampire")),
    VETERINARIAN(listOf("Veterinarian")), VIDEOGAMES(listOf("E-Sports", "Video Games")), VIKINGS(listOf("Vikings")),
    VIRTUALWORLD(listOf("Virtual World", "Augmented Reality")), VOLLEYBALL(listOf("Volleyball")), VTUBER(listOf("VTuber", "Vocal Synth")), WEREWOLF(listOf("Werewolf")),
    WITCH(listOf("Witch")), WRESTLING(listOf("Wrestling")), WRITING(listOf("Writing")), YANDERE(listOf("Yandere")), YOUKAI(listOf("Youkai")), YURI(listOf("Yuri")),
    ZOMBIE(listOf("Zombie"));

    constructor(genre: String) : this(emptyList(), genre)
}

private val BY_TAG = Costume.entries.flatMap { costume -> costume.tags.map { it to costume } }.toMap()

/** En dessous, un thème n'est qu'un détail de la série. */
private const val MAIN_TAG = 70
private const val MAIN_BROAD_TAG = 85

/** Le thème le plus marqué habille Kai, sinon le genre. `null` : aucun des deux n'est connu. */
fun costumeOf(genres: List<String>, tags: List<AnimeTag> = emptyList()): Costume? =
    tags.sortedByDescending { it.percent }.mapNotNull { tag -> BY_TAG[tag.name]?.takeIf { tag.percent >= if (it.broad) MAIN_BROAD_TAG else MAIN_TAG } }.minByOrNull { it.broad }
        ?: Costume.entries.find { it.genre in genres }
