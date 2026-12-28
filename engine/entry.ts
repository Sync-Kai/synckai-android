import './stubs/url';
import type { AniListMedia } from '@synckai/background/anilist/media';
import { candidateSteps, type CandidateSteps, type CatalogRequest, type CollectedCandidates } from '@synckai/background/sync/candidates';
import { gateByPlatformLink } from '@synckai/background/sync/matching/judge';
import { isLinked, SERIES_FORMATS, type MediaCandidate, type ResolveResult, type SyncTarget } from '@synckai/background/sync/matching/model';
import { policyOf } from '@synckai/background/sync/matching/policies/registry';
import { resolveTarget } from '@synckai/background/sync/matching/rules-engine';
import { groupSeasons } from '@synckai/background/sync/matching/season-groups';
import { seasonPool } from '@synckai/background/sync/matching/season-pool';
import { hasSeriesTitle, titleSeasonOf } from '@synckai/background/sync/matching/season-titles';
import { normalizeTitle } from '@synckai/shared/title';
import type { EpisodeInfo, StreamingPlatform } from '@synckai/shared/episode.types';
import { parseMedia, type RawMedia } from './media';

// Moteur de correspondance de l'extension, piloté par l'application : chaque appel rend soit une requête à envoyer à
// AniList, soit le résultat. Aucun réseau, aucune horloge, aucun stockage ici ; tout passe en texte JSON.

/** Ce que le téléphone sait d'un épisode : jamais d'identifiant de série, saison absente sur Crunchyroll. */
interface PhoneEpisode {
  platform: StreamingPlatform;
  series: string;
  season: number | null;
  number: number | null;
  title: string | null;
  /** Durée de l'épisode (minutes) */
  minutes: number | null;
  /** Un film : `number` vaut 1 */
  film?: boolean;
  /** Année du film, lue sur sa page */
  year?: number | null;
  /** La plateforme ou la personne a dit que c'est un anime */
  anime: boolean;
  /** Aujourd'hui, en jours depuis 1970 : une fiche prévue plus tard ne peut pas être celle qu'on regarde */
  day: number;
}

interface Choice {
  id: number;
  title: string;
  format: string | null;
  episodes: number | null;
  year: number | null;
  /** Numéro de l'épisode dans cette fiche, `null` s'il n'y tient pas */
  progress: number | null;
  cover: string | null;
}

type Answer = readonly (readonly RawMedia[])[];
type Output = { search: readonly string[] } | { ids: readonly number[] } | { result: Result };
type Result = { status: 'high' | 'low' | 'ignored' | 'not-found'; mediaId: number | null; progress: number | null; reason: string; choices: Choice[] };

const MAX_CHOICES = 8;
/** Écart de durée admis, comme la concordance de l'extension */
const DURATION_TOLERANCE = 0.3;

/** Marge pour une fiche qu'AniList n'a pas encore passée « en cours » le jour de sa sortie, ou une avant-première */
const RELEASE_MARGIN_DAYS = 7;
const DAY_MS = 86_400_000;

type Run = Generator<CatalogRequest, Result, readonly (readonly AniListMedia[])[]>;
let run: Run | null = null;
let today: number | null = null;
let series = '';
/** Titres anglais et japonais de chaque fiche reçue, sans les synonymes */
const originalTitles = new Map<number, string[]>();

/** « & » se lit « et », « and »… : la plateforme et AniList n'écrivent pas toujours le même. L'extension s'en passe, elle a l'identifiant de la série. */
const AND = ['et', 'and', 'y', 'und', 'e'];
const spellings = (title: string): string[] => (title.includes('&') ? AND.map((word) => normalizeTitle(title.replaceAll('&', ` ${word} `))) : [normalizeTitle(title)]);

/** « Ranma1/2 (2024) » : AniList ajoute l'année d'une nouvelle version, la plateforme non. */
const withoutYear = (title: string): string => title.replace(/\s*\(\d{4}\)$/, '');

