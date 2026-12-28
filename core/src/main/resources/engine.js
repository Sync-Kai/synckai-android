// Généré par engine/, depuis l'extension SyncKai bbb3159. Ne pas modifier.
var engine = (function(exports) {
	Object.defineProperty(exports, Symbol.toStringTag, { value: "Module" });
	// engine/stubs/url.ts
	/** QuickJS n'a pas `URL`. Le moteur ne lit que l'hôte, le chemin et les paramètres des liens d'AniList. */
	var SimpleUrl = class {
		hostname;
		pathname;
		searchParams;
		constructor(url) {
			const parts = /^https?:\/\/(?:[^/?#@]*@)?([^/?#:]+)(?::\d+)?([^?#]*)(?:\?([^#]*))?/i.exec(url.trim());
			if (!parts?.[1]) throw new TypeError(`URL invalide : ${url}`);
			this.hostname = parts[1].toLowerCase();
			this.pathname = parts[2] || "/";
			const query = (parts[3] ?? "").split("&").map((pair) => pair.split("="));
			this.searchParams = { get: (name) => {
				const pair = query.find(([key]) => key === name);
				return pair ? decodeURIComponent((pair[1] ?? "").replace(/\+/g, " ")) : null;
			} };
		}
	};
	Object.assign(globalThis, { URL: SimpleUrl });
	// ../SyncKai/src/shared/hosts.ts
	/** Prédicat : `hostname` est l'un de ces domaines ou l'un de leurs sous-domaines (casse ignorée) */
	function domainOrSubdomain(...domains) {
		return (hostname) => {
			const host = hostname.toLowerCase();
			return domains.some((domain) => host === domain || host.endsWith(`.${domain}`));
		};
	}
	// ../SyncKai/src/platforms/ids.ts
	/** Ordre fixe des plateformes (liens, réglages, repli de « Ouvrir ») */
	var STREAMING_PLATFORMS = [
		"crunchyroll",
		"adn",
		"netflix",
		"disney",
		"prime"
	];
	/** Record exhaustif construit plateforme par plateforme (ex : délais par défaut de l'agenda) */
	function platformRecord(value) {
		return Object.fromEntries(STREAMING_PLATFORMS.map((platform) => [platform, value(platform)]));
	}
	// ../SyncKai/src/platforms/registry.ts
	var CRUNCHYROLL_ID = /^[A-Z0-9]{4,20}$/i;
	var ADN_ID = /^\d{1,9}$/;
	var NETFLIX_ID = /^\d{1,12}$/;
	var DISNEY_ENTITY_ID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
	/** GTI compact de Prime Video (26 caractères, chemin /detail/{id} d'une page de saison) */
	var PRIME_COMPACT_GTI = /^[0-9A-Z]{26}$/i;
	var PLATFORMS = {
		crunchyroll: {
			label: "Crunchyroll",
			icon: "/brands/crunchyroll.png",
			homeUrl: "https://www.crunchyroll.com",
			matchesHost: domainOrSubdomain("crunchyroll.com"),
			linkRequired: false,
			searchable: true,
			optionalMatches: [],
			seriesIdInPath: /^\/(?:[a-z]{2}(?:-[a-z]{2})?\/)?series\/([A-Z0-9]+)(?:\/|$)/i,
			seriesUrl: (seriesId, slug) => seriesId !== null && CRUNCHYROLL_ID.test(seriesId) ? `https://www.crunchyroll.com/series/${seriesId.toUpperCase()}${slug ? `/${slug}` : ""}` : null,
			searchUrl: (query) => `https://www.crunchyroll.com/search?q=${query}`
		},
		adn: {
			label: "ADN",
			icon: "/brands/adn.png",
			homeUrl: "https://animationdigitalnetwork.com",
			matchesHost: domainOrSubdomain("animationdigitalnetwork.com", "animationdigitalnetwork.fr", "animationdigitalnetwork.de"),
			linkRequired: false,
			searchable: true,
			optionalMatches: [],
			seriesIdInPath: /^\/(?:[a-z]{2}\/)?video\/(\d+)-/i,
			seriesUrl: (seriesId, slug) => seriesId !== null && ADN_ID.test(seriesId) && slug !== null ? `https://animationdigitalnetwork.com/video/${seriesId}-${slug}` : null,
			searchUrl: (query) => `https://animationdigitalnetwork.com/video?search=${query}`
		},
		netflix: {
			label: "Netflix",
			icon: "/brands/netflix.png",
			homeUrl: "https://www.netflix.com",
			matchesHost: domainOrSubdomain("netflix.com"),
			linkRequired: true,
			searchable: false,
			optionalMatches: ["https://*.netflix.com/*"],
			seriesIdInPath: /^\/(?:[a-z]{2}(?:-[a-z]{2})?\/)?title\/(\d+)(?:\/|$)/i,
			seriesUrl: (seriesId) => seriesId !== null && NETFLIX_ID.test(seriesId) ? `https://www.netflix.com/title/${seriesId}` : null,
			searchUrl: (query) => `https://www.netflix.com/search?q=${query}`
		},
		disney: {
			label: "Disney+",
			icon: "/brands/disney.png",
			homeUrl: "https://www.disneyplus.com",
			matchesHost: domainOrSubdomain("disneyplus.com"),
			linkRequired: true,
			searchable: false,
			optionalMatches: ["https://*.disneyplus.com/*"],
			seriesIdInPath: /^\/(?:[a-z]{2,3}(?:-[a-z0-9]{2,4})?\/)?browse\/entity-([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})(?:\/|$)/i,
			seriesUrl: (seriesId) => seriesId !== null && DISNEY_ENTITY_ID.test(seriesId) ? `https://www.disneyplus.com/browse/entity-${seriesId.toLowerCase()}` : null,
			searchUrl: (query) => `https://www.disneyplus.com/search?q=${query}`
		},
		prime: {
			label: "Prime Video",
			icon: "/brands/prime.png",
			homeUrl: "https://www.primevideo.com",
			matchesHost: domainOrSubdomain("primevideo.com"),
			linkRequired: false,
			searchable: false,
			optionalMatches: ["https://*.primevideo.com/*"],
			seriesIdInPath: /^\/(?:region\/[a-z]{2}\/)?(?:-\/[a-z]{2}(?:-[a-z]{2})?\/)?detail\/([A-Z0-9]{10}|[0-9A-Z]{26}|amzn1\.dv\.gti\.[0-9a-f-]{36})(?:\/|$)/i,
			seriesUrl: (seriesId) => seriesId !== null && PRIME_COMPACT_GTI.test(seriesId) ? `https://www.primevideo.com/detail/${seriesId.toUpperCase()}` : null,
			searchUrl: (query) => `https://www.primevideo.com/search?phrase=${query}`
		}
	};
	STREAMING_PLATFORMS.flatMap((platform) => PLATFORMS[platform].optionalMatches);
	platformRecord((platform) => PLATFORMS[platform].label);
	// ../SyncKai/src/shared/title.ts
	/** "Shingeki no Kyojin: Season 2" → "shingeki no kyojin season 2" (accents et ponctuation retirés) */
	function normalizeTitle(title) {
		return title.normalize("NFKD").replace(/[̀-ͯ]/g, "").toLowerCase().replace(/[^a-z0-9]+/g, " ").trim();
	}
	/**
	* Titre sans accents pour la recherche AniList : sa recherche ignore les synonymes accentués
	* (« Moi, quand je me réincarne en Slime » : aucun résultat, « … reincarne … » : la fiche). null si rien à retirer.
	*/
	function withoutDiacritics(title) {
		const stripped = title.normalize("NFKD").replace(/[̀-ͯ]/g, "").normalize("NFC");
		return stripped !== title.normalize("NFC") ? stripped : null;
	}
	/** Slug d'URL (« that-time-i-got-reincarnated-as-a-slime ») en texte de recherche, null s'il est vide */
	function slugSearchTitle(slug) {
		if (!slug) return null;
		let decoded = slug;
		try {
			decoded = decodeURIComponent(slug);
		} catch {}
		return decoded.replace(/[-_]+/g, " ").replace(/\s+/g, " ").trim() || null;
	}
	// engine/stubs/logger.ts
	var silent = () => {};
	var createLogger = () => ({
		debug: silent,
		info: silent,
		warn: silent,
		error: silent
	});
	// engine/stubs/i18n.ts
	/** Le moteur rend la clé de la raison ; l'application a ses propres textes. */
	var t = (key) => key;
	var formatList = (items) => items.join(", ");
	// ../SyncKai/src/background/sync/matching/season-groups.ts
	var ROMAN = {
		i: 1,
		ii: 2,
		iii: 3,
		iv: 4,
		v: 5,
		vi: 6,
		vii: 7,
		viii: 8,
		ix: 9,
		x: 10
	};
	/** Séparateurs tolérés avant le marqueur : " Part 2", ": Part 2", " - Part 2", " (Part 2)", " ～第2クール～" */
	var LEAD = String.raw`[\s:：\-–—~～(（\[]*`;
	var TRAIL = String.raw`\s*[)）\]~～]?\s*$`;
	/**
	* Marqueurs de partie en fin de titre (titre brut, avant normalisation : les caractères japonais
	* seraient perdus). Le groupe 1 capture le numéro de la partie.
	*/
	var COUR_MARKERS = [
		new RegExp(String.raw`${LEAD}\b(?:part|cour)\s*\.?\s*(\d+|[ivx]+)${TRAIL}`, "i"),
		new RegExp(String.raw`${LEAD}\b(\d+)\s*(?:st|nd|rd|th)\s+(?:part|cour)${TRAIL}`, "i"),
		new RegExp(String.raw`${LEAD}第\s*([0-9０-９]+)\s*(?:クール|部)${TRAIL}`)
	];
	function toPartNumber(raw) {
		const ascii = raw.replace(/[０-９]/g, (d) => String.fromCharCode(d.charCodeAt(0) - 65248)).toLowerCase();
		const value = /^\d+$/.test(ascii) ? Number.parseInt(ascii, 10) : ROMAN[ascii] ?? null;
		return value !== null && value >= 1 && value <= 10 ? value : null;
	}
	/**
	* Retire un marqueur de partie final : "Mushoku Tensei II: … Part 2" → { base: "mushoku tensei ii …", part: 2 }.
	* "Season 2 Part 2" → base "… season 2". null si le titre ne se termine pas par un marqueur.
	*/
	function stripCourMarker(title) {
		for (const marker of COUR_MARKERS) {
			const match = marker.exec(title);
			const part = match ? toPartNumber(match[1] ?? "") : null;
			if (!match || part === null) continue;
			const base = normalizeTitle(title.slice(0, match.index));
			if (base) return {
				base,
				part
			};
		}
		return null;
	}
	/** Clés de référence d'une fiche : titres normalisés, avec et sans marqueur de partie */
	function referenceKeys(titles) {
		const keys = /* @__PURE__ */ new Set();
		for (const title of titles) {
			const key = normalizeTitle(title);
			if (key) keys.add(key);
			const stripped = stripCourMarker(title);
			if (stripped) keys.add(stripped.base);
		}
		return keys;
	}
	/**
	* Vrai si `entry` prolonge la saison des fiches de référence : l'un de ses titres porte un marqueur
	* de partie ≥ 2 et, sans ce marqueur, correspond à un titre d'une fiche de référence.
	* Prudent : une suite sans marqueur de partie ("II", "Season 2", "2nd Season", "Final Season") n'est jamais rattachée.
	*/
	function continuesSeason(entry, references) {
		const keys = new Set(references.flatMap((titles) => [...referenceKeys(titles)]));
		return entry.some((title) => {
			const stripped = stripCourMarker(title);
			return stripped !== null && stripped.part >= 2 && keys.has(stripped.base);
		});
	}
	/**
	* Regroupe les fiches d'une série (ordre de diffusion, voir seasonPool) en saisons :
	* une fiche « Part 2 » / « Cour 2 » rejoint la saison de la fiche précédente ou de la première fiche de cette saison.
	* Ex. Mushoku Tensei : [S1, S1 Part 2, II, II Part 2, III, III Part 2] → 3 saisons de 2 fiches.
	* Limite : seule la saison en cours de constitution est comparée (une partie diffusée après une autre saison
	* liée, ou titrée sans marqueur reconnu, forme une saison à part).
	*/
	function groupSeasons(pool) {
		const groups = [];
		for (const entry of pool) {
			const current = groups.at(-1);
			const head = current?.[0];
			const previous = current?.at(-1);
			if (current && head && previous && continuesSeason(entry.titles, [head.titles, previous.titles])) current.push(entry);
			else groups.push([entry]);
		}
		return groups;
	}
	// ../SyncKai/src/background/sync/matching/model.ts
	/** Formats AniList considérés comme des "saisons" (exclut films, OVA, spéciaux, clips) */
	var SERIES_FORMATS = /* @__PURE__ */ new Set([
		"TV",
		"TV_SHORT",
		"ONA"
	]);
	/** Formats AniList d'un épisode spécial, d'un OVA ou d'un film (saisons « spéciales » de la plateforme) */
	var SPECIAL_FORMATS = /* @__PURE__ */ new Set([
		"OVA",
		"ONA",
		"SPECIAL",
		"MOVIE"
	]);
	/** Fiche liée seulement à une autre série de la plateforme (identifiant ou ancien slug différent) */
	var isOtherSeries = (candidate) => candidate.link === "other" || candidate.link === "other-slug";
	/** Fiche rattachée à la série de la plateforme (lien direct, épisode ou suite/préquelle d'une fiche liée) */
	var isLinked = (candidate) => candidate.link !== null && !isOtherSeries(candidate);
	/** Fiche liée directement à la série ou à l'épisode (hors rattachement par relation) */
	var isDirectlyLinked = (candidate) => candidate.link === "id" || candidate.link === "slug" || candidate.link === "episode" || candidate.link === "platform";
	/**
	* Numérotation absolue : numéro affiché au-delà du numéro dans la saison (One Piece : « E1180 » affiché pour le 25e
	* épisode de la saison 24). Numéro absent (null ou non transmis) : non.
	*/
	var isAbsoluteNumbering = (episode) => episode.displayedEpisodeNumber !== void 0 && episode.displayedEpisodeNumber !== null && episode.seasonEpisodeNumber !== void 0 && episode.seasonEpisodeNumber !== null && episode.displayedEpisodeNumber > episode.seasonEpisodeNumber;
	function isValidProgress(progress, episodes) {
		return Number.isInteger(progress) && progress >= 1 && (episodes === null || progress <= episodes);
	}
	var fits = (candidate, progress) => isValidProgress(progress, candidate.episodes);
	var byStartDate = (a, b) => (a.startDate ?? Number.MAX_SAFE_INTEGER) - (b.startDate ?? Number.MAX_SAFE_INTEGER);
	/** Total des épisodes de fiches consécutives (parties d'une saison) ; null si l'un d'eux est inconnu (fiche en cours) */
	function totalEpisodes(entries) {
		let total = 0;
		for (const entry of entries) {
			if (entry.episodes === null) return null;
			total += entry.episodes;
		}
		return total;
	}
	/**
	* Répartit un numéro sur des saisons consécutives à partir de `startIndex`
	* (ex : épisode 30 avec des saisons de 25 et 12 épisodes → 2e saison, épisode 5).
	*/
	function walkSeasons(seasons, startIndex, episode) {
		let remaining = episode;
		for (let i = startIndex; i < seasons.length; i++) {
			const episodes = seasons[i]?.episodes ?? null;
			if (episodes === null || remaining <= episodes) return {
				index: i,
				progress: remaining
			};
			remaining -= episodes;
		}
		return null;
	}
	// ../SyncKai/src/background/sync/matching/concordance.ts
	/** Signaux qui prouvent un groupe (au-delà du titre) */
	var PROOF_SIGNALS = [
		"seasonYear",
		"seriesYear",
		"episodeCount",
		"originalTitle"
	];
	/** Durée : ±30 % ; format court (< 8 min) contre normal (≥ 20 min) : contradiction */
	var DURATION_TOLERANCE$1 = .3;
	var SHORT_MINUTES = 8;
	var NORMAL_MINUTES = 20;
	/** Fiche encore ouverte (épisodes à venir) : une saison de la plateforme peut commencer au milieu */
	var OPEN_STATUSES = /* @__PURE__ */ new Set([
		"RELEASING",
		"HIATUS",
		"NOT_YET_RELEASED"
	]);
	var yearOf = (entry) => entry.startDate === null ? null : Math.floor(entry.startDate / 1e4);
	var isOpen = (entries) => entries.some((e) => OPEN_STATUSES.has(e.status ?? "") || e.episodes === null && e.status !== "FINISHED");
	/** Fin de diffusion du groupe (année), null si inconnue */
	function endYearOf(entries) {
		const years = entries.flatMap((e) => [e.endYear ?? null, yearOf(e)]).filter((y) => y !== null);
		return years.length > 0 ? Math.max(...years) : null;
	}
	/**
	* Année de début (saison ou série) comparée au premier épisode du groupe : égale → `agree` ; à un an près → `weak-agree`
	* (rendu contradictoire par concordanceVerdict si un autre groupe tombe juste) ; saison commencée pendant la diffusion
	* du groupe (fiche longue ou en cours : arcs de One Piece) → `unknown` ; sinon `contradict`.
	*/
	function yearCheck(year, entries) {
		const [head] = entries;
		const start = head ? yearOf(head) : null;
		if (start === null) return "unknown";
		if (start === year) return "agree";
		const end = endYearOf(entries);
		if (year > start && (isOpen(entries) || end !== null && year <= end)) return "unknown";
		return Math.abs(year - start) === 1 ? "weak-agree" : "contradict";
	}
	/**
	* Année de la SÉRIE : comparée au premier groupe de la franchise seulement. Saison suivante : contradiction seulement si
	* la série commence APRÈS elle (ou si le premier groupe de sa franchise est contredit : autre franchise au même titre).
	*/
	function seriesYearCheck(year, group, firstCheck) {
		if (group.first) return yearCheck(year, group.entries);
		if (firstCheck === "contradict") return "contradict";
		const [head] = group.entries;
		const start = head ? yearOf(head) : null;
		return start !== null && year > start ? "contradict" : "unknown";
	}
	/**
	* Nombre d'épisodes de la saison contre le total du groupe : ±2 → `agree` ; groupe nettement plus court (et terminé)
	* → `contradict`, sauf numérotation absolue ou saison en cours sur la plateforme ; plateforme plus courte (saison
	* partielle, en cours) ou total inconnu → `unknown`. La marge de contradiction vaut par partie du groupe : la plateforme
	* peut compter un récapitulatif ou un spécial dans chaque partie (86 EIGHTY-SIX Crunchyroll S1 : 26 épisodes pour
	* 11 + 12) ; entre ±2 et cette marge, `unknown` (jamais une preuve).
	*/
	function countCheck(count, entries, airing, context) {
		const total = totalEpisodes(entries);
		if (total !== null && Math.abs(total - count) <= 2) return "agree";
		if (context.absolute || airing || total === null || isOpen(entries)) return "unknown";
		return count > total + 2 * entries.length ? "contradict" : "unknown";
	}
	function minutesCheck(minutes, entries) {
		const durations = entries.map((e) => e.duration ?? null).filter((d) => d !== null && d > 0);
		if (durations.length === 0) return "unknown";
		const sorted = [...durations].sort((a, b) => a - b);
		const duration = sorted[Math.floor(sorted.length / 2)];
		if (duration === void 0) return "unknown";
		if (Math.abs(minutes - duration) <= duration * DURATION_TOLERANCE$1) return "agree";
		const isShort = (value) => value < SHORT_MINUTES;
		const isNormal = (value) => value >= NORMAL_MINUTES;
		return isShort(minutes) && isNormal(duration) || isNormal(minutes) && isShort(duration) ? "contradict" : "unknown";
	}
	/**
	* Format : un film de la plateforme écarte une série de plusieurs épisodes (une ONA d'un épisode publiée comme film,
	* MONSTERS, reste possible) ; une série écarte un film AniList ; un spécial ne contredit jamais rien.
	*/
	function formatCheck(format, entries) {
		if (format === void 0 || format === "special" || entries.length === 0) return "unknown";
		const isSeries = entries.every((e) => e.format !== null && SERIES_FORMATS.has(e.format));
		const isMovie = entries.every((e) => e.format === "MOVIE");
		if (format === "movie") {
			if (isMovie) return "weak-agree";
			return isSeries && !entries.every((e) => e.episodes === 1) ? "contradict" : "unknown";
		}
		if (isMovie) return "contradict";
		return isSeries ? "weak-agree" : "unknown";
	}
	/** Pays : même pays → indice ; série chinoise ou coréenne pour une plateforme qui la dit japonaise → indice contraire */
	function countryCheck(country, entries) {
		const own = entries[0]?.country ?? null;
		if (own === null) return "unknown";
		if (own === country) return "weak-agree";
		return country === "JP" && (own === "CN" || own === "KR") ? "weak-contradict" : "unknown";
	}
	/**
	* Clés de comparaison exacte d'un titre : normalisé (accents, ponctuation, casse, romaji), et brut sans accents (titres
	* non latins, que normalizeTitle vide). Titre original de la plateforme ici, titre exact de la série (matching.ts › hasExactTitle).
	*/
	function exactTitleKeys(title) {
		const rawKey = (withoutDiacritics(title) ?? title).normalize("NFKC").toLowerCase().replace(/\s+/g, " ").trim();
		return [normalizeTitle(title), rawKey].filter((key) => key.length > 0);
	}
	function originalTitleCheck(original, entries) {
		const wanted = new Set(exactTitleKeys(original));
		return entries.some((e) => e.titles.some((title) => exactTitleKeys(title).some((key) => wanted.has(key)))) ? "agree" : "unknown";
	}
	/** Signaux comparés au groupe (`firstCheck` : année de série du premier groupe de la même franchise) */
	function checkGroup(group, signals, context, firstCheck) {
		const checks = {};
		const { entries } = group;
		if (signals.format !== void 0) checks.format = formatCheck(signals.format, entries);
		if (signals.seasonYear !== void 0) checks.seasonYear = yearCheck(signals.seasonYear, entries);
		if (signals.seriesYear !== void 0) checks.seriesYear = seriesYearCheck(signals.seriesYear, group, firstCheck);
		if (signals.seasonEpisodeCount !== void 0) checks.episodeCount = countCheck(signals.seasonEpisodeCount, entries, signals.airing === true, context);
		if (signals.episodeMinutes !== void 0) checks.episodeMinutes = minutesCheck(signals.episodeMinutes, entries);
		if (signals.country !== void 0) checks.country = countryCheck(signals.country, entries);
		if (signals.originalTitle !== void 0) checks.originalTitle = originalTitleCheck(signals.originalTitle, entries);
		return checks;
	}
	var contradicts = (checks) => Object.values(checks).includes("contradict");
	/** Signaux qui confirment (preuve) ou contredisent le groupe, dans l'ordre de SignalName */
	function signalsWith(checks, check) {
		return Object.keys(checks).filter((name) => checks[name] === check);
	}
	/** Au moins un signal comparé au groupe (autre que `unknown`) */
	var isApplicable = (checks) => Object.values(checks).some((check) => check !== "unknown");
	/** Confirmé au-delà du titre (année, épisodes, titre original), sans indice contraire */
	var isConfirmed = (checks) => PROOF_SIGNALS.some((name) => checks[name] === "agree") && !Object.values(checks).includes("weak-contradict");
	var agreeCount = (checks) => Object.values(checks).filter((check) => check === "agree").length;
	/**
	* Verdict sur les groupes de saison. Une année à un an près ne vaut que s'il n'existe aucun groupe exact : sinon le
	* groupe exact l'emporte et l'autre est contredit (Berserk 2016 contre « Berserk 2 », 2017, pour une saison de 2016).
	*/
	function concordanceVerdict(groups, signals, context) {
		const firstChecks = /* @__PURE__ */ new Map();
		for (const group of groups) if (group.first && signals.seriesYear !== void 0) firstChecks.set(group.chain, yearCheck(signals.seriesYear, group.entries));
		const evaluated = groups.map((group) => ({
			...group,
			checks: checkGroup(group, signals, context, firstChecks.get(group.chain))
		}));
		for (const name of ["seasonYear", "seriesYear"]) {
			if (!evaluated.some((group) => group.checks[name] === "agree")) continue;
			for (const group of evaluated) if (group.checks[name] === "weak-agree") group.checks[name] = "contradict";
		}
		const kept = evaluated.filter((group) => !contradicts(group.checks));
		const [onlyKept] = kept;
		return {
			groups: evaluated,
			kept,
			best: [...kept].sort((a, b) => agreeCount(b.checks) - agreeCount(a.checks))[0] ?? null,
			proven: kept.length === 1 && onlyKept !== void 0 && isConfirmed(onlyKept.checks),
			allContradict: evaluated.length > 0 && kept.length === 0
		};
	}
	// ../SyncKai/src/background/sync/matching/season-titles.ts
	/** Titre (normalisé) terminé par un mot de spécial : « … season 5 ova », « … specials », « … recap » */
	var SPECIAL_TITLE_END = / (?:ovas?|oads?|specials?|recaps?)$/;
	/** ONA titrée comme un spécial (« My Hero Academia Season 5 OVA ») : pas une saison, elle décalerait les suivantes */
	var isSpecialTitled = (c) => c.titles.some((title) => SPECIAL_TITLE_END.test(normalizeTitle(title)));
	/**
	* Mots « saison » lus dans un titre, côté AniList (seasonMarker) comme côté plateforme (seasonNumberFromTitle). Le titre de
	* saison de la plateforme accepte aussi « Temporada » (SEASON_WORDS_PLATFORM) : un titre AniList « … Temporada 2 » ne
	* désigne aucune saison (écart relevé par l'audit 1-D11, gardé tel quel).
	*/
	var SEASON_WORDS = [
		"season",
		"saison",
		"staffel"
	];
	var SEASON_WORDS_PLATFORM = [...SEASON_WORDS, "temporada"];
	/** Titre de fiche (normalisé) terminé par « season N » / « saison N » / « staffel N » */
	var SEASON_MARKER_END = new RegExp(String.raw` (?:${SEASON_WORDS.join("|")}) (\d{1,2})$`);
	/** « kaiju no 8 season 2 » → { base: « kaiju no 8 », season: 2 } (titre normalisé) ; null sans numéro de saison final */
	function seasonMarker(key) {
		const match = SEASON_MARKER_END.exec(key) ?? / (\d{1,2})(?:st|nd|rd|th) season$/.exec(key);
		const season = match ? Number(match[1]) : 0;
		return match && season >= 1 ? {
			base: key.slice(0, match.index),
			season
		} : null;
	}
	/**
	* Saison désignée par le titre d'une fiche, pour une série sans lien vers la plateforme : 1 pour le titre de la
	* série (ou l'une de ses parties « Part 2 »), N pour « Série Season N » / « Série 2nd Season » (parties comprises),
	* null si la fiche ne porte pas le titre de la série.
	*/
	function titleSeasonOf(titles, animeKey) {
		let numbered = null;
		for (const title of titles) {
			const key = normalizeTitle(title);
			const part = stripCourMarker(title);
			if (key === animeKey || part?.base === animeKey) return 1;
			const marker = seasonMarker(part?.base ?? key);
			if (marker && marker.base === animeKey) numbered ??= marker.season;
		}
		return numbered;
	}
	/** Fiche dont l'un des titres est celui de la série (ou d'une de ses saisons / parties), voir titleSeasonOf */
	function hasSeriesTitle(titles, animeTitle) {
		return titleSeasonOf(titles, normalizeTitle(animeTitle)) !== null;
	}
	/** Titre de saison de la plateforme : « Season 2 », « Saison 2 », « Staffel 2 », « Temporada 2 » (n'importe où) */
	var PLATFORM_SEASON_NUMBER = new RegExp(String.raw`\b(?:${SEASON_WORDS_PLATFORM.join("|")})\s*(\d{1,2})\b`, "i");
	/**
	* Numéro de saison écrit dans le titre de saison : « Season 2 », « Saison 2 », « Staffel 2 », « 2nd Season ».
	* Crunchyroll compte parfois une saison spéciale dans `season_number` (Kaiju No. 8 : S3 « Season 2 »).
	* « Part N » n'est pas un numéro de saison (JoJo « Part 3 », cours d'une même saison).
	*/
	function seasonNumberFromTitle(seasonTitle) {
		if (!seasonTitle) return null;
		const match = PLATFORM_SEASON_NUMBER.exec(seasonTitle) ?? /\b(\d{1,2})\s*(?:st|nd|rd|th)\s+season\b/i.exec(seasonTitle);
		const value = match ? Number(match[1]) : null;
		return value !== null && value >= 1 ? value : null;
	}
	/** Numéro de saison retenu pour choisir la fiche : celui du titre de saison s'il en contient un, sinon celui de la plateforme */
	function effectiveSeasonNumber(episode) {
		return seasonNumberFromTitle(episode.seasonTitle) ?? episode.seasonNumber;
	}
	/** Mots qui désignent une saison spéciale dans son titre (« OVA Season 1 », « Extras », « Specials », « Movie »…) */
	var SPECIAL_SEASON = /\b(?:ovas?|oads?|extras?|specials?|speciaux|movies?|films?|recaps?)\b/;
	/**
	* Saison spéciale de la plateforme : saison 0, titre de saison (hors titre de la série) désignant des OVA, des extras,
	* des spéciaux ou un film, ou saison réduite à une œuvre (isSingleWorkSeason). Ses épisodes ne sont jamais ceux de la
	* N-ième saison AniList.
	*/
	function isSpecialSeason(episode) {
		if (episode.seasonNumber === 0) return true;
		if (!episode.seasonTitle) return false;
		const animeKey = normalizeTitle(episode.animeTitle);
		let key = normalizeTitle(episode.seasonTitle);
		if (!key || key === animeKey) return false;
		if (key.startsWith(`${animeKey} `)) key = key.slice(animeKey.length + 1);
		return SPECIAL_SEASON.test(key) || isSingleWorkSeason(episode);
	}
	/**
	* Saison nommée dont l'épisode porte le nom de la saison elle-même (titre de la série et article « the » mis à part) :
	* film, spécial ou OVA publié comme une saison de la série (Crunchyroll : saison « Attack on Titan: Last Attack », épisode
	* « E1 - Attack on Titan: The Last Attack », film de 2 h 24). Son rang dans le menu (numéro de saison) ne désigne jamais
	* une saison TV : seule une fiche dédiée (titre, lien vers l'épisode) peut la recevoir.
	*/
	function isSingleWorkSeason({ animeTitle, seasonTitle, episodeTitle }) {
		if (!seasonTitle || !episodeTitle) return false;
		const animeKey = titleWords(animeTitle);
		const withoutSeries = (key) => key.startsWith(`${animeKey} `) ? key.slice(animeKey.length + 1) : key;
		const season = withoutSeries(titleWords(seasonTitle));
		return season.length >= 3 && season !== animeKey && withoutSeries(titleWords(episodeTitle)) === season;
	}
	/**
	* Recherche AniList complémentaire pour un titre de saison distinct de la série : « One Piece HEROINES ».
	* Un titre de saison qui reprend déjà la série ("Attack on Titan Season 2") est cherché tel quel.
	* null : pas de titre de saison, ou identique à la série.
	*/
	function seasonSearchQuery(animeTitle, seasonTitle) {
		if (!seasonTitle) return null;
		const animeKey = normalizeTitle(animeTitle);
		const seasonKey = normalizeTitle(seasonTitle);
		if (!seasonKey || seasonKey === animeKey) return null;
		return seasonKey.startsWith(`${animeKey} `) ? seasonTitle : `${animeTitle} ${seasonTitle}`;
	}
	/**
	* Page de série sur une saison nommée, sans numéro ni plage d'épisodes absolus (Crunchyroll « HEROINES », spécial rangé
	* dans One Piece), rattachée à une fiche dont aucun titre ne reprend le nom de la saison : ni numéro ni titre ne la
	* désignent, le choix n'est jamais certain (la fiche principale de la série prendrait sinon la place d'une saison dont la
	* fiche manque à la recherche). Saison spéciale, numérotée, ou au titre de la série : non concernée.
	*/
	function isUnmatchedNamedSeason(season, candidate) {
		const { seasonTitle } = season;
		if (!seasonTitle || season.seasonNumber !== null || season.seasonFirstEpisode !== void 0) return false;
		if (seasonNumberFromTitle(seasonTitle) !== null || isSpecialSeason(season)) return false;
		const seasonKey = titleWords(seasonTitle);
		if (!seasonKey || seasonKey === titleWords(season.animeTitle)) return false;
		return !candidate.titles.some((title) => containsWords(titleWords(title), seasonKey));
	}
	/** Mots du titre de saison retrouvés tels quels dans un titre normalisé ("heroines" ⊂ "one piece heroines") */
	var containsWords = (key, words) => ` ${key} `.includes(` ${words} `);
	/**
	* Titre normalisé sans l'article « the », que la plateforme et AniList n'écrivent pas toujours de la même façon
	* (Crunchyroll « Attack on Titan: Last Attack », titre du film « Attack on Titan: THE LAST ATTACK ») : rapprochement
	* d'un titre de saison et du titre d'une fiche dédiée uniquement.
	*/
	function titleWords(title) {
		return normalizeTitle(title).split(" ").filter((word) => word !== "the").join(" ");
	}
	/** « ova season 1 » → « ova » : la 1re saison d'OVA porte souvent le titre AniList « … OVA » */
	var withoutFirstSeason = (key) => key.replace(/ (?:season 1|saison 1|staffel 1|1st season)$/, "");
	// ../SyncKai/src/background/sync/matching/season-pool.ts
	/**
	* Saisons de la série, dans l'ordre de diffusion : fiches séries liées à la plateforme,
	* ou à défaut fiches séries au titre identique. Partagé par la synchro et la fiche de la page.
	*/
	function seasonPool(candidates, animeTitle) {
		const formats = candidates.filter((c) => c.format !== null && SERIES_FORMATS.has(c.format) && !isOtherSeries(c));
		const regular = formats.filter((c) => !isSpecialTitled(c));
		const seasons = (regular.length > 0 ? regular : formats).sort(byStartDate);
		const linked = seasons.filter(isLinked);
		if (linked.length > 0) return linked;
		const animeKey = normalizeTitle(animeTitle);
		return seasons.filter((c) => titleSeasonOf(c.titles, animeKey) !== null);
	}
	/**
	* Groupe de saison désigné par le titre de saison de la plateforme (étape seasonByTitle) : titre exact de fiches d'un
	* même groupe, ou contenu dans le titre d'une seule fiche. `from` : fiches où placer l'épisode, depuis la fiche au titre
	* exact (« Dr. STONE NEW WORLD » E22 = « NEW WORLD Part 2 » E11) ou depuis la première partie du groupe pour un titre
	* seulement contenu (« L'Attaque des Titans Saison 3 » dans le synonyme « … Saison 3 Partie 2 »). null : titre absent, celui
	* de la série, ambigu ou retrouvé dans aucune saison.
	*/
	function titleSeasonGroup(episode, pool, groups = groupSeasons(pool)) {
		const seasonKey = episode.seasonTitle ? normalizeTitle(episode.seasonTitle) : "";
		if (!seasonKey || seasonKey === normalizeTitle(episode.animeTitle)) return null;
		const exact = pool.filter((c) => c.titles.some((t) => normalizeTitle(t) === seasonKey));
		const matches = exact.length > 0 ? exact : pool.filter((c) => c.titles.some((t) => normalizeTitle(t).includes(seasonKey)));
		const [first] = matches;
		const group = first === void 0 ? void 0 : groups.find((g) => g.includes(first));
		if (!group || !(exact.length > 0 ? exact.every((c) => group.includes(c)) : matches.length === 1)) return null;
		const [firstExact] = exact;
		return {
			group,
			from: firstExact !== void 0 ? group.slice(group.indexOf(firstExact)) : group
		};
	}
	// ../SyncKai/src/background/sync/matching/matching.ts
	function toSortableDate(date) {
		if (!date?.year) return null;
		return date.year * 1e4 + (date.month ?? 12) * 100 + (date.day ?? 31);
	}
	/**
	* Saisons de la série sur la plateforme (épisodes par saison, Netflix) rapprochées des fiches AniList de la franchise,
	* quand AniList lie certaines saisons à un AUTRE titre de la plateforme (Ranma1/2 : saisons 1 et 2 liées à
	* /title/81301833, saison 3 à /title/81171925, la série affichée) : ces fiches sont marquées `other` et la saison 3
	* resterait seule (« Fiche unique », épisodes de la saison 1 envoyés sur la saison 3).
	* Franchise : fiches séries (TV, TV court, ONA, hors spéciaux) reliées par suite / préquelle aux fiches liées
	* directement (`id`), dans l'ordre de diffusion, regroupées par saison (parties « Part 2 », voir groupSeasons).
	* Alignement retenu si les saisons 1..S de la plateforme correspondent à S groupes consécutifs, à ±2 épisodes près
	* (dernière saison : en cours de diffusion, moins d'épisodes ou total AniList inconnu), qui contiennent toutes les fiches
	* liées directement, et qu'un seul départ convient. Retourne les fiches des saisons alignées, null sinon (rien ne change :
	* une suite publiée à part, Naruto pour Naruto Shippuden, ne s'aligne pas sur les épisodes de la plateforme).
	*/
	function alignPlatformSeasons(platformSeasons, candidates, neighbors) {
		const count = platformSeasons.length;
		const byId = new Map(candidates.filter((c) => c.format !== null && SERIES_FORMATS.has(c.format) && !isSpecialTitled(c)).map((c) => [c.id, c]));
		const directIds = new Set([...byId.values()].filter((c) => c.link === "id").map((c) => c.id));
		if (count === 0 || directIds.size === 0) return null;
		const chain = /* @__PURE__ */ new Map();
		const queue = [...directIds];
		for (let id = queue.shift(); id !== void 0; id = queue.shift()) {
			const candidate = byId.get(id);
			if (!candidate || chain.has(id)) continue;
			chain.set(id, candidate);
			queue.push(...neighbors.get(id) ?? []);
		}
		const groups = groupSeasons([...chain.values()].sort(byStartDate));
		const fitsFrom = (start) => platformSeasons.every((episodes, i) => {
			const group = groups[start + i];
			const anilist = group ? totalEpisodes(group) : null;
			if (!group) return false;
			if (i === count - 1) return anilist === null || episodes <= anilist + 2;
			return anilist !== null && Math.abs(anilist - episodes) <= 2;
		});
		const coversLinked = (start) => groups.every((group, index) => index >= start && index < start + count || !group.some((c) => directIds.has(c.id)));
		const starts = Array.from({ length: Math.max(0, groups.length - count + 1) }, (_, start) => start).filter((start) => fitsFrom(start) && coversLinked(start));
		const [start] = starts;
		if (starts.length !== 1 || start === void 0) return null;
		return groups.slice(start, start + count).flatMap((group) => group.map((c) => c.id));
	}
	/**
	* Plateforme généraliste : fiche retenue seule saison de la série (« Fiche unique ») alors qu'elle est la suite d'une
	* autre fiche série et que rien ne montre qu'elle couvre toutes les saisons de la plateforme. Le choix devient à
	* vérifier : une saison 1 pourrait sinon être envoyée sur la saison 3 (voir alignPlatformSeasons).
	* - Nombre d'épisodes connu : doute s'il est inférieur au total des saisons de la plateforme (ou total inconnu) ; une
	*   fiche qui les couvre toutes (Naruto Shippuden, 500 épisodes) reste certaine.
	* - Fiche en cours de diffusion (épisodes inconnus) : doute seulement si une autre fiche série de la recherche est
	*   sortie avant elle (saison précédente possible : Ranma1/2 2024 et sa 2e saison avant la 3e). One Piece (1999), dont
	*   la « préquelle » MONSTERS (ONA, 2024) est sortie après, reste certaine.
	*/
	function singleEntryDoubt(episode, candidates, mediaId) {
		if (!PLATFORMS[episode.platform].linkRequired) return false;
		const pool = seasonPool(candidates, episode.animeTitle);
		const [only] = pool;
		if (pool.length !== 1 || only?.id !== mediaId || only.hasPrequel !== true) return false;
		const seasons = episode.platformSeasons;
		if (seasons !== void 0 && seasons.length <= 1) return false;
		return !spansPlatformSeasons(only, candidates, seasons);
	}
	/**
	* La fiche couvre-t-elle toutes les saisons de la plateforme ? Épisodes connus : au moins leur total (±2) ; total
	* inconnu : non. En cours de diffusion (épisodes inconnus) : oui, sauf si une autre fiche série de la recherche est
	* sortie avant elle (saison précédente possible).
	*/
	function spansPlatformSeasons(only, candidates, seasons) {
		if (only.episodes === null) {
			const start = only.startDate;
			return start !== null && !candidates.some((c) => c.id !== only.id && c.format !== null && SERIES_FORMATS.has(c.format) && !isSpecialTitled(c) && c.startDate !== null && c.startDate < start);
		}
		if (seasons === void 0) return false;
		return only.episodes + 2 >= seasons.reduce((sum, value) => sum + value, 0);
	}
	/**
	* Page de série d'une plateforme dont la série compte plusieurs saisons (Netflix : arcs de One Piece) rattachée à UNE
	* fiche AniList liée directement à la série, qui couvre toutes ces saisons (voir spansPlatformSeasons) : la fiche est
	* la série entière, certaine quelle que soit la saison affichée (« Saison 40 mais une seule fiche » n'est pas un doute ici).
	*/
	function representsWholeShow(page, candidates, mediaId) {
		const seasons = page.platformSeasons;
		if (seasons === void 0 || seasons.length < 2) return false;
		const pool = seasonPool(candidates, page.animeTitle);
		const [only] = pool;
		return pool.length === 1 && only?.id === mediaId && only.link === "id" && spansPlatformSeasons(only, candidates, seasons);
	}
	/** Fiche dont un titre (romaji, anglais, natif ou synonyme) est exactement celui de la série, après normalisation */
	function hasExactTitle(candidate, animeTitle) {
		const wanted = new Set(exactTitleKeys(animeTitle));
		return wanted.size > 0 && candidate.titles.some((title) => exactTitleKeys(title).some((key) => wanted.has(key)));
	}
	/** Verdict « série ignorée » (filtre « anime » : voir judge.ts › syncResult ; ou verdict mémorisé : voir ignored-series.ts) */
	function ignoredResult(episode) {
		return {
			ok: false,
			reason: t("match.noEntry", { title: episode.animeTitle }),
			ignored: true
		};
	}
	// ../SyncKai/src/background/sync/matching/policies/policy.ts
	/** URL analysée, null si invalide */
	function parseUrl(url) {
		if (typeof url !== "string") return url;
		try {
			return new URL(url);
		} catch {
			return null;
		}
	}
	/** Segments du chemin, en minuscules */
	var pathSegments = (url) => url.pathname.toLowerCase().split("/").filter(Boolean);
	/**
	* Autre série d'un lien, à partir des lectures de la plateforme : identifiant explicite différent → `id` ; ancien slug sans
	* identifiant différent (`sameSlug` : même série, page doublée comprise sur Crunchyroll) → `slug`. Un slug seul n'est qu'un
	* signal faible : renommé ou fusionné, il ne doit pas exclure à tort une saison (voir resolveTarget).
	*/
	function otherSeriesBy(policy, url, { seriesId, seriesSlug }, sameSlug = (linkedSlug, slug) => linkedSlug === slug) {
		const linkedId = seriesId ? policy.seriesIdInLink(url) : null;
		if (linkedId !== null && seriesId && linkedId !== seriesId.toLowerCase()) return "id";
		const linkedSlug = seriesSlug ? policy.legacySlugInLink(url) : null;
		return linkedSlug !== null && seriesSlug && !sameSlug(linkedSlug, seriesSlug.toLowerCase()) ? "slug" : null;
	}
	/**
	* Lien d'une fiche avec la série de la page (toutes plateformes) :
	* - plateforme sans identifiant de série (`titleBound`) : fiche hors titre de la série (ou de la saison) et sans lien vers la
	*   page elle-même → aucun lien ;
	* - lien vers l'épisode lui-même → `episode` (prime sur le lien vers la série) ;
	* - lien vers la série → son genre, ou `platform` (présence seule, voir hasTrustedLinks) sur une plateforme sans identifiant
	*   de série, sauf lien vers la page elle-même ;
	* - sinon, liée seulement à une autre série de la plateforme → `other` (identifiant) ou `other-slug` (ancien slug), jamais une
	*   saison par relation.
	*/
	function linkOfMedia(policy, media, query) {
		const urls = media.externalLinkUrls;
		const isOwnEntity = policy.titleBound && urls.some((url) => policy.isOwnLink(url, query));
		if (policy.titleBound && !isOwnEntity && !hasSeriesTitle(media.titles, query.animeTitle) && !(query.seasonTitle && hasSeriesTitle(media.titles, query.seasonTitle))) return null;
		const kinds = urls.map((url) => policy.matchLink(url, query));
		if (kinds.includes("episode")) return "episode";
		const own = kinds.find((k) => k !== null);
		if (own) return policy.titleBound && !isOwnEntity ? "platform" : own;
		const others = urls.map((url) => policy.otherSeries(url, query));
		if (others.includes("id")) return "other";
		return others.includes("slug") ? "other-slug" : null;
	}
	/**
	* Filtre « anime » d'une plateforme généraliste (PLATFORMS[…].linkRequired : Netflix, Disney+) : `linked` (fiche liée à la
	* série), `title` (fiches au titre de la série seulement : jamais fiable), `none` (série ignorée).
	*/
	function linkRequiredVerdict(query, candidates) {
		if (candidates.some(isLinked)) return "linked";
		const animeKey = normalizeTitle(query.animeTitle);
		return seasonPool(candidates, query.animeTitle).length > 0 || candidates.some((c) => c.titles.some((title) => normalizeTitle(title) === animeKey)) ? "title" : "none";
	}
	// ../SyncKai/src/background/sync/matching/policies/adn.ts
	/** Lien ADN vers la série : identifiant explicite d'abord, slug de l'ancien format sinon */
	function matchAdnLink(url, seriesId, seriesSlug) {
		const parsed = parseUrl(url);
		if (!parsed || !PLATFORMS.adn.matchesHost(parsed.hostname)) return null;
		const segments = pathSegments(parsed);
		const series = segments[segments.indexOf("video") + 1];
		if (!segments.includes("video") || !series) return null;
		const [, linkedId, linkedSlug] = /^(?:(\d+)-)?(.+)$/.exec(series) ?? [];
		if (linkedId !== void 0) return seriesId !== null && linkedId === seriesId ? "id" : null;
		return seriesSlug && linkedSlug === seriesSlug ? "slug" : null;
	}
	var adnLinks = {
		/** /video/{id}-{slug} */
		seriesIdInLink(url) {
			const parsed = parseUrl(url);
			if (!parsed || !PLATFORMS.adn.matchesHost(parsed.hostname)) return null;
			const segments = pathSegments(parsed);
			const index = segments.indexOf("video");
			return index === -1 ? null : /^(\d+)-/.exec(segments[index + 1] ?? "")?.[1] ?? null;
		},
		/** /video/{slug} sans identifiant (avec identifiant : signal fort, voir seriesIdInLink) */
		legacySlugInLink(url) {
			const parsed = parseUrl(url);
			if (!parsed || !PLATFORMS.adn.matchesHost(parsed.hostname)) return null;
			const segments = pathSegments(parsed);
			const index = segments.indexOf("video");
			const linkedSlug = index === -1 ? void 0 : segments[index + 1];
			return linkedSlug !== void 0 && !/^\d+-/.test(linkedSlug) ? linkedSlug : null;
		}
	};
	var base$4 = {
		titleBound: false,
		matchLink: (url, { seriesId, seriesSlug }) => matchAdnLink(url, seriesId, seriesSlug),
		isOwnLink: () => false,
		...adnLinks,
		otherSeries: (url, target) => otherSeriesBy(adnLinks, url, target),
		animeGate: () => "open",
		filtersAnime: () => false,
		ignoredBeforeSearch: () => false,
		countsAsPresence: true
	};
	var adnPolicy = {
		...base$4,
		linkOf: (media, query) => linkOfMedia(base$4, media, query)
	};
	// ../SyncKai/src/background/sync/matching/policies/crunchyroll.ts
	function matchCrunchyrollLink(url, seriesId, seriesSlug) {
		const parsed = parseUrl(url);
		if (!parsed || !PLATFORMS.crunchyroll.matchesHost(parsed.hostname)) return null;
		const segments = pathSegments(parsed);
		const seriesIndex = segments.indexOf("series");
		if (seriesIndex !== -1) return seriesId && segments[seriesIndex + 1] === seriesId.toLowerCase() ? "id" : null;
		return seriesSlug && segments.length <= 2 && segments.at(-1) === seriesSlug ? "slug" : null;
	}
	/** Lien Crunchyroll vers la page de lecture d'un épisode précis : /watch/{episodeId}[/slug] */
	function matchCrunchyrollEpisodeLink(url, episodeId) {
		if (!episodeId) return false;
		const parsed = parseUrl(url);
		if (!parsed || !PLATFORMS.crunchyroll.matchesHost(parsed.hostname)) return false;
		const segments = pathSegments(parsed);
		const watchIndex = segments.indexOf("watch");
		return watchIndex !== -1 && segments[watchIndex + 1] === episodeId.toLowerCase();
	}
	/**
	* Même série sur l'ancien site Crunchyroll : même slug, ou sa page de version doublée
	* (« attack-on-titan-dubs », fréquente dans les liens AniList à côté de la page principale).
	*/
	function isSameCrunchyrollSlug(linkedSlug, slug) {
		return linkedSlug === slug || linkedSlug === `${slug}-dubs` || linkedSlug === `${slug}-dub`;
	}
	var crunchyrollLinks = {
		/** /series/{id} */
		seriesIdInLink(url) {
			const parsed = parseUrl(url);
			if (!parsed || !PLATFORMS.crunchyroll.matchesHost(parsed.hostname)) return null;
			const segments = pathSegments(parsed);
			const index = segments.indexOf("series");
			return index === -1 ? null : segments[index + 1] ?? null;
		},
		/** Page de série de l'ancien site uniquement : /{slug} ou /{langue}/{slug} (pas /{slug}/episode-…, /series/…, /watch/…) */
		legacySlugInLink(url) {
			const parsed = parseUrl(url);
			if (!parsed || !PLATFORMS.crunchyroll.matchesHost(parsed.hostname)) return null;
			const segments = pathSegments(parsed);
			const isSeriesPage = segments.length === 1 || segments.length === 2 && /^[a-z]{2}(?:-[a-z]{2})?$/.test(segments[0] ?? "");
			const linkedSlug = segments.at(-1);
			return isSeriesPage && linkedSlug !== void 0 && !["series", "watch"].includes(linkedSlug) ? linkedSlug : null;
		}
	};
	var base$3 = {
		titleBound: false,
		matchLink: (url, { seriesId, seriesSlug, episodeId }) => matchCrunchyrollEpisodeLink(url, episodeId ?? null) ? "episode" : matchCrunchyrollLink(url, seriesId, seriesSlug),
		isOwnLink: () => false,
		...crunchyrollLinks,
		otherSeries: (url, target) => otherSeriesBy(crunchyrollLinks, url, target, isSameCrunchyrollSlug),
		animeGate: () => "open",
		filtersAnime: () => false,
		ignoredBeforeSearch: () => false,
		countsAsPresence: true
	};
	var crunchyrollPolicy = {
		...base$3,
		linkOf: (media, query) => linkOfMedia(base$3, media, query)
	};
	// ../SyncKai/src/background/sync/matching/policies/disney.ts
	/** Lien Disney+ vers une page de série : /browse/entity-{uuid}, éventuellement précédé de la langue */
	var DISNEY_ENTITY_PATH = /^\/(?:[a-z]{2,3}(?:-[a-z0-9]{2,4})?\/)?browse\/entity-([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})\/?$/i;
	/** uuid de l'entité d'un lien Disney+ /browse/entity-{uuid} (minuscules), null pour une autre forme ou un autre site */
	function disneyEntityInLink(url) {
		const parsed = parseUrl(url);
		if (!parsed || !PLATFORMS.disney.matchesHost(parsed.hostname)) return null;
		return DISNEY_ENTITY_PATH.exec(parsed.pathname)?.[1]?.toLowerCase() ?? null;
	}
	/** Ancien lien Disney+ vers une série : /series/{slug}/{id}, éventuellement précédé de la langue */
	var DISNEY_LEGACY_SERIES_PATH = /^\/(?:[a-z]{2,3}(?:-[a-z0-9]{2,4})?\/)?series\/[^/]+\/([a-z0-9]{6,20})\/?$/i;
	/**
	* Série Disney+ désignée par un lien AniList : « series:{id} » (ancien lien /series/{slug}/{id}) ou « entity:{uuid} »
	* (/browse/entity-{uuid}). Deux liens de même forme et de clés différentes désignent deux séries Disney+ distinctes ;
	* deux formes différentes ne se comparent pas. null pour une autre forme ou un autre site.
	*/
	function disneySeriesKey(url) {
		const entity = disneyEntityInLink(url);
		if (entity) return `entity:${entity}`;
		const parsed = parseUrl(url);
		if (!parsed || !PLATFORMS.disney.matchesHost(parsed.hostname)) return null;
		const id = DISNEY_LEGACY_SERIES_PATH.exec(parsed.pathname)?.[1];
		return id ? `series:${id.toLowerCase()}` : null;
	}
	/**
	* Lien de la fiche vers la série Disney+ elle-même (page de série : `seriesId` = uuid de l'entité) : correspondance
	* certaine, sans condition de titre. Faux sur une page de lecture (aucun identifiant de série).
	*/
	function isDisneyEntityLink(url, seriesId) {
		return seriesId !== null && disneyEntityInLink(url) === seriesId.toLowerCase();
	}
	/**
	* Lien Disney+ (source « Disney Plus » d'AniList, toutes formes : /series/{slug}/{id}, /browse/entity-{uuid}…) :
	* la page de lecture ne donne aucun identifiant de série, le lien prouve seulement que la fiche est sur Disney+.
	* Retenu comme lien de la série uniquement si un titre de la fiche est celui de la série (voir titleBound), ou
	* s'il désigne l'entité de la page de série (isDisneyEntityLink). Page de série : un lien vers une AUTRE entité ne
	* rattache pas la fiche (sans l'exclure pour autant : une saison peut être publiée comme série à part).
	*/
	function matchDisneyLink(url, seriesId = null) {
		const parsed = parseUrl(url);
		if (!parsed || !PLATFORMS.disney.matchesHost(parsed.hostname)) return null;
		const entity = seriesId !== null ? disneyEntityInLink(url) : null;
		return entity !== null && entity !== seriesId?.toLowerCase() ? null : "id";
	}
	/**
	* Fiche liée à Disney+ mais refusée par la règle du titre, dont le lien désigne une AUTRE série Disney+ que celle des fiches
	* retenues (BLEACH, /series/bleach/…, pour BLEACH: Thousand-Year Blood War, /series/bleach-thousand-year-blood-war/…) : autre
	* série de la plateforme, jamais une saison par relation (sinon BLEACH, préquelle, deviendrait la saison 1). Même lien qu'une
	* fiche retenue (« The Separation », suite publiée dans la même série Disney+) : fiche de la série.
	*/
	function settleDisneyLinks(media, links) {
		const all = [...media];
		const ownKeys = new Set(all.filter((m) => links.get(m.id) === "id" || links.get(m.id) === "platform").flatMap((m) => m.externalLinkUrls.flatMap((url) => disneySeriesKey(url) ?? [])));
		if (ownKeys.size === 0) return;
		const ownForms = new Set([...ownKeys].map((key) => key.split(":")[0]));
		for (const entry of all) {
			const link = links.get(entry.id);
			if (link !== null && link !== "relation") continue;
			const keys = entry.externalLinkUrls.flatMap((url) => disneySeriesKey(url) ?? []);
			if (keys.some((key) => ownKeys.has(key))) links.set(entry.id, "platform");
			else if (keys.some((key) => ownForms.has(key.split(":")[0]))) links.set(entry.id, "other");
		}
	}
	var base$2 = {
		titleBound: true,
		matchLink: (url, { seriesId }) => matchDisneyLink(url, seriesId),
		isOwnLink: (url, { seriesId }) => isDisneyEntityLink(url, seriesId),
		seriesIdInLink: () => null,
		legacySlugInLink: () => null,
		otherSeries: () => null,
		settleLinks: settleDisneyLinks,
		animeGate: linkRequiredVerdict,
		filtersAnime: () => true,
		ignoredBeforeSearch: () => false,
		countsAsPresence: true
	};
	var disneyPolicy = {
		...base$2,
		linkOf: (media, query) => linkOfMedia(base$2, media, query)
	};
	// ../SyncKai/src/background/sync/matching/policies/netflix.ts
	/**
	* Série Netflix d'un lien AniList : /title/{id}, éventuellement précédé du pays (/be-fr/title/{id}, /us/title/{id}) ; null pour
	* un autre site ou une autre page, dont les pages de lecture /watch/{id} (filtre « anime » de l'import de l'historique Netflix,
	* liens des fiches)
	*/
	function netflixShowIdInLink(url) {
		const parsed = parseUrl(url);
		if (!parsed || !PLATFORMS.netflix.matchesHost(parsed.hostname)) return null;
		return /^\/(?:[a-z]{2}(?:-[a-z]{2})?\/)?title\/(\d+)\/?$/i.exec(parsed.pathname)?.[1] ?? null;
	}
	/** Lien Netflix vers la fiche de la série elle-même (audit 1-D15 : une seule lecture du chemin, netflixShowIdInLink) */
	function matchNetflixLink(url, seriesId) {
		return seriesId && netflixShowIdInLink(url) === seriesId ? "id" : null;
	}
	var netflixLinks = {
		seriesIdInLink: (url) => netflixShowIdInLink(url),
		legacySlugInLink: () => null
	};
	var base$1 = {
		titleBound: false,
		matchLink: (url, { seriesId }) => matchNetflixLink(url, seriesId),
		isOwnLink: () => false,
		...netflixLinks,
		otherSeries: (url, target) => otherSeriesBy(netflixLinks, url, target),
		animeGate: linkRequiredVerdict,
		filtersAnime: () => true,
		ignoredBeforeSearch: () => false,
		countsAsPresence: true
	};
	var netflixPolicy = {
		...base$1,
		linkOf: (media, query) => linkOfMedia(base$1, media, query)
	};
	// ../SyncKai/src/shared/match-signals.ts
	/** Au moins un signal comparable (`airing` seul ne dit rien de la fiche) */
	function hasSignals(signals) {
		if (!signals) return false;
		const { seasonYear, seriesYear, seasonEpisodeCount, episodeMinutes, format, originalTitle, country } = signals;
		return [
			seasonYear,
			seriesYear,
			seasonEpisodeCount,
			episodeMinutes,
			format,
			originalTitle,
			country
		].some((value) => value !== void 0);
	}
	// ../SyncKai/src/shared/episode.types.ts
	function isSentPrimeAnimeVerdict(value) {
		return value === "anime" || value === "animation-ja" || value === "animation-exact-only";
	}
	// ../SyncKai/src/platforms/prime/metadata.ts
	/** GTI complet (« amzn1.dv.gti.{uuid} »), minuscules */
	var PRIME_GTI_REGEX = /^amzn1\.dv\.gti\.[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/;
	/** GTI compact (26 caractères, chemin /detail/{id}), majuscules */
	var PRIME_COMPACT_GTI_REGEX = /^[0-9A-Z]{26}$/;
	/** ASIN (10 caractères), majuscules : anciens liens et pages régionales */
	var PRIME_ASIN_REGEX = /^[0-9A-Z]{10}$/;
	/** GTI complet en minuscules, sinon null */
	function primeGti(value) {
		if (typeof value !== "string") return null;
		const lower = value.trim().toLowerCase();
		return PRIME_GTI_REGEX.test(lower) ? lower : null;
	}
	/**
	* Identifiant Prime Video quelconque (GTI, GTI compact, ASIN) sous sa forme canonique (GTI en minuscules, les autres en
	* majuscules), sinon null
	*/
	function primeId(value) {
		if (typeof value !== "string") return null;
		const gti = primeGti(value);
		if (gti) return gti;
		const upper = value.trim().toUpperCase();
		return PRIME_COMPACT_GTI_REGEX.test(upper) || PRIME_ASIN_REGEX.test(upper) ? upper : null;
	}
	/** Chemin d'une page de détail : /[region/{xx}/][-/{langue}/]detail/{id}[/…] */
	var DETAIL_PATH = /^\/(?:region\/[a-z]{2}\/)?(?:-\/[a-z]{2}(?:[-_][a-z]{2})?\/)?detail\/([^/?#]+)(?:\/|$)/i;
	/** Identifiant de la page de détail d'un chemin (GTI compact, ASIN ou GTI), sinon null */
	function parsePrimeDetailId(pathname) {
		const raw = DETAIL_PATH.exec(pathname)?.[1];
		if (raw === void 0) return null;
		let decoded = raw;
		try {
			decoded = decodeURIComponent(raw);
		} catch {
			return null;
		}
		return primeId(decoded);
	}
	/** Domaines Amazon d'un lien AniList vers Prime Video (boutique : amazon.com, amazon.co.uk, amazon.de, amazon.co.jp…) */
	var AMAZON_HOST = /^(?:www\.|smile\.)?amazon\.(?:com|ca|com\.mx|com\.br|co\.uk|de|fr|it|es|nl|se|pl|com\.tr|co\.jp|in|com\.au|sg|ae|sa|eg)$/;
	/**
	* Identifiant Prime Video d'un lien AniList (primevideo.com ou amazon.<tld>) : /detail/{id}, /dp/{id}, /gp/video/detail/{id},
	* paramètre `gti`. Lecture seulement (le service worker décidera du rapprochement) ; null pour un autre site ou une autre page.
	*/
	function primeIdInLink(url) {
		let parsed;
		try {
			parsed = new URL(url);
		} catch {
			return null;
		}
		const host = parsed.hostname.toLowerCase();
		const prime = domainOrSubdomain("primevideo.com")(host);
		if (!prime && !AMAZON_HOST.test(host)) return null;
		const fromQuery = primeGti(parsed.searchParams.get("gti"));
		if (fromQuery) return fromQuery;
		const detail = parsePrimeDetailId(parsed.pathname);
		if (detail) return detail;
		if (prime) return null;
		const dp = /^\/(?:[^/]+\/)?(?:dp|gp\/video\/detail|gp\/product)\/([0-9A-Za-z]{10})(?:[/?]|$)/.exec(parsed.pathname)?.[1];
		return dp ? primeId(dp) : null;
	}
	// ../SyncKai/src/background/sync/matching/policies/prime.ts
	/**
	* Lien Prime Video d'une fiche AniList (primevideo.com ou amazon.<tld> : /detail/{id}, /dp/{ASIN}, /gp/video/detail/{id},
	* `?gti=`) : prouve seulement que la fiche est sur Prime Video (identifiants régionaux, une saison par lien). Retenu comme
	* lien de la série si un titre de la fiche est celui de la série (titleBound) ou s'il désigne la page elle-même
	* (isPrimeOwnLink). null pour un autre site ou une autre page.
	*/
	function matchPrimeLink(url) {
		return primeIdInLink(url) !== null ? "id" : null;
	}
	/**
	* Identifiants Prime Video de la page (forme canonique de primeId) : GTI compact de la saison (`seriesId` d'une page de
	* détail), épisode en lecture (`episodeId`, GTI de l'épisode) et identifiant du chemin /detail/{id} de l'URL de l'épisode
	* (GTI compact de sa saison).
	*/
	function primeOwnIds(query) {
		let fromUrl = null;
		try {
			fromUrl = query.url ? parsePrimeDetailId(new URL(query.url).pathname) : null;
		} catch {
			fromUrl = null;
		}
		return [...new Set([
			query.seriesId,
			query.episodeId ?? null,
			fromUrl
		].flatMap((id) => primeId(id) ?? []))];
	}
	/** Lien Prime Video vers la page elle-même (saison ou épisode, voir primeOwnIds) : correspondance certaine, sans condition de titre */
	function isPrimeOwnLink(url, ownIds) {
		const id = primeIdInLink(url);
		return id !== null && ownIds.includes(id);
	}
	/** Identifiants de la page d'une requête (URL de l'épisode seulement si elle est connue) */
	var ownIdsOf = ({ seriesId, episodeId, url }) => primeOwnIds({
		seriesId,
		episodeId: episodeId ?? null,
		...url !== void 0 ? { url } : {}
	});
	/**
	* Verdict « anime » de Prime Video (script de contenu, genres de la page de détail : voir EpisodeInfo.primeAnime) :
	* - `anime` : résolution normale (`open`), comme Crunchyroll / ADN ;
	* - `animation-ja` (animation avec une piste japonaise : indice faible, l'animation occidentale a aussi des doublages
	*   japonais, Secret Level le 2026-10-16) : résolution normale si une fiche est liée à la série ou porte son titre (saison
	*   numérotée « Season 2 » comprise, voir seasonPool) ; sinon `none` (ignorée en silence, jamais « introuvable ») ;
	* - `animation-exact-only` (animation sans piste japonaise : animation occidentale possible) : suivie seulement si une
	*   fiche porte exactement le titre de la série, ou est liée à Prime Video (lien vers la page, ou lien au titre de la
	*   série : voir titleBound) ; sinon `none` (ignorée en silence, comme une série Netflix sans fiche liée) ;
	* - verdict absent ou inconnu (ne devrait jamais arriver : `ignored` ne quitte pas le script de contenu) : `none`.
	* Autres plateformes : `open` (rien à filtrer ici).
	*/
	function primeAnimeGate(episode, candidates) {
		if (episode.platform !== "prime") return "open";
		const verdict = episode.primeAnime;
		if (!isSentPrimeAnimeVerdict(verdict)) return "none";
		if (verdict === "anime") return "open";
		const { animeTitle } = episode;
		return (verdict === "animation-ja" ? candidates.some((c) => isLinked(c) || hasExactTitle(c, animeTitle)) || seasonPool(candidates, animeTitle).length > 0 : candidates.some((c) => isDirectlyLinked(c) || hasExactTitle(c, animeTitle))) ? "open" : "none";
	}
	var base = {
		titleBound: true,
		matchLink: (url) => matchPrimeLink(url),
		isOwnLink: (url, target) => isPrimeOwnLink(url, ownIdsOf(target)),
		seriesIdInLink: () => null,
		legacySlugInLink: () => null,
		otherSeries: () => null,
		animeGate: (query, candidates) => primeAnimeGate({
			...query,
			platform: "prime"
		}, candidates),
		filtersAnime: ({ primeAnime }) => primeAnime !== "anime",
		ignoredBeforeSearch: ({ primeAnime }) => !isSentPrimeAnimeVerdict(primeAnime),
		countsAsPresence: false
	};
	// ../SyncKai/src/background/sync/matching/policies/registry.ts
	var POLICIES = {
		crunchyroll: crunchyrollPolicy,
		adn: adnPolicy,
		netflix: netflixPolicy,
		disney: disneyPolicy,
		prime: {
			...base,
			linkOf: (media, query) => linkOfMedia(base, media, query)
		}
	};
	var policyOf = (platform) => POLICIES[platform];
	/** Filtre « anime » de la plateforme sur les candidats (voir PlatformLinkVerdict, judge.ts) */
	function platformLinkVerdict(episode, candidates) {
		return POLICIES[episode.platform].animeGate(episode, candidates);
	}
	// ../SyncKai/src/background/sync/candidates.ts
	var log = createLogger("sync");
	var FRANCHISE_RELATIONS = /* @__PURE__ */ new Set(["SEQUEL", "PREQUEL"]);
	/** Limite les requêtes supplémentaires pour récupérer les saisons absentes de la recherche */
	var MAX_FETCH_ROUNDS = 2;
	/** Recherches de plus d'un film introuvable sous son titre (titre raccourci d'un mot à chaque fois, 2 mots au moins) */
	var MAX_SHORTENED_SEARCHES = 3;
	var EMPTY_SET = {
		media: /* @__PURE__ */ new Map(),
		links: /* @__PURE__ */ new Map()
	};
	/** Classement : fiches nouvelles ajoutées avec leur lien (règles de la plateforme), `fallback` si aucun */
	function classify(set, { policy, query }, list, fallback = null) {
		const media = new Map(set.media);
		const links = new Map(set.links);
		for (const entry of list) {
			if (media.has(entry.id)) continue;
			media.set(entry.id, entry);
			links.set(entry.id, policy.linkOf(entry, query) ?? fallback);
		}
		return {
			media,
			links
		};
	}
	/** Règlement des liens entre fiches (Disney+ : clé de série Disney+ des fiches retenues, voir policies/disney.ts) */
	function settle(set, { policy }) {
		if (!policy.settleLinks) return set;
		const links = new Map(set.links);
		policy.settleLinks(set.media.values(), links);
		return {
			media: set.media,
			links
		};
	}
	/** Fiche rattachée à la série parmi les fiches collectées */
	var hasLinkedEntry = (set) => [...set.links.values()].some((link) => isLinked({ link }));
	/**
	* Lien vers une AUTRE plateforme prise en charge, et aucun vers celle de la série (MONSTERS : Netflix seulement).
	* Plateforme dont les liens ne prouvent pas la présence (`countsAsPresence` faux : Prime Video) : n'entre pas en compte, ni
	* d'un côté ni de l'autre ; ses liens AniList sont rares (Vinland Saga, SPY×FAMILY… n'en ont aucun) et souvent vers
	* d'anciennes pages amazon.com, leur absence ne prouve rien.
	*/
	function linksElsewhereOnly(media, platform) {
		if (!policyOf(platform).countsAsPresence) return false;
		const hosts = media.externalLinkUrls.flatMap((url) => {
			try {
				return [new URL(url).hostname];
			} catch {
				return [];
			}
		});
		const onPlatform = (id) => hosts.some((host) => PLATFORMS[id].matchesHost(host));
		return !onPlatform(platform) && STREAMING_PLATFORMS.some((other) => other !== platform && policyOf(other).countsAsPresence && onPlatform(other));
	}
	var sortableStart = (media) => toSortableDate(media.startDate);
	/**
	* Suite / préquelle d'une fiche liée à la série : saison de la série par relation, sauf
	* - préquelle sortie APRÈS la fiche (ou suite sortie avant) : récit annexe daté autrement (MONSTERS, ONA 2024, « préquelle »
	*   de One Piece 1999), jamais la saison 2 ;
	* - fiche présente sur une autre plateforme prise en charge mais pas sur celle de la série (MONSTERS : Netflix seulement,
	*   page Crunchyroll de One Piece). Plateforme aux liens rattachés par le titre (Disney+) : une fiche au titre de la série
	*   reste une saison, le lien manque seulement sur AniList (Tokyo Revengers saison 1). Sans elle, toutes les saisons se
	*   décalent d'un cran ; Disney+ garde les numéros d'origine quand la saison 1 manque dans un pays (saisons 2 et 3).
	*/
	function isSeasonRelation(from, relationType, to, { platform, animeTitle }) {
		const start = sortableStart(from);
		const other = sortableStart(to);
		if (start !== null && other !== null && (relationType === "PREQUEL" && other > start || relationType === "SEQUEL" && other < start)) return false;
		return policyOf(platform).titleBound && hasSeriesTitle(to.titles, animeTitle) || !linksElsewhereOnly(to, platform);
	}
	/**
	* Numérotation absolue : le cumul part de la 1re saison TV. Préquelle série, ou préquelle d'une saison série publiée dans un
	* autre format (Slime saison 2 → PREQUEL l'OVA « Coleus no Yume » → PREQUEL la saison 1) : demandée aussi, sinon la chaîne
	* s'arrête et la saison 1 manque au cumul (Saison 3 E72 comptée sur la saison 4)
	*/
	var bridgesToEarlierSeason = (media, rel) => rel.relationType === "PREQUEL" && rel.format !== null && rel.format !== "MUSIC" && (SERIES_FORMATS.has(rel.format) || media.format !== null && SERIES_FORMATS.has(media.format));
	/**
	* Propagation : un tour sur les relations SEQUEL / PREQUEL des fiches liées. Une fiche sans aucun lien devient `relation` si
	* la relation tient (isSeasonRelation) ; une fiche `other` / `other-slug` le reste. Un lien vers un épisode précis (spécial,
	* film) ne fait pas de ses suites des saisons de la série, ni une fiche d'une autre série de la plateforme (Naruto ne propage
	* rien vers Boruto sur la page Shippuden). Un lien posé pendant le tour compte pour les fiches suivantes du même tour.
	*/
	function propagate(set, { episode }) {
		const links = new Map(set.links);
		let changed = false;
		const missing = /* @__PURE__ */ new Set();
		const prequels = /* @__PURE__ */ new Set();
		const isAbsolute = isAbsoluteNumbering(episode);
		for (const media of set.media.values()) {
			const link = links.get(media.id);
			if (link === void 0 || link === null || link === "episode" || isOtherSeries({ link })) continue;
			for (const rel of media.relations) {
				if (rel.type !== "ANIME" || !FRANCHISE_RELATIONS.has(rel.relationType ?? "")) continue;
				const related = set.media.get(rel.id);
				if (related) {
					if (links.get(rel.id) === null && isSeasonRelation(media, rel.relationType, related, episode)) {
						links.set(rel.id, "relation");
						changed = true;
					}
				} else if (rel.format !== null) {
					if (SERIES_FORMATS.has(rel.format)) missing.add(rel.id);
					if (isAbsolute && bridgesToEarlierSeason(media, rel)) prequels.add(rel.id);
				}
			}
		}
		return {
			set: {
				media: set.media,
				links
			},
			changed,
			missing: [...missing],
			prequels: [...prequels]
		};
	}
	/**
	* Numérotation absolue (One Piece E1180) déjà couverte par une fiche série liée directement (en cours de diffusion, ou
	* assez d'épisodes) : la saison est trouvée sans les suites / préquelles absentes de la recherche, qui ne sont pas
	* demandées à AniList (budget de requêtes : un début de lecture ne coûte que la recherche)
	*/
	function coveredByLinkedEntry(set, { episode }) {
		const absolute = episode.displayedEpisodeNumber ?? null;
		return isAbsoluteNumbering(episode) && absolute !== null && [...set.media.values()].some((m) => (set.links.get(m.id) === "id" || set.links.get(m.id) === "platform") && m.format !== null && SERIES_FORMATS.has(m.format) && (m.episodes === null || m.episodes >= absolute));
	}
	/** Fiches comparées par les règles et la concordance, dans l'ordre d'arrivée */
	var toCandidates = (set) => [...set.media.values()].map((m) => asCandidate(m, set.links.get(m.id) ?? null));
	/**
	* Alignement : saisons de la plateforme (Netflix : épisodes par saison) rapprochées des fiches de la franchise (voir
	* alignPlatformSeasons) ; une saison liée à un autre titre de la plateforme (`other`) ou sans lien devient une saison de la
	* série (`relation`) si les nombres d'épisodes concordent. Fiches alignées, et l'ensemble mis à jour.
	*/
	function align(set, platformSeasons) {
		const neighbors = /* @__PURE__ */ new Map();
		const relate = (a, b) => {
			neighbors.set(a, [...neighbors.get(a) ?? [], b]);
			neighbors.set(b, [...neighbors.get(b) ?? [], a]);
		};
		for (const media of set.media.values()) for (const rel of media.relations) if (rel.type === "ANIME" && FRANCHISE_RELATIONS.has(rel.relationType ?? "")) relate(media.id, rel.id);
		const aligned = alignPlatformSeasons(platformSeasons, toCandidates(set), neighbors) ?? [];
		const links = new Map(set.links);
		for (const id of aligned) {
			const link = links.get(id);
			if (link === null || link === void 0 || isOtherSeries({ link })) links.set(id, "relation");
		}
		return {
			set: {
				media: set.media,
				links
			},
			aligned
		};
	}
	/**
	* Règles de collectCandidates, étape par étape : chaque requête au catalogue est cédée (yield) à l'appelant, qui renvoie
	* ses résultats. Une seule source pour les requêtes : la résolution (collectCandidates) et le pré-chargement groupé de
	* l'import (resolver.ts › prefetchCandidates) demandent exactement les mêmes recherches, donc les mêmes clés du cache du
	* catalogue.
	*/
	function* candidateSteps(episode) {
		const ctx = {
			episode,
			policy: policyOf(episode.platform),
			query: {
				seriesId: episode.seriesId,
				seriesSlug: episode.seriesSlug,
				episodeId: episode.episodeId ?? null,
				...episode.url !== void 0 ? { url: episode.url } : {},
				animeTitle: episode.animeTitle,
				seasonTitle: episode.seasonTitle
			}
		};
		const seasonQuery = seasonSearchQuery(episode.animeTitle, episode.seasonTitle);
		const [main = [], bySeason = []] = yield {
			kind: "search",
			queries: seasonQuery ? [episode.animeTitle, seasonQuery] : [episode.animeTitle]
		};
		let set = classify(classify(EMPTY_SET, ctx, main), ctx, bySeason);
		if (!hasLinkedEntry(set) && episode.seasonTitle && normalizeTitle(episode.seasonTitle) !== normalizeTitle(episode.animeTitle) && episode.seasonTitle !== seasonQuery) set = classify(set, ctx, (yield {
			kind: "search",
			queries: [episode.seasonTitle]
		})[0] ?? []);
		const searched = /* @__PURE__ */ new Set([episode.animeTitle.toLowerCase()]);
		for (const query of [withoutDiacritics(episode.animeTitle), slugSearchTitle(episode.seriesSlug)]) {
			if (!query || searched.has(query.toLowerCase())) continue;
			if (hasLinkedEntry(set)) break;
			searched.add(query.toLowerCase());
			set = classify(set, ctx, (yield {
				kind: "search",
				queries: [query]
			})[0] ?? []);
		}
		const { signals } = episode;
		if (set.media.size === 0 && signals?.format === "movie") {
			const words = (withoutDiacritics(episode.animeTitle) ?? episode.animeTitle).trim().split(/\s+/);
			for (let n = words.length - 1; n >= Math.max(2, words.length - MAX_SHORTENED_SEARCHES); n--) {
				const found = (yield {
					kind: "search",
					queries: [words.slice(0, n).join(" ")]
				})[0] ?? [];
				if (found.length === 0) continue;
				const agreeing = found.filter((m) => filmAgrees(m, signals));
				if (agreeing.length === 1) set = classify(set, ctx, agreeing.map((m) => ({
					...m,
					titles: [...m.titles, episode.animeTitle]
				})));
				break;
			}
		}
		set = settle(set, ctx);
		let fetchRounds = 0;
		for (;;) {
			const round = propagate(set, ctx);
			set = round.set;
			let { changed } = round;
			if (round.missing.length > 0 && fetchRounds < MAX_FETCH_ROUNDS && !coveredByLinkedEntry(set, ctx)) {
				fetchRounds++;
				set = settle(classify(set, ctx, (yield {
					kind: "ids",
					ids: round.missing
				})[0] ?? []), ctx);
				changed = true;
			} else if (round.prequels.length > 0 && fetchRounds < 6 && !coveredByLinkedEntry(set, ctx)) {
				fetchRounds++;
				set = settle(classify(set, ctx, (yield {
					kind: "ids",
					ids: round.prequels
				})[0] ?? []), ctx);
				changed = true;
			}
			if (!changed) break;
		}
		if (episode.platformSeasons && episode.platformSeasons.length > 0) {
			const { set: alignedSet, aligned } = align(set, episode.platformSeasons);
			set = alignedSet;
			if (aligned.length > 0) log.info("Saisons de la plateforme alignées sur les fiches :", aligned);
		}
		return {
			candidates: toCandidates(set),
			media: [...set.media.values()]
		};
	}
	/** Film de la plateforme et fiche AniList : MOVIE, même année (connue des deux côtés), durée à ±10 % si connue des deux côtés */
	function filmAgrees(media, signals) {
		const year = signals.seasonYear ?? signals.seriesYear;
		const minutes = signals.episodeMinutes;
		return media.format === "MOVIE" && year !== void 0 && media.year === year && (minutes === void 0 || media.duration == null || Math.abs(media.duration - minutes) <= minutes * .1);
	}
	/** Fiche AniList comparée par les règles et la concordance */
	function asCandidate(m, link) {
		return {
			id: m.id,
			format: m.format,
			episodes: m.episodes,
			startDate: toSortableDate(m.startDate),
			titles: m.titles,
			link,
			hasPrequel: m.relations.some((rel) => rel.type === "ANIME" && rel.relationType === "PREQUEL" && rel.format !== null && SERIES_FORMATS.has(rel.format)),
			...candidateSignals(m)
		};
	}
	/** Signaux AniList d'une fiche, comparés à ceux de la plateforme (concordance.ts) */
	function candidateSignals(media) {
		return {
			endYear: media.endDate?.year ?? null,
			status: media.status ?? null,
			duration: media.duration ?? null,
			country: media.countryOfOrigin ?? null,
			relations: media.relations.flatMap((rel) => rel.type === "ANIME" && (rel.relationType === "SEQUEL" || rel.relationType === "PREQUEL") ? [{
				id: rel.id,
				type: rel.relationType
			}] : [])
		};
	}
	// ../SyncKai/src/background/sync/matching/signal-groups.ts
	/**
	* Groupes de saison comparés aux signaux : fiches séries (hors autre série de la plateforme et spéciaux titrés) liées à
	* la série ou au titre de la série (saisons « Season N » et parties comprises), avec leurs suites / préquelles dans
	* l'ordre de diffusion (« Berserk 2 », suite de Berserk 2016, ne porte pas le titre). Une franchise par composante
	* reliée (deux remakes au même titre : deux franchises), chacune découpée en groupes (parties « Part 2 » réunies).
	*/
	function signalGroups(candidates, animeTitle) {
		const animeKey = normalizeTitle(animeTitle);
		const series = candidates.filter((c) => c.format !== null && SERIES_FORMATS.has(c.format) && !isOtherSeries(c) && !isSpecialTitled(c));
		const byId = new Map(series.map((c) => [c.id, c]));
		const neighbors = (c) => (c.relations ?? []).flatMap((rel) => {
			const other = byId.get(rel.id);
			if (!other) return [];
			return c.startDate !== null && other.startDate !== null && (rel.type === "SEQUEL" ? other.startDate < c.startDate : other.startDate > c.startDate) ? [] : [other];
		});
		const seeds = series.filter((c) => isLinked(c) || titleSeasonOf(c.titles, animeKey) !== null);
		const chainOf = /* @__PURE__ */ new Map();
		const chains = [];
		for (const seed of seeds) {
			if (chainOf.has(seed.id)) continue;
			const members = [];
			const queue = [seed];
			chainOf.set(seed.id, chains.length);
			for (let current = queue.shift(); current !== void 0; current = queue.shift()) {
				members.push(current);
				const linkedHere = [...neighbors(current), ...series.filter((other) => neighbors(other).includes(current))];
				for (const next of linkedHere) {
					if (chainOf.has(next.id)) continue;
					chainOf.set(next.id, chains.length);
					queue.push(next);
				}
			}
			chains.push(members);
		}
		const startOf = (members) => members[0]?.startDate ?? Number.MAX_SAFE_INTEGER;
		return chains.map((members) => [...members].sort(byStartDate)).sort((a, b) => startOf(a) - startOf(b)).flatMap((members, chain) => groupSeasons(members).map((entries, index) => ({
			entries,
			chain,
			first: index === 0
		})));
	}
	/**
	* Liens vers la série dignes de confiance : sans lien `platform` (présence seule sur Disney+ / Prime Video), toujours ;
	* sinon seulement si les fiches liées directement (`id`, `platform`…) qui portent le titre de la série comme 1re saison
	* (titre exact ou ses parties, pas « Série Season 2 ») appartiennent à une seule franchise (suites / préquelles, voir
	* signalGroups). Deux remakes au même titre liés chacun à la plateforme : non.
	*/
	function hasTrustedLinks(candidates, animeTitle) {
		if (!candidates.some((c) => c.link === "platform")) return true;
		const animeKey = normalizeTitle(animeTitle);
		const isFirstSeason = (c) => isDirectlyLinked(c) && titleSeasonOf(c.titles, animeKey) === 1;
		return new Set(signalGroups(candidates, animeTitle).filter((group) => group.entries.some(isFirstSeason)).map((group) => group.chain)).size <= 1;
	}
	/**
	* Fiche dont la franchise (fiches séries reliées par suite / préquelle, voir signalGroups) contient une fiche liée à la
	* série de la plateforme : un groupe prouvé par les signaux n'y vaut un lien que dans ce cas (remake homonyme non lié).
	*/
	function inLinkedFranchise(candidates, animeTitle, mediaId) {
		const groups = signalGroups(candidates, animeTitle);
		const chain = groups.find((group) => group.entries.some((c) => c.id === mediaId))?.chain;
		return chain !== void 0 && groups.some((group) => group.chain === chain && group.entries.some(isLinked));
	}
	function signalConcordance(episode, candidates, signals) {
		let kept = [...candidates];
		let formatContradicts = false;
		if (signals.format !== void 0) {
			const isContradicted = (c) => c.format !== "MUSIC" && formatCheck(signals.format, [c]) === "contradict";
			if (candidates.filter((c) => c.format !== "MUSIC" && !isContradicted(c)).length > 0) kept = candidates.filter((c) => !isContradicted(c));
			else formatContradicts = candidates.some(isContradicted);
		}
		const verdict = concordanceVerdict(signalGroups(kept, episode.animeTitle), signals, { absolute: isAbsoluteNumbering(episode) });
		const keptChains = new Set(verdict.kept.map((group) => group.chain));
		const dropped = keptChains.size > 0 ? verdict.groups.filter((group) => !keptChains.has(group.chain)) : [];
		const droppedIds = new Set(dropped.flatMap((group) => group.entries.map((c) => c.id)));
		if (droppedIds.size > 0) kept = kept.filter((c) => !droppedIds.has(c.id));
		const byYear = dropped.some((group) => group.checks.seasonYear === "contradict" || group.checks.seriesYear === "contradict");
		const contradicting = formatContradicts ? ["format"] : [...new Set(verdict.groups.flatMap((group) => signalsWith(group.checks, "contradict")))];
		return {
			signals,
			candidates: kept,
			verdict,
			forceLow: formatContradicts || verdict.allContradict,
			contradicting,
			remakeYear: byYear ? signals.seasonYear ?? signals.seriesYear ?? null : null
		};
	}
	/** Libellés des signaux (raisons « À vérifier » et journal), année de saison et de série confondues */
	function signalList(names) {
		const labels = {
			seasonYear: t("match.signal.year"),
			seriesYear: t("match.signal.year"),
			episodeCount: t("match.signal.episodes"),
			episodeMinutes: t("match.signal.duration"),
			format: t("match.signal.format"),
			country: t("match.signal.country"),
			originalTitle: t("match.signal.originalTitle")
		};
		return formatList([...new Set(names.map((name) => labels[name]))]);
	}
	var agreeReason = (concordance, checks) => concordance.remakeYear !== null ? t("match.yearRemake", { year: String(concordance.remakeYear) }) : t("match.signalsAgree", { signals: signalList(signalsWith(checks, "agree")) });
	/**
	* Résultat des règles confronté aux signaux :
	* - tout se contredit, ou fiche retenue dans un groupe contredit → à vérifier ;
	* - fiche sans lien vers la plateforme (titre seul) jugée sûre par les règles : sûre seulement si les signaux la
	*   prouvent (groupe unique confirmé, ou fiche hors saisons confirmée sans contradiction) ; aucun signal comparable
	*   (données absentes) → inchangé, comme sans signaux.
	*/
	function checkedBySignals(episode, result, concordance) {
		if (!result.ok || result.target.bySignals) return result;
		const { target } = result;
		const low = (reason) => ({
			ok: true,
			target: {
				...target,
				confidence: "low",
				reason
			}
		});
		const disagree = (names) => t("match.signalsContradict", { signals: signalList(names) });
		if (concordance.forceLow) return low(disagree(concordance.contradicting));
		const group = concordance.verdict.groups.find((g) => g.entries.some((c) => c.id === target.mediaId));
		if (group && contradicts(group.checks)) return low(disagree(signalsWith(group.checks, "contradict")));
		const chosen = concordance.candidates.find((c) => c.id === target.mediaId);
		if (target.confidence !== "high" || !chosen || isLinked(chosen)) return result;
		const checks = group?.checks ?? checkGroup({
			entries: [chosen],
			chain: -1,
			first: false
		}, concordance.signals, { absolute: isAbsoluteNumbering(episode) });
		if (!isApplicable(checks)) return result;
		if (!group && contradicts(checks)) return low(disagree(signalsWith(checks, "contradict")));
		if (group ? concordance.verdict.proven && concordance.verdict.kept[0] === group : isConfirmed(checks)) return {
			ok: true,
			target: {
				...target,
				reason: agreeReason(concordance, checks)
			}
		};
		return low(episode.platform === "prime" ? t("match.platformTitleOnly", { platform: PLATFORMS.prime.label }) : t("match.titleOnly"));
	}
	// ../SyncKai/src/background/sync/matching/judge.ts
	/**
	* Nombre d'épisodes de la saison affiché par la page très différent de celui des fiches AniList retenues (somme des
	* parties), au-delà de l'écart toléré (épisode 0, récapitulatif compté à part…). Inconnu d'un côté ou de l'autre (saison en
	* cours) → pas d'alerte.
	*/
	function episodeCountMismatch(pageCount, episodes) {
		if (pageCount === null || pageCount === void 0 || episodes.length === 0) return false;
		const total = totalEpisodes(episodes.map((count) => ({ episodes: count })));
		return total !== null && Math.abs(pageCount - total) > 2;
	}
	/** Spécifications nommées, dans l'ordre où la synchro les applique */
	var DOUBTS = [
		["titleOnly", (f) => f.verdict === "title"],
		["singleEntry", (f) => singleEntryDoubt(f.query, f.candidates, f.mediaId)],
		["unlinkedEntry", (f) => f.verdict === "linked" && !(f.chosen !== void 0 && isLinked(f.chosen)) && !(f.bySignals && inLinkedFranchise(f.candidates, f.query.animeTitle, f.mediaId))],
		["unmatchedName", (f) => f.chosen !== void 0 && isUnmatchedNamedSeason({
			animeTitle: f.query.animeTitle,
			seasonTitle: f.query.seasonTitle ?? null,
			seasonNumber: f.query.seasonNumber ?? null,
			seasonFirstEpisode: f.query.seasonFirstEpisode
		}, f.chosen)],
		["countMismatch", (f) => {
			if (f.query.seasonEpisodeCount === null || f.query.seasonEpisodeCount === void 0) return false;
			const group = groupSeasons(seasonPool(f.candidates, f.query.animeTitle)).find((entries) => entries.some((c) => c.id === f.mediaId));
			return group !== void 0 && episodeCountMismatch(f.query.seasonEpisodeCount, group.map((c) => c.episodes));
		}]
	];
	/** Juge le résultat des règles (resolveTarget) pour la série : filtre « anime », doutes sur la fiche retenue */
	function judge(query, candidates, result) {
		const verdict = platformLinkVerdict(query, candidates);
		if (!result.ok) return {
			verdict,
			result,
			doubts: [],
			wholeShow: false,
			bySignals: false
		};
		const { mediaId } = result.target;
		const bySignals = result.target.bySignals === true;
		const facts = {
			query,
			candidates,
			verdict,
			mediaId,
			chosen: candidates.find((c) => c.id === mediaId),
			bySignals
		};
		return {
			verdict,
			result,
			doubts: DOUBTS.filter(([, holds]) => holds(facts)).map(([name]) => name),
			wholeShow: representsWholeShow(query, candidates, mediaId),
			bySignals
		};
	}
	/**
	* Jugement traduit pour la synchro (filtre « anime » des plateformes généralistes : PLATFORMS[…].linkRequired, Netflix,
	* Disney+ ; Prime Video selon son verdict de genre, voir primeAnimeGate) :
	* 1. une fiche liée à la série → résultat inchangé, mais confiance basse pour une fiche unique qui ne couvre pas les
	*    saisons de la plateforme (singleEntry) ou une fiche non liée retenue à côté (unlinkedEntry) ;
	* 2. sinon, des fiches au titre de la série → correspondance jamais fiable (carte « à vérifier »), échec inchangé ;
	* 3. sinon → série ignorée (probablement pas un anime : ni carte de vérification ni toast).
	* Les autres doutes (saison nommée, nombre d'épisodes) ne valent que pour la page de série.
	*/
	function syncResult(query, { verdict, result, doubts }) {
		if (verdict === "open") return result;
		if (verdict === "none") return ignoredResult(query);
		const platform = PLATFORMS[query.platform].label;
		if (!result.ok) return result;
		const low = (reason) => ({
			ok: true,
			target: {
				...result.target,
				confidence: "low",
				reason
			}
		});
		if (doubts.includes("titleOnly")) return low(t("match.platformTitleOnly", { platform }));
		if (result.target.confidence !== "high") return result;
		if (doubts.includes("singleEntry")) return low(t("match.platformSeasonsSingle", { platform }));
		if (doubts.includes("unlinkedEntry")) return low(t("match.platformUnlinkedEntry", { platform }));
		return result;
	}
	/** Synchro : résultat des règles jugé puis traduit (voir syncResult) */
	function gateByPlatformLink(query, candidates, result) {
		return syncResult(query, judge(query, candidates, result));
	}
	// ../SyncKai/src/background/sync/matching/stages/context.ts
	var isProposal = (result) => "candidate" in result;
	var failure = (reason) => ({
		ok: false,
		reason
	});
	var noEntry = (ctx) => failure(t("match.noEntry", { title: ctx.episode.animeTitle }));
	/** Confiance d'une règle jugée sûre : fiable seulement avec des liens dignes de confiance, ou un titre seul fiable */
	var level = (ctx, isConfident) => isConfident && (ctx.linked.length > 0 && !ctx.untrustedLinks || ctx.trustedTitleMatch) ? "high" : "low";
	/** Titre et numéro en désaccord (fiche retenue hors du groupe désigné par le titre de saison) : jamais sûr */
	var outsideTitle = (ctx, candidate) => ctx.designated !== null && !ctx.designated.group.includes(candidate);
	/** Confiance d'un placement par numéro : basse hors du groupe désigné par le titre, sinon level */
	var levelByNumber = (ctx, candidate, isConfident) => outsideTitle(ctx, candidate) ? "low" : level(ctx, isConfident);
	// ../SyncKai/src/background/sync/matching/stages/absolute-split.ts
	/** Plusieurs saisons, numérotation absolue : répartition cumulative du numéro affiché depuis la 1re saison */
	var absoluteSplit = (ctx) => {
		const { pool, displayed, seasonNumber } = ctx;
		if (!ctx.isAbsolute || displayed === null) return null;
		const hit = walkSeasons(pool, 0, displayed);
		const entry = hit ? pool[hit.index] : void 0;
		if (!hit || !entry || !fits(entry, hit.progress)) return null;
		const titled = titleSeasonOf(entry.titles, ctx.animeKey);
		const agrees = seasonNumber !== null && titled === seasonNumber;
		const disagrees = seasonNumber !== null && titled !== null && titled >= 2 && titled > seasonNumber;
		return {
			candidate: entry,
			base: displayed,
			progress: hit.progress,
			numbering: "displayed",
			confidence: disagrees ? "low" : agrees ? "high" : level(ctx, true),
			reason: t("match.absoluteSplit", { count: pool.length }),
			trustedReason: t("match.titleOnlySeason", { season: seasonNumber ?? "?" })
		};
	};
	// ../SyncKai/src/background/sync/matching/stages/dedicated.ts
	/**
	* Fiche hors des saisons de la série désignant précisément l'épisode (numérotation relative uniquement) :
	* a) fiche liée à la page de lecture de l'épisode (/watch/{episodeId}) ;
	* b) fiche dont le titre est celui de la saison ("HEROINES" → « ONE PIECE HEROINES », spécial rangé
	*    en saison 30 de One Piece sur Crunchyroll) : titre exact, « série + saison », ou titre commençant par
	*    la série et contenant le titre de saison ; une seule fiche doit correspondre ;
	* c) aucune saison série : fiche unique au titre exact de la série (ex : spécial publié comme série à part).
	*/
	function dedicatedEntry(episode, candidates, pool, relative) {
		const poolIds = new Set(pool.map((c) => c.id));
		const outside = candidates.filter((c) => c.format !== "MUSIC" && !poolIds.has(c.id));
		if (outside.length === 0) return null;
		const byEpisode = outside.filter((c) => c.link === "episode");
		const [onlyByEpisode] = byEpisode;
		if (byEpisode.length === 1 && onlyByEpisode) {
			const progress = fits(onlyByEpisode, relative) ? relative : onlyByEpisode.episodes === 1 ? 1 : null;
			if (progress !== null) return {
				candidate: onlyByEpisode,
				progress,
				confident: true,
				exactTitle: false,
				reason: t("match.episodeLink")
			};
		}
		const hasLinkedSeries = candidates.some((c) => isLinked(c) && c.format !== null && SERIES_FORMATS.has(c.format));
		if (episode.seasonNumber === null && !hasLinkedSeries) {
			const direct = outside.filter((c) => (c.link === "id" || c.link === "slug" || c.link === "platform") && c.format !== null && !SERIES_FORMATS.has(c.format));
			const [onlyDirect] = direct;
			if (direct.length === 1 && onlyDirect && fits(onlyDirect, relative)) return {
				candidate: onlyDirect,
				progress: relative,
				confident: true,
				exactTitle: false,
				reason: t("match.linkedEntry")
			};
		}
		const animeKey = titleWords(episode.animeTitle);
		const seasonKey = episode.seasonTitle ? titleWords(episode.seasonTitle) : "";
		const keysOf = (c) => c.titles.map(titleWords);
		const isPoolSeason = pool.some((c) => keysOf(c).some((k) => containsWords(k, seasonKey)));
		if (seasonKey.length >= 3 && seasonKey !== animeKey && !isPoolSeason) {
			const compound = seasonKey.startsWith(`${animeKey} `) ? seasonKey : `${animeKey} ${seasonKey}`;
			const exact = outside.filter((c) => keysOf(c).some((k) => k === compound || k === seasonKey));
			const loose = outside.filter((c) => keysOf(c).some((k) => k.startsWith(`${animeKey} `) && containsWords(k, seasonKey)));
			const matches = exact.length > 0 ? exact : loose;
			const [only] = matches;
			if (matches.length === 1 && only && fits(only, relative)) {
				const exactTitle = keysOf(only).includes(compound);
				return {
					candidate: only,
					progress: relative,
					confident: isLinked(only) || exactTitle,
					exactTitle,
					reason: t("match.dedicatedSeason", { title: episode.seasonTitle ?? "" })
				};
			}
		}
		if (pool.length === 0) {
			const seriesKey = normalizeTitle(episode.animeTitle);
			const sameTitle = outside.filter((c) => c.titles.some((title) => normalizeTitle(title) === seriesKey));
			const [only] = sameTitle;
			if (sameTitle.length === 1 && only && fits(only, relative)) return {
				candidate: only,
				progress: relative,
				confident: isLinked(only),
				exactTitle: false,
				reason: t("match.dedicatedSeries")
			};
		}
		return null;
	}
	/**
	* Fiche dédiée à l'épisode ou à sa saison (spécial rangé dans une saison de la série) : prime sur la fiche unique, qui
	* avalerait sinon l'épisode 1 de « saison 30 » comme épisode 1 de One Piece. Jamais en numérotation absolue (One Piece
	* E1180 reste sur la fiche principale). Groupe prouvé par les signaux de la saison : prime sur le rang des saisons, pas
	* sur une fiche dédiée fiable.
	*/
	var dedicated = (ctx) => {
		if (ctx.isAbsolute) return null;
		const own = dedicatedEntry(ctx.episode, ctx.candidates, ctx.pool, ctx.relative);
		if (!own || !own.confident && ctx.proven) return null;
		return {
			candidate: own.candidate,
			base: ctx.relative,
			progress: own.progress,
			numbering: "season",
			confidence: own.confident ? "high" : "low",
			reason: own.reason,
			byExactTitle: own.exactTitle
		};
	};
	// ../SyncKai/src/background/sync/matching/stages/displayed-beyond-season.ts
	/**
	* Numéro affiché au-delà de la saison N alors que la numérotation n'a pas été reconnue comme absolue (position dans la
	* saison inconnue ou faussée : Attack on Titan S4 E87, Kaiju No. 8 « Season 2 » E23) : cumul depuis la 1re saison,
	* retenu seulement s'il tombe dans la saison N.
	*/
	var displayedBeyondSeason = (ctx) => {
		const { pool, groups, displayed, season, seasonNumber } = ctx;
		if (ctx.isAbsolute || displayed === null || season === null || season < 1) return null;
		const group = groups[season - 1];
		if (!group) return null;
		const hit = displayed > (totalEpisodes(group) ?? Number.POSITIVE_INFINITY) ? walkSeasons(pool, 0, displayed) : null;
		const entry = hit ? pool[hit.index] : void 0;
		if (!hit || !entry || !group.includes(entry) || !fits(entry, hit.progress)) return null;
		const agrees = seasonNumber !== null && titleSeasonOf(entry.titles, ctx.animeKey) === seasonNumber;
		return {
			candidate: entry,
			base: displayed,
			progress: hit.progress,
			numbering: "displayed",
			confidence: outsideTitle(ctx, entry) ? "low" : agrees ? "high" : level(ctx, true),
			reason: t("match.absoluteSplit", { count: pool.length }),
			trustedReason: t("match.titleOnlySeason", { season: seasonNumber ?? "?" })
		};
	};
	// ../SyncKai/src/background/sync/matching/stages/proven-by-signals.ts
	/**
	* Groupe prouvé par les signaux de la SAISON (année de début ou nombre d'épisodes) : épisode placé dans ce groupe par
	* son numéro dans la saison, quel que soit le rang des saisons (Mushoku Tensei S2 Netflix = « II » + « II Part 2 », alors
	* que « Part 2 », liée seulement à Crunchyroll, manque aux fiches liées à Netflix). null : pas de preuve, saison de la
	* plateforme plus courte que le groupe (cours découpé autrement : position inconnue), ou épisode hors du groupe.
	*/
	function provenProposal(concordance, relative) {
		const { verdict, signals } = concordance;
		const [group] = verdict.kept;
		if (!verdict.proven || !group || group.checks.seasonYear !== "agree" && group.checks.episodeCount !== "agree") return null;
		const total = totalEpisodes(group.entries);
		const count = signals.seasonEpisodeCount;
		if (count !== void 0 && total !== null && count < total - 2 && signals.airing !== true) return null;
		const hit = walkSeasons(group.entries, 0, relative);
		const chosen = hit ? group.entries[hit.index] : void 0;
		if (!hit || !chosen || !fits(chosen, hit.progress)) return null;
		const proofs = PROOF_SIGNALS.filter((name) => group.checks[name] === "agree");
		const countOnly = proofs.length === 1 && proofs[0] === "episodeCount";
		return {
			candidate: chosen,
			base: relative,
			progress: hit.progress,
			numbering: "season",
			confidence: "high",
			reason: agreeReason(concordance, group.checks),
			bySignals: true,
			...countOnly ? { countOnlyProof: true } : {}
		};
	}
	/** Groupe prouvé par les signaux (calculé avec le contexte, voir RulesContext.proven) : prime sur le rang des saisons */
	var provenBySignals = (ctx) => ctx.proven;
	// ../SyncKai/src/background/sync/matching/stages/season-by-number.ts
	/**
	* Placement par le seul rang de la saison (voir SyncTarget.byRank) : numéro brut de la plateforme ≥ 2, saison nommée
	* sans numéro dans son titre, et aucun signal pour confirmer.
	*/
	function byRankOnly({ episode, animeKey, concordance }) {
		const seasonKey = episode.seasonTitle ? normalizeTitle(episode.seasonTitle) : "";
		return concordance === null && seasonKey !== "" && seasonKey !== animeKey && seasonNumberFromTitle(episode.seasonTitle) === null && (episode.seasonNumber ?? 0) >= 2;
	}
	/**
	* Saison identifiée par son numéro. AniList découpe souvent une saison en plusieurs fiches (« Part 2 », « Cour 2 ») que
	* la plateforme réunit : la saison N est le N-ième groupe de fiches (voir groupSeasons), avec report sur la partie
	* suivante quand le numéro dépasse la première. Numéro du titre de saison prioritaire (« Season 2 » rangée en S3 par
	* Crunchyroll) ; sans numéro, une série dont les fiches forment une seule saison est la saison 1.
	*/
	var seasonByNumber = (ctx) => {
		const { pool, groups, season, relative } = ctx;
		if (season === null || season < 1) return null;
		const isGrouped = groups.length < pool.length;
		const group = isGrouped ? groups[season - 1] : void 0;
		if (group) {
			const [head] = group;
			const start = head ? pool.indexOf(head) : -1;
			const hit = walkSeasons(pool, start, relative);
			const entry = hit ? pool[hit.index] : void 0;
			if (!hit || !entry || !fits(entry, hit.progress)) return failure(t("match.undetermined"));
			const part = group.indexOf(entry);
			const groupTotal = group.reduce((sum, c) => sum + (c.episodes ?? 0), 0);
			const reason = part === -1 ? t("match.beyondSeason", {
				episode: relative,
				season,
				total: groupTotal
			}) : group.length > 1 ? t("match.seasonGroup", {
				season,
				part: part + 1,
				parts: group.length
			}) : t("match.seasonExact", {
				season,
				index: start + 1
			});
			return {
				candidate: entry,
				base: relative,
				progress: hit.progress,
				numbering: "season",
				confidence: levelByNumber(ctx, entry, part !== -1),
				reason,
				byRank: byRankOnly(ctx)
			};
		}
		const index = season - 1;
		const hit = walkSeasons(pool, index, relative);
		const entry = hit ? pool[hit.index] : void 0;
		if (!hit || !entry || !fits(entry, hit.progress)) return null;
		const isExact = hit.index === index;
		const reason = isExact ? t("match.seasonExact", {
			season,
			index: index + 1
		}) : t("match.seasonSplit", { season });
		return {
			candidate: entry,
			base: relative,
			progress: hit.progress,
			numbering: "season",
			confidence: levelByNumber(ctx, entry, isExact && !isGrouped),
			reason,
			byRank: byRankOnly(ctx)
		};
	};
	// ../SyncKai/src/background/sync/matching/stages/season-by-title.ts
	/**
	* Numérotation relative : saison identifiée par son titre, prioritaire sur son numéro (la plateforme peut compter un
	* spécial comme saison : Dr. STONE « NEW WORLD » est la saison 4 de Crunchyroll, le 3e groupe de fiches AniList). Titre
	* qui désigne un groupe sans y placer l'épisode : les étapes suivantes en tiennent compte (voir outsideTitle).
	*/
	var seasonByTitle = (ctx) => {
		const { designated } = ctx;
		if (!designated) return null;
		const hit = walkSeasons(designated.from, 0, ctx.relative);
		const entry = hit ? designated.from[hit.index] : void 0;
		if (!hit || !entry || !fits(entry, hit.progress)) return null;
		return {
			candidate: entry,
			base: ctx.relative,
			progress: hit.progress,
			numbering: "season",
			confidence: level(ctx, true),
			reason: t("match.seasonByTitle", { title: ctx.episode.seasonTitle ?? "" })
		};
	};
	// ../SyncKai/src/background/sync/matching/stages/single-entry.ts
	/** Aucune saison de la série (ni fiche dédiée, ni groupe prouvé avant) : introuvable */
	var noSeason = (ctx) => ctx.pool.length === 0 ? noEntry(ctx) : null;
	/** Fiche unique (ex : One Piece, une seule entrée AniList) : décide toujours quand la série n'a qu'une saison */
	var singleEntry = (ctx) => {
		const [only] = ctx.pool;
		if (ctx.pool.length !== 1 || !only) return null;
		const { displayed, relative, isAbsolute, seasonNumber } = ctx;
		if (isAbsolute && displayed !== null && fits(only, displayed)) return {
			candidate: only,
			base: displayed,
			progress: displayed,
			numbering: "displayed",
			confidence: "high",
			reason: t("match.singleAbsolute"),
			trustedReason: t("match.titleOnlyAbsolute")
		};
		if (fits(only, relative)) {
			const isLaterSeason = !isAbsolute && (seasonNumber ?? 1) > 1;
			const reason = isLaterSeason ? t("match.singleLaterSeason", { season: seasonNumber ?? "?" }) : t("match.single");
			return {
				candidate: only,
				base: relative,
				progress: relative,
				numbering: "season",
				confidence: level(ctx, !isLaterSeason),
				reason
			};
		}
		return failure(t("match.beyondAniList", {
			episode: displayed ?? relative,
			total: only.episodes ?? "?"
		}));
	};
	// ../SyncKai/src/background/sync/matching/stages/special-season.ts
	/**
	* Fiche d'une saison spéciale (OVA, spéciaux, film) : fiche unique au titre exact parmi les formats spéciaux.
	* Titres acceptés : celui de la saison, « série + saison » (sans « Season 1 »), ou celui de la série pour une
	* saison sans titre propre (JUJUTSU KAISEN 0 · S0 → film « Jujutsu Kaisen 0 »). null si aucune ou plusieurs.
	*/
	function specialEntry(episode, candidates, relative) {
		const animeKey = normalizeTitle(episode.animeTitle);
		const seasonKey = episode.seasonTitle ? normalizeTitle(episode.seasonTitle) : "";
		const wanted = /* @__PURE__ */ new Set();
		if (!seasonKey || seasonKey === animeKey) wanted.add(animeKey);
		else {
			const compound = seasonKey.startsWith(`${animeKey} `) ? seasonKey : `${animeKey} ${seasonKey}`;
			for (const key of [seasonKey, compound]) {
				wanted.add(key);
				wanted.add(withoutFirstSeason(key));
			}
			wanted.delete(animeKey);
		}
		const matches = candidates.filter((c) => c.format !== null && SPECIAL_FORMATS.has(c.format) && c.titles.some((title) => wanted.has(normalizeTitle(title))));
		const [only] = matches;
		return matches.length === 1 && only && fits(only, relative) ? only : null;
	}
	/**
	* Saison spéciale (OVA, extras, spéciaux, film) : jamais la N-ième saison de la série. Fiche liée à l'épisode ou dédiée à
	* la saison, sinon fiche spéciale unique au titre exact, sinon à choisir. Décide toujours pour une saison spéciale.
	*/
	var specialSeason = (ctx) => {
		if (!isSpecialSeason(ctx.episode)) return null;
		const { relative } = ctx;
		const own = dedicatedEntry(ctx.episode, ctx.candidates, ctx.pool, relative);
		if (own?.confident) return {
			candidate: own.candidate,
			base: relative,
			progress: own.progress,
			numbering: "season",
			confidence: "high",
			reason: own.reason,
			trustedReason: own.reason,
			byExactTitle: own.exactTitle
		};
		const special = specialEntry(ctx.episode, ctx.candidates, relative);
		if (special) return {
			candidate: special,
			base: relative,
			progress: relative,
			numbering: "season",
			confidence: "high",
			reason: t("match.specialTitle"),
			trustedReason: t("match.specialTitle")
		};
		if (own) return {
			candidate: own.candidate,
			base: relative,
			progress: own.progress,
			numbering: "season",
			confidence: "low",
			reason: own.reason
		};
		return failure(t("match.specialSeason"));
	};
	// ../SyncKai/src/background/sync/matching/rules-engine.ts
	var STAGES = [
		specialSeason,
		dedicated,
		provenBySignals,
		noSeason,
		singleEntry,
		absoluteSplit,
		seasonByTitle,
		displayedBeyondSeason,
		seasonByNumber
	];
	/**
	* Choisit la fiche AniList et la progression correspondant à un épisode. Signaux de la plateforme (année, épisodes,
	* durée…) : candidats filtrés et groupe prouvé d'abord (signalConcordance, provenBySignals), résultat des règles vérifié
	* ensuite (checkedBySignals). Sans signal : règles seules, comportement d'avant.
	*/
	function resolveTarget(episode, candidates) {
		if (!hasSignals(episode.signals)) return resolveByRules(episode, candidates, null);
		const concordance = signalConcordance(episode, candidates, episode.signals);
		return bridgeProofCapped(episode, candidates, checkedBySignals(episode, resolveByRules(episode, concordance.candidates, concordance), concordance));
	}
	/**
	* Plateformes résolues par le titre seul dont les signaux viennent d'un pont du monde MAIN : des données de la page,
	* qu'un script de la page peut forger (audit SEC-01 / SEC-05). Netflix et Disney+ (pont aussi) exigent un lien AniList :
	* gateByPlatformLink y rend déjà tout titre seul « À vérifier », et n'accepte une fiche prouvée que dans la franchise
	* liée (H1). ADN : JSON-LD de la page de série servie par le site, pas un pont.
	*/
	var BRIDGE_SIGNAL_PLATFORMS = /* @__PURE__ */ new Set(["crunchyroll", "prime"]);
	/**
	* Signaux du seul pont (décision 1, SEC-01) : ils peuvent faire baisser la confiance, jamais rendre sûre à eux seuls une
	* correspondance par le titre seul (fiche sans lien vers la plateforme, hors d'une franchise liée). Une telle fiche reste
	* sûre seulement si les règles la jugent déjà sûre sans les signaux (même fiche, même progression) ; sinon « À vérifier »
	* avec la fiche proposée (jamais mise en cache).
	*/
	function bridgeProofCapped(episode, candidates, result) {
		if (!result.ok || result.target.confidence !== "high" || episode.platform === void 0 || !BRIDGE_SIGNAL_PLATFORMS.has(episode.platform)) return result;
		const { target } = result;
		const plain = resolveByRules(episode, candidates, null);
		const plainHigh = plain.ok && plain.target.confidence === "high";
		if (plainHigh && plain.target.mediaId === target.mediaId && plain.target.progress === target.progress) return result;
		const chosen = candidates.find((c) => c.id === target.mediaId);
		if (!plainHigh && chosen && (isLinked(chosen) || inLinkedFranchise(candidates, episode.animeTitle, chosen.id))) return result;
		const reason = episode.platform === "prime" ? t("match.platformTitleOnly", { platform: PLATFORMS.prime.label }) : t("match.titleOnly");
		const { bySignals: _bySignals, ...rest } = target;
		return {
			ok: true,
			target: {
				...rest,
				confidence: "low",
				reason
			}
		};
	}
	function resolveByRules(episode, candidates, concordance) {
		const ctx = rulesContext(episode, candidates, concordance);
		if ("ok" in ctx) return ctx;
		for (const stage of STAGES) {
			const result = stage(ctx);
			if (result !== null) return isProposal(result) ? finalize(ctx, result) : result;
		}
		return failure(t("match.undetermined"));
	}
	/** Contexte des étapes ; échec si l'épisode n'a pas de numéro exploitable */
	function rulesContext(episode, candidates, concordance) {
		const linked = candidates.filter((c) => isLinked(c) && c.format !== null && SERIES_FORMATS.has(c.format));
		const animeKey = normalizeTitle(episode.animeTitle);
		const pool = seasonPool(candidates, episode.animeTitle);
		const seasonNumber = effectiveSeasonNumber(episode);
		const basePool = linked.length > 0 ? pool : pool.filter((c) => titleSeasonOf(c.titles, animeKey) === 1);
		const soleSeason = basePool.length > 0 && groupSeasons(basePool).length === 1;
		const displayed = episode.displayedEpisodeNumber;
		const relative = episode.seasonEpisodeNumber ?? displayed;
		if (relative === null) return pool.length === 0 ? noEntry({ episode }) : failure(t("match.noNumber"));
		if (!Number.isInteger(relative) || displayed !== null && !Number.isInteger(displayed)) return pool.length === 0 ? noEntry({ episode }) : failure(t("match.special"));
		const groups = groupSeasons(pool);
		return {
			episode,
			candidates,
			pool,
			groups,
			animeKey,
			linked,
			untrustedLinks: linked.length > 0 && !hasTrustedLinks(candidates, episode.animeTitle),
			trustedTitleMatch: linked.length === 0 && soleSeason && (seasonNumber ?? 1) === 1,
			soleSeason,
			weakExclusion: candidates.some((c) => c.link === "other-slug"),
			seasonNumber,
			season: seasonNumber ?? (soleSeason ? 1 : null),
			displayed,
			relative,
			isAbsolute: isAbsoluteNumbering(episode),
			designated: titleSeasonGroup(episode, pool, groups),
			concordance,
			proven: concordance ? provenProposal(concordance, relative) : null
		};
	}
	/**
	* Seul passage d'une proposition au résultat. Règles transversales :
	* - plafond « autre slug » : une fiche écartée sur un ancien slug rend tout choix sûr à vérifier, sauf fiche liée
	*   directement ou dédiée au titre exact ;
	* - raison : liens non fiables (remakes Disney+ / Prime Video), ou absence de tout lien (titre seul) plutôt que la règle ;
	* - groupe prouvé par les signaux : tel quel (l'année de la saison place l'épisode sans le rang des saisons), sauf preuve
	*   par le seul nombre d'épisodes à côté d'une fiche écartée sur un ancien slug : plafonné, sans la marque bySignals (audit
	*   L1, décision 9 : une saison décalée de même longueur concorderait aussi).
	*/
	function finalize(ctx, proposal) {
		const { candidate, base, progress, numbering, confidence, reason } = proposal;
		const placement = {
			mediaId: candidate.id,
			numbering,
			offset: base - progress,
			episodes: candidate.episodes,
			progress
		};
		const isCapped = confidence === "high" && ctx.weakExclusion && !isDirectlyLinked(candidate) && proposal.byExactTitle !== true;
		if (proposal.bySignals) {
			if (isCapped && proposal.countOnlyProof === true) return {
				ok: true,
				target: {
					...placement,
					confidence: "low",
					reason: t("match.otherSeriesExcluded")
				}
			};
			return {
				ok: true,
				target: {
					...placement,
					confidence,
					reason,
					bySignals: true
				}
			};
		}
		const { episode } = ctx;
		const finalReason = isCapped ? t("match.otherSeriesExcluded") : ctx.untrustedLinks && confidence !== "high" && episode.platform !== void 0 ? t("match.platformTitleOnly", { platform: PLATFORMS[episode.platform].label }) : ctx.linked.length === 0 && !isLinked(candidate) ? confidence === "high" ? proposal.trustedReason ?? t("match.titleOnlyTrusted") : episode.platform === "prime" ? t("match.platformTitleOnly", { platform: PLATFORMS.prime.label }) : t("match.titleOnly") : reason;
		const target = {
			...placement,
			confidence: isCapped ? "low" : confidence,
			reason: finalReason
		};
		return {
			ok: true,
			target: proposal.byRank ? {
				...target,
				byRank: true
			} : target
		};
	}
	// engine/media.ts
	/** Même fiche normalisée que `parseMedia` de l'extension (background/anilist/media.ts), qui n'est pas exportée. */
	function parseMedia(raw) {
		const { romaji = null, english = null, native = null } = raw.title ?? {};
		return {
			id: raw.id,
			idMal: null,
			format: raw.format ?? null,
			episodes: raw.episodes ?? null,
			startDate: raw.startDate ?? null,
			displayTitle: romaji ?? english ?? native ?? `#${raw.id}`,
			titles: [...new Set([
				romaji,
				english,
				native,
				...raw.synonyms ?? []
			].filter((title) => !!title))],
			year: raw.seasonYear ?? raw.startDate?.year ?? null,
			coverUrl: raw.coverImage?.medium?.startsWith("https://") ? raw.coverImage.medium : null,
			externalLinkUrls: (raw.externalLinks ?? []).flatMap((link) => link?.url ?? []),
			relations: (raw.relations?.edges ?? []).flatMap((edge) => edge?.node ? [{
				relationType: edge.relationType ?? null,
				id: edge.node.id,
				type: edge.node.type ?? null,
				format: edge.node.format ?? null
			}] : []),
			duration: raw.duration ?? null,
			countryOfOrigin: raw.countryOfOrigin ?? null,
			status: raw.status ?? null,
			endDate: raw.endDate ?? null
		};
	}
	// engine/entry.ts
	var MAX_CHOICES = 8;
	/** Écart de durée admis, comme la concordance de l'extension */
	var DURATION_TOLERANCE = .3;
	/** Marge pour une fiche qu'AniList n'a pas encore passée « en cours » le jour de sa sortie, ou une avant-première */
	var RELEASE_MARGIN_DAYS = 7;
	var DAY_MS = 864e5;
	var run = null;
	var today = null;
	var series = "";
	/** Titres anglais et japonais de chaque fiche reçue, sans les synonymes */
	var originalTitles = /* @__PURE__ */ new Map();
	/** « & » se lit « et », « and »… : la plateforme et AniList n'écrivent pas toujours le même. L'extension s'en passe, elle a l'identifiant de la série. */
	var AND = [
		"et",
		"and",
		"y",
		"und",
		"e"
	];
	var spellings = (title) => title.includes("&") ? AND.map((word) => normalizeTitle(title.replaceAll("&", ` ${word} `))) : [normalizeTitle(title)];
	/** « Ranma1/2 (2024) » : AniList ajoute l'année d'une nouvelle version, la plateforme non. */
	var withoutYear = (title) => title.replace(/\s*\(\d{4}\)$/, "");
	/** Ajoute à la fiche le titre de la plateforme s'il n'en diffère que par « & » ou par l'année. */
	function withPlatformTitle(media) {
		const wanted = spellings(series);
		return media.titles.some((title) => spellings(withoutYear(title)).some((spelling) => wanted.includes(spelling))) ? {
			...media,
			titles: [...media.titles, series]
		} : media;
	}
	/** Sans jour précis, une sortie annoncée n'est pas imminente. */
	function isFuture({ status, startDate }, day) {
		if (status !== "NOT_YET_RELEASED") return false;
		if (!startDate?.year || !startDate.month || !startDate.day) return true;
		return Date.UTC(startDate.year, startDate.month - 1, startDate.day) / DAY_MS > day + RELEASE_MARGIN_DAYS;
	}
	function* collect(episode, known) {
		const steps = candidateSteps(episode);
		let step = steps.next([]);
		while (!step.done) {
			const key = JSON.stringify(step.value);
			const answer = known.get(key) ?? (yield step.value);
			known.set(key, answer);
			step = steps.next(answer);
		}
		return step.value;
	}
	/** Épisode complet, tel que l'extension le lit sur le site : sert à vérifier que le moteur donne les mêmes résultats. */
	function* resolveFull(episode) {
		const collected = yield* collect(episode, /* @__PURE__ */ new Map());
		return toResult(gateByPlatformLink(episode, collected.candidates, resolveTarget(episode, collected.candidates)), collected, episode);
	}
	function* resolvePhone(phone) {
		const known = /* @__PURE__ */ new Map();
		const episode = toEpisode(phone);
		let collected = yield* collect(episode, known);
		const series = seriesOf(phone, collected.media);
		if (series) {
			Object.assign(episode, series);
			collected = yield* collect(episode, known);
		}
		const { candidates } = collected;
		const result = gateByPlatformLink(episode, candidates, resolveTarget(episode, candidates));
		const first = result.ok && result.target.confidence === "low" && !candidates.some(isLinked) ? collected.media.find((m) => m.id === result.target.mediaId) : void 0;
		if (first && phone.season !== null && phone.season > 1 && titleSeasonOf(first.titles, normalizeTitle(phone.series)) === 1) return yield* laterSeason(phone.season, first, episode, collected, known);
		const found = toResult(result, collected, episode);
		const output = phone.film && !found.choices.some((choice) => choice.id === found.mediaId) ? {
			...found,
			mediaId: null,
			progress: null
		} : found;
		if (phone.film && output.choices.length === 0) return yield* franchiseFilms(episode, output, known);
		if (output.status === "not-found" && candidates.some((c) => ofSeries(c, episode.animeTitle))) return {
			...output,
			status: "low"
		};
		const doubt = result.ok && result.target.confidence === "high" ? phoneDoubt(phone, candidates, result.target) : null;
		return doubt === null ? output : {
			...output,
			status: "low",
			reason: doubt
		};
	}
	/**
	* AniList ne traduit souvent que le titre de la première saison (« L'Attaque des Titans », puis « Attack on Titan Season 2 ») :
	* la saison demandée est cherchée sous les titres d'origine de cette fiche. Toujours à confirmer ; introuvable, la
	* première saison n'est pas proposée à sa place.
	*/
	function* laterSeason(season, first, episode, before, known) {
		for (const title of originalTitles.get(first.id) ?? []) {
			const renamed = {
				...episode,
				animeTitle: title
			};
			const collected = yield* collect(renamed, known);
			const result = resolveTarget(renamed, collected.candidates);
			const chosen = result.ok ? collected.candidates.find((c) => c.id === result.target.mediaId) : void 0;
			if (chosen && titleSeasonOf(chosen.titles, normalizeTitle(title)) === season) return {
				...toResult(result, collected, renamed),
				status: "low"
			};
		}
		return {
			...toResult({
				ok: false,
				reason: ""
			}, before, episode),
			status: "low"
		};
	}
	/**
	* AniList ne traduit pas toujours le titre d'un film (« CHAINSAW MAN – LE FILM : L'ARC DE REZE ») : les films trouvés sous
	* le nom de la série, avant le tiret ou les deux-points, sont proposés. Aucun n'est prouvé.
	*/
	function* franchiseFilms(episode, before, known) {
		const name = episode.animeTitle.split(/\s+[–—-]\s+|\s*[:：]\s+/)[0]?.trim() ?? "";
		if (name === "" || name === episode.animeTitle) return before;
		const renamed = {
			...episode,
			animeTitle: name
		};
		const { choices } = toResult({
			ok: false,
			reason: ""
		}, yield* collect(renamed, known), renamed);
		return choices.length === 0 ? before : {
			...before,
			status: "low",
			choices
		};
	}
	/** Un film ne remplit qu'une œuvre d'un seul épisode (« Bubble » est une ONA sur AniList). */
	var isWhole = (media) => media?.format === "MOVIE" || media?.episodes === 1;
	function toEpisode({ platform, series, season, number, title, minutes, anime, film, year }) {
		const signals = {
			...minutes === null ? {} : { episodeMinutes: minutes },
			...film ? { format: "movie" } : {},
			...year ? { seasonYear: year } : {}
		};
		return {
			platform,
			episodeId: "",
			seriesId: null,
			seriesSlug: null,
			animeTitle: series,
			seasonNumber: season,
			seasonTitle: null,
			seasonEpisodeNumber: number,
			displayedEpisodeNumber: number,
			episodeTitle: title,
			url: "",
			...platform === "prime" ? { primeAnime: anime ? "anime" : "animation-exact-only" } : {},
			...Object.keys(signals).length === 0 ? {} : { signals }
		};
	}
	/**
	* Le téléphone ne voit pas l'identifiant de la série. Si toutes les fiches à ce titre mènent à une seule série de la
	* plateforme, c'est elle ; plusieurs séries homonymes : aucune.
	*/
	function seriesOf({ platform, series }, media) {
		const policy = policyOf(platform);
		if (policy.titleBound) return null;
		const urls = media.filter((m) => hasSeriesTitle(m.titles, series)).flatMap((m) => m.externalLinkUrls);
		const only = (read) => {
			const found = new Set(urls.flatMap((url) => read(url) ?? []));
			return found.size === 1 ? [...found][0] ?? null : null;
		};
		const seriesId = only((url) => policy.seriesIdInLink(url));
		const seriesSlug = seriesId === null ? only((url) => policy.legacySlugInLink(url)) : null;
		return seriesId === null && seriesSlug === null ? null : {
			seriesId,
			seriesSlug
		};
	}
	/** Ce que l'extension prouve par la page, et que le téléphone doit prouver autrement. */
	function phoneDoubt({ platform, series, season, number, minutes, anime, film }, all, target) {
		const chosen = all.find((c) => c.id === target.mediaId);
		if (film && (!isWhole(chosen) || all.some((c) => c !== chosen && isWhole(c) && c.titles.some((title) => compact(title) === compact(series))))) return "phone.film";
		const candidates = all.filter((c) => c === chosen || sameDuration(minutes, c.duration ?? null));
		if (!film && season === null && (groupSeasons(seasonPool(candidates, series)).length > 1 || candidates.some((c) => c.id !== target.mediaId && couldHold(c, series, number)))) return "phone.seasonUnknown";
		if (!film && all.filter((c) => SERIES_FORMATS.has(c.format ?? "") && c.titles.some((title) => compact(title) === compact(series))).length > 1) return "phone.sameTitle";
		if (season !== null && target.reason === "match.absoluteSplit") return "phone.beyondSeason";
		const isGeneralist = platform !== "crunchyroll" && platform !== "adn" && !(platform === "prime" && anime);
		const duration = chosen?.duration ?? null;
		if (!sameDuration(minutes, duration)) return "phone.duration";
		return isGeneralist && (minutes === null || duration === null) ? "phone.durationUnknown" : null;
	}
	var compact = (title) => normalizeTitle(withoutYear(title)).replaceAll(" ", "");
	var sameDuration = (minutes, duration) => minutes === null || duration === null || Math.abs(minutes - duration) <= duration * DURATION_TOLERANCE;
	/** Autre œuvre au nom de la série où ce numéro existe aussi (« One Piece HEROINES », une saison à part sur Crunchyroll) */
	function couldHold(candidate, series, number) {
		if (candidate.format === "MUSIC" || candidate.format === "MOVIE") return false;
		const key = `${normalizeTitle(series)} `;
		return candidate.titles.some((title) => `${normalizeTitle(title)} `.startsWith(key)) && (candidate.episodes === null || number === null || candidate.episodes >= number);
	}
	var ofSeries = (candidate, series) => isLinked(candidate) || hasSeriesTitle(candidate.titles, series);
	/**
	* Fiches proposées : celle retenue, puis celles que la plateforme diffuse d'après AniList, puis les autres ; dans chaque
	* groupe, les saisons de la série dans l'ordre de diffusion d'abord. Seules celles où l'épisode existe.
	*/
	function toResult(result, { candidates, media }, { platform, animeTitle: series, seasonNumber, displayedEpisodeNumber: number, signals }) {
		const target = result.ok ? result.target : null;
		const start = (m) => (m.startDate?.year ?? 9999) * 100 + (m.startDate?.month ?? 0);
		const own = new Set(candidates.filter((c) => ofSeries(c, series)).map((c) => c.id));
		const rank = (m) => m.id === target?.mediaId ? 0 : own.has(m.id) ? SERIES_FORMATS.has(m.format ?? "") ? 1 : 2 : 3;
		const { seriesIdInLink } = policyOf(platform);
		const elsewhere = (m) => m.id === target?.mediaId || m.externalLinkUrls.some((url) => seriesIdInLink(url) !== null) ? 0 : 1;
		const longest = signals?.episodeMinutes ?? Math.max(0, ...media.filter((m) => own.has(m.id) && m.format === "TV").map((m) => m.duration ?? 0));
		const seasons = media.filter((m) => own.has(m.id) && SERIES_FORMATS.has(m.format ?? "") && (m.duration ?? longest) * 2 >= longest).sort((a, b) => start(a) - start(b));
		const groups = groupSeasons(seasons);
		/** Numéro dans une fiche quand la plateforme compte depuis la première de `parts` */
		const countedIn = (parts, id) => {
			const at = parts.findIndex((m) => m.id === id);
			const rest = (number ?? 0) - parts.slice(0, Math.max(0, at)).reduce((sum, m) => sum + (m.episodes ?? number ?? 0), 0);
			return at >= 0 && rest >= 1 && rest <= (parts[at]?.episodes ?? rest) ? rest : null;
		};
		const inSeason = (id) => countedIn(groups.find((parts) => parts.some((m) => m.id === id)) ?? [], id);
		const asked = target?.reason === "match.beyondSeason" || target?.reason === "match.absoluteSplit" ? groups[(seasonNumber ?? 0) - 1] ?? [] : [];
		const outside = (m) => asked.includes(m) && inSeason(m.id) !== null ? 0 : 1;
		const progressIn = ({ id, episodes }) => {
			if (id === target?.mediaId) return target.progress;
			if (number === null || !Number.isInteger(number)) return null;
			if (episodes === null || number <= episodes) return number;
			return seasonNumber === null ? countedIn(seasons, id) ?? inSeason(id) : inSeason(id) ?? countedIn(seasons, id);
		};
		/** Suite d'une saison : son numéro à elle et celui compté depuis la première partie sont tous deux possibles */
		const numbersIn = (m) => {
			const progress = progressIn(m);
			const counted = m.id === target?.mediaId ? null : inSeason(m.id);
			return [...new Set([counted, progress].filter((value) => value !== null))];
		};
		const choices = media.filter((m) => m.format !== "MUSIC" && (signals?.format !== "movie" || isWhole(m))).sort((a, b) => outside(a) - outside(b) || elsewhere(a) - elsewhere(b) || rank(a) - rank(b) || start(a) - start(b)).flatMap((m) => numbersIn(m).map((progress) => ({
			id: m.id,
			title: m.displayTitle,
			format: m.format,
			episodes: m.episodes,
			year: m.year,
			progress,
			cover: m.coverUrl
		}))).slice(0, MAX_CHOICES);
		if (target) return {
			status: target.confidence,
			mediaId: target.mediaId,
			progress: target.progress,
			reason: target.reason,
			choices
		};
		return {
			status: !result.ok && result.ignored ? "ignored" : "not-found",
			mediaId: null,
			progress: null,
			reason: result.ok ? "" : result.reason,
			choices
		};
	}
	function advance(answer) {
		if (!run) throw new Error("aucun épisode en cours");
		const step = run.next(answer);
		if (step.done) run = null;
		const output = step.done ? { result: step.value } : step.value.kind === "search" ? { search: step.value.queries } : { ids: step.value.ids };
		return JSON.stringify(output);
	}
	function start(episode) {
		const phone = JSON.parse(episode);
		today = phone.day;
		series = phone.series;
		originalTitles.clear();
		run = resolvePhone(phone);
		return advance([]);
	}
	function startFull(episode) {
		today = null;
		series = "";
		run = resolveFull(JSON.parse(episode));
		return advance([]);
	}
	/** Une liste de fiches par recherche, ou une seule pour des identifiants. */
	function next(answer) {
		return advance(JSON.parse(answer).map((list) => list.filter((raw) => today === null || !isFuture(raw, today)).map((raw) => {
			originalTitles.set(raw.id, [raw.title?.english, raw.title?.romaji].filter((title) => !!title));
			return withPlatformTitle(parseMedia(raw));
		})));
	}
	exports.next = next;
	exports.start = start;
	exports.startFull = startFull;
	return exports;
})({});
