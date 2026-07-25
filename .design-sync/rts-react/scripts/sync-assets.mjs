// Copies the app's real CSS (SSOT: webapp/src/main/webapp/css) and the vendored
// Bootstrap 5.3.8 + Bootstrap Icons 1.11.3 (same versions head.jsp loads from CDN)
// into src/styles/. Runs on every build so the port never drifts from the repo CSS.
import { cpSync, mkdirSync, readdirSync, existsSync } from 'node:fs';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const pkgRoot = resolve(dirname(fileURLToPath(import.meta.url)), '..');
const rtsOut = join(pkgRoot, 'src/styles/rts');
const vendorOut = join(pkgRoot, 'src/styles/vendor');

// The app's CSS is the SSOT. Outside the repo (e.g. the distributable zip) fall
// back to the bundled snapshot so the package still builds standalone.
const repoCssPath = resolve(pkgRoot, '../../webapp/src/main/webapp/css');
const snapshotPath = join(pkgRoot, 'css-snapshot');
const repoCss = existsSync(repoCssPath) ? repoCssPath : snapshotPath;

if (!existsSync(repoCss)) {
  console.error(`css source not found — looked in:\n  ${repoCssPath}\n  ${snapshotPath}`);
  process.exit(1);
}
if (repoCss === snapshotPath) {
  console.error('! using bundled css-snapshot/ (repo webapp/ not found) — snapshot may lag the app');
}

mkdirSync(rtsOut, { recursive: true });
mkdirSync(vendorOut, { recursive: true });

let copied = 0;
for (const f of readdirSync(repoCss)) {
  if (!f.endsWith('.css')) continue;
  cpSync(join(repoCss, f), join(rtsOut, f));
  copied++;
}
console.log(`rts css: ${copied} files copied from ${repoCss}`);

const nm = join(pkgRoot, 'node_modules');
cpSync(join(nm, 'bootstrap/dist/css/bootstrap.min.css'), join(vendorOut, 'bootstrap.min.css'));
cpSync(join(nm, 'bootstrap-icons/font/bootstrap-icons.css'), join(vendorOut, 'bootstrap-icons.css'));
cpSync(join(nm, 'bootstrap-icons/font/fonts'), join(vendorOut, 'fonts'), { recursive: true });
console.log('vendor css: bootstrap.min.css + bootstrap-icons.css (+fonts) copied');
