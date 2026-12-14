import { asAng, fetchJson, lineView, queryPattern, rankLines } from './corpus.js';

let catalogRequest;
const sources = new Map();
const banis = new Map();

function catalog() {
  catalogRequest ??= fetchJson('./data/catalog.json').catch(error => {
    catalogRequest = undefined;
    throw error;
  });
  return catalogRequest;
}

function readFile(cache, id, type) {
  if (!cache.has(id)) {
    cache.set(id, fetchJson(`./data/${type}-${id}.json`).catch(error => {
      cache.delete(id);
      throw error;
    }));
  }
  return cache.get(id);
}

async function find(collection, query, filter) {
  const ang = asAng(query);
  const pattern = queryPattern(query);
  const results = [];
  if (ang === null && !pattern) return results;
  for (const source of collection) {
    if (filter && filter !== source.id) continue;
    if (ang !== null && (!['SGGS', 'SDGR'].includes(source.id) || ang < 1 || ang > source.maxAng)) continue;
    const rows = await readFile(sources, source.id, 'source');
    const hits = ang === null ? rankLines(rows, pattern, 100 - results.length) : rows.filter(row => row[5] === ang).slice(0, 1);
    results.push(...hits.map(row => ({ ...lineView(row), source: source.id, ang: ang !== null })));
    if (results.length >= 100) break;
  }
  return results;
}

async function run(operation, params) {
  const { sources: collection, banis: library } = await catalog();
  if (operation === 'search') return find(collection, params.query, params.filter);
  if (operation === 'bani') {
    if (!library.some(item => item.id === params.id)) return [];
    return (await readFile(banis, params.id, 'bani')).map(lineView);
  }
  if (!collection.some(source => source.id === params.source)) return [];
  const rows = await readFile(sources, params.source, 'source');
  if (operation === 'ang') return rows.filter(row => row[5] === params.ang).map(lineView);
  if (operation === 'shabad') return rows.filter(row => row[3] === params.shabad).map(lineView);
  return [];
}

self.addEventListener('message', async ({ data }) => {
  const { request, operation, params } = data;
  try {
    self.postMessage({ request, result: await run(operation, params) });
  } catch (error) {
    self.postMessage({ request, error: error.message });
  }
});
