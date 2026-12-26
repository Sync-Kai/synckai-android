# Roadmap

1. **Foundations** (`feature/foundation`): detection validated on a phone with the prototype, episode tracking, welcome, home and settings screens. Nothing leaves the phone.
2. **Matching engine**: the TypeScript engine of the extension, embedded, finds the AniList entry and the episode number. Done when the extension's corpus gives the same results on Android.
3. **AniList**: sign-in (implicit grant, token encrypted with the Android Keystore), progress update that never goes back, retry when offline, confirmation of uncertain series.
4. **Release**: privacy policy, accessibility declaration, Google Play.

## Known limits

- French screens only; ADN is not supported.
- Ads may shift the position (not measured).
- Prime Video gives no duration: an episode counts as finished when less than 15 % of 24 minutes is left.
- Prime Video at accelerated speed: the remaining time is counted at normal speed.
