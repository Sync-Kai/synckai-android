# Privacy Policy · Politique de confidentialité · Datenschutzerklärung

**SyncKai for Android** (`app.synckai.android`) · Effective date / Date d'effet / Gültig ab: **2026-12-30**

English is the reference version; the French and German translations follow. The browser extension has [its own policy](https://github.com/Sync-Kai/SyncKai/blob/HEAD/PRIVACY.md).

- [English](#english)
- [Français](#français)
- [Deutsch](#deutsch)

---

## English

### In short

SyncKai has **no server** and its developer receives **none of your data**. What you watch is recognised on your phone. Only AniList and MyAnimeList are contacted to find your series and update your lists. No ads, no analytics by SyncKai, no selling of data.

### What SyncKai reads on your phone

**Text on the screen (accessibility service).** Only if you accept it on a dedicated screen, then turn the service on in Android's settings. SyncKai reads the text shown by five apps only: Crunchyroll, ADN, Netflix, Disney+ and Prime Video. It looks for the series, the season, the episode, the title of a film and the remaining time. The text is analysed in memory on your phone; the screen content itself is neither saved nor sent. SyncKai never reads your other apps, never reads what you type and never taps anything for you.

**Playback state ("notification access").** Android puts the access to media sessions behind this permission. SyncKai reads the title, position, duration and play or pause state of the same five apps. It reads **no notification**.

You can turn off each permission in Android's settings, and each streaming app in Settings › Platforms.

### What is sent, and to whom

| Recipient | What | When |
| --- | --- | --- |
| AniList (`graphql.anilist.co`) | The title of the series or film being played, **without your account**, to know if it is an anime and find its entry. On Netflix, Disney+ and Prime Video, this can also be the title of something that is not an anime | When you play it |
| AniList, if you connect your account | Your access token, with the finished episode and the changes you make: progress, status, score, dates, comments, custom lists, favourites, likes, replies, messages to members, follows, review votes, account settings | When an episode is finished, or when you act |
| MyAnimeList (`api.myanimelist.net`), if you connect your account | Your access token, with the finished episode and the changes you make to your list | Same |
| AniList and MyAnimeList | Requests to show your lists, your profile and statistics, series pages, the schedule, the activity feed, suggestions, announced sequels and what you search for | When you open these screens, and in the background for new episode and sequel alerts, and for the widget if you add it |
| Image servers of AniList and MyAnimeList | The address of the cover or avatar to load | When it is shown |
| Google (ML Kit) | If you tap « Translate »: the translation is made **on your phone**, the text is not sent. Google's library downloads the language and [sends Google technical data](https://developers.google.com/ml-kit/android-data-disclosure): device and app information, an installation identifier, performance and errors | When you translate |
| Google Play, to update SyncKai from the app | [Technical data](https://developer.android.com/guide/playcore/in-app-updates): device information and the version of SyncKai, to know if a newer one exists and its size. Nothing about what you watch. Nothing is downloaded without your agreement | When you open SyncKai |

Like any internet service, these recipients see your IP address. Their own policies apply: [AniList](https://anilist.co/terms), [MyAnimeList](https://myanimelist.net/about/privacy_policy), [Google](https://policies.google.com/privacy). All requests use HTTPS.

What you post, like or change on AniList or MyAnimeList can be public there, depending on your settings on these services. A message to an AniList member is public unless you send it as private.

### What stays on your phone

In the private storage of the app, which other apps cannot read:

- your settings, the answers and matches you chose, the excluded series, the AniList members you hid;
- the last 200 finished episodes at most, with the result of their sync;
- the episode being played, for 12 hours at most, to recognise it after a restart;
- for « Kai's pulse », for 14 days: when an episode was recognised on each platform, and when a playback was not. No title;
- the last 5 episodes stopped before the end, for 14 days, with their series and the share watched, to explain why they were not added;
- copies of your list, of announced sequels and of suggestions, to show them faster;
- the series pages and the weeks of the schedule you opened, for 3 days at most, to show them at once, even offline;
- your access tokens, **encrypted** with a key kept by the Android Keystore. SyncKai never sees your password: you sign in on the AniList or MyAnimeList website;
- the diagnostic log, **only if you turn it on**: what SyncKai recognised, never your tokens. It leaves your phone only if you share it yourself.

Nothing is included in Android's cloud backup or device transfer. The backup file you can export contains your settings, matches and history, never your tokens; you choose where it is saved. If you turn on the automatic backup, the same file is written every week to the folder you pick; SyncKai only deletes its own older copies. These files stay in the folder until you delete them.

### Deleting your data

- **Sign out** (Settings › Accounts): deletes the token and the copies of the list of that account.
- **Clear finished episodes** (Settings): deletes the history and the log.
- **Uninstall the app**, or clear its storage in Android's settings: deletes everything on the phone.
- What was added to your lists stays on AniList and MyAnimeList: delete it there. You can also revoke SyncKai's access in the settings of your AniList and MyAnimeList accounts.

The developer holds no data about you, so there is nothing to request or to delete on their side.

### Children

SyncKai is not directed at children. AniList and MyAnimeList set their own minimum age.

### Changes and contact

Changes are published on this page, with a new date; its [history is public](https://github.com/Sync-Kai/synckai-android/commits/HEAD/PRIVACY.md). Questions: [GitHub Issues](https://github.com/Sync-Kai/synckai-android/issues), without personal information since they are public, or the e-mail address on the app's Google Play page.

SyncKai is not affiliated with AniList, MyAnimeList, Crunchyroll, ADN, Netflix, Disney+, Prime Video or Google.

---

## Français

### En bref

SyncKai n'a **aucun serveur** et son développeur ne reçoit **aucune de tes données**. Ce que tu regardes est reconnu sur ton téléphone. Seuls AniList et MyAnimeList sont contactés, pour trouver tes séries et mettre tes listes à jour. Aucune publicité, aucune mesure d'audience par SyncKai, aucune revente de données.

### Ce que SyncKai lit sur ton téléphone

**Le texte à l'écran (service d'accessibilité).** Seulement si tu l'acceptes sur un écran dédié, puis si tu actives le service dans les réglages d'Android. SyncKai lit le texte affiché par cinq applications seulement : Crunchyroll, ADN, Netflix, Disney+ et Prime Video. Il y cherche la série, la saison, l'épisode, le titre d'un film et le temps restant. Le texte est analysé en mémoire, sur ton téléphone ; le contenu de l'écran n'est ni enregistré ni envoyé. SyncKai ne lit jamais tes autres applications ni ce que tu tapes, et n'appuie jamais sur rien à ta place.

**L'état de la lecture (« accès aux notifications »).** Android range l'accès aux sessions de lecture derrière cette autorisation. SyncKai lit le titre, la position, la durée et l'état lecture ou pause de ces cinq mêmes applications. Il ne lit **aucune notification**.

Tu peux retirer chaque autorisation dans les réglages d'Android, et chaque application de streaming dans Réglages › Plateformes.

### Ce qui est envoyé, et à qui

| Destinataire | Quoi | Quand |
| --- | --- | --- |
| AniList (`graphql.anilist.co`) | Le titre de la série ou du film en lecture, **sans ton compte**, pour savoir si c'est un anime et trouver sa fiche. Sur Netflix, Disney+ et Prime Video, ce peut aussi être le titre d'un programme qui n'est pas un anime | Quand tu le lances |
| AniList, si tu connectes ton compte | Ton jeton d'accès, avec l'épisode terminé et les changements que tu fais : progression, statut, note, dates, commentaires, listes personnalisées, favoris, mentions « J'aime », réponses, messages aux membres, abonnements, votes sur les critiques, réglages du compte | Quand un épisode est terminé, ou quand tu agis |
| MyAnimeList (`api.myanimelist.net`), si tu connectes ton compte | Ton jeton d'accès, avec l'épisode terminé et les changements que tu fais dans ta liste | Idem |
| AniList et MyAnimeList | Les demandes pour afficher tes listes, ton profil et tes statistiques, les fiches, l'agenda, le fil d'activité, les suggestions, les suites annoncées et tes recherches | Quand tu ouvres ces écrans, et en arrière-plan pour les alertes de nouveaux épisodes et de suites, et pour le widget si tu l'ajoutes |
| Serveurs d'images d'AniList et de MyAnimeList | L'adresse de l'affiche ou de l'avatar à charger | Quand il s'affiche |
| Google (ML Kit) | Si tu appuies sur « Traduire » : la traduction se fait **sur ton téléphone**, le texte n'est pas envoyé. La bibliothèque de Google télécharge la langue et [envoie à Google des données techniques](https://developers.google.com/ml-kit/android-data-disclosure) : informations sur l'appareil et l'application, identifiant d'installation, performances et erreurs | Quand tu traduis |
| Google Play, pour mettre SyncKai à jour depuis l'application | [Des données techniques](https://developer.android.com/guide/playcore/in-app-updates) : informations sur l'appareil et version de SyncKai, pour savoir s'il en existe une plus récente et sa taille. Rien sur ce que tu regardes. Rien n'est téléchargé sans ton accord | Quand tu ouvres SyncKai |

Comme tout service sur Internet, ces destinataires voient ton adresse IP. Leurs propres règles s'appliquent : [AniList](https://anilist.co/terms), [MyAnimeList](https://myanimelist.net/about/privacy_policy), [Google](https://policies.google.com/privacy). Toutes les demandes passent en HTTPS.

Ce que tu publies, aimes ou changes sur AniList ou MyAnimeList peut y être public, selon tes réglages sur ces services. Un message à un membre d'AniList est public, sauf si tu l'envoies en privé.

### Ce qui reste sur ton téléphone

Dans l'espace privé de l'application, que les autres applications ne peuvent pas lire :

- tes réglages, tes réponses et les correspondances que tu as choisies, les séries exclues, les membres d'AniList que tu as masqués ;
- les 200 derniers épisodes terminés au plus, avec le résultat de leur synchronisation ;
- l'épisode en cours, 12 heures au plus, pour le reconnaître après un redémarrage ;
- pour « Le pouls de Kai », pendant 14 jours : quand un épisode a été reconnu sur chaque plateforme, et quand une lecture ne l'a pas été. Aucun titre ;
- les 5 derniers épisodes arrêtés avant la fin, pendant 14 jours, avec leur série et la part vue, pour t'expliquer pourquoi ils n'ont pas été notés ;
- des copies de ta liste, des suites annoncées et des suggestions, pour les afficher plus vite ;
- les fiches et les semaines de l'agenda que tu as ouvertes, 3 jours au plus, pour les afficher aussitôt, même sans réseau ;
- tes jetons d'accès, **chiffrés** avec une clé gardée par le Keystore d'Android. SyncKai ne voit jamais ton mot de passe : la connexion se fait sur le site d'AniList ou de MyAnimeList ;
- le journal de diagnostic, **seulement si tu l'actives** : ce que SyncKai a reconnu, jamais tes jetons. Il ne quitte ton téléphone que si tu le partages toi-même.

Rien n'est inclus dans la sauvegarde en ligne d'Android ni dans le transfert vers un autre appareil. Le fichier de sauvegarde que tu peux exporter contient tes réglages, tes correspondances et ton historique, jamais tes jetons ; tu choisis où l'enregistrer. Si tu actives la copie automatique, le même fichier est écrit chaque semaine dans le dossier que tu choisis ; SyncKai n'y efface que ses propres copies plus anciennes. Ces fichiers restent dans le dossier jusqu'à ce que tu les supprimes.

### Supprimer tes données

- **Te déconnecter** (Réglages › Comptes) : supprime le jeton et les copies de la liste de ce compte.
- **Effacer les épisodes terminés** (Réglages) : supprime l'historique et le journal.
- **Désinstaller l'application**, ou effacer son stockage dans les réglages d'Android : supprime tout ce qui est sur le téléphone.
- Ce qui a été ajouté à tes listes reste sur AniList et MyAnimeList : supprime-le là-bas. Tu peux aussi retirer l'accès de SyncKai dans les réglages de tes comptes AniList et MyAnimeList.

Le développeur ne détient aucune donnée sur toi : il n'y a rien à lui demander ni à faire supprimer chez lui.

### Enfants

SyncKai ne s'adresse pas aux enfants. AniList et MyAnimeList fixent leur propre âge minimum.

### Modifications et contact

Les modifications sont publiées sur cette page, avec une nouvelle date ; son [historique est public](https://github.com/Sync-Kai/synckai-android/commits/HEAD/PRIVACY.md). Questions : [GitHub Issues](https://github.com/Sync-Kai/synckai-android/issues), sans information personnelle car elles sont publiques, ou l'adresse e-mail de la page Google Play de l'application.

SyncKai n'est affilié ni à AniList, ni à MyAnimeList, Crunchyroll, ADN, Netflix, Disney+, Prime Video ou Google.

---

## Deutsch

### Kurz gesagt

SyncKai hat **keinen Server**, und der Entwickler erhält **keine deiner Daten**. Was du schaust, wird auf deinem Handy erkannt. Nur AniList und MyAnimeList werden kontaktiert, um deine Serien zu finden und deine Listen zu aktualisieren. Keine Werbung, keine Nutzungsanalyse durch SyncKai, kein Verkauf von Daten.

### Was SyncKai auf deinem Handy liest

**Text auf dem Bildschirm (Bedienungshilfe).** Nur wenn du auf einem eigenen Bildschirm zustimmst und den Dienst danach in den Android-Einstellungen einschaltest. SyncKai liest nur den Text, den fünf Apps anzeigen: Crunchyroll, ADN, Netflix, Disney+ und Prime Video. Gesucht werden Serie, Staffel, Folge, Filmtitel und Restzeit. Der Text wird im Arbeitsspeicher deines Handys ausgewertet; der Bildschirminhalt selbst wird weder gespeichert noch gesendet. SyncKai liest nie deine anderen Apps, nie deine Eingaben und tippt nie etwas für dich an.

**Wiedergabestatus („Benachrichtigungszugriff“).** Android verlangt diese Berechtigung für den Zugriff auf Mediensitzungen. SyncKai liest Titel, Position, Dauer und den Status Wiedergabe oder Pause derselben fünf Apps. Es liest **keine Benachrichtigung**.

Du kannst jede Berechtigung in den Android-Einstellungen entziehen und jede Streaming-App unter Einstellungen › Plattformen ausschalten.

### Was an wen gesendet wird

| Empfänger | Was | Wann |
| --- | --- | --- |
| AniList (`graphql.anilist.co`) | Der Titel der laufenden Serie oder des Films, **ohne dein Konto**, um zu prüfen, ob es ein Anime ist, und den Eintrag zu finden. Bei Netflix, Disney+ und Prime Video kann das auch der Titel einer Sendung sein, die kein Anime ist | Wenn du sie abspielst |
| AniList, wenn du dein Konto verbindest | Dein Zugriffstoken mit der beendeten Folge und deinen Änderungen: Fortschritt, Status, Bewertung, Daten, Kommentare, eigene Listen, Favoriten, „Gefällt mir“, Antworten, Nachrichten an Mitglieder, gefolgte Personen und Diskussionen, Stimmen zu Rezensionen, Kontoeinstellungen | Wenn eine Folge beendet ist oder du etwas tust |
| MyAnimeList (`api.myanimelist.net`), wenn du dein Konto verbindest | Dein Zugriffstoken mit der beendeten Folge und deinen Änderungen an der Liste | Ebenso |
| AniList und MyAnimeList | Anfragen, um deine Listen, dein Profil und deine Statistiken, Serienseiten, Kalender, Aktivitäten, Vorschläge, angekündigte Fortsetzungen und deine Suchen zu zeigen | Wenn du diese Seiten öffnest, und im Hintergrund für Hinweise auf neue Folgen und Fortsetzungen und für das Widget, falls du es hinzufügst |
| Bildserver von AniList und MyAnimeList | Die Adresse des Covers oder Avatars | Wenn das Bild angezeigt wird |
| Google (ML Kit) | Wenn du auf „Übersetzen“ tippst: Die Übersetzung entsteht **auf deinem Handy**, der Text wird nicht gesendet. Googles Bibliothek lädt die Sprache herunter und [sendet technische Daten an Google](https://developers.google.com/ml-kit/android-data-disclosure): Angaben zu Gerät und App, eine Installationskennung, Leistung und Fehler | Wenn du übersetzt |
| Google Play, um SyncKai in der App zu aktualisieren | [Technische Daten](https://developer.android.com/guide/playcore/in-app-updates): Angaben zum Gerät und die Version von SyncKai, um zu prüfen, ob es eine neuere gibt und wie groß sie ist. Nichts darüber, was du schaust. Ohne deine Zustimmung wird nichts heruntergeladen | Wenn du SyncKai öffnest |

Wie jeder Internetdienst sehen diese Empfänger deine IP-Adresse. Es gelten ihre eigenen Regeln: [AniList](https://anilist.co/terms), [MyAnimeList](https://myanimelist.net/about/privacy_policy), [Google](https://policies.google.com/privacy). Alle Anfragen laufen über HTTPS.

Was du auf AniList oder MyAnimeList veröffentlichst, magst oder änderst, kann dort je nach deinen Einstellungen öffentlich sein. Eine Nachricht an ein AniList-Mitglied ist öffentlich, außer du sendest sie privat.

### Was auf deinem Handy bleibt

Im privaten Speicher der App, den andere Apps nicht lesen können:

- deine Einstellungen, Antworten und gewählten Zuordnungen, ausgeschlossene Serien, von dir ausgeblendete AniList-Mitglieder;
- höchstens die letzten 200 beendeten Folgen mit dem Ergebnis ihrer Synchronisierung;
- die laufende Folge, höchstens 12 Stunden, um sie nach einem Neustart wiederzuerkennen;
- für „Kais Puls“, 14 Tage lang: wann auf jeder Plattform eine Folge erkannt wurde und wann eine Wiedergabe nicht. Kein Titel;
- die letzten 5 vor dem Ende gestoppten Folgen, 14 Tage lang, mit Serie und gesehenem Anteil, um dir zu erklären, warum sie nicht eingetragen wurden;
- Kopien deiner Liste, der angekündigten Fortsetzungen und der Vorschläge, um sie schneller zu zeigen;
- deine Zugriffstoken, **verschlüsselt** mit einem Schlüssel aus dem Android Keystore. SyncKai sieht dein Passwort nie: Du meldest dich auf der Website von AniList oder MyAnimeList an;
- das Diagnoseprotokoll, **nur wenn du es einschaltest**: was SyncKai erkannt hat, nie deine Token. Es verlässt dein Handy nur, wenn du es selbst teilst.

Nichts davon gelangt in die Cloud-Sicherung von Android oder die Übertragung auf ein anderes Gerät. Die Sicherungsdatei, die du exportieren kannst, enthält Einstellungen, Zuordnungen und Verlauf, nie deine Token; du wählst, wo sie gespeichert wird. Wenn du die automatische Sicherung einschaltest, wird dieselbe Datei jede Woche in den Ordner geschrieben, den du auswählst; SyncKai löscht dort nur seine eigenen älteren Kopien. Diese Dateien bleiben im Ordner, bis du sie löschst.

### Deine Daten löschen

- **Abmelden** (Einstellungen › Konten): löscht das Token und die Kopien der Liste dieses Kontos.
- **Beendete Folgen löschen** (Einstellungen): löscht Verlauf und Protokoll.
- **App deinstallieren** oder ihren Speicher in den Android-Einstellungen leeren: löscht alles auf dem Handy.
- Was deinen Listen hinzugefügt wurde, bleibt auf AniList und MyAnimeList: Lösche es dort. Du kannst SyncKai den Zugriff auch in den Einstellungen deiner AniList- und MyAnimeList-Konten entziehen.

Der Entwickler besitzt keine Daten über dich; bei ihm gibt es nichts anzufordern oder zu löschen.

### Kinder

SyncKai richtet sich nicht an Kinder. AniList und MyAnimeList legen ihr eigenes Mindestalter fest.

### Änderungen und Kontakt

Änderungen erscheinen auf dieser Seite mit neuem Datum; der [Verlauf ist öffentlich](https://github.com/Sync-Kai/synckai-android/commits/HEAD/PRIVACY.md). Fragen: [GitHub Issues](https://github.com/Sync-Kai/synckai-android/issues), ohne persönliche Angaben, da sie öffentlich sind, oder die E-Mail-Adresse auf der Google-Play-Seite der App.

SyncKai steht in keiner Verbindung zu AniList, MyAnimeList, Crunchyroll, ADN, Netflix, Disney+, Prime Video oder Google.
