#!/usr/bin/env node
// check-i18n.mjs — S-G.1 (paridad i18n ×3 + claves usadas vs definidas).
//
// Sin dependencias externas. Dos chequeos:
//
//   (a) Paridad ×3 por namespace: toda clave hoja presente en es/en/fr debe
//       existir en los otros dos locales. Recorre src/i18n/locales/<lng>/*.json.
//
//   (b) Claves usadas vs definidas: greppea los usos `t('key')` / `useTranslation('ns')`
//       en src/**/*.{ts,tsx} y reporta claves usadas que no existen en el bundle
//       `es` de su namespace (es es el locale default/fallback del proyecto).
//       Las claves con interpolación dinámica (`` t(`enum.category.${slug}`) ``)
//       se validan por PREFIJO (el segmento estático antes de `${`) contra el
//       árbol de objetos — no se puede resolver el sufijo en static analysis.
//
// Uso:
//   node scripts/check-i18n.mjs
//
// Exit code 1 si hay al menos un gap (de (a) o (b)); 0 si todo OK.

import { readFileSync, readdirSync, statSync } from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const FRONTEND_ROOT = path.resolve(__dirname, '..');
const LOCALES_DIR = path.join(FRONTEND_ROOT, 'src', 'i18n', 'locales');
const SRC_DIR = path.join(FRONTEND_ROOT, 'src');
const LANGUAGES = ['es', 'en', 'fr'];
const DEFAULT_NS = 'common';

// i18next plural CLDR suffixes — a base key like "counter.filtered" is
// satisfied if the bundle instead defines "counter.filtered_one"/"_other"/etc.
const PLURAL_SUFFIXES = ['_zero', '_one', '_two', '_few', '_many', '_other'];

/** Recursively flattens a JSON object into a Set of dot-separated leaf paths. */
function flattenLeaves(obj, prefix, out) {
  for (const [key, value] of Object.entries(obj)) {
    const fullKey = prefix ? `${prefix}.${key}` : key;
    if (value !== null && typeof value === 'object' && !Array.isArray(value)) {
      flattenLeaves(value, fullKey, out);
    } else {
      out.add(fullKey);
    }
  }
  return out;
}

/** Collects every path that resolves to an object (i.e. a valid prefix for a dynamic key). */
function collectObjectPaths(obj, prefix, out) {
  for (const [key, value] of Object.entries(obj)) {
    const fullKey = prefix ? `${prefix}.${key}` : key;
    if (value !== null && typeof value === 'object' && !Array.isArray(value)) {
      out.add(fullKey);
      collectObjectPaths(value, fullKey, out);
    }
  }
  return out;
}

function listNamespaces(lng) {
  const dir = path.join(LOCALES_DIR, lng);
  return readdirSync(dir)
    .filter((f) => f.endsWith('.json'))
    .map((f) => f.replace(/\.json$/, ''))
    .sort();
}

function loadNamespaceJson(lng, ns) {
  const file = path.join(LOCALES_DIR, lng, `${ns}.json`);
  return JSON.parse(readFileSync(file, 'utf-8'));
}

function walkFiles(dir, exts, out) {
  for (const entry of readdirSync(dir)) {
    const full = path.join(dir, entry);
    const st = statSync(full);
    if (st.isDirectory()) {
      walkFiles(full, exts, out);
    } else if (exts.some((ext) => entry.endsWith(ext))) {
      out.push(full);
    }
  }
  return out;
}

// ---------------------------------------------------------------------------
// (a) Paridad ×3 por namespace
// ---------------------------------------------------------------------------

