# Instructions

- Reply to the owner in French. Documentation and commit messages in English (Conventional Commits), code comments in French.
- **Never guess a series.** Only a `Verdict.Sure` may ever be written without asking.
- `:core` stays pure Kotlin: no Android, no clock (`now` is a parameter). One detector per platform in `core/detection`; a platform's screen rules live only there.
- A detection bug starts with a failing test that reproduces the texts really observed on the phone, then the fix. Never put a profile name, account id or token in a test or a log.
- The accessibility service only reads the packages declared in `screen_reader_service.xml`, never acts on the screen, never reads an input field.
- Screens are stateless composables, colours come from the theme (extension's « Kotatsu » tokens), every text is in `strings.xml` (`values/` English, the default, then fr, de, es, es-419, it, pt-BR, ja, pl): a new text is written in the nine languages, with the words of the extension's catalogs.
- Spacing, colours, radii and components follow the design charter (`docs/design/README.md` of the extension): 4 dp grid, 12 dp inside a card, 16 dp between sections, one filled sakura button (`PrimaryButton`), neutral selection, except in the menu (owner's choice of 2026-12-30): no frame, the chosen section's icon and name in the accent colour.
- Every version with something new for the person gets its entry in « What's new »: `NEWS` (`ui/NewsPage.kt`) and one `news_<minor>` text in the nine languages, plain words, no code terms (`NewsTest` fails without it).
- Gitflow with a linear history (`main`, `develop`, `feature/*`): commit, merge, push, tag and release only on the owner's explicit go.
- **No mention of Claude** in commits, tags, releases or PRs. Author and committer: `QuentinGeerts`.
- The owner's feature document (kanban) is kept up to date all the time: a card for every request, moved at every step (to do, in progress, to be tried by the owner, done, dropped), without being asked.
- Before a merge: green CI. Point out what was not tried on a real phone.
