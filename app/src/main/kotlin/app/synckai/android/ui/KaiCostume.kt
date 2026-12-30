package app.synckai.android.ui

import androidx.compose.ui.platform.LocalConfiguration
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.kai.Costume
import app.synckai.android.core.kai.Holiday
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Ce que Kai porte ce jour-là. Son expression est dessinée par-dessus. */
@get:DrawableRes
internal val Holiday.outfit: Int
    get() = when (this) {
        Holiday.NEW_YEAR -> R.drawable.kai_day_newyear
        Holiday.KINGS -> R.drawable.kai_day_kings
        Holiday.VALENTINE -> R.drawable.kai_day_valentine
        Holiday.CARNIVAL -> R.drawable.kai_day_carnival
        Holiday.APRIL_FOOLS -> R.drawable.kai_day_aprilfools
        Holiday.EASTER -> R.drawable.kai_day_easter
        Holiday.HANAMI -> R.drawable.kai_day_hanami
        Holiday.TANABATA -> R.drawable.kai_day_tanabata
        Holiday.SUMMER -> R.drawable.kai_day_summer
        Holiday.HALLOWEEN -> R.drawable.kai_day_halloween
        Holiday.CHRISTMAS -> R.drawable.kai_day_christmas
    }

/** Son expression quand il est content. */
internal val Holiday.face: KaiFace
    get() = when (this) {
        Holiday.VALENTINE -> KaiFace.LOVE
        Holiday.CARNIVAL -> KaiFace.AWAKE
        Holiday.APRIL_FOOLS -> KaiFace.WINK
        Holiday.KINGS, Holiday.HANAMI -> KaiFace.CALM
        Holiday.TANABATA -> KaiFace.STARS
        Holiday.HALLOWEEN -> KaiFace.PUMPKIN
        else -> KaiFace.HAPPY
    }

