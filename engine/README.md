# Matching engine

Finds the AniList entry and the episode number in it. This is the matching engine of the
[SyncKai extension](https://github.com/Sync-Kai/SyncKai), bundled unchanged into
`core/src/main/resources/engine.js` and run by [QuickJS](https://github.com/dokar3/quickjs-kt).

- `entry.ts`: the calls made from Kotlin (`MatchEngine.kt`), and the doubts specific to the phone, which does not
  see the platform's series id (« & » is therefore read as « et » or « and » in titles, and a trailing year is ignored) nor, on Crunchyroll, the season. Two versions of a series with the same name
  are always asked, the one AniList links to the platform first. A doubt always lowers the result to a question.
- `media.ts`: AniList's answers, normalized like the extension does.
- `stubs/`: replacements for the extension's browser modules.

The engine never touches the network: it asks for searches, and the app answers.

## Rebuilding

With the extension cloned next to this repository (or its path in `SYNCKAI`) and its `npm ci` done:

```sh
node ../SyncKai/node_modules/vite/bin/vite.js build -c engine/vite.config.mjs
```

The first line of `engine.js` names the extension's commit. `core/src/test/resources/corpus.json` holds the cases of
the extension's `src/background/sync/__corpus__` with their recorded AniList answers; `MatchEngineTest` checks that
the results are the same.
