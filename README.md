# SyncKai for Android

Companion of the [SyncKai](https://github.com/Sync-Kai/SyncKai) browser extension: it detects the anime episode you watch in the official Crunchyroll, ADN, Netflix, Disney+ and Prime Video apps. Once an AniList or MyAnimeList account is connected, the finished episodes are added to the list (see [docs/roadmap.md](docs/roadmap.md) for what comes next).

## How it works

Two sources are combined, one alone is never enough except on Disney+:

- the **media session** (`PlaybackListenerService`) gives the episode, its position and its duration;
- the **text on screen** (`ScreenReaderService`, an accessibility service limited to the five apps) gives the series.

Example: you open the page of « Fool Night » on Netflix, then the session announces « S1 : E2 - Baie de saphir ». That episode was on the page, so the series is known for sure. At 85 % of the duration, the episode counts as finished.

ADN opens no media session: the series, the episode, the position and the pause are read in its player when its controls are visible, then the time spent in front of the player moves the position forward. Nothing counts while the player is out of sight.

A silent notification shows the episode being played, another says when an episode is added to AniList or needs an answer; both can be turned off in Settings. A series finished without a score waits in Activity › To rate.

A verdict is **sure**, **to confirm** or **unknown**. SyncKai never guesses: without proof, the series stays unknown.

## Anime or not

A series is an anime when the platform says so (Crunchyroll, ADN, the « Anime » genre of a Prime Video page), or when one AniList entry has the same title, a link to that platform and a compatible duration. The title alone proves nothing: « One Piece » is also a live-action series. If every entry with that title is contradicted by the duration or the episode number, the series is hidden (Réglages › Synchronisation › Séries exclues brings it back). Otherwise the app asks once.

### Which AniList entry

The extension's matching engine ([engine/](engine/README.md)) finds the AniList entry and the episode number in it, for example « Tokyo Revengers » season 2 episode 14 on Disney+ is episode 1 of the second entry. When it is not proven (Crunchyroll's app never shows the season), the app asks and remembers the choice. When AniList does not know the platform's title (« Ippo le challenger » on Netflix is « Hajime no Ippo »), the person searches with another title.

### Updating the list

MyAnimeList can be connected next to AniList, or alone: the sign-in uses PKCE with a public client (no secret), and the short-lived token is renewed on its own. Each service is sent to separately (`ListSyncer`), so a failure on one does not hold the other, and a change made in « Mes séries » is carried over to the other account when the series is in its list. MyAnimeList only serves the person's list and profile; the catalogue comes from AniList's public API, and « Pour toi », the watch order, the similar series and the announced sequels need an AniList account.

Signing in to AniList uses its implicit grant in the browser: the app never sees the password, and the token is encrypted with a key kept by the Android Keystore. The rules are the extension's (`core/sync/ListUpdate.kt`): progress never goes back, a completed series is never touched, a rewatch stays a rewatch.

An episode is sent without asking only when the series and the entry are both sure (or the entry was chosen by the user) and it was watched since the sign-in. Otherwise « Activité » shows a card « À vérifier », one per season, and so does a jump of more than 12 episodes to the finale: the person picks the entry and the episode number, ignores the episode, or excludes the series. « Corriger » reopens a card for an episode already sent; the entry filled by mistake is never emptied, the card says so. What is left to send is deduced from the history, so it survives a restart or a lost connection.

Settings › My data compares the two full lists (`core/list/Compare.kt`, `ListComparer`). On request, one list is aligned on the other, in the direction the user picks (AniList to MyAnimeList at first), as in the extension. Both lists are read again first, each entry once more just before its write, and nothing is ever removed.

The same page exports a backup file and reads it back (`data/Backup.kt`): settings, matches and exclusions made by the user, finished episodes. Never the sign-ins. An import adds to what is there, and its episodes are never sent to a list.

The Internet access serves AniList and, once its account is connected, MyAnimeList. For the searches, titles, and the ids of the entries found, are sent to AniList's public API, without any account. The answers are kept: per season, or per episode when the season is unknown.

### My series

« Mes séries » shows the entries in progress on the default account (Settings › Accounts), or on the only connected one (`SeriesList`, one `ListService` per account). For a MyAnimeList list, AniList's public API gives the entry, the next episode and the platforms from the MyAnimeList ids; a series it does not know keeps its MyAnimeList id, negated. MyAnimeList does not return the rewatches with the series in progress, so they are missing from that list, as in the extension. The screen follows the extension's rules (`core/list/`): next episode, sorting, −/+, status and score in the format of the profile. An entry is read again just before each change. The last list is kept on the phone until the sign-out; the covers come from the image server of the service.

### For you