/** Son expression en fait partie : un vampire n'a pas les yeux d'un pirate. */
@get:DrawableRes
internal val Costume.outfit: Int
    get() = when (this) {
        Costume.MAGICAL -> R.drawable.kai_genre_magical
        Costume.MECHA -> R.drawable.kai_genre_mecha
        Costume.MUSIC -> R.drawable.kai_genre_music
        Costume.SPORTS -> R.drawable.kai_genre_sports
        Costume.COOKING -> R.drawable.kai_genre_cooking
        Costume.HORROR -> R.drawable.kai_genre_horror
        Costume.MYSTERY -> R.drawable.kai_genre_mystery
        Costume.THRILLER -> R.drawable.kai_genre_thriller
        Costume.PSYCHOLOGICAL -> R.drawable.kai_genre_psychological
        Costume.SCI_FI -> R.drawable.kai_genre_scifi
        Costume.SUPERNATURAL -> R.drawable.kai_genre_supernatural
        Costume.ROMANCE -> R.drawable.kai_genre_romance
        Costume.DAILY -> R.drawable.kai_genre_daily
        Costume.FANTASY -> R.drawable.kai_genre_fantasy
        Costume.ADVENTURE -> R.drawable.kai_genre_adventure
        Costume.ACTION -> R.drawable.kai_genre_action
        Costume.DRAMA -> R.drawable.kai_genre_drama
        Costume.COMEDY -> R.drawable.kai_genre_comedy
        Costume.ACHROMATIC -> R.drawable.kai_theme_achromatic
        Costume.ACROBATICS -> R.drawable.kai_theme_acrobatics
        Costume.ACTING -> R.drawable.kai_theme_acting
        Costume.ADULTS -> R.drawable.kai_theme_adults
        Costume.ADVERTISEMENT -> R.drawable.kai_theme_advertisement
        Costume.AFTERLIFE -> R.drawable.kai_theme_afterlife
        Costume.AGEGAP -> R.drawable.kai_theme_agegap
        Costume.AGENDER -> R.drawable.kai_theme_agender
        Costume.AGEREGRESSION -> R.drawable.kai_theme_ageregression
        Costume.AIRSOFT -> R.drawable.kai_theme_airsoft
        Costume.ALCHEMY -> R.drawable.kai_theme_alchemy
        Costume.ALIENS -> R.drawable.kai_theme_aliens
        Costume.ALTERNATEUNIVERSE -> R.drawable.kai_theme_alternateuniverse
        Costume.AMERICANFOOTBALL -> R.drawable.kai_theme_americanfootball
        Costume.AMNESIA -> R.drawable.kai_theme_amnesia
        Costume.ANCIENTCHINA -> R.drawable.kai_theme_ancientchina
        Costume.ANGELS -> R.drawable.kai_theme_angels
        Costume.ANIMALS -> R.drawable.kai_theme_animals
        Costume.ANTHOLOGY -> R.drawable.kai_theme_anthology
        Costume.ANTIHERO -> R.drawable.kai_theme_antihero
        Costume.ARCHERY -> R.drawable.kai_theme_archery
        Costume.AROMANTIC -> R.drawable.kai_theme_aromantic
        Costume.ASEXUAL -> R.drawable.kai_theme_asexual
        Costume.ASSASSINS -> R.drawable.kai_theme_assassins
        Costume.ASTRONOMY -> R.drawable.kai_theme_astronomy
        Costume.ATHLETICS -> R.drawable.kai_theme_athletics
        Costume.AVIATION -> R.drawable.kai_theme_aviation
        Costume.BADMINTON -> R.drawable.kai_theme_badminton
        Costume.BALLET -> R.drawable.kai_theme_ballet
        Costume.BAND -> R.drawable.kai_theme_band
        Costume.BAR -> R.drawable.kai_theme_bar
        Costume.BASEBALL -> R.drawable.kai_theme_baseball
        Costume.BASKETBALL -> R.drawable.kai_theme_basketball
        Costume.BISEXUAL -> R.drawable.kai_theme_bisexual
        Costume.BLACKMAIL -> R.drawable.kai_theme_blackmail
        Costume.BOARDGAME -> R.drawable.kai_theme_boardgame
        Costume.BODYHORROR -> R.drawable.kai_theme_bodyhorror
        Costume.BODYIMAGE -> R.drawable.kai_theme_bodyimage
        Costume.BODYSWAPPING -> R.drawable.kai_theme_bodyswapping
        Costume.BOWLING -> R.drawable.kai_theme_bowling
        Costume.BOXING -> R.drawable.kai_theme_boxing
        Costume.BOYSLOVE -> R.drawable.kai_theme_boyslove
        Costume.BRAINWASHING -> R.drawable.kai_theme_brainwashing
        Costume.BULLYING -> R.drawable.kai_theme_bullying
        Costume.BUTLER -> R.drawable.kai_theme_butler
        Costume.CALLIGRAPHY -> R.drawable.kai_theme_calligraphy
        Costume.CAMPING -> R.drawable.kai_theme_camping
        Costume.CANNIBALISM -> R.drawable.kai_theme_cannibalism
        Costume.CARDBATTLE -> R.drawable.kai_theme_cardbattle
        Costume.CARS -> R.drawable.kai_theme_cars
        Costume.CENTAUR -> R.drawable.kai_theme_centaur
        Costume.CGI -> R.drawable.kai_theme_cgi
        Costume.CHEATING -> R.drawable.kai_theme_cheating
        Costume.CHEERLEADING -> R.drawable.kai_theme_cheerleading
        Costume.CHIBI -> R.drawable.kai_theme_chibi
        Costume.CHUUNIBYOU -> R.drawable.kai_theme_chuunibyou
        Costume.CIRCUS -> R.drawable.kai_theme_circus
        Costume.CLASSICALMUSIC -> R.drawable.kai_theme_classicalmusic
        Costume.CLASSICLIT -> R.drawable.kai_theme_classiclit
        Costume.COASTAL -> R.drawable.kai_theme_coastal
        Costume.COHABITATION -> R.drawable.kai_theme_cohabitation
        Costume.COMINGOFAGE -> R.drawable.kai_theme_comingofage
        Costume.CONSPIRACY -> R.drawable.kai_theme_conspiracy
        Costume.COSMICHORROR -> R.drawable.kai_theme_cosmichorror
        Costume.COSPLAY -> R.drawable.kai_theme_cosplay
        Costume.COWBOYS -> R.drawable.kai_theme_cowboys
        Costume.CRAFTS -> R.drawable.kai_theme_crafts
        Costume.CREATURETAMING -> R.drawable.kai_theme_creaturetaming
        Costume.CRIME -> R.drawable.kai_theme_crime
        Costume.CROSSDRESSING -> R.drawable.kai_theme_crossdressing
        Costume.CROSSOVER -> R.drawable.kai_theme_crossover
        Costume.CURSES -> R.drawable.kai_theme_curses
        Costume.CUTEGROUP -> R.drawable.kai_theme_cutegroup
        Costume.CYBERPUNK -> R.drawable.kai_theme_cyberpunk
        Costume.CYCLING -> R.drawable.kai_theme_cycling
        Costume.DANCING -> R.drawable.kai_theme_dancing
        Costume.DEATHGAME -> R.drawable.kai_theme_deathgame
        Costume.DELINQUENTS -> R.drawable.kai_theme_delinquents
        Costume.DEMONS -> R.drawable.kai_theme_demons
        Costume.DENPA -> R.drawable.kai_theme_denpa
        Costume.DESERT -> R.drawable.kai_theme_desert
        Costume.DINOSAURS -> R.drawable.kai_theme_dinosaurs
        Costume.DISABILITY -> R.drawable.kai_theme_disability
        Costume.DISSOCIATIVE -> R.drawable.kai_theme_dissociative
        Costume.DRAGONS -> R.drawable.kai_theme_dragons
        Costume.DRAWING -> R.drawable.kai_theme_drawing
        Costume.DRUGS -> R.drawable.kai_theme_drugs
        Costume.DULLAHAN -> R.drawable.kai_theme_dullahan
        Costume.DUNGEON -> R.drawable.kai_theme_dungeon
        Costume.DYSTOPIAN -> R.drawable.kai_theme_dystopian
        Costume.ECONOMICS -> R.drawable.kai_theme_economics
        Costume.EDUCATIONAL -> R.drawable.kai_theme_educational
        Costume.ELDERLY -> R.drawable.kai_theme_elderly
        Costume.ELF -> R.drawable.kai_theme_elf
        Costume.ENSEMBLE -> R.drawable.kai_theme_ensemble
        Costume.ENVIRONMENT -> R.drawable.kai_theme_environment
        Costume.EPISODIC -> R.drawable.kai_theme_episodic
        Costume.EROGURO -> R.drawable.kai_theme_eroguro
        Costume.ESPIONAGE -> R.drawable.kai_theme_espionage
        Costume.ESTRANGEDFAMILY -> R.drawable.kai_theme_estrangedfamily
        Costume.EXILED -> R.drawable.kai_theme_exiled
        Costume.EXORCISM -> R.drawable.kai_theme_exorcism
        Costume.FAIRY -> R.drawable.kai_theme_fairy
        Costume.FAIRYTALE -> R.drawable.kai_theme_fairytale
        Costume.FAMILY -> R.drawable.kai_theme_family
        Costume.FASHION -> R.drawable.kai_theme_fashion
        Costume.FENCING -> R.drawable.kai_theme_fencing
        Costume.FILMMAKING -> R.drawable.kai_theme_filmmaking
        Costume.FIREFIGHTERS -> R.drawable.kai_theme_firefighters
        Costume.FISHING -> R.drawable.kai_theme_fishing
        Costume.FITNESS -> R.drawable.kai_theme_fitness
        Costume.FLASH -> R.drawable.kai_theme_flash
        Costume.FOOTBALL -> R.drawable.kai_theme_football
        Costume.FOREIGN -> R.drawable.kai_theme_foreign
        Costume.FUGITIVE -> R.drawable.kai_theme_fugitive
        Costume.FULLCOLOR -> R.drawable.kai_theme_fullcolor
        Costume.GEKIGA -> R.drawable.kai_theme_gekiga
        Costume.GENDERBENDING -> R.drawable.kai_theme_genderbending
        Costume.GHOST -> R.drawable.kai_theme_ghost
        Costume.GO -> R.drawable.kai_theme_go
        Costume.GOBLIN -> R.drawable.kai_theme_goblin
        Costume.GODS -> R.drawable.kai_theme_gods
        Costume.GOLF -> R.drawable.kai_theme_golf
        Costume.GORE -> R.drawable.kai_theme_gore
        Costume.GRADUATIONPROJECT -> R.drawable.kai_theme_graduationproject
        Costume.GUNS -> R.drawable.kai_theme_guns
        Costume.GYARU -> R.drawable.kai_theme_gyaru
        Costume.HANDBALL -> R.drawable.kai_theme_handball
        Costume.HAREM -> R.drawable.kai_theme_harem
        Costume.HENSHIN -> R.drawable.kai_theme_henshin
        Costume.HERO -> R.drawable.kai_theme_hero
        Costume.HEROINE -> R.drawable.kai_theme_heroine
        Costume.HETEROSEXUAL -> R.drawable.kai_theme_heterosexual
        Costume.HIKIKOMORI -> R.drawable.kai_theme_hikikomori
        Costume.HIPHOP -> R.drawable.kai_theme_hiphop
        Costume.HISTORICAL -> R.drawable.kai_theme_historical
        Costume.HOMELESS -> R.drawable.kai_theme_homeless
        Costume.HORTICULTURE -> R.drawable.kai_theme_horticulture
        Costume.HUMANEXPERIMENT -> R.drawable.kai_theme_humanexperiment
        Costume.ICESPORTS -> R.drawable.kai_theme_icesports
        Costume.IDOL -> R.drawable.kai_theme_idol
        Costume.INCEST -> R.drawable.kai_theme_incest
        Costume.INDIGENOUS -> R.drawable.kai_theme_indigenous
        Costume.INN -> R.drawable.kai_theme_inn
        Costume.INSEKI -> R.drawable.kai_theme_inseki
        Costume.ISEKAI -> R.drawable.kai_theme_isekai
        Costume.IYASHIKEI -> R.drawable.kai_theme_iyashikei
        Costume.JAZZ -> R.drawable.kai_theme_jazz
        Costume.JOSEI -> R.drawable.kai_theme_josei
        Costume.JUDO -> R.drawable.kai_theme_judo
        Costume.KABUKI -> R.drawable.kai_theme_kabuki
        Costume.KAIJU -> R.drawable.kai_theme_kaiju
        Costume.KARUTA -> R.drawable.kai_theme_karuta
        Costume.KEMONOMIMI -> R.drawable.kai_theme_kemonomimi
        Costume.KIDS -> R.drawable.kai_theme_kids
        Costume.KONBINI -> R.drawable.kai_theme_konbini
        Costume.KUUDERE -> R.drawable.kai_theme_kuudere
        Costume.LACROSSE -> R.drawable.kai_theme_lacrosse
        Costume.LGBTQ -> R.drawable.kai_theme_lgbtq
        Costume.LONGSTRIP -> R.drawable.kai_theme_longstrip
        Costume.LOSTCIVILIZATION -> R.drawable.kai_theme_lostcivilization
        Costume.LOVETRIANGLE -> R.drawable.kai_theme_lovetriangle
        Costume.MAGIC -> R.drawable.kai_theme_magic
        Costume.MAHJONG -> R.drawable.kai_theme_mahjong
        Costume.MAIDS -> R.drawable.kai_theme_maids
        Costume.MAKEUP -> R.drawable.kai_theme_makeup
        Costume.MARRIAGE -> R.drawable.kai_theme_marriage
        Costume.MARTIALARTS -> R.drawable.kai_theme_martialarts
        Costume.MATRIARCHY -> R.drawable.kai_theme_matriarchy
        Costume.MEDICINE -> R.drawable.kai_theme_medicine
        Costume.MEDIEVAL -> R.drawable.kai_theme_medieval
        Costume.MERMAID -> R.drawable.kai_theme_mermaid
        Costume.METAL -> R.drawable.kai_theme_metal
        Costume.MILITARY -> R.drawable.kai_theme_military
        Costume.MIXEDMEDIA -> R.drawable.kai_theme_mixedmedia
        Costume.MONSTERS -> R.drawable.kai_theme_monsters
        Costume.MOTORCYCLES -> R.drawable.kai_theme_motorcycles
        Costume.MOUNTAINEERING -> R.drawable.kai_theme_mountaineering
        Costume.MUSICALTHEATER -> R.drawable.kai_theme_musicaltheater
        Costume.NATURALDISASTER -> R.drawable.kai_theme_naturaldisaster
        Costume.NEKOMIMI -> R.drawable.kai_theme_nekomimi
        Costume.NINJA -> R.drawable.kai_theme_ninja
        Costume.NODIALOGUE -> R.drawable.kai_theme_nodialogue
        Costume.NONFICTION -> R.drawable.kai_theme_nonfiction
        Costume.NUDITY -> R.drawable.kai_theme_nudity
        Costume.NUN -> R.drawable.kai_theme_nun
        Costume.OFFICE -> R.drawable.kai_theme_office
        Costume.OIRAN -> R.drawable.kai_theme_oiran
        Costume.OJOUSAMA -> R.drawable.kai_theme_ojousama
        Costume.ORPHAN -> R.drawable.kai_theme_orphan
        Costume.OTAKU -> R.drawable.kai_theme_otaku
        Costume.PARKOUR -> R.drawable.kai_theme_parkour
        Costume.PARODY -> R.drawable.kai_theme_parody
        Costume.PHILOSOPHY -> R.drawable.kai_theme_philosophy
        Costume.PHOTOGRAPHY -> R.drawable.kai_theme_photography
        Costume.PIRATES -> R.drawable.kai_theme_pirates
        Costume.POKER -> R.drawable.kai_theme_poker
        Costume.POLICE -> R.drawable.kai_theme_police
        Costume.POLITICS -> R.drawable.kai_theme_politics
        Costume.POSTAPOCALYPTIC -> R.drawable.kai_theme_postapocalyptic
        Costume.POV -> R.drawable.kai_theme_pov
        Costume.PRISON -> R.drawable.kai_theme_prison
        Costume.PROPHECY -> R.drawable.kai_theme_prophecy
        Costume.PROXYBATTLE -> R.drawable.kai_theme_proxybattle
        Costume.PSYCHOSEXUAL -> R.drawable.kai_theme_psychosexual
        Costume.PUPPETRY -> R.drawable.kai_theme_puppetry
        Costume.RAKUGO -> R.drawable.kai_theme_rakugo
        Costume.REALROBOT -> R.drawable.kai_theme_realrobot
        Costume.RECOVERY -> R.drawable.kai_theme_recovery
        Costume.REINCARNATION -> R.drawable.kai_theme_reincarnation
        Costume.RELIGION -> R.drawable.kai_theme_religion
        Costume.RESTAURANT -> R.drawable.kai_theme_restaurant
        Costume.REVENGE -> R.drawable.kai_theme_revenge
        Costume.ROBOTS -> R.drawable.kai_theme_robots
        Costume.ROTOSCOPING -> R.drawable.kai_theme_rotoscoping
        Costume.RUGBY -> R.drawable.kai_theme_rugby
        Costume.RURAL -> R.drawable.kai_theme_rural
        Costume.SAMURAI -> R.drawable.kai_theme_samurai
        Costume.SCHOOL -> R.drawable.kai_theme_school
        Costume.SCUBADIVING -> R.drawable.kai_theme_scubadiving
        Costume.SEINEN -> R.drawable.kai_theme_seinen
        Costume.SHAPESHIFTING -> R.drawable.kai_theme_shapeshifting
        Costume.SHIPS -> R.drawable.kai_theme_ships
        Costume.SHOGI -> R.drawable.kai_theme_shogi
        Costume.SHOUJO -> R.drawable.kai_theme_shoujo
        Costume.SHOUNEN -> R.drawable.kai_theme_shounen
        Costume.SHRINEMAIDEN -> R.drawable.kai_theme_shrinemaiden
        Costume.SKATEBOARDING -> R.drawable.kai_theme_skateboarding
        Costume.SKELETON -> R.drawable.kai_theme_skeleton
        Costume.SLAPSTICK -> R.drawable.kai_theme_slapstick
        Costume.SLAVERY -> R.drawable.kai_theme_slavery
        Costume.SNOWSCAPE -> R.drawable.kai_theme_snowscape
        Costume.SOFTWARE -> R.drawable.kai_theme_software
        Costume.SPACE -> R.drawable.kai_theme_space
        Costume.SPEARPLAY -> R.drawable.kai_theme_spearplay
        Costume.STEAMPUNK -> R.drawable.kai_theme_steampunk
        Costume.STOPMOTION -> R.drawable.kai_theme_stopmotion
        Costume.SUICIDE -> R.drawable.kai_theme_suicide
        Costume.SUMO -> R.drawable.kai_theme_sumo
        Costume.SUPERHERO -> R.drawable.kai_theme_superhero
        Costume.SUPERROBOT -> R.drawable.kai_theme_superrobot
        Costume.SURFING -> R.drawable.kai_theme_surfing
        Costume.SURREAL -> R.drawable.kai_theme_surreal
        Costume.SURVIVAL -> R.drawable.kai_theme_survival
        Costume.SWIMMING -> R.drawable.kai_theme_swimming
        Costume.TABLETENNIS -> R.drawable.kai_theme_tabletennis
        Costume.TANNEDSKIN -> R.drawable.kai_theme_tannedskin
        Costume.TEACHER -> R.drawable.kai_theme_teacher
        Costume.TEENS -> R.drawable.kai_theme_teens
        Costume.TEENSLOVE -> R.drawable.kai_theme_teenslove
        Costume.TENNIS -> R.drawable.kai_theme_tennis
        Costume.TERRORISM -> R.drawable.kai_theme_terrorism
        Costume.TIME -> R.drawable.kai_theme_time
        Costume.TOMBOY -> R.drawable.kai_theme_tomboy
        Costume.TORTURE -> R.drawable.kai_theme_torture
        Costume.TRAGEDY -> R.drawable.kai_theme_tragedy
        Costume.TRAINS -> R.drawable.kai_theme_trains
        Costume.TRANSGENDER -> R.drawable.kai_theme_transgender
        Costume.TSUNDERE -> R.drawable.kai_theme_tsundere
        Costume.TWINS -> R.drawable.kai_theme_twins
        Costume.UNREQUITED -> R.drawable.kai_theme_unrequited
        Costume.URBAN -> R.drawable.kai_theme_urban
        Costume.URBANFANTASY -> R.drawable.kai_theme_urbanfantasy
        Costume.VAMPIRE -> R.drawable.kai_theme_vampire
        Costume.VETERINARIAN -> R.drawable.kai_theme_veterinarian
        Costume.VIDEOGAMES -> R.drawable.kai_theme_videogames
        Costume.VIKINGS -> R.drawable.kai_theme_vikings
        Costume.VIRTUALWORLD -> R.drawable.kai_theme_virtualworld
        Costume.VOLLEYBALL -> R.drawable.kai_theme_volleyball
        Costume.VTUBER -> R.drawable.kai_theme_vtuber
        Costume.WEREWOLF -> R.drawable.kai_theme_werewolf
        Costume.WITCH -> R.drawable.kai_theme_witch
        Costume.WRESTLING -> R.drawable.kai_theme_wrestling
        Costume.WRITING -> R.drawable.kai_theme_writing
        Costume.YANDERE -> R.drawable.kai_theme_yandere
        Costume.YONKOMA -> R.drawable.kai_theme_yonkoma
        Costume.YOUKAI -> R.drawable.kai_theme_youkai
        Costume.YURI -> R.drawable.kai_theme_yuri
        Costume.ZOMBIE -> R.drawable.kai_theme_zombie
    }

