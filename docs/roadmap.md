# Roadmap

1. **Foundations** (`feature/foundation`): detection validated on a phone with the prototype, episode tracking, welcome, home and settings screens. Nothing leaves the phone.
   Then **anime or not** (`feature/anime-detection`): public AniList search by title, one question when in doubt.
2. **Matching engine** (`feature/anilist-matching`): the TypeScript engine of the extension, embedded, finds the AniList entry and the episode number. Done when the extension's corpus gives the same results on Android.
3. **AniList** (`feature/anilist-account`): sign-in (implicit grant, token encrypted with the Android Keystore), progress update that never goes back, retry when offline, confirmation of uncertain series.
4. **Release**: privacy policy, accessibility declaration, Google Play.

## Known limits

- Screens in French, and in English for Prime Video and Crunchyroll; Netflix in English still to capture. ADN is not supported.
- Ads may shift the position (not measured).
- Prime Video: the duration is read on the progress bar; until it is seen, 24 minutes are assumed.
- Films are not recognised: the session gives a title without a series.
- Prime Video at accelerated speed: the remaining time is counted at normal speed.
