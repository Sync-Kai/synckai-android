# How it works

Two sources are combined, one alone is never enough except on Disney+:

- the **media session** (`PlaybackListenerService`) gives the episode, its position and its duration;
- the **text on screen** (`ScreenReaderService`, an accessibility service limited to the five apps) gives the series.

Example: you open the page of « Fool Night » on Netflix, then the session announces « S1 : E2 - Baie de saphir ». That episode was on the page, so the series is known for sure. At 85 % of the duration, the episode counts as finished.

A downloaded episode of Crunchyroll has a session without a title. The player opens upright and shows the series and the number: SyncKai uses what it read during that very session, and forgets it as soon as the position goes back to zero, the length changes or another session opens. In full screen, the next episode stays unknown until the player is seen upright again.

A film has no episode number: its session only gives a title (`FilmPage.kt`). The page open before the player says it is a film, and the length it announces must be the one being played, because a trailer often has the same title. Crunchyroll is the exception: it shows a film as a series of one episode with the same name, so its player screen is enough. A film counts as episode 1 of its entry.

ADN opens no media session: the series, the episode, the position and the pause are read in its player when its controls are visible, then the time spent in front of the player moves the position forward. Nothing counts while the player is out of sight.

A silent notification shows the episode being played, another says when an episode is added to AniList or needs an answer; both can be turned off in Settings. A series finished without a score waits in Activity › To rate.

A verdict is **sure**, **to confirm** or **unknown**. SyncKai never guesses: without proof, the series stays unknown.

## Anime or not

A series is an anime when the platform says so (Crunchyroll, ADN, the « Anime » genre of a Prime Video page), or when one AniList entry has the same title, a link to that platform and a compatible duration. The title alone proves nothing: « One Piece » is also a live-action series. If every entry with that title is contradicted by the duration or the episode number, the series is hidden (Réglages › Synchronisation › Séries exclues brings it back). Otherwise the app asks once.

### Which AniList entry

The extension's matching engine ([engine/](../engine/README.md)) finds the AniList entry and the episode number in it, for example « Tokyo Revengers » season 2 episode 14 on Disney+ is episode 1 of the second entry. When it is not proven (Crunchyroll's app never shows the season), the app asks and remembers the choice. When the platform counts on past the end of an entry (1 to 24 for two entries of 12), « Où commence la suite ? » asks for the number the next entry starts at: one answer is a rule (`EntryAnswer.fixed`) for every later episode of that entry, and the earlier numbers keep theirs. Episodes already sent are not sent again. When AniList does not know the platform's title (« Ippo le challenger » on Netflix is « Hajime no Ippo »), the person searches with another title.

### Updating the list

MyAnimeList can be connected next to AniList, or alone: the sign-in uses PKCE with a public client (no secret), and the short-lived token is renewed on its own. Each service is sent to separately (`ListSyncer`), so a failure on one does not hold the other, and a change made in « Mes séries » is carried over to the other account when the series is in its list. MyAnimeList only serves the person's list and profile; the catalogue comes from AniList's public API, and « Pour toi », the watch order and the similar series need an AniList account.

Signing in to AniList uses its implicit grant in the browser: the app never sees the password, and the token is encrypted with a key kept by the Android Keystore. The rules are the extension's (`core/sync/ListUpdate.kt`): progress never goes back, a completed series is never touched, a rewatch stays a rewatch.

An episode is sent without asking only when the series and the entry are both sure (or the entry was chosen by the user) and it was watched since the sign-in. Otherwise « Activité » shows a card « À vérifier », one per season, and so does a jump of more than 12 episodes to the finale: the person picks the entry and the episode number, ignores the episode, or excludes the series. « Corriger » reopens a card for an episode already sent; the entry filled by mistake is never emptied, the card says so. What is left to send is deduced from the history, so it survives a restart or a lost connection.

Settings › My data compares the two full lists (`core/list/Compare.kt`, `ListComparer`). On request, one list is aligned on the other, in the direction the user picks (AniList to MyAnimeList at first), as in the extension. Both lists are read again first, each entry once more just before its write, and nothing is ever removed.

The same page exports a backup file and reads it back (`data/Backup.kt`): settings, matches and exclusions made by the user, finished episodes. Never the sign-ins. An import adds to what is there, and its episodes are never sent to a list. « Copie automatique » writes the same file every week, from the hourly job (which waits for a network), to a folder picked with Android's picker (`service/AutoCopy.kt`). The four latest are kept: only a file this phone wrote, still under its name, is ever deleted (`core/backup/AutoCopy.kt`). On a new phone, the welcome page opens « On défait les cartons » (`ui/MovingScreen.kt`), which reads a backup, then lists what it does not hold: accounts and permissions.

