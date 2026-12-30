# Roadmap

1. **Foundations** (`feature/foundation`): detection validated on a phone with the prototype, episode tracking, welcome, home and settings screens. Nothing leaves the phone.
   Then **anime or not** (`feature/anime-detection`): public AniList search by title, one question when in doubt.
2. **Matching engine** (`feature/anilist-matching`): the TypeScript engine of the extension, embedded, finds the AniList entry and the episode number. Done when the extension's corpus gives the same results on Android.
3. **AniList** (`feature/anilist-account`): sign-in (implicit grant, token encrypted with the Android Keystore), progress update that never goes back, retry when offline, confirmation of uncertain series.
4. **The extension's features**, one batch at a time:
   1. My series (`feature/my-series`): entries in progress, next episode, −/+, status, score.
   2. Schedule and Activity with the extension's screens (`feature/extension-screens`): calendar week, announced sequels, reviews, corrections.
   3. Sync (`feature/sync-feedback`): notification when an episode is added or needs an answer, end-of-series rating, series excluded from My series.
   4. Franchises (`feature/franchises`): watch order of a series, notification when a sequel is announced.
   5. For you (`feature/discovery`): one suggestion at a time from the scores. The stats are in the profile.
   6. New episode alerts, similar series (`feature/finishing`).
   7. MyAnimeList (`feature/myanimelist`): sign-in, episodes sent to both lists, profile, sign-in page.
   8. MyAnimeList's « My series » (`feature/mal-series`): list of the default account, changes carried over to the other one.
   9. Nine languages (`feature/languages`): en, fr, de, es, es-419, it, pt-BR, ja, pl.
   10. Anime page in the app (`feature/anime-page`).
   11. Language choice in the settings (`feature/language-setting`).
   12. Synopsis translated on the phone (`feature/translate-synopsis`, ML Kit). Before Google Play: official « Google Translate » badge next to the translation, ML Kit diagnostics in the data safety form and the privacy policy.
   13. Tablets (`feature/tablet`): menu on the left and centred content from 840 dp wide; anime page to the right of the list from 1200 dp (`feature/two-panes`).
   14. More of AniList on the anime page (`feature/dense-page`): figures, rankings, characters, related anime, tags without spoilers, scores, staff. Tightened in `feature/compact-page`, then `feature/page-return` and `feature/page-height`.
   15. Search for an anime from « Watching » (`feature/search`).
   16. Pages for characters, voices, staff, studios and AniList members (`feature/people`).
   17. Activity feed: followed members and self, then global (`feature/feed`).
   18. Search in the menu with AniList's filters, settings in the header, own comment on the anime page (`feature/menu-search`).
   19. Likes, comments and replies in the activity feed (`feature/feed-talk`).
   20. All of AniList's statistics on the profile and the anime page (`feature/full-stats`).
   21. More of the extension's settings: auto sync, rating prompt, preferred platform, release delays, dormant series, opening tab, remembered matches (`feature/more-settings`).
   22. Backup file, comparison of the two lists (`feature/backup-compare`).
   23. Direction swap in the comparison (`feature/compare-swap`).
   24. Animated start: Kai wakes up, winks, smiles (`feature/splash`).
   25. Pull down to refresh, with Kai as the indicator (`feature/pull-refresh`).
   26. Who liked an activity or a comment, by holding the heart (`feature/likers`).
   27. Own MyAnimeList changes in the activity, with MyAnimeList alone (`feature/mal-feed`).
   28. Announced sequels with MyAnimeList alone (`feature/mal-announced`).
   29. The entry on the anime page with MyAnimeList alone (`feature/mal-page`).
   30. Whole entry edited from the anime page (`feature/edit-entry`).
   31. AniList custom lists, browsed and ticked (`feature/custom-lists`).
   32. Films (`feature/films`).
   33. AniList members hidden or reported (`feature/play-ready`).
   34. « My lists » from MyAnimeList (`feature/mal-lists`).
   35. Covers, banners and portraits opened full screen (`feature/image-viewer`).
   36. The anime page in the colours of its cover, and the cover flying from the list to the page (`feature/page-color`).
   37. The week of the schedule as a manga page, on trial behind a button (`feature/manga-agenda`).
   38. Touching a row or a suggestion anywhere opens its page (`feature/open-anywhere`).
   39. "Where was I?" on the page of a series left aside for three weeks (`feature/where-i-was`).
   40. Downloaded episodes of Crunchyroll, whose session has no title (`bugfix/crunchyroll-downloads`).
   41. Offline: a banner, − and + kept until the network is back (`feature/offline`).
   42. Touching the open tab again goes back to its start (`feature/tab-home`).
   43. Home screen widget in three sizes: next episode, catch-up, the week (`feature/widget`).
   44. Kai in the app: asleep late at night, carried away at the third episode in a row, and six moods for the score (`feature/kai-moods`).
   45. « I have time »: a plan that fits in 25 minutes to 2 hours, with the episodes waiting in My series (`feature/evening`).
   46. Kai dresses up: a costume for each genre on an anime's page, a holiday outfit at start-up and on refresh (`feature/kai-costumes`).
   47. « Your year in anime » on the profile: the series finished in the year, their genres, the best one, and an image to share (`feature/year-review`).
   48. The selection of split tabs slides like a bubble, from one screen to the other too (`feature/sliding-tabs`).
   49. Tapping Kai on a series page names the costume for a few seconds (`feature/costume-name`).
   50. Kai waits on every loading screen: he searches, thinks or reads (`feature/kai-everywhere`).
   51. Kai has a costume for 279 more themes, read from AniList's tags (`feature/kai-themes`).
   52. Kai's wardrobe on the profile: the costumes given by the finished series, twelve achievements, and the one he wears at start-up (`feature/wardrobe`).
   53. A page opens at once with the title, cover, progress and score the list already knows; Kai only shows up after 0.2 s, and his place is kept (`feature/instant-page`).
   54. The pages and the weeks of the schedule already opened are kept for three days, shown at once and even offline; going back to a page no longer reads it again within five minutes (`feature/kept-pages`).
   55. « What's new » in the settings: what each version brought, in the nine languages, with a dot on the gear after an update (`feature/whats-new`).
   56. Swiping a series in "Watching": right for one more episode, kept five seconds so it can be undone, left to pause it; holding it opens a preview (`feature/swipe-preview`).
   57. Kai and the chosen outfit are the icon of the Profile tab (`feature/swipe-preview`).
   58. The episode being watched follows from tab to tab, or stays in "Watching" (Settings › Display); "My lists" as rows, covers or a mosaic; four shortcuts on the app's icon; a quick settings tile (`feature/everywhere`).
   59. Spoiler shield: comments about an episode not seen yet stay hidden until tapped (Settings › Display); "For you" also draws from "Plan to watch" (`feature/dice-shield`).
   60. A bell next to the settings: AniList notifications, marked as read when opened; with MyAnimeList alone, whose API has none, the episodes and sequels SyncKai announced (`feature/bell`).
   61. "You know this voice": on a character or a voice actor, their other roles in the series the person watched (`feature/voice`).
   62. "Guess the anime", one blurred cover a day, and "Your sky", the finished series as constellations by genre, both from the Profile (`feature/guess`).
   63. "Together": the anime planned by both the person and someone they follow on AniList, and how close their scores are, from "For you" › "My list" (`feature/duo`).
   64. A status or a message opened from the bell, with its likes and comments, instead of the website (`feature/status`).
   65. Light theme, chosen in Settings › Display: dark, light or like the phone (`feature/light-theme`). The start-up, "Your sky" and the widgets stay dark.
   66. Every like, reply, mention and forum notification opens in the app, manga activities and forum threads included (`feature/bell-opens-here`).
   67. The AniList feed by anime: who is where, one card open at a time, or in order as before; on a tablet, the preview of a series shows in the right-hand pane; a countdown while AniList asks for a pause, then the screen reads again by itself; a search in the settings (`feature/activity-by-anime`).
   68. An anime's page folds under a bar with its title, its contents and the list buttons; Kai's pulse says when an app is no longer recognised, and "Why?" explains each episode in Activity; one correction sets where the sequel starts for every later episode; a copy every week, and a new phone set up from it; the translation languages can be removed (`feature/folding-and-pulse`).
   69. "Bedside Kai", an Android screen saver: a dim clock at night, a sunrise before the alarm, then the day's episodes in the sky; the gear always opens the first page of the settings; a sequel whose start is unknown is asked, never prefilled (`feature/bedside-kai`).

   Not portable as they are: side panel, keyboard shortcuts, « On this page », history imports (they live in the browser).
5. **Release**: [APK on GitHub](releasing.md), updated from the app, with a [privacy policy](../PRIVACY.md). Google Play was dropped on 2026-12-30.

## Known limits

- Netflix is read in the app's nine languages (captured on 2026-12-28), Prime Video and Crunchyroll in French and English, Disney+ films in the languages whose word for animation starts with « anima » and in Japanese. ADN is read in French only.
- Ads may shift the position (not measured).
- Prime Video: the duration is read on the progress bar; until it is seen, 24 minutes are assumed.
- Films are recognised on Crunchyroll, and on Disney+, Netflix and Prime Video once their page has been open before the player (on Prime Video, once the player's controls have been shown too). A film that AniList does not know under Netflix's title is hidden (Settings › Sync › Excluded series). A film whose translated title is unknown to AniList is asked, with the films of its series as choices. Not on ADN yet.
- Prime Video in a floating window: the episode is kept while another page of Prime Video is open behind it (to confirm if the remaining time was never read); back in full screen, or near the credits, the controls must be shown again.
- Prime Video at accelerated speed: the remaining time is counted at normal speed.