function checkParity() {
  const namespacesByLang = {};
  for (const lng of LANGUAGES) {
    namespacesByLang[lng] = new Set(listNamespaces(lng));
  }

  const allNamespaces = new Set([
    ...namespacesByLang.es,
    ...namespacesByLang.en,
    ...namespacesByLang.fr,
  ]);

  /** @type {{ ns: string, missingIn: string, key: string }[]} */
  const gaps = [];
  const missingFiles = [];

  for (const ns of [...allNamespaces].sort()) {
    for (const lng of LANGUAGES) {
      if (!namespacesByLang[lng].has(ns)) {
        missingFiles.push(`${lng}/${ns}.json`);
      }
    }

    const leavesByLang = {};
    for (const lng of LANGUAGES) {
      if (namespacesByLang[lng].has(ns)) {
        leavesByLang[lng] = flattenLeaves(loadNamespaceJson(lng, ns), '', new Set());
      } else {
        leavesByLang[lng] = new Set();
      }
    }

    const allKeys = new Set([...leavesByLang.es, ...leavesByLang.en, ...leavesByLang.fr]);
    for (const key of [...allKeys].sort()) {
      for (const lng of LANGUAGES) {
        if (namespacesByLang[lng].has(ns) && !leavesByLang[lng].has(key)) {
          gaps.push({ ns, missingIn: lng, key });
        }
      }
    }
  }

  return { gaps, missingFiles };
}

// ---------------------------------------------------------------------------
// (b) Claves usadas en el código vs definidas en es/<ns>.json
// ---------------------------------------------------------------------------