@get:StringRes
private val Costume.theme: Int?
    get() = when (this) {
        Costume.COOKING -> R.string.costume_cooking
        Costume.ACHROMATIC -> R.string.theme_achromatic
        Costume.ACROBATICS -> R.string.theme_acrobatics
        Costume.ACTING -> R.string.theme_acting
        Costume.ADULTS -> R.string.theme_adults
        Costume.ADVERTISEMENT -> R.string.theme_advertisement
        Costume.AFTERLIFE -> R.string.theme_afterlife
        Costume.AGEGAP -> R.string.theme_agegap
        Costume.AGENDER -> R.string.theme_agender
        Costume.AGEREGRESSION -> R.string.theme_ageregression
        Costume.AIRSOFT -> R.string.theme_airsoft
        Costume.ALCHEMY -> R.string.theme_alchemy
        Costume.ALIENS -> R.string.theme_aliens
        Costume.ALTERNATEUNIVERSE -> R.string.theme_alternateuniverse
        Costume.AMERICANFOOTBALL -> R.string.theme_americanfootball
        Costume.AMNESIA -> R.string.theme_amnesia
        Costume.ANCIENTCHINA -> R.string.theme_ancientchina
        Costume.ANGELS -> R.string.theme_angels
        Costume.ANIMALS -> R.string.theme_animals
        Costume.ANTHOLOGY -> R.string.theme_anthology
        Costume.ANTIHERO -> R.string.theme_antihero
        Costume.ARCHERY -> R.string.theme_archery
        Costume.AROMANTIC -> R.string.theme_aromantic
        Costume.ASEXUAL -> R.string.theme_asexual
        Costume.ASSASSINS -> R.string.theme_assassins
        Costume.ASTRONOMY -> R.string.theme_astronomy
        Costume.ATHLETICS -> R.string.theme_athletics
        Costume.AVIATION -> R.string.theme_aviation
        Costume.BADMINTON -> R.string.theme_badminton
        Costume.BALLET -> R.string.theme_ballet
        Costume.BAND -> R.string.theme_band
        Costume.BAR -> R.string.theme_bar
        Costume.BASEBALL -> R.string.theme_baseball
        Costume.BASKETBALL -> R.string.theme_basketball
        Costume.BISEXUAL -> R.string.theme_bisexual
        Costume.BLACKMAIL -> R.string.theme_blackmail
        Costume.BOARDGAME -> R.string.theme_boardgame
        Costume.BODYHORROR -> R.string.theme_bodyhorror
        Costume.BODYIMAGE -> R.string.theme_bodyimage
        Costume.BODYSWAPPING -> R.string.theme_bodyswapping
        Costume.BOWLING -> R.string.theme_bowling
        Costume.BOXING -> R.string.theme_boxing
        Costume.BOYSLOVE -> R.string.theme_boyslove
        Costume.BRAINWASHING -> R.string.theme_brainwashing
        Costume.BULLYING -> R.string.theme_bullying
        Costume.BUTLER -> R.string.theme_butler
        Costume.CALLIGRAPHY -> R.string.theme_calligraphy
        Costume.CAMPING -> R.string.theme_camping
        Costume.CANNIBALISM -> R.string.theme_cannibalism
        Costume.CARDBATTLE -> R.string.theme_cardbattle
        Costume.CARS -> R.string.theme_cars
        Costume.CENTAUR -> R.string.theme_centaur
        Costume.CGI -> R.string.theme_cgi
        Costume.CHEATING -> R.string.theme_cheating
        Costume.CHEERLEADING -> R.string.theme_cheerleading
        Costume.CHIBI -> R.string.theme_chibi
        Costume.CHUUNIBYOU -> R.string.theme_chuunibyou
        Costume.CIRCUS -> R.string.theme_circus
        Costume.CLASSICALMUSIC -> R.string.theme_classicalmusic
        Costume.CLASSICLIT -> R.string.theme_classiclit
        Costume.COASTAL -> R.string.theme_coastal
        Costume.COHABITATION -> R.string.theme_cohabitation
        Costume.COMINGOFAGE -> R.string.theme_comingofage
        Costume.CONSPIRACY -> R.string.theme_conspiracy
        Costume.COSMICHORROR -> R.string.theme_cosmichorror
        Costume.COSPLAY -> R.string.theme_cosplay
        Costume.COWBOYS -> R.string.theme_cowboys
        Costume.CRAFTS -> R.string.theme_crafts
        Costume.CREATURETAMING -> R.string.theme_creaturetaming
        Costume.CRIME -> R.string.theme_crime
        Costume.CROSSDRESSING -> R.string.theme_crossdressing
        Costume.CROSSOVER -> R.string.theme_crossover
        Costume.CURSES -> R.string.theme_curses
        Costume.CUTEGROUP -> R.string.theme_cutegroup
        Costume.CYBERPUNK -> R.string.theme_cyberpunk
        Costume.CYCLING -> R.string.theme_cycling
        Costume.DANCING -> R.string.theme_dancing
        Costume.DEATHGAME -> R.string.theme_deathgame
        Costume.DELINQUENTS -> R.string.theme_delinquents
        Costume.DEMONS -> R.string.theme_demons
        Costume.DENPA -> R.string.theme_denpa
        Costume.DESERT -> R.string.theme_desert
        Costume.DINOSAURS -> R.string.theme_dinosaurs
        Costume.DISABILITY -> R.string.theme_disability
        Costume.DISSOCIATIVE -> R.string.theme_dissociative
        Costume.DRAGONS -> R.string.theme_dragons
        Costume.DRAWING -> R.string.theme_drawing
        Costume.DRUGS -> R.string.theme_drugs
        Costume.DULLAHAN -> R.string.theme_dullahan
        Costume.DUNGEON -> R.string.theme_dungeon
        Costume.DYSTOPIAN -> R.string.theme_dystopian
        Costume.ECONOMICS -> R.string.theme_economics
        Costume.EDUCATIONAL -> R.string.theme_educational
        Costume.ELDERLY -> R.string.theme_elderly
        Costume.ELF -> R.string.theme_elf
        Costume.ENSEMBLE -> R.string.theme_ensemble
        Costume.ENVIRONMENT -> R.string.theme_environment
        Costume.EPISODIC -> R.string.theme_episodic
        Costume.EROGURO -> R.string.theme_eroguro
        Costume.ESPIONAGE -> R.string.theme_espionage
        Costume.ESTRANGEDFAMILY -> R.string.theme_estrangedfamily
        Costume.EXILED -> R.string.theme_exiled
        Costume.EXORCISM -> R.string.theme_exorcism
        Costume.FAIRY -> R.string.theme_fairy
        Costume.FAIRYTALE -> R.string.theme_fairytale
        Costume.FAMILY -> R.string.theme_family
        Costume.FASHION -> R.string.theme_fashion
        Costume.FENCING -> R.string.theme_fencing
        Costume.FILMMAKING -> R.string.theme_filmmaking
        Costume.FIREFIGHTERS -> R.string.theme_firefighters
        Costume.FISHING -> R.string.theme_fishing
        Costume.FITNESS -> R.string.theme_fitness
        Costume.FLASH -> R.string.theme_flash
        Costume.FOOTBALL -> R.string.theme_football
        Costume.FOREIGN -> R.string.theme_foreign
        Costume.FUGITIVE -> R.string.theme_fugitive
        Costume.FULLCOLOR -> R.string.theme_fullcolor
        Costume.GEKIGA -> R.string.theme_gekiga
        Costume.GENDERBENDING -> R.string.theme_genderbending
        Costume.GHOST -> R.string.theme_ghost
        Costume.GO -> R.string.theme_go
        Costume.GOBLIN -> R.string.theme_goblin
        Costume.GODS -> R.string.theme_gods
        Costume.GOLF -> R.string.theme_golf
        Costume.GORE -> R.string.theme_gore
        Costume.GRADUATIONPROJECT -> R.string.theme_graduationproject
        Costume.GUNS -> R.string.theme_guns
        Costume.GYARU -> R.string.theme_gyaru
        Costume.HANDBALL -> R.string.theme_handball
        Costume.HAREM -> R.string.theme_harem
        Costume.HENSHIN -> R.string.theme_henshin
        Costume.HERO -> R.string.theme_hero
        Costume.HEROINE -> R.string.theme_heroine
        Costume.HETEROSEXUAL -> R.string.theme_heterosexual
        Costume.HIKIKOMORI -> R.string.theme_hikikomori
        Costume.HIPHOP -> R.string.theme_hiphop
        Costume.HISTORICAL -> R.string.theme_historical
        Costume.HOMELESS -> R.string.theme_homeless
        Costume.HORTICULTURE -> R.string.theme_horticulture
        Costume.HUMANEXPERIMENT -> R.string.theme_humanexperiment
        Costume.ICESPORTS -> R.string.theme_icesports
        Costume.IDOL -> R.string.theme_idol
        Costume.INCEST -> R.string.theme_incest
        Costume.INDIGENOUS -> R.string.theme_indigenous
        Costume.INN -> R.string.theme_inn
        Costume.INSEKI -> R.string.theme_inseki
        Costume.ISEKAI -> R.string.theme_isekai
        Costume.IYASHIKEI -> R.string.theme_iyashikei
        Costume.JAZZ -> R.string.theme_jazz
        Costume.JOSEI -> R.string.theme_josei
        Costume.JUDO -> R.string.theme_judo
        Costume.KABUKI -> R.string.theme_kabuki
        Costume.KAIJU -> R.string.theme_kaiju
        Costume.KARUTA -> R.string.theme_karuta
        Costume.KEMONOMIMI -> R.string.theme_kemonomimi
        Costume.KIDS -> R.string.theme_kids
        Costume.KONBINI -> R.string.theme_konbini
        Costume.KUUDERE -> R.string.theme_kuudere
        Costume.LACROSSE -> R.string.theme_lacrosse
        Costume.LGBTQ -> R.string.theme_lgbtq
        Costume.LONGSTRIP -> R.string.theme_longstrip
        Costume.LOSTCIVILIZATION -> R.string.theme_lostcivilization
        Costume.LOVETRIANGLE -> R.string.theme_lovetriangle
        Costume.MAGIC -> R.string.theme_magic
        Costume.MAHJONG -> R.string.theme_mahjong
        Costume.MAIDS -> R.string.theme_maids
        Costume.MAKEUP -> R.string.theme_makeup
        Costume.MARRIAGE -> R.string.theme_marriage
        Costume.MARTIALARTS -> R.string.theme_martialarts
        Costume.MATRIARCHY -> R.string.theme_matriarchy
        Costume.MEDICINE -> R.string.theme_medicine
        Costume.MEDIEVAL -> R.string.theme_medieval
        Costume.MERMAID -> R.string.theme_mermaid
        Costume.METAL -> R.string.theme_metal
        Costume.MILITARY -> R.string.theme_military
        Costume.MIXEDMEDIA -> R.string.theme_mixedmedia
        Costume.MONSTERS -> R.string.theme_monsters
        Costume.MOTORCYCLES -> R.string.theme_motorcycles
        Costume.MOUNTAINEERING -> R.string.theme_mountaineering
        Costume.MUSICALTHEATER -> R.string.theme_musicaltheater
        Costume.NATURALDISASTER -> R.string.theme_naturaldisaster
        Costume.NEKOMIMI -> R.string.theme_nekomimi
        Costume.NINJA -> R.string.theme_ninja
        Costume.NODIALOGUE -> R.string.theme_nodialogue
        Costume.NONFICTION -> R.string.theme_nonfiction
        Costume.NUDITY -> R.string.theme_nudity
        Costume.NUN -> R.string.theme_nun
        Costume.OFFICE -> R.string.theme_office
        Costume.OIRAN -> R.string.theme_oiran
        Costume.OJOUSAMA -> R.string.theme_ojousama
        Costume.ORPHAN -> R.string.theme_orphan
        Costume.OTAKU -> R.string.theme_otaku
        Costume.PARKOUR -> R.string.theme_parkour
        Costume.PARODY -> R.string.theme_parody
        Costume.PHILOSOPHY -> R.string.theme_philosophy
        Costume.PHOTOGRAPHY -> R.string.theme_photography
        Costume.PIRATES -> R.string.theme_pirates
        Costume.POKER -> R.string.theme_poker
        Costume.POLICE -> R.string.theme_police
        Costume.POLITICS -> R.string.theme_politics
        Costume.POSTAPOCALYPTIC -> R.string.theme_postapocalyptic
        Costume.POV -> R.string.theme_pov
        Costume.PRISON -> R.string.theme_prison
        Costume.PROPHECY -> R.string.theme_prophecy
        Costume.PROXYBATTLE -> R.string.theme_proxybattle
        Costume.PSYCHOSEXUAL -> R.string.theme_psychosexual
        Costume.PUPPETRY -> R.string.theme_puppetry
        Costume.RAKUGO -> R.string.theme_rakugo
        Costume.REALROBOT -> R.string.theme_realrobot
        Costume.RECOVERY -> R.string.theme_recovery
        Costume.REINCARNATION -> R.string.theme_reincarnation
        Costume.RELIGION -> R.string.theme_religion
        Costume.RESTAURANT -> R.string.theme_restaurant
        Costume.REVENGE -> R.string.theme_revenge
        Costume.ROBOTS -> R.string.theme_robots
        Costume.ROTOSCOPING -> R.string.theme_rotoscoping
        Costume.RUGBY -> R.string.theme_rugby
        Costume.RURAL -> R.string.theme_rural
        Costume.SAMURAI -> R.string.theme_samurai
        Costume.SCHOOL -> R.string.theme_school
        Costume.SCUBADIVING -> R.string.theme_scubadiving
        Costume.SEINEN -> R.string.theme_seinen
        Costume.SHAPESHIFTING -> R.string.theme_shapeshifting
        Costume.SHIPS -> R.string.theme_ships
        Costume.SHOGI -> R.string.theme_shogi
        Costume.SHOUJO -> R.string.theme_shoujo
        Costume.SHOUNEN -> R.string.theme_shounen
        Costume.SHRINEMAIDEN -> R.string.theme_shrinemaiden
        Costume.SKATEBOARDING -> R.string.theme_skateboarding
        Costume.SKELETON -> R.string.theme_skeleton
        Costume.SLAPSTICK -> R.string.theme_slapstick
        Costume.SLAVERY -> R.string.theme_slavery
        Costume.SNOWSCAPE -> R.string.theme_snowscape
        Costume.SOFTWARE -> R.string.theme_software
        Costume.SPACE -> R.string.theme_space
        Costume.SPEARPLAY -> R.string.theme_spearplay
        Costume.STEAMPUNK -> R.string.theme_steampunk
        Costume.STOPMOTION -> R.string.theme_stopmotion
        Costume.SUICIDE -> R.string.theme_suicide
        Costume.SUMO -> R.string.theme_sumo
        Costume.SUPERHERO -> R.string.theme_superhero
        Costume.SUPERROBOT -> R.string.theme_superrobot
        Costume.SURFING -> R.string.theme_surfing
        Costume.SURREAL -> R.string.theme_surreal
        Costume.SURVIVAL -> R.string.theme_survival
        Costume.SWIMMING -> R.string.theme_swimming
        Costume.TABLETENNIS -> R.string.theme_tabletennis
        Costume.TANNEDSKIN -> R.string.theme_tannedskin
        Costume.TEACHER -> R.string.theme_teacher
        Costume.TEENS -> R.string.theme_teens
        Costume.TEENSLOVE -> R.string.theme_teenslove
        Costume.TENNIS -> R.string.theme_tennis
        Costume.TERRORISM -> R.string.theme_terrorism
        Costume.TIME -> R.string.theme_time
        Costume.TOMBOY -> R.string.theme_tomboy
        Costume.TORTURE -> R.string.theme_torture
        Costume.TRAGEDY -> R.string.theme_tragedy
        Costume.TRAINS -> R.string.theme_trains
        Costume.TRANSGENDER -> R.string.theme_transgender
        Costume.TSUNDERE -> R.string.theme_tsundere
        Costume.TWINS -> R.string.theme_twins
        Costume.UNREQUITED -> R.string.theme_unrequited
        Costume.URBAN -> R.string.theme_urban
        Costume.URBANFANTASY -> R.string.theme_urbanfantasy
        Costume.VAMPIRE -> R.string.theme_vampire
        Costume.VETERINARIAN -> R.string.theme_veterinarian
        Costume.VIDEOGAMES -> R.string.theme_videogames
        Costume.VIKINGS -> R.string.theme_vikings
        Costume.VIRTUALWORLD -> R.string.theme_virtualworld
        Costume.VOLLEYBALL -> R.string.theme_volleyball
        Costume.VTUBER -> R.string.theme_vtuber
        Costume.WEREWOLF -> R.string.theme_werewolf
        Costume.WITCH -> R.string.theme_witch
        Costume.WRESTLING -> R.string.theme_wrestling
        Costume.WRITING -> R.string.theme_writing
        Costume.YANDERE -> R.string.theme_yandere
        Costume.YONKOMA -> R.string.theme_yonkoma
        Costume.YOUKAI -> R.string.theme_youkai
        Costume.YURI -> R.string.theme_yuri
        Costume.ZOMBIE -> R.string.theme_zombie
        else -> null
    }