The Internet access serves AniList and, once its account is connected, MyAnimeList. For the searches, titles, and the ids of the entries found, are sent to AniList's public API, without any account. The answers are kept: per season, or per episode when the season is unknown.

### « Why? » and « Kai's pulse »

A finished episode keeps what proved it (`Watched.proof`, one word such as `TAPPED_CARD`, never the text read on screen) and the share watched. In Activity, tapping an episode explains it (`ui/WhySheet.kt`): the name, the number, the end, the entry. An older episode kept no proof, and the sheet says so. The last 5 episodes stopped before the threshold are kept 14 days in their own file (`left.json`), which the sending never reads.

Settings › Kai's pulse (`ui/PulsePage.kt`) tells when a platform is no longer recognised. For each one, `pulse.json` keeps the days with a recognised episode and the playbacks of more than five minutes without one, for 14 days and without any title. Three of these in a row raise a warning on that page, never a notification. A playback of an hour or more is taken for a film and not counted. If ADN's player itself is no longer recognised, no playback is seen, so nothing warns.

### My series

« Mes séries » shows the entries in progress on the default account (Settings › Accounts), or on the only connected one (`SeriesList`, one `ListService` per account). For a MyAnimeList list, AniList's public API gives the entry, the next episode and the platforms from the MyAnimeList ids; a series it does not know keeps its MyAnimeList id, negated. MyAnimeList does not return the rewatches with the series in progress, so they are missing from that list, as in the extension. The screen follows the extension's rules (`core/list/`): next episode, sorting, −/+, status and score in the format of the profile. An entry is read again just before each change. The last list is kept on the phone until the sign-out; the covers come from the image server of the service.

### Images of adult titles

Titles that AniList marks `isAdult` (or lists as Hentai), and those MyAnimeList rates `rx` or `black`, stay in the lists and are followed like the others, but their images never show: a neutral drawing of Kai takes the place of the cover and of their characters, and the banner is left out. It is done once, on every answer of both services (`data/AdultImages.kt`), so it holds for every screen, the widget and the copies kept on the phone. Every query that asks for a cover must also ask for the rating (`AdultImagesTest`).

### For you

