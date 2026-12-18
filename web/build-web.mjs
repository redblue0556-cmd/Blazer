import fs from 'node:fs';
import path from 'node:path';
import crypto from 'node:crypto';

const root = process.cwd();
const sourceHtmlPath = path.join(root, 'app', 'src', 'main', 'assets', 'Block_Blazer_2D_v7.html');
const outDir = path.join(root, 'dist-web');
const iconsOutDir = path.join(outDir, 'icons');

if (!fs.existsSync(sourceHtmlPath)) {
  console.error(`Source HTML not found: ${sourceHtmlPath}`);
  process.exit(1);
}

fs.rmSync(outDir, { recursive: true, force: true });
fs.mkdirSync(iconsOutDir, { recursive: true });

let html = fs.readFileSync(sourceHtmlPath, 'utf8');
const desktopCss = fs.readFileSync(path.join(root, 'web', 'desktop-responsive.css'), 'utf8');
const manifestRaw = fs.readFileSync(path.join(root, 'web', 'manifest.webmanifest'), 'utf8');
const swRaw = fs.readFileSync(path.join(root, 'web', 'sw.js'), 'utf8');

// Validate manifest JSON before copying
JSON.parse(manifestRaw);

const headInjection = [
  '<link rel="manifest" href="./manifest.webmanifest">',
  '<link rel="icon" type="image/png" sizes="192x192" href="./icons/icon-192.png">',
  '<link rel="apple-touch-icon" href="./icons/icon-192.png">',
  `<style id="desktop-responsive">\n${desktopCss}\n</style>`
].join('\n');

const bodyInjection = `<script>
(function(){
  if ('serviceWorker' in navigator && /^https?:/.test(location.protocol)) {
    window.addEventListener('load', function() {
      navigator.serviceWorker.register('./sw.js', { scope: './' }).catch(function(){});
    });
  }
  window.addEventListener('keydown', function(e) {
    if (e.key !== 'Escape') return;
    var shr = document.querySelector('#shr');
    if (shr && shr.classList.contains('show')) { shr.classList.remove('show'); return; }
    var ch = document.querySelector('#ch');
    if (ch && ch.classList.contains('show')) { if (typeof chQuit === 'function') chQuit(); return; }
    var pauseEl = document.querySelector('#pause');
    if (pauseEl && pauseEl.classList.contains('show')) { if (typeof resume === 'function') resume(); return; }
    var ovs = document.querySelectorAll('.ov.dim.show');
    if (ovs.length > 0) { if (typeof hideAll === 'function') hideAll(); return; }
    if (typeof G !== 'undefined' && G && !G.over && !G.paused && G.mode !== 'duel' && typeof pause === 'function') {
      pause();
    }
  });
})();
</script>`;

if (!html.includes('</head>') || !html.includes('</body>')) {
  console.error('Invalid HTML structure: missing </head> or </body>');
  process.exit(1);
}

html = html.replace('</head>', `${headInjection}\n</head>`);
html = html.replace('</body>', `${bodyInjection}\n</body>`);

const buildHash = crypto.createHash('sha256').update(html).digest('hex').slice(0, 10);
const stampedSw = swRaw.replace('__CACHE_VERSION__', buildHash);

fs.writeFileSync(path.join(outDir, 'index.html'), html, 'utf8');
fs.writeFileSync(path.join(outDir, 'manifest.webmanifest'), manifestRaw, 'utf8');
fs.writeFileSync(path.join(outDir, 'sw.js'), stampedSw, 'utf8');
fs.writeFileSync(path.join(outDir, '.nojekyll'), '', 'utf8');

for (const iconFile of ['icon-192.png', 'icon-512.png']) {
  const srcIcon = path.join(root, 'web', 'icons', iconFile);
  if (!fs.existsSync(srcIcon)) {
    console.error(`Missing PWA icon: ${srcIcon}`);
    process.exit(1);
  }
  fs.copyFileSync(srcIcon, path.join(iconsOutDir, iconFile));
}

console.log(`Built dist-web/ successfully (cache=${buildHash}, html=${(html.length / 1024 / 1024).toFixed(2)} MB)`);
