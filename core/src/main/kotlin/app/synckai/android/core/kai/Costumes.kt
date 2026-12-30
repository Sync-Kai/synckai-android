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

/** Thème si courant qu'il passe après un thème plus parlant. */
private const val BROAD = 1

/** Il ne dit presque rien de la série : seulement quand aucun genre n'est connu. */
private const val LAST = 2

/**
 * Costume d'un genre d'AniList (`genre`), du plus parlant au plus courant (une série de robots géants est presque toujours aussi « Action »),
 * puis d'un thème, d'après ses mots-clés (`tags`). `rank` : 0 pour un thème parlant, sinon `BROAD` ou `LAST`.
 */
enum class Costume(val tags: List<String>, val genre: String? = null, val rank: Int = 0) {
    MAGICAL("Mahou Shoujo"), MECHA("Mecha"), MUSIC("Music"), SPORTS("Sports"), HORROR("Horror"), MYSTERY("Mystery", "Detective"),
    THRILLER("Thriller"), PSYCHOLOGICAL("Psychological"), SCI_FI("Sci-Fi"), SUPERNATURAL("Supernatural"), ROMANCE("Romance"),
    DAILY("Slice of Life"), FANTASY("Fantasy"), ADVENTURE("Adventure"), ACTION("Action"), DRAMA("Drama"), COMEDY("Comedy"),