« Pour toi », opened from « En cours », draws one suggestion at a time (`core/list/Recommendations.kt`, the extension's rules): AniList's community recommendations for the best rated series of the person, weighted by their scores and their usual genres, without what is already in the list, adult entries or the sequels of unwatched series. With too few series watched, the best rated of the season stand in. The batch is built once a day and kept on the phone; nothing is written to the list unless « + À regarder » is pressed.

Two other tabs draw from the person's own « Plan to watch » list: « My list » takes any of it, « My friends » only what people they follow on AniList scored 8 or more, with who and how much (`core/list/Around.kt`, `loved`). At most 200 scores are read, hidden members are left out, and none of it is kept on the phone.

« Dans le même esprit », in the menu of a series, lists five of its community recommendations that are not in the list.

### Watch order

« Ordre de visionnage », in the menu of a series, shows its franchise in release order (`core/list/Franchise.kt`, the extension's rules): the chain of sequels, then the side stories with « Tout ». The relations are read from AniList's public API without the account and kept in memory for a day; the state of each entry comes from the person's list, read again at each opening.

### Schedule

« Agenda » shows the extension's calendar week for the entries in progress, with its rules (`core/list/Schedule.kt`): the day is the one of the Japanese broadcast in local time, and the time on the platform is an estimate, one hour later unless the person sets another delay for the series. The ids of these entries are sent to AniList's public calendar, without the account; the answer stays in memory. On trial, a button beside the title shows the week as a manga page (`ui/MangaBoard.kt`): the first five episodes still to watch, the rest of the week as rows below. The list is the default; the choice is kept.

« Annoncées » lists the upcoming entries of the list and the announced sequels missing from it (`core/list/Announced.kt`). The list is AniList's, or MyAnimeList's when it is the only account: AniList's public API then gives the sequels from the MyAnimeList ids, and « + À regarder » writes to MyAnimeList (a sequel without a MyAnimeList id has no button). The whole list is read at most once a day; the result is kept on the phone until the sign-out. « + À regarder » adds a sequel, and never changes an entry already in the list. A job (`AlertJob`) reads the list again once a day while the app is closed, and a silent notification says when a sequel is new. Settings turns it off.

The same job looks every hour for the new episodes of the entries in progress (`service/EpisodeAlerts.kt`), at the times of the schedule: up to 24 hours back, 2 hours on the first run. The progress is read again before a notification, so that an episode seen elsewhere is not announced. Without a network the job waits for its return. Android may delay it when the phone sleeps.

### « I have time »

The button beside the time left in « My series » suggests what to watch in 25 minutes, 45 minutes, 1.5 or 2 hours (`core/list/Evening.kt`). The first idea starts with the series watched last, and the time that remains goes to the others; each « Another idea » starts with another series. Only episodes already broadcast count, dormant series are left out, and nothing is asked to AniList.

### Widget

One widget, three layouts chosen from the space it is given (`ui/WidgetViews.kt`): small (one series), medium (the next episode, with « Watch » once it is out) and large (the seven days). What it shows is decided in `core/list/WidgetPlan.kt`, at the times of the schedule: what came out in the last 24 hours, what comes out today, then the series to catch up on and the following days. Several small or medium widgets each show another series. It is drawn for both orientations at once, and the home screen picks the one it needs. In the hour before an episode, Kai looks over the card and the remaining time counts down by itself.

It is drawn again when something changes in SyncKai, when an episode is due (an alarm that does not wake the phone) and every hour by `AlertJob`, when there is a network, which reads the list and AniList's calendar again when they are older than three hours (`service/Widgets.kt`). Nothing is read for it when no widget is placed.

### Anime page

Touching an anime, on any screen, opens its page in the app (`ui/AnimeScreen.kt`): cover, dates, episodes, genres, studio, AniList score, the entry of the list (−/+ for an entry of « My series », « + Plan to watch » for an absent one), where to watch, synopsis, watch order and similar series. The page is read from AniList each time it opens (`service/AnimePageReader.kt`), without an account too, and is not kept. With MyAnimeList alone, the entry, its score, dates and comment come from there (`MalList.fill`), and « + Plan to watch » writes there. The synopsis only exists in English; the phone translates it on demand (ML Kit), and each downloaded language can be removed in Settings › Language. The person's own comment is shown and edited there. « Edit » opens the rest of the entry (`ui/EntryForm.kt`): status, episodes, score, dates, rewatches and removal. Nothing is sent before « Save »; the entry is read again first, only what changed is written (`core/list/OwnEntry.kt`), then carried over to the other account from its own entry. With AniList, the form also ticks the person's custom lists; AniList replaces the whole selection, so the current one is read again and only the ticks the person changed move (`core/list/AnimeLists.kt`).

Without a network (`service/Network.kt`), « En cours » says so in a banner. − and + are kept with the progress they started from (`WaitingStep`), shown at once, and sent when the network is back; a list changed elsewhere in the meantime wins. Finished episodes were already kept in the history: they now leave at once instead of at the next try, five minutes later at most.

« My lists », beside « My series », browses those custom lists, then one list per status, with a search by title in the open one, « Watching » at first (`ui/ListsScreen.kt`, `service/ListsReader.kt`). They are read when the tab opens and kept in memory only. With both accounts, the person picks AniList or MyAnimeList, starting on the default account. MyAnimeList has no custom lists; the AniList page of one of its entries is only looked up when it is opened (`MalList.mediaId`). An entry unknown to AniList opens on MyAnimeList.

A list can be sorted (score, date added, length, AniList score, title) and filtered by genre; MyAnimeList only offers the score and the title, because its API is not asked for more than the sync needs. « Watch first » keeps chosen anime on top of « Plan to watch »: it lives in the app's settings and its backup, nothing is written on AniList or MyAnimeList.

« Your year in anime » also names the Japanese voice and the animation studio heard and seen in the most series finished that year (`core/profile/YearStars.kt`; a character of several seasons is shown once, a tie is said): one public read per fifty series when the review opens, ten characters per anime; without an answer in ten seconds, the review opens without them.

Settings, Accounts, « Activity, bell and messages » (`service/ChoicesKeeper.kt`, `ui/ChoicesPage.kt`) changes the AniList account itself: which list changes are published, which notifications ring, who can send a message. Nothing is written without a press; the account is read again just before, whole lists are sent so that nothing is erased, and each press can be undone. « Language of titles » (Settings, Display) stays in the app: queries ask for that title beside the usual one (`data/AniListChoices.kt`), and series recognition still reads every title.

« To complete », in Activity (`ui/FillCard.kt`), offers the completed series without a score, or without an end date on AniList, five at a time. A score or a date already there is never replaced, on either account, and the end year is only written on AniList. Neither is sent before « Save ». What the person does not remember is set aside in the settings.

A series being watched but left aside for more than three weeks, with episodes to see, has a « Where was I? » block at the top of its page (`core/list/Resume.kt`, `ui/ResumeBlock.kt`): its last two episodes, with the titles and dates of the ones SyncKai saw, the next one, and a button to the platform of the last episode. It leaves once an episode is watched.

The page takes the dominant colour of its cover, as AniList gives it (`ui/theme/PageColors.kt`): only the hue of the backgrounds, borders and secondary texts changes, never their lightness, so the contrasts of the charter hold. A grey or unknown colour changes nothing. On a phone, the touched cover flies from the list to the page and back (`ui/CoverFlight.kt`); it stays in place while the page loads. The page read during the flight waits for the landing, then fades in; its colour is known from the start when it comes from « My series », the schedule or « For you ». Nothing flies when the list stays beside the page, when the same series is on the screen twice, or when animations are off in Android.

Characters, voices, staff, studios and AniList members open the same way (`ui/PersonScreen.kt`). On these pages, touching the cover, the banner or the portrait opens it full screen (`ui/ImageViewer.kt`): pinch or double tap to zoom, tap or Back to close.

With an AniList account, the number of favorites on these pages is a button (`HeartKeeper` in `service/PageKeepers.kt`): it adds the page to the person's AniList favorites, or takes it out. AniList only knows how to flip it, so its present state is read just before.

The manga or novel an anime comes from (AniList's `SOURCE` relation) has its folded card, with « + Plan to read » (`OriginKeeper`). An entry already in the list is never changed, and only the one just added there can be removed. SyncKai does not say which chapter to start from: AniList has no such data.

Two folded cards show who else is around an anime (`service/AroundReader.kt`), kept in memory only:

- **Your friends**: the people followed on AniList who have it in their list, with where they are and their score. Someone further than the person is only shown as « ahead », without episode nor score, and is left out of the average. Private entries are never sent by AniList, and hidden members are left out.
- **Discussions**: the forum topics about this anime. AniList has no episode number on a topic, so it is read from the title (« Episode 5 Discussion », `core/list/Around.kt`); a number above the anime's episode count is not trusted. The topic of the last episode watched comes first, a later one opens with its comments hidden, and the other topics stay folded because their titles can give things away. At most 150 topics are read.

The page lists three AniList reviews, the most helpful or the lowest scores, and opens them in the app (`service/CritiqueReader.kt`). When the anime is not finished, a warning comes before the text, unless the spoiler shield is off; what the author marked as a spoiler stays hidden either way. SyncKai never votes on a review.

A topic can be followed (AniList then notifies its new replies), and its comments translated on the phone, like the synopsis.

### Search

« Chercher », in the menu, finds an anime by its title, by filters (genres, year, season, format, status, sort) or both (`service/AnimeSearch.kt`). The words and the filters go to AniList and are not kept. A tag touched on an anime page opens the search on it, with that anime's other tags to add; Back returns to the page and to the former search.

### Feed

Touching the open tab again brings it back to its start: its own first screen, at the top, with no search, no other week and no block left open.

« Activité » also shows AniList's feed: the members the person follows, or everyone (`service/FeedReader.kt`). It is read when the tab is opened, by pages, and forgotten on sign-out. A line can be liked and commented (`ui/TalkScreen.kt`): both are public on AniList under the person's name, so nothing is sent without a press. A comment is shown as plain text, its spoilers hidden.

With MyAnimeList alone, the tab shows the latest change of the 50 series the person changed last (`MalList.latest`), read from their own list: MyAnimeList's API has no feed, no friends, and keeps one state per series. AniList's public API gives the entry to open.

### Profile

« Profil » shows the AniList profile and its statistics, with the extension's Stats blocks (`core/profile/`): what SyncKai added to the list per day or per month (from the phone's history of 200 episodes), the time left to catch up, then the statistics of the account. It is read at most once an hour, kept in memory only and forgotten on sign-out; nothing of it goes to the log.

Under the numbers, one row of the AniList card shows who follows the person and who they follow (`CircleRow` in `ui/ProfileParts.kt`): three faces, the number, and the list in one tap. `MembersReader.count` reads both in one request, at most once an hour, and again after following or unfollowing someone. AniList stops counting at 5,000, shown as « 5,000+ »; hidden members lose their face, not their place in the number.

« Your year in anime » (`core/profile/YearReview.kt`, `ui/YearScreen.kt`) covers the current year from December 1st, the previous one until then. AniList does not say how many episodes were seen in a year, only when a series was finished: everything is counted on the series finished that year. The list is read once, when it opens. The image is built on the phone and leaves it only through Android's share sheet. AniList accounts only.

### Updates

On each return to the app, at most once an hour, `service/AppUpdater.kt` reads the latest version of the [releases page](https://github.com/Sync-Kai/synckai-android/releases) (`data/GitHubReleases.kt`). A bar offers it: a first tap downloads the APK straight into an Android install session, a second one installs it. Android refuses a file signed with another key, asks for confirmation the first time, and closes SyncKai while it installs; a notification then leads back to it. A refused version is not offered again, except in Settings › Help & about. A test build (`-debug`) never looks for updates.