« Pour toi », opened from « En cours », draws one suggestion at a time (`core/list/Recommendations.kt`, the extension's rules): AniList's community recommendations for the best rated series of the person, weighted by their scores and their usual genres, without what is already in the list, adult entries or the sequels of unwatched series. With too few series watched, the best rated of the season stand in. The batch is built once a day and kept on the phone; nothing is written to the list unless « + À regarder » is pressed.

« Dans le même esprit », in the menu of a series, lists five of its community recommendations that are not in the list.

### Watch order

« Ordre de visionnage », in the menu of a series, shows its franchise in release order (`core/list/Franchise.kt`, the extension's rules): the chain of sequels, then the side stories with « Tout ». The relations are read from AniList's public API without the account and kept in memory for a day; the state of each entry comes from the person's list, read again at each opening.

### Schedule

« Agenda » shows the extension's calendar week for the entries in progress, with its rules (`core/list/Schedule.kt`): the day is the one of the Japanese broadcast in local time, and the time on the platform is an estimate, one hour later unless the person sets another delay for the series. The ids of these entries are sent to AniList's public calendar, without the account; the answer stays in memory.

« Annoncées » lists the upcoming entries of the AniList list and the announced sequels missing from it (`core/list/Announced.kt`). The whole list is read at most once a day; the result is kept on the phone until the sign-out. « + À regarder » adds a sequel, and never changes an entry already in the list. A job (`AlertJob`) reads the list again once a day while the app is closed, and a silent notification says when a sequel is new. Settings turns it off.

The same job looks every hour for the new episodes of the entries in progress (`service/EpisodeAlerts.kt`), at the times of the schedule: up to 24 hours back, 2 hours on the first run. The progress is read again before a notification, so that an episode seen elsewhere is not announced. Android may delay the job when the phone sleeps.

### Anime page

Touching an anime, on any screen, opens its page in the app (`ui/AnimeScreen.kt`): cover, dates, episodes, genres, studio, AniList score, the entry of the list (−/+ for an entry of « My series », « + Plan to watch » for an absent one), where to watch, synopsis, watch order and similar series. The page is read from AniList each time it opens (`service/AnimePageReader.kt`), without an account too, and is not kept. The synopsis only exists in English; the phone translates it on demand (ML Kit). The person's own comment is shown and edited there. An entry unknown to AniList opens on MyAnimeList.

Characters, voices, staff, studios and AniList members open the same way (`ui/PersonScreen.kt`).

### Search

« Chercher », in the menu, finds an anime by its title, by filters (genres, year, season, format, status, sort) or both (`service/AnimeSearch.kt`). The words and the filters go to AniList and are not kept.

### Feed

« Activité » also shows AniList's feed: the members the person follows, or everyone (`service/FeedReader.kt`). It is read when the tab is opened, by pages, and forgotten on sign-out. A line can be liked and commented (`ui/TalkScreen.kt`): both are public on AniList under the person's name, so nothing is sent without a press. A comment is shown as plain text, its spoilers hidden.

### Profile

« Profil » shows the AniList profile and its statistics, with the extension's Stats blocks (`core/profile/`): what SyncKai added to the list per day or per month (from the phone's history of 200 episodes), the time left to catch up, then the statistics of the account. It is read at most once an hour, kept in memory only and forgotten on sign-out; nothing of it goes to the log.

## Modules

| Module | Role |
| --- | --- |
| `:core` | Pure Kotlin, no Android. `detection/` holds one detector per platform, `tracking/` decides when an episode is finished, `matching/` runs the engine that finds the AniList entry, `sync/` decides what is written to the list, `list/` holds the rules of « Mes séries », `profile/` those of the profile statistics. |
| `:app` | Services, storage (DataStore) and Compose screens. |

The app speaks nine languages: English, French, German, Spanish (Spain and Latin America), Italian, Brazilian Portuguese, Japanese and Polish. It follows the phone, or the language chosen in Settings › Language (on Android 13+, the same choice as in the phone's settings). **This is about SyncKai's own texts, not about what it can read in the other apps.**

The screens read by the detectors were captured in French on a real phone (all platforms) and in English on an emulator (Prime Video and Crunchyroll). Netflix pages are read in French only, and Disney+ in English was never observed. Another language stays unknown until its screens are captured.

## Build

Requires JDK 17+ and the Android SDK (platform 37.1).

```sh
./gradlew :core:test                 # detection, tracking and matching
./gradlew :app:testDebugUnitTest     # screens and manifest
./gradlew :app:recordRoborazziDebug  # screenshots in app/build/outputs/roborazzi
./gradlew :app:lintDebug :app:assembleDebug
```

CI runs all of it on every push and keeps the debug APK as an artifact. Once set up, it also sends each build to the Google Play internal testing track ([docs/play-testing.md](docs/play-testing.md)).

## Signing

`app/debug.keystore` is a shared development key with the standard Android password, so that each debug build installs over the previous one. It protects nothing. The release key must never be committed.

## Credits

The look follows the extension's charter ([docs/design](https://github.com/Sync-Kai/SyncKai/tree/develop/docs/design)): same tokens, icons and row layout. Fonts: [Nunito](https://github.com/googlefonts/nunito) ([license](docs/NUNITO-LICENSE.txt)) and M PLUS Rounded 1c ([license](docs/MPLUS-ROUNDED-LICENSE.txt)), SIL Open Font License. SyncKai is not affiliated with the streaming platforms; their logos belong to them.