    COOKING(listOf("Food")),
    ACHROMATIC(listOf("Achromatic"), rank = BROAD), ACROBATICS(listOf("Acrobatics")), ACTING(listOf("Acting")), ADULTS(listOf("Primarily Adult Cast"), rank = LAST),
    ADVERTISEMENT(listOf("Advertisement"), rank = LAST), AFTERLIFE(listOf("Afterlife")), AGEGAP(listOf("Age Gap"), rank = BROAD),
    AGENDER(listOf("Agender"), rank = BROAD), AGEREGRESSION(listOf("Age Regression"), rank = BROAD), AIRSOFT(listOf("Airsoft")), ALCHEMY(listOf("Alchemy")),
    ALIENS(listOf("Aliens")), ALTERNATEUNIVERSE(listOf("Alternate Universe"), rank = BROAD), AMERICANFOOTBALL(listOf("American Football")),
    AMNESIA(listOf("Amnesia", "Memory Manipulation")), ANCIENTCHINA(listOf("Ancient China", "Wuxia", "Cultivation")), ANGELS(listOf("Angels")),
    ANIMALS(listOf("Animals", "Primarily Animal Cast", "Anthropomorphism"), rank = BROAD), ANTHOLOGY(listOf("Anthology"), rank = BROAD),
    ANTIHERO(listOf("Anti-Hero"), rank = BROAD), ARCHERY(listOf("Archery")), AROMANTIC(listOf("Aromantic"), rank = BROAD), ASEXUAL(listOf("Asexual"), rank = BROAD),
    ASSASSINS(listOf("Assassins")), ASTRONOMY(listOf("Astronomy")), ATHLETICS(listOf("Athletics")), AVIATION(listOf("Aviation")), BADMINTON(listOf("Badminton")),
    BALLET(listOf("Ballet")), BAND(listOf("Band", "Rock Music")), BAR(listOf("Bar")), BASEBALL(listOf("Baseball")), BASKETBALL(listOf("Basketball")),
    BISEXUAL(listOf("Bisexual"), rank = BROAD), BLACKMAIL(listOf("Blackmail")), BOARDGAME(listOf("Board Game")), BODYHORROR(listOf("Body Horror")),
    BODYIMAGE(listOf("Body Image")), BODYSWAPPING(listOf("Body Swapping")), BOWLING(listOf("Bowling")), BOXING(listOf("Boxing")), BOYSLOVE(listOf("Boys' Love")),
    BRAINWASHING(listOf("Brainwashing")), BULLYING(listOf("Bullying")), BUTLER(listOf("Butler")), CALLIGRAPHY(listOf("Calligraphy")),
    CAMPING(listOf("Camping", "Outdoor Activities", "Wilderness"), rank = BROAD), CANNIBALISM(listOf("Cannibalism")), CARDBATTLE(listOf("Card Battle")),
    CARS(listOf("Cars")), CENTAUR(listOf("Centaur")), CGI(listOf("CGI", "Full CGI"), rank = BROAD), CHEATING(listOf("Cheating")), CHEERLEADING(listOf("Cheerleading")),
    CHIBI(listOf("Chibi"), rank = BROAD), CHUUNIBYOU(listOf("Chuunibyou")), CIRCUS(listOf("Circus")), CLASSICALMUSIC(listOf("Classical Music")),
    CLASSICLIT(listOf("Classic Literature")), COASTAL(listOf("Coastal")), COHABITATION(listOf("Cohabitation")), COMINGOFAGE(listOf("Coming of Age"), rank = BROAD),
    CONSPIRACY(listOf("Conspiracy")), COSMICHORROR(listOf("Cosmic Horror")), COSPLAY(listOf("Cosplay")), COWBOYS(listOf("Cowboys")), CRAFTS(listOf("Crafts")),
    CREATURETAMING(listOf("Creature Taming")), CRIME(listOf("Crime", "Criminal Organization", "Gangs", "Mafia", "Triads", "Yakuza", "Noir"), rank = BROAD),
    CROSSDRESSING(listOf("Crossdressing", "Femboy"), rank = BROAD), CROSSOVER(listOf("Crossover"), rank = BROAD), CURSES(listOf("Curses")),
    CUTEGROUP(listOf("Cute Girls Doing Cute Things", "Cute Boys Doing Cute Things"), rank = BROAD), CYBERPUNK(listOf("Cyberpunk")), CYCLING(listOf("Cycling")),
    DANCING(listOf("Dancing")), DEATHGAME(listOf("Death Game", "Battle Royale")), DELINQUENTS(listOf("Delinquents")), DEMONS(listOf("Demons", "Succubus")),
    DENPA(listOf("Denpa")), DESERT(listOf("Desert", "Middle East")), DINOSAURS(listOf("Dinosaurs")), DISABILITY(listOf("Disability"), rank = BROAD),
    DISSOCIATIVE(listOf("Dissociative Identities")), DRAGONS(listOf("Dragons")), DRAWING(listOf("Drawing")), DRUGS(listOf("Drugs"), rank = BROAD),
    DULLAHAN(listOf("Dullahan")), DUNGEON(listOf("Dungeon")), DYSTOPIAN(listOf("Dystopian")), ECONOMICS(listOf("Economics")),
    EDUCATIONAL(listOf("Educational"), rank = BROAD), ELDERLY(listOf("Elderly Protagonist"), rank = BROAD), ELF(listOf("Elf")),
    ENSEMBLE(listOf("Ensemble Cast"), rank = LAST), ENVIRONMENT(listOf("Environmental", "Eco-Horror")), EPISODIC(listOf("Episodic"), rank = LAST),
    EROGURO(listOf("Ero Guro")), ESPIONAGE(listOf("Espionage")), ESTRANGEDFAMILY(listOf("Estranged Family"), rank = BROAD), EXILED(listOf("Exiled")),
    EXORCISM(listOf("Exorcism")), FAIRY(listOf("Fairy")), FAIRYTALE(listOf("Fairy Tale")),
    FAMILY(listOf("Family Life", "Parenthood", "Adoption", "Found Family", "Pregnancy"), rank = BROAD), FASHION(listOf("Fashion", "Modeling")),
    FENCING(listOf("Fencing")), FILMMAKING(listOf("Filmmaking")), FIREFIGHTERS(listOf("Firefighters", "Rescue")), FISHING(listOf("Fishing")), FITNESS(listOf("Fitness")),
    FLASH(listOf("Flash"), rank = BROAD), FOOTBALL(listOf("Football")), FOREIGN(listOf("Foreign", "Language Barrier", "Travel"), rank = BROAD),
    FUGITIVE(listOf("Fugitive")), FULLCOLOR(listOf("Full Color"), rank = LAST), GEKIGA(listOf("Gekiga"), rank = BROAD), GENDERBENDING(listOf("Gender Bending")),
    GHOST(listOf("Ghost")), GO(listOf("Go")), GOBLIN(listOf("Goblin")), GODS(listOf("Gods", "Mythology")), GOLF(listOf("Golf")), GORE(listOf("Gore"), rank = BROAD),
    GRADUATIONPROJECT(listOf("Graduation Project"), rank = BROAD), GUNS(listOf("Guns")), GYARU(listOf("Gyaru")), HANDBALL(listOf("Handball")),
    HAREM(listOf("Female Harem", "Male Harem", "Mixed Gender Harem", "Polyamorous"), rank = BROAD), HENSHIN(listOf("Henshin", "Tokusatsu")),
    HERO(listOf("Male Protagonist", "Primarily Male Cast"), rank = LAST), HEROINE(listOf("Female Protagonist", "Primarily Female Cast"), rank = LAST),
    HETEROSEXUAL(listOf("Heterosexual"), rank = LAST), HIKIKOMORI(listOf("Hikikomori")), HIPHOP(listOf("Hip-hop Music")), HISTORICAL(listOf("Historical"), rank = BROAD),
    HOMELESS(listOf("Poverty", "Homeless"), rank = BROAD), HORTICULTURE(listOf("Horticulture")), HUMANEXPERIMENT(listOf("Human Experimentation")),
    ICESPORTS(listOf("Ice Sports")), IDOL(listOf("Idol")), INCEST(listOf("Incest")), INDIGENOUS(listOf("Indigenous Cultures")), INN(listOf("Inn")),
    INSEKI(listOf("Inseki")), ISEKAI(listOf("Isekai", "Reverse Isekai")), IYASHIKEI(listOf("Iyashikei")), JAZZ(listOf("Jazz Music")), JOSEI(listOf("Josei"), rank = LAST),
    JUDO(listOf("Judo")), KABUKI(listOf("Kabuki")), KAIJU(listOf("Kaiju")), KARUTA(listOf("Karuta")), KEMONOMIMI(listOf("Kemonomimi")),
    KIDS(listOf("Kids", "Primarily Child Cast"), rank = BROAD), KONBINI(listOf("Konbini")), KUUDERE(listOf("Kuudere"), rank = BROAD), LACROSSE(listOf("Lacrosse")),
    LGBTQ(listOf("LGBTQ+ Themes")), LONGSTRIP(listOf("Long Strip", "Vertical Video"), rank = LAST), LOSTCIVILIZATION(listOf("Lost Civilization")),
    LOVETRIANGLE(listOf("Love Triangle")), MAGIC(listOf("Magic"), rank = BROAD), MAHJONG(listOf("Mahjong")), MAIDS(listOf("Maids")), MAKEUP(listOf("Makeup")),
    MARRIAGE(listOf("Marriage", "Arranged Marriage", "Matchmaking", "Fake Relationship")), MARTIALARTS(listOf("Martial Arts")), MATRIARCHY(listOf("Matriarchy")),
    MEDICINE(listOf("Medicine", "Pandemic")), MEDIEVAL(listOf("Medieval", "Kingdom Management", "Royal Affairs")), MERMAID(listOf("Mermaid")),
    METAL(listOf("Metal Music")), MILITARY(listOf("Military", "War", "Tanks"), rank = BROAD), MIXEDMEDIA(listOf("Mixed Media"), rank = BROAD),
    MONSTERS(listOf("Monster Boy", "Monster Girl", "Chimera", "Interspecies"), rank = BROAD), MOTORCYCLES(listOf("Motorcycles", "Mopeds")),
    MOUNTAINEERING(listOf("Mountaineering")), MUSICALTHEATER(listOf("Musical Theater")), NATURALDISASTER(listOf("Natural Disaster")), NEKOMIMI(listOf("Nekomimi")),
    NINJA(listOf("Ninja")), NODIALOGUE(listOf("No Dialogue"), rank = BROAD), NONFICTION(listOf("Non-fiction", "Autobiographical", "Biographical"), rank = BROAD),
    NUDITY(listOf("Nudity"), rank = LAST), NUN(listOf("Nun")), OFFICE(listOf("Office", "Office Lady", "Work"), rank = BROAD), OIRAN(listOf("Oiran")),
    OJOUSAMA(listOf("Ojou-sama", "Villainess")), ORPHAN(listOf("Orphan"), rank = BROAD), OTAKU(listOf("Otaku Culture")), PARKOUR(listOf("Parkour")),
    PARODY(listOf("Parody", "Satire", "Meta"), rank = BROAD), PHILOSOPHY(listOf("Philosophy"), rank = BROAD), PHOTOGRAPHY(listOf("Photography")),
    PIRATES(listOf("Pirates")), POKER(listOf("Poker", "Gambling")), POLICE(listOf("Police"), rank = BROAD), POLITICS(listOf("Politics", "Class Struggle")),
    POSTAPOCALYPTIC(listOf("Post-Apocalyptic")), POV(listOf("POV")), PRISON(listOf("Prison")), PROPHECY(listOf("Prophecy")), PROXYBATTLE(listOf("Proxy Battle"), rank = BROAD),
    PSYCHOSEXUAL(listOf("Psychosexual")), PUPPETRY(listOf("Puppetry")), RAKUGO(listOf("Rakugo", "Manzai")), REALROBOT(listOf("Real Robot")),
    RECOVERY(listOf("Rehabilitation"), rank = BROAD), REINCARNATION(listOf("Reincarnation")), RELIGION(listOf("Religion", "Cult")), RESTAURANT(listOf("Restaurant")),
    REVENGE(listOf("Revenge")), ROBOTS(listOf("Robots", "Artificial Intelligence", "Cyborg")), ROTOSCOPING(listOf("Rotoscoping")), RUGBY(listOf("Rugby")),
    RURAL(listOf("Rural", "Agriculture"), rank = BROAD), SAMURAI(listOf("Samurai", "Swordplay")),
    SCHOOL(listOf("School", "School Club", "Boarding School", "College"), rank = BROAD), SCUBADIVING(listOf("Scuba Diving")), SEINEN(listOf("Seinen"), rank = LAST),
    SHAPESHIFTING(listOf("Shapeshifting")), SHIPS(listOf("Ships")), SHOGI(listOf("Shogi")), SHOUJO(listOf("Shoujo"), rank = LAST),
    SHOUNEN(listOf("Shounen"), rank = LAST), SHRINEMAIDEN(listOf("Shrine Maiden")), SKATEBOARDING(listOf("Skateboarding")), SKELETON(listOf("Skeleton", "Necromancy")),
    SLAPSTICK(listOf("Slapstick"), rank = BROAD), SLAVERY(listOf("Slavery")), SNOWSCAPE(listOf("Snowscape")), SOFTWARE(listOf("Software Development")),
    SPACE(listOf("Space", "Space Opera")), SPEARPLAY(listOf("Spearplay")), STEAMPUNK(listOf("Steampunk")), STOPMOTION(listOf("Stop Motion")), SUICIDE(listOf("Suicide")),
    SUMO(listOf("Sumo")), SUPERHERO(listOf("Superhero", "Super Power"), rank = BROAD), SUPERROBOT(listOf("Super Robot")), SURFING(listOf("Surfing")),
    SURREAL(listOf("Surreal Comedy"), rank = BROAD), SURVIVAL(listOf("Survival"), rank = BROAD), SWIMMING(listOf("Swimming")), TABLETENNIS(listOf("Table Tennis")),
    TANNEDSKIN(listOf("Tanned Skin"), rank = LAST), TEACHER(listOf("Teacher")), TEENS(listOf("Primarily Teen Cast"), rank = LAST),
    TEENSLOVE(listOf("Teens' Love"), rank = BROAD), TENNIS(listOf("Tennis")), TERRORISM(listOf("Terrorism")),
    TIME(listOf("Time Loop", "Time Manipulation", "Time Skip", "Achronological Order", "Anachronism"), rank = BROAD), TOMBOY(listOf("Tomboy"), rank = BROAD),
    TORTURE(listOf("Torture")), TRAGEDY(listOf("Tragedy"), rank = BROAD), TRAINS(listOf("Trains")), TRANSGENDER(listOf("Transgender"), rank = BROAD),
    TSUNDERE(listOf("Tsundere"), rank = BROAD), TWINS(listOf("Twins", "Clone")), UNREQUITED(listOf("Unrequited Love")), URBAN(listOf("Urban"), rank = BROAD),
    URBANFANTASY(listOf("Urban Fantasy")), VAMPIRE(listOf("Vampire")), VETERINARIAN(listOf("Veterinarian")), VIDEOGAMES(listOf("Video Games", "E-Sports")),
    VIKINGS(listOf("Vikings")), VIRTUALWORLD(listOf("Virtual World", "Augmented Reality")), VOLLEYBALL(listOf("Volleyball")), VTUBER(listOf("VTuber", "Vocal Synth")),
    WEREWOLF(listOf("Werewolf")), WITCH(listOf("Witch")), WRESTLING(listOf("Wrestling")), WRITING(listOf("Writing")), YANDERE(listOf("Yandere"), rank = BROAD),
    YONKOMA(listOf("4-koma", "Short-Form Chapter"), rank = LAST), YOUKAI(listOf("Youkai")), YURI(listOf("Yuri")), ZOMBIE(listOf("Zombie"));