/** Ajoute à la fiche le titre de la plateforme s'il n'en diffère que par « & » ou par l'année. */
function withPlatformTitle(media: AniListMedia): AniListMedia {
  const wanted = spellings(series);
  const same = media.titles.some((title) => spellings(withoutYear(title)).some((spelling) => wanted.includes(spelling)));
  return same ? { ...media, titles: [...media.titles, series] } : media;
}

/** Sans jour précis, une sortie annoncée n'est pas imminente. */
function isFuture({ status, startDate }: RawMedia, day: number): boolean {
  if (status !== 'NOT_YET_RELEASED') return false;
  if (!startDate?.year || !startDate.month || !startDate.day) return true;
  return Date.UTC(startDate.year, startDate.month - 1, startDate.day) / DAY_MS > day + RELEASE_MARGIN_DAYS;
}

function* collect(episode: EpisodeInfo, known: Map<string, readonly (readonly AniListMedia[])[]>): Generator<CatalogRequest, CollectedCandidates, readonly (readonly AniListMedia[])[]> {
  const steps: CandidateSteps = candidateSteps(episode);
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
function* resolveFull(episode: EpisodeInfo): Run {
  const collected = yield* collect(episode, new Map());
  return toResult(gateByPlatformLink(episode, collected.candidates, resolveTarget(episode, collected.candidates)), collected, episode);
}

function* resolvePhone(phone: PhoneEpisode): Run {
  const known = new Map<string, readonly (readonly AniListMedia[])[]>();
  const episode = toEpisode(phone);
  let collected = yield* collect(episode, known);
  const series = seriesOf(phone, collected.media);
  if (series) {
    Object.assign(episode, series);
    collected = yield* collect(episode, known);
  }
  const { candidates } = collected;
  const result = gateByPlatformLink(episode, candidates, resolveTarget(episode, candidates));
  const first = result.ok && result.target.confidence === 'low' && !candidates.some(isLinked) ? collected.media.find((m) => m.id === result.target.mediaId) : undefined;
  if (first && phone.season !== null && phone.season > 1 && titleSeasonOf(first.titles, normalizeTitle(phone.series)) === 1) return yield* laterSeason(phone.season, first, episode, collected, known);
  const found = toResult(result, collected, episode);
  // Une série du même nom n'est pas le film
  const output = phone.film && !found.choices.some((choice) => choice.id === found.mediaId) ? { ...found, mediaId: null, progress: null } : found;
  if (phone.film && output.choices.length === 0) return yield* franchiseFilms(episode, output, known);
  // Série connue mais saison indécise : à la personne de choisir, sans fiche proposée
  if (output.status === 'not-found' && candidates.some((c) => ofSeries(c, episode.animeTitle))) return { ...output, status: 'low' };
  const doubt = result.ok && result.target.confidence === 'high' ? phoneDoubt(phone, candidates, result.target) : null;
  return doubt === null ? output : { ...output, status: 'low', reason: doubt };
}

/**
 * AniList ne traduit souvent que le titre de la première saison (« L'Attaque des Titans », puis « Attack on Titan Season 2 ») :
 * la saison demandée est cherchée sous les titres d'origine de cette fiche. Toujours à confirmer ; introuvable, la
 * première saison n'est pas proposée à sa place.
 */
function* laterSeason(season: number, first: AniListMedia, episode: EpisodeInfo, before: CollectedCandidates, known: Map<string, readonly (readonly AniListMedia[])[]>): Run {
  for (const title of originalTitles.get(first.id) ?? []) {
    const renamed = { ...episode, animeTitle: title };
    const collected = yield* collect(renamed, known);
    const result = resolveTarget(renamed, collected.candidates);
    const chosen = result.ok ? collected.candidates.find((c) => c.id === result.target.mediaId) : undefined;
    if (chosen && titleSeasonOf(chosen.titles, normalizeTitle(title)) === season) return { ...toResult(result, collected, renamed), status: 'low' };
  }
  return { ...toResult({ ok: false, reason: '' }, before, episode), status: 'low' };
}

/**
 * AniList ne traduit pas toujours le titre d'un film (« CHAINSAW MAN – LE FILM : L'ARC DE REZE ») : les films trouvés sous
 * le nom de la série, avant le tiret ou les deux-points, sont proposés. Aucun n'est prouvé.
 */
function* franchiseFilms(episode: EpisodeInfo, before: Result, known: Map<string, readonly (readonly AniListMedia[])[]>): Run {
  const name = episode.animeTitle.split(/\s+[–—-]\s+|\s*[:：]\s+/)[0]?.trim() ?? '';
  if (name === '' || name === episode.animeTitle) return before;
  const renamed = { ...episode, animeTitle: name };
  const { choices } = toResult({ ok: false, reason: '' }, yield* collect(renamed, known), renamed);
  return choices.length === 0 ? before : { ...before, status: 'low', choices };
}

/** Un film ne remplit qu'une œuvre d'un seul épisode (« Bubble » est une ONA sur AniList). */
const isWhole = (media: { format: string | null; episodes: number | null } | undefined): boolean => media?.format === 'MOVIE' || media?.episodes === 1;

function toEpisode({ platform, series, season, number, title, minutes, anime, film, year }: PhoneEpisode): EpisodeInfo {
  const signals = { ...(minutes === null ? {} : { episodeMinutes: minutes }), ...(film ? { format: 'movie' as const } : {}), ...(year ? { seasonYear: year } : {}) };
  return {
    platform,
    episodeId: '',
    seriesId: null,
    seriesSlug: null,
    animeTitle: series,
    seasonNumber: season,
    seasonTitle: null,
    seasonEpisodeNumber: number,
    displayedEpisodeNumber: number,
    episodeTitle: title,
    url: '',
    ...(platform === 'prime' ? { primeAnime: anime ? 'anime' : 'animation-exact-only' } : {}),
    ...(Object.keys(signals).length === 0 ? {} : { signals }),
  };
}

/**
 * Le téléphone ne voit pas l'identifiant de la série. Si toutes les fiches à ce titre mènent à une seule série de la
 * plateforme, c'est elle ; plusieurs séries homonymes : aucune.
 */
function seriesOf({ platform, series }: PhoneEpisode, media: readonly AniListMedia[]): Pick<EpisodeInfo, 'seriesId' | 'seriesSlug'> | null {
  const policy = policyOf(platform);
  if (policy.titleBound) return null;
  const urls = media.filter((m) => hasSeriesTitle(m.titles, series)).flatMap((m) => m.externalLinkUrls);
  const only = (read: (url: string) => string | null): string | null => {
    const found = new Set(urls.flatMap((url) => read(url) ?? []));
    return found.size === 1 ? ([...found][0] ?? null) : null;
  };
  const seriesId = only((url) => policy.seriesIdInLink(url));
  const seriesSlug = seriesId === null ? only((url) => policy.legacySlugInLink(url)) : null;
  return seriesId === null && seriesSlug === null ? null : { seriesId, seriesSlug };
}

/** Ce que l'extension prouve par la page, et que le téléphone doit prouver autrement. */
function phoneDoubt({ platform, series, season, number, minutes, anime, film }: PhoneEpisode, all: readonly MediaCandidate[], target: SyncTarget): string | null {
  const chosen = all.find((c) => c.id === target.mediaId);
  // Le film doit être le seul à ce titre
  if (film && (!isWhole(chosen) || all.some((c) => c !== chosen && isWhole(c) && c.titles.some((title) => compact(title) === compact(series))))) return 'phone.film';
  // Une fiche d'une tout autre durée (mini-épisodes) ne peut pas être celle qu'on regarde
  const candidates = all.filter((c) => c === chosen || sameDuration(minutes, c.duration ?? null));
  if (!film && season === null && (groupSeasons(seasonPool(candidates, series)).length > 1 || candidates.some((c) => c.id !== target.mediaId && couldHold(c, series, number)))) return 'phone.seasonUnknown';
  // Deux versions du même nom (« Ranma 1/2 » de 1989 et de 2024) : le lien d'AniList met la bonne en tête, sans le prouver
  if (!film && all.filter((c) => SERIES_FORMATS.has(c.format ?? '') && c.titles.some((title) => compact(title) === compact(series))).length > 1) return 'phone.sameTitle';
  // La plateforme donne la saison : un numéro au-delà de sa fiche ne se compte pas depuis le début de la série
  if (season !== null && target.reason === 'match.absoluteSplit') return 'phone.beyondSeason';
  const isGeneralist = platform !== 'crunchyroll' && platform !== 'adn' && !(platform === 'prime' && anime);
  const duration = chosen?.duration ?? null;
  if (!sameDuration(minutes, duration)) return 'phone.duration';
  return isGeneralist && (minutes === null || duration === null) ? 'phone.durationUnknown' : null;
}

const compact = (title: string): string => normalizeTitle(withoutYear(title)).replaceAll(' ', '');

const sameDuration = (minutes: number | null, duration: number | null): boolean =>
  minutes === null || duration === null || Math.abs(minutes - duration) <= duration * DURATION_TOLERANCE;

/** Autre œuvre au nom de la série où ce numéro existe aussi (« One Piece HEROINES », une saison à part sur Crunchyroll) */
function couldHold(candidate: MediaCandidate, series: string, number: number | null): boolean {
  if (candidate.format === 'MUSIC' || candidate.format === 'MOVIE') return false;
  const key = `${normalizeTitle(series)} `;
  return candidate.titles.some((title) => `${normalizeTitle(title)} `.startsWith(key)) && (candidate.episodes === null || number === null || candidate.episodes >= number);
}

const ofSeries = (candidate: MediaCandidate, series: string): boolean => isLinked(candidate) || hasSeriesTitle(candidate.titles, series);

/**
 * Fiches proposées : celle retenue, puis celles que la plateforme diffuse d'après AniList, puis les autres ; dans chaque
 * groupe, les saisons de la série dans l'ordre de diffusion d'abord. Seules celles où l'épisode existe.
 */
function toResult(result: ResolveResult, { candidates, media }: CollectedCandidates, { platform, animeTitle: series, seasonNumber, displayedEpisodeNumber: number, signals }: EpisodeInfo): Result {
  const target = result.ok ? result.target : null;
  const start = (m: AniListMedia): number => (m.startDate?.year ?? 9999) * 100 + (m.startDate?.month ?? 0);
  const own = new Set(candidates.filter((c) => ofSeries(c, series)).map((c) => c.id));
  const rank = (m: AniListMedia): number => (m.id === target?.mediaId ? 0 : own.has(m.id) ? (SERIES_FORMATS.has(m.format ?? '') ? 1 : 2) : 3);
  const { seriesIdInLink } = policyOf(platform);
  const elsewhere = (m: AniListMedia): number => (m.id === target?.mediaId || m.externalLinkUrls.some((url) => seriesIdInLink(url) !== null) ? 0 : 1);
  // Sans les mini-épisodes, que la plateforme ne compte pas dans la série
  const longest = signals?.episodeMinutes ?? Math.max(0, ...media.filter((m) => own.has(m.id) && m.format === 'TV').map((m) => m.duration ?? 0));
  const seasons = media.filter((m) => own.has(m.id) && SERIES_FORMATS.has(m.format ?? '') && (m.duration ?? longest) * 2 >= longest).sort((a, b) => start(a) - start(b));
  const groups = groupSeasons(seasons);
  /** Numéro dans une fiche quand la plateforme compte depuis la première de `parts` */
  const countedIn = (parts: readonly AniListMedia[], id: number): number | null => {
    const at = parts.findIndex((m) => m.id === id);
    const rest = (number ?? 0) - parts.slice(0, Math.max(0, at)).reduce((sum, m) => sum + (m.episodes ?? number ?? 0), 0);
    return at >= 0 && rest >= 1 && rest <= (parts[at]?.episodes ?? rest) ? rest : null;
  };
  // Saison en plusieurs fiches (« Part 2 ») : la plateforme continue souvent les numéros de la première
  const inSeason = (id: number): number | null => countedIn(groups.find((parts) => parts.some((m) => m.id === id)) ?? [], id);
  // La règle est sortie de la saison donnée par la plateforme : les fiches de cette saison d'abord
  const asked = target?.reason === 'match.beyondSeason' || target?.reason === 'match.absoluteSplit' ? (groups[(seasonNumber ?? 0) - 1] ?? []) : [];
  const outside = (m: AniListMedia): number => (asked.includes(m) && inSeason(m.id) !== null ? 0 : 1);
  // Numéro compté dans la saison, sinon depuis le début de la série
  const progressIn = ({ id, episodes }: AniListMedia): number | null => {
    if (id === target?.mediaId) return target.progress;
    if (number === null || !Number.isInteger(number)) return null;
    if (episodes === null || number <= episodes) return number;
    return seasonNumber === null ? (countedIn(seasons, id) ?? inSeason(id)) : (inSeason(id) ?? countedIn(seasons, id));
  };
  /** Suite d'une saison : son numéro à elle et celui compté depuis la première partie sont tous deux possibles */
  const numbersIn = (m: AniListMedia): number[] => {
    const progress = progressIn(m);
    const counted = m.id === target?.mediaId ? null : inSeason(m.id);
    return [...new Set([counted, progress].filter((value) => value !== null))];
  };
  const choices = media
    .filter((m) => m.format !== 'MUSIC' && (signals?.format !== 'movie' || isWhole(m)))
    .sort((a, b) => outside(a) - outside(b) || elsewhere(a) - elsewhere(b) || rank(a) - rank(b) || start(a) - start(b))
    .flatMap((m) => numbersIn(m).map((progress) => ({ id: m.id, title: m.displayTitle, format: m.format, episodes: m.episodes, year: m.year, progress, cover: m.coverUrl })))
    .slice(0, MAX_CHOICES);
  if (target) return { status: target.confidence, mediaId: target.mediaId, progress: target.progress, reason: target.reason, choices };
  return { status: !result.ok && result.ignored ? 'ignored' : 'not-found', mediaId: null, progress: null, reason: result.ok ? '' : result.reason, choices };
}

function advance(answer: readonly (readonly AniListMedia[])[]): string {
  if (!run) throw new Error('aucun épisode en cours');
  const step = run.next(answer);
  if (step.done) run = null;
  const output: Output = step.done ? { result: step.value } : step.value.kind === 'search' ? { search: step.value.queries } : { ids: step.value.ids };
  return JSON.stringify(output);
}

export function start(episode: string): string {
  const phone = JSON.parse(episode) as PhoneEpisode;
  today = phone.day;
  series = phone.series;
  originalTitles.clear();
  run = resolvePhone(phone);
  return advance([]);
}

export function startFull(episode: string): string {
  today = null;
  series = '';
  run = resolveFull(JSON.parse(episode) as EpisodeInfo);
  return advance([]);
}

/** Une liste de fiches par recherche, ou une seule pour des identifiants. */
export function next(answer: string): string {
  return advance((JSON.parse(answer) as Answer).map((list) => list.filter((raw) => today === null || !isFuture(raw, today))
    .map((raw) => {
      originalTitles.set(raw.id, [raw.title?.english, raw.title?.romaji].filter((title): title is string => !!title));
      return withPlatformTitle(parseMedia(raw));
    })));
}
