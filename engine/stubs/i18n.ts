/** Le moteur rend la clé de la raison ; l'application a ses propres textes. */
export const t = (key: string): string => key;
export const formatList = (items: readonly string[]): string => items.join(', ');
