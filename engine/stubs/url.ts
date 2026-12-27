/** QuickJS n'a pas `URL`. Le moteur ne lit que l'hôte, le chemin et les paramètres des liens d'AniList. */
class SimpleUrl {
  readonly hostname: string;
  readonly pathname: string;
  readonly searchParams: { get(name: string): string | null };

  constructor(url: string) {
    const parts = /^https?:\/\/(?:[^/?#@]*@)?([^/?#:]+)(?::\d+)?([^?#]*)(?:\?([^#]*))?/i.exec(url.trim());
    if (!parts?.[1]) throw new TypeError(`URL invalide : ${url}`);
    this.hostname = parts[1].toLowerCase();
    this.pathname = parts[2] || '/';
    const query = (parts[3] ?? '').split('&').map((pair) => pair.split('='));
    this.searchParams = {
      get: (name) => {
        const pair = query.find(([key]) => key === name);
        return pair ? decodeURIComponent((pair[1] ?? '').replace(/\+/g, ' ')) : null;
      },
    };
  }
}

Object.assign(globalThis, { URL: SimpleUrl });