@Composable
internal fun Costume.label(): String = theme?.let { stringResource(it) } ?: genreText(genre.orEmpty())

/** Nom adouci ou trop large pour dire le mot-clé. */
private val VAGUE = setOf(Costume.MONSTERS, Costume.TIME, Costume.INCEST, Costume.SUICIDE)
private val NAMED = (Costume.entries - VAGUE).filter { it.theme != null }.associateBy { it.tags.first() }

/** Le nom du costume dit autre chose que le mot-clé. */
private val OWN_NAMES = mapOf("Time Loop" to R.string.tag_time_loop, "Primarily Adult Cast" to R.string.tag_adult_cast, "Coming of Age" to R.string.tag_coming_of_age, "Drugs" to R.string.tag_drugs)

/** Mot-clé d'AniList, écrit en anglais : dans la langue de l'application quand il a son texte, ou quand un costume porte son nom. */
@Composable
internal fun tagText(tag: String): String = when {
    LocalConfiguration.current.locales[0].language == "en" -> tag
    else -> OWN_NAMES[tag]?.let { stringResource(it) } ?: NAMED[tag]?.label() ?: tag
}

/** Kai déguisé d'après le thème ou le genre d'une série. */
@Composable
internal fun DressedKai(costume: Costume, modifier: Modifier) = Kai(null, modifier, painterResource(costume.outfit))

