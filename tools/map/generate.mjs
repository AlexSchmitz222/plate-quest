// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Writes app/src/main/assets/basemap/style-<light|dark>-<language>.json from VersaTiles Style.
// Needs network (inlineSources resolves the TileJSON of tiles.versatiles.org). Run: npm install && npm run build
import { osm, inlineSources } from '@versatiles/style';
import { mkdirSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const out = join(dirname(fileURLToPath(import.meta.url)), '../../app/src/main/assets/basemap');
mkdirSync(out, { recursive: true });

// A muted palette keeps the district shapes and circles of the app readable on top of the map.
const themes = { light: 'muted', dark: 'muted-dark' };
const languages = ['en', 'de'];

// Roads are only there to orient oneself, so they are drawn at a fraction of their opacity.
const STREET_OPACITY = 0.4;
function dimStreets(style) {
  for (const layer of style.layers) {
    if (layer['source-layer'] !== 'streets' && layer['source-layer'] !== 'street_polygons') continue;
    const [kind, key] = layer.type === 'line' ? ['paint', 'line-opacity'] : layer.type === 'fill' ? ['paint', 'fill-opacity'] : [null, null];
    if (!kind) continue;
    layer.paint ??= {};
    const current = layer.paint[key] ?? 1;
    layer.paint[key] = ['*', STREET_OPACITY, current];
  }
}

for (const [mode, theme] of Object.entries(themes)) {
  for (const language of languages) {
    const style = osm({ theme, text: { language } });
    const resolved = await inlineSources(style);
    dimStreets(resolved);
    // The tile schema listing is only metadata and makes up most of the file.
    for (const source of Object.values(resolved.sources)) delete source.vector_layers;
    const file = join(out, `style-${mode}-${language}.json`);
    writeFileSync(file, JSON.stringify(resolved));
    console.log(file);
  }
}
