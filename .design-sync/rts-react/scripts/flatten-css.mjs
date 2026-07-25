// Flattens src/styles/index.css (an @import hub) into dist/styles.css — a single
// compiled stylesheet the design-sync converter can append to _ds_bundle.css.
// Font url()s are rewritten to ./fonts/<basename> and the font files copied to
// dist/fonts/ so the converter's @font-face extraction resolves them.
import { readFileSync, writeFileSync, mkdirSync, cpSync, existsSync } from 'node:fs';
import { dirname, join, resolve, basename } from 'node:path';
import { fileURLToPath } from 'node:url';

const pkgRoot = resolve(dirname(fileURLToPath(import.meta.url)), '..');
const entry = join(pkgRoot, 'src/styles/index.css');
const outDir = join(pkgRoot, 'dist');
const fontsOut = join(outDir, 'fonts');
mkdirSync(fontsOut, { recursive: true });

const seen = new Set();
let fontsCopied = 0;

function inline(file) {
  const real = resolve(file);
  if (seen.has(real)) return '';
  seen.add(real);
  const dir = dirname(real);
  let css = readFileSync(real, 'utf8');

  // Rewrite url() references to local font files → ./fonts/<basename>, copying the file.
  css = css.replace(/url\(\s*['"]?([^'")]+?\.(?:woff2?|ttf|otf))(\?[^'")]*)?['"]?\s*\)/gi, (m, p) => {
    if (/^(https?:|data:)/i.test(p)) return m;
    const src = resolve(dir, p);
    if (!existsSync(src)) {
      console.error(`! font not found: ${p} (from ${basename(real)})`);
      return m;
    }
    const name = basename(src);
    cpSync(src, join(fontsOut, name));
    fontsCopied++;
    // Unquoted on purpose: the converter's dead-@font-face check mishandles the
    // quoted ./fonts/ form (optional-quote backtracking) and drops the block.
    return `url(./fonts/${name})`;
  });

  // Recursively inline relative @imports.
  css = css.replace(/@import\s+(?:url\()?['"]([^'"]+)['"]\)?\s*;/g, (m, p) => {
    if (/^https?:/i.test(p)) return m;
    const target = resolve(dir, p);
    if (!existsSync(target)) {
      console.error(`! @import not found: ${p} (from ${basename(real)})`);
      return `/* missing import: ${p} */`;
    }
    return `\n/* ── inlined: ${p} ── */\n` + inline(target);
  });

  return css;
}

const flat = inline(entry);
writeFileSync(join(outDir, 'styles.css'), flat);
console.log(`dist/styles.css: ${(flat.length / 1024).toFixed(0)} KB flattened from ${seen.size} files; ${fontsCopied} font copies`);