/** Le temps de lire la bulle. */
private const val COSTUME_NAME = 3_000L

/** Kai déguisé ; toucher ouvre une bulle qui dit en quoi, quelques secondes. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NamedKai(costume: Costume, modifier: Modifier) {
    val name = stringResource(R.string.kai_costume, costume.label())
    val bubble = rememberTooltipState(isPersistent = true)
    val scope = rememberCoroutineScope()
    // Une bulle ordinaire ne reste qu'une seconde et demie, trop court pour la lire
    LaunchedEffect(bubble.isVisible) {
        if (!bubble.isVisible) return@LaunchedEffect
        delay(COSTUME_NAME)
        bubble.dismiss()
    }
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = {
            PlainTooltip(
                // Material colle la bulle au bord de l'écran : la marge en fait partie
                modifier = Modifier.padding(horizontal = 8.dp).border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.small),
                maxWidth = 320.dp, // les 200 dp de Material coupent les noms longs en deux lignes
                shape = MaterialTheme.shapes.small,
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ) {
                Text(name, Modifier.padding(4.dp), style = MaterialTheme.typography.labelMedium)
            }
        },
        state = bubble,
    ) {
        // Sans surbrillance : la bulle répond déjà à l'appui
        DressedKai(costume, modifier.clickable(null, null, role = Role.Button) { scope.launch { bubble.show() } }.semantics { contentDescription = name })
    }
}
