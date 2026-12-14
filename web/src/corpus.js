// The exported row order matches the Android app's ord and section order.
export async function fetchJson(url) {
  const response = await fetch(url);
  if (!response.ok) throw new Error('The Gurbani data could not be loaded.');
  return response.json();
}

const equivalent = {
  ਆ: 'ਅ', ਐ: 'ਅ', ਔ: 'ਅ', ਇ: 'ੲ', ਈ: 'ੲ', ਏ: 'ੲ', ਉ: 'ੳ', ਊ: 'ੳ', ਓ: 'ੳ',
  ਸ਼: 'ਸ', ਖ਼: 'ਖ', ਗ਼: 'ਗ', ਜ਼: 'ਜ', ਫ਼: 'ਫ', ਲ਼: 'ਲ',
};
const latin = {
  a: 'ਅ', b: 'ਬਭ', c: 'ਚਛ', d: 'ਡਢਦਧ', e: 'ੲ', f: 'ਫ', g: 'ਗਘ', h: 'ਹ',
  i: 'ੲ', j: 'ਜਝ', k: 'ਕਖ', l: 'ਲ', m: 'ਮ', n: 'ਨਣਙਞ', o: 'ੳ', p: 'ਪਫ',
  q: 'ਕ', r: 'ਰੜ', s: 'ਸ', t: 'ਟਠਤਥ', u: 'ੳ', v: 'ਵ', w: 'ਵ', y: 'ਯ', z: 'ਜ',
};

export function queryPattern(query) {
  const gurmukhi = Array.from(query, letter => equivalent[letter] ?? letter)
    .filter(letter => /[ਅ-ਹੜ-ਫ਼ੲ-ੴ]/u.test(letter)).join('');
  if (gurmukhi) return new RegExp(gurmukhi, 'u');
  const letters = query.toLowerCase().normalize('NFD').match(/[a-z]/g);
  if (!letters || letters.some(letter => !latin[letter])) return null;
  return new RegExp(letters.map(letter => `[${latin[letter]}]`).join(''), 'u');
}

export function asAng(query) {
  const normalized = query.trim().replace(/[੦-੯]/gu, digit => digit.codePointAt(0) - 0xA66);
  return /^\d+$/.test(normalized) ? Number(normalized) : null;
}

export function plain(text) {
  return text.replace(/[;,.](?= |$)/g, '');
}

export function lineView([id, text, translit, shabad, , page, number]) {
  return { id, text, translit, shabad, page, number };
}

export function rankLines(rows, pattern, limit) {
  const starts = [];
  const contains = [];
  for (const row of rows) {
    const letters = row[4];
    if (!pattern.test(letters)) continue;
    if (letters.replace(/^ੴ+/u, '').search(pattern) === 0) {
      starts.push(row);
      if (starts.length === limit) break;
    } else if (contains.length < limit) {
      contains.push(row);
    }
  }
  return starts.concat(contains).slice(0, limit);
}

export function ashtpadis(lines) {
  const starts = lines.flatMap((line, index) => plain(line.text).trim() === 'ਸਲੋਕੁ ॥' ? [index] : []);
  const boundaries = [0, ...starts.slice(1)];
  return boundaries.map((start, index) => lines.slice(start, boundaries[index + 1]));
}