    constructor(genre: String, vararg tags: String) : this(tags.toList(), genre)
}

private val BY_TAG = Costume.entries.flatMap { costume -> costume.tags.map { it to costume } }.toMap()

/** En dessous, un thème n'est qu'un détail de la série. */
private const val MAIN_TAG = 70
private const val MAIN_BROAD_TAG = 85

/** Le costume de ce thème, s'il compte vraiment dans la série. */
private fun AnimeTag.costume(): Costume? = BY_TAG[name]?.takeIf { percent >= if (it.rank == 0) MAIN_TAG else MAIN_BROAD_TAG }

/** Tous les costumes d'une série : ses genres et ses thèmes marqués. */
fun costumesOf(genres: List<String>, tags: List<AnimeTag>): Set<Costume> = Costume.entries.filter { it.genre in genres }.toSet() + tags.mapNotNull { it.costume() }

/** Un thème parlant passe devant un thème courant, sauf si celui-ci est bien plus marqué : le premier n'est alors qu'un détail. */
private const val DETAIL = 10

/** Le thème le plus marqué habille Kai, sinon le genre. `null` : aucun des deux n'est connu. */
fun costumeOf(genres: List<String>, tags: List<AnimeTag> = emptyList()): Costume? {
    val themes = tags.sortedByDescending { it.percent }.mapNotNull { tag -> tag.costume()?.let { it to tag.percent } }
    val broad = themes.find { it.first.rank == BROAD }
    val telling = themes.find { it.first.rank == 0 }?.takeIf { broad == null || it.second >= broad.second - DETAIL }
    return (telling ?: broad)?.first ?: Costume.entries.find { it.genre in genres } ?: themes.firstOrNull()?.first
}
