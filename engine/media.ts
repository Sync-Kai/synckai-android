import type { AniListMedia } from '@synckai/background/anilist/media';

interface FuzzyDate {
  year: number | null;
  month: number | null;
  day: number | null;
}

/** Fiche telle qu'AniList la renvoie pour les champs demandés par l'application (AniListCatalog.kt). */
export interface RawMedia {
  id: number;
  format?: string | null;
  episodes?: number | null;
  startDate?: FuzzyDate | null;
  seasonYear?: number | null;
  title?: { romaji?: string | null; english?: string | null; native?: string | null } | null;
  synonyms?: (string | null)[] | null;
  externalLinks?: ({ url?: string | null } | null)[] | null;
  relations?: { edges?: ({ relationType?: string | null; node?: { id: number; type?: string | null; format?: string | null } | null } | null)[] | null } | null;
  duration?: number | null;
  countryOfOrigin?: string | null;
  status?: string | null;
  coverImage?: { medium?: string | null } | null;
  endDate?: FuzzyDate | null;
}

/** Même fiche normalisée que `parseMedia` de l'extension (background/anilist/media.ts), qui n'est pas exportée. */
export function parseMedia(raw: RawMedia): AniListMedia {
  const { romaji = null, english = null, native = null } = raw.title ?? {};
  return {
    id: raw.id,
    idMal: null,
    format: raw.format ?? null,
    episodes: raw.episodes ?? null,
    startDate: raw.startDate ?? null,
    displayTitle: romaji ?? english ?? native ?? `#${raw.id}`,
    titles: [...new Set([romaji, english, native, ...(raw.synonyms ?? [])].filter((title): title is string => !!title))],
    year: raw.seasonYear ?? raw.startDate?.year ?? null,
    coverUrl: raw.coverImage?.medium?.startsWith('https://') ? raw.coverImage.medium : null,
    externalLinkUrls: (raw.externalLinks ?? []).flatMap((link) => link?.url ?? []),
    relations: (raw.relations?.edges ?? []).flatMap((edge) =>
      edge?.node ? [{ relationType: edge.relationType ?? null, id: edge.node.id, type: edge.node.type ?? null, format: edge.node.format ?? null }] : [],
    ),
    duration: raw.duration ?? null,
    countryOfOrigin: raw.countryOfOrigin ?? null,
    status: raw.status ?? null,
    endDate: raw.endDate ?? null,
  };
}
