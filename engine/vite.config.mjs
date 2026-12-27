import { execSync } from 'node:child_process';
import { createRequire } from 'node:module';
import { resolve } from 'node:path';

// Construit core/src/main/resources/engine.js à partir du code de l'extension (README de ce dossier).
const here = import.meta.dirname;
const synckai = resolve(process.env.SYNCKAI ?? resolve(here, '../../SyncKai'));
const { defineConfig } = await import(createRequire(`${synckai}/`).resolve('vite'));
const commit = execSync('git rev-parse --short HEAD', { cwd: synckai }).toString().trim();

/** Modules du navigateur, inutiles au moteur : textes traduits, journal, réseau. */
const STUBS = [
  [/(^|\/)i18n$/, 'i18n'],
  [/browser\/logger$/, 'logger'],
  [/anilist\/catalog$/, 'catalog'],
];

export default defineConfig({
  root: here,
  define: { __SYNCKAI_DEBUG__: 'false' },
  resolve: { alias: [{ find: /^@synckai/, replacement: `${synckai}/src` }] },
  plugins: [
    {
      name: 'stubs',
      enforce: 'pre',
      resolveId: (id) => {
        const stub = STUBS.find(([pattern]) => pattern.test(id));
        return stub ? `${here}/stubs/${stub[1]}.ts` : undefined;
      },
    },
  ],
  build: {
    lib: { entry: 'entry.ts', formats: ['iife'], name: 'engine', fileName: () => 'engine.js' },
    rollupOptions: { output: { banner: `// Généré par engine/, depuis l'extension SyncKai ${commit}. Ne pas modifier.` } },
    outDir: `${here}/../core/src/main/resources`,
    emptyOutDir: false,
    minify: false,
  },
});