// const { t } = useTranslation('ns');            -> alias "t", ns "ns"
// const { t: tFoo } = useTranslation('ns');       -> alias "tFoo", ns "ns"
// const { t } = useTranslation();                -> alias "t", ns DEFAULT_NS
const USE_TRANSLATION_RE =
  /const\s*\{\s*t(?:\s*:\s*(\w+))?[^}]*\}\s*=\s*useTranslation\(\s*(?:['"]([\w-]+)['"])?\s*\)/g;

function extractAliasMap(fileText) {
  const aliasToNs = new Map();
  for (const match of fileText.matchAll(USE_TRANSLATION_RE)) {
    const alias = match[1] ?? 't';
    const ns = match[2] ?? DEFAULT_NS;
    aliasToNs.set(alias, ns);
  }
  return aliasToNs;
}

/**
 * Finds every `alias('key' | "key" | `key`)` call for aliases known in this file.
 * Returns { key, isDynamic, alias } — isDynamic true when the literal contains `${`.
 */
function extractCalls(fileText, aliases) {
  if (aliases.length === 0) {
    return [];
  }
  const aliasPattern = aliases.map((a) => a.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')).join('|');
  // Matches: aliasName( followed by a quoted string (single, double or backtick) as first arg.
  const callRe = new RegExp(
    `(?:^|[^\\w.])(${aliasPattern})\\(\\s*` +
      "(`(?:\\\\.|[^`\\\\])*`|'(?:\\\\.|[^'\\\\])*'|\"(?:\\\\.|[^\"\\\\])*\")",
    'g',
  );
  const calls = [];
  for (const match of fileText.matchAll(callRe)) {
    const alias = match[1];
    const rawLiteral = match[2];
    const quote = rawLiteral[0];
    const inner = rawLiteral.slice(1, -1);
    const isDynamic = quote === '`' && inner.includes('${');
    const key = isDynamic ? inner.split('${')[0].replace(/\.$/, '') : inner;
    if (key.length === 0) {
      continue;
    }
    calls.push({ alias, key, isDynamic });
  }
  return calls;
}

function checkUsages() {
  const files = walkFiles(SRC_DIR, ['.ts', '.tsx'], []).filter((f) => {
    const rel = path.relative(SRC_DIR, f);
    if (rel.startsWith('i18n' + path.sep)) return false; // bootstrap module itself
    if (rel.startsWith('test' + path.sep)) return false; // test harness/mocks
    if (/\.test\.tsx?$/.test(rel) || /\.integration\.test\.tsx?$/.test(rel)) return false;
    return true;
  });

  // Preload es leaves + object-path prefixes per namespace (lazy cache).
  const esLeavesCache = new Map();
  const esPrefixesCache = new Map();
  const esNamespaces = new Set(listNamespaces('es'));

  function esLeavesFor(ns) {
    if (!esLeavesCache.has(ns)) {
      esLeavesCache.set(
        ns,
        esNamespaces.has(ns) ? flattenLeaves(loadNamespaceJson('es', ns), '', new Set()) : new Set(),
      );
    }
    return esLeavesCache.get(ns);
  }

  function esPrefixesFor(ns) {
    if (!esPrefixesCache.has(ns)) {
      esPrefixesCache.set(
        ns,
        esNamespaces.has(ns)
          ? collectObjectPaths(loadNamespaceJson('es', ns), '', new Set())
          : new Set(),
      );
    }
    return esPrefixesCache.get(ns);
  }

  function keyExists(ns, key) {
    const leaves = esLeavesFor(ns);
    if (leaves.has(key)) return true;
    if (PLURAL_SUFFIXES.some((suffix) => leaves.has(`${key}${suffix}`))) return true;
    // `t('objectKey', { returnObjects: true })` targets an object node, not a leaf.
    return esPrefixesFor(ns).has(key);
  }

  function prefixExists(ns, prefix) {
    if (prefix === '') return true; // fully dynamic key, e.g. t(`${x}`) — cannot validate
    return esPrefixesFor(ns).has(prefix) || esLeavesFor(ns).has(prefix);
  }

  /** @type {{ file: string, ns: string, key: string }[]} */
  const missingUsages = [];
  /** @type {{ file: string, ns: string, prefix: string }[]} */
  const unresolvedDynamicPrefixes = [];

  for (const file of files) {
    const text = readFileSync(file, 'utf-8');
    if (!text.includes('useTranslation')) continue;

    const aliasToNs = extractAliasMap(text);
    if (aliasToNs.size === 0) continue;

    const rel = path.relative(FRONTEND_ROOT, file);
    const calls = extractCalls(text, [...aliasToNs.keys()]);

    for (const { alias, key, isDynamic } of calls) {
      const ns = aliasToNs.get(alias);
      if (!ns) continue;

      if (isDynamic) {
        if (!prefixExists(ns, key)) {
          unresolvedDynamicPrefixes.push({ file: rel, ns, prefix: key });
        }
        continue;
      }

      if (!keyExists(ns, key)) {
        missingUsages.push({ file: rel, ns, key });
      }
    }
  }

  return { missingUsages, unresolvedDynamicPrefixes };
}

// ---------------------------------------------------------------------------
// Report
// ---------------------------------------------------------------------------

function main() {
  const { gaps, missingFiles } = checkParity();
  const { missingUsages, unresolvedDynamicPrefixes } = checkUsages();

  let hasGaps = false;

  console.log('=== (a) Paridad i18n ×3 (es/en/fr) por namespace ===\n');

  if (missingFiles.length > 0) {
    hasGaps = true;
    console.log('Archivos de namespace faltantes:');
    for (const f of missingFiles) {
      console.log(`  - ${f}`);
    }
    console.log('');
  }

  if (gaps.length > 0) {
    hasGaps = true;
    const byNs = new Map();
    for (const gap of gaps) {
      if (!byNs.has(gap.ns)) byNs.set(gap.ns, []);
      byNs.get(gap.ns).push(gap);
    }
    for (const [ns, nsGaps] of [...byNs.entries()].sort()) {
      console.log(`[${ns}]`);
      for (const gap of nsGaps) {
        console.log(`  falta en ${gap.missingIn}: ${gap.key}`);
      }
    }
  } else {
    console.log('OK — sin gaps de paridad ×3.');
  }

  console.log('\n=== (b) Claves usadas en código vs definidas en es/<ns>.json ===\n');

  if (missingUsages.length > 0) {
    hasGaps = true;
    for (const usage of missingUsages) {
      console.log(`  ${usage.file} — t('${usage.key}') no existe en es/${usage.ns}.json`);
    }
  } else {
    console.log('OK — todas las claves estáticas usadas existen en es.');
  }

  if (unresolvedDynamicPrefixes.length > 0) {
    hasGaps = true;
    console.log('\nPrefijos dinámicos sin objeto correspondiente en es/<ns>.json:');
    for (const u of unresolvedDynamicPrefixes) {
      console.log(`  ${u.file} — t(\`${u.prefix}.\${...}\`) — prefijo "${u.prefix}" no existe en es/${u.ns}.json`);
    }
  }

  console.log('');
  console.log(hasGaps ? 'RESULTADO: hay gaps — ver arriba.' : 'RESULTADO: todo OK.');

  process.exit(hasGaps ? 1 : 0);
}

main();
