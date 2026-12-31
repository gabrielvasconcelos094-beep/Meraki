// Tudo aqui é só desta pasta. Os outros sites da conta dividem o mesmo armazenamento:
// nunca apagar um cache que não comece com PREFIXO.
const PREFIXO = 'meraki-app-';
const TIPO = new URL(self.location.href).searchParams.get('tipo') === 'js' ? 'js' : 'wasmJs';
const CACHE = PREFIXO + '80ede711760d' + '-' + TIPO;
const ARQUIVOS = ["./", "icone-180.png", "icone-192.png", "icone-512.png", "letras/figtree_400.ttf", "letras/figtree_500.ttf", "letras/figtree_600.ttf", "letras/figtree_700.ttf", "letras/fraunces_500.ttf", "letras/fraunces_600.ttf", "letras/jersey15.ttf", "letras/reserva/notocoloremoji/v39/Yq6P-KqIXTD0t4D9z1ESnKM3-HpFabsE4tq3luCC7p-aXxcn.0.woff2", "letras/reserva/notocoloremoji/v39/Yq6P-KqIXTD0t4D9z1ESnKM3-HpFabsE4tq3luCC7p-aXxcn.1.woff2", "letras/reserva/notocoloremoji/v39/Yq6P-KqIXTD0t4D9z1ESnKM3-HpFabsE4tq3luCC7p-aXxcn.2.woff2", "letras/reserva/notocoloremoji/v39/Yq6P-KqIXTD0t4D9z1ESnKM3-HpFabsE4tq3luCC7p-aXxcn.3.woff2", "letras/reserva/notocoloremoji/v39/Yq6P-KqIXTD0t4D9z1ESnKM3-HpFabsE4tq3luCC7p-aXxcn.4.woff2", "letras/reserva/notocoloremoji/v39/Yq6P-KqIXTD0t4D9z1ESnKM3-HpFabsE4tq3luCC7p-aXxcn.5.woff2", "letras/reserva/notocoloremoji/v39/Yq6P-KqIXTD0t4D9z1ESnKM3-HpFabsE4tq3luCC7p-aXxcn.6.woff2", "letras/reserva/notocoloremoji/v39/Yq6P-KqIXTD0t4D9z1ESnKM3-HpFabsE4tq3luCC7p-aXxcn.7.woff2", "letras/reserva/notocoloremoji/v39/Yq6P-KqIXTD0t4D9z1ESnKM3-HpFabsE4tq3luCC7p-aXxcn.8.woff2", "letras/reserva/notocoloremoji/v39/Yq6P-KqIXTD0t4D9z1ESnKM3-HpFabsE4tq3luCC7p-aXxcn.9.woff2", "letras/reserva/notosansmath/v18/7Aump_cpkSecTWaHRlH2hyV5UEkB81w.woff2", "letras/reserva/notosansmath/v18/7Aump_cpkSecTWaHRlH2hyV5UEkF81wI8A.woff2", "letras/reserva/notosansmath/v18/7Aump_cpkSecTWaHRlH2hyV5UEl981wI8A.woff2", "letras/reserva/notosanssymbols/v47/rP2up3q65FkAtHfwd-eIS2brbDN6gxP34F9jRRCe4W3gfQ8QA_9Edkw.woff2", "letras/reserva/notosanssymbols/v47/rP2up3q65FkAtHfwd-eIS2brbDN6gxP34F9jRRCe4W3gfQ8QY_9Edkw.woff2", "letras/reserva/notosanssymbols/v47/rP2up3q65FkAtHfwd-eIS2brbDN6gxP34F9jRRCe4W3gfQ8Qbf9E.woff2", "letras/reserva/notosanssymbols2/v25/I_uyMoGduATTei9eI8daxVHDyfisHr71-gTBWXPM4Q.woff2", "letras/reserva/notosanssymbols2/v25/I_uyMoGduATTei9eI8daxVHDyfisHr71-jrBWXPM4Q.woff2", "letras/reserva/notosanssymbols2/v25/I_uyMoGduATTei9eI8daxVHDyfisHr71-pTgfA.woff2", "letras/reserva/notosanssymbols2/v25/I_uyMoGduATTei9eI8daxVHDyfisHr71-prgfE71.woff2", "letras/reserva/notosanssymbols2/v25/I_uyMoGduATTei9eI8daxVHDyfisHr71-ujgfE71.woff2", "letras/reserva/notosanssymbols2/v25/I_uyMoGduATTei9eI8daxVHDyfisHr71-vrgfE71.woff2", "manifest.webmanifest"].concat(TIPO === 'js' ? ["js/6c56c39d16176f79727d.wasm", "js/app.js"] : ["wasmJs/6c56c39d16176f79727d.wasm", "wasmJs/app.js", "wasmJs/c2c08938af173396d12f.wasm"]);
const MEUS = new Set(ARQUIVOS.map((u) => new URL(u, self.registration.scope).href));

self.addEventListener('install', (e) => {
  // 'reload' fura o cache do navegador, para não guardar arquivo da versão anterior.
  // Sem skipWaiting: a versão nova só entra quando a antiga estiver fechada, e os arquivos nunca se misturam.
  e.waitUntil(caches.open(CACHE).then((c) => c.addAll(ARQUIVOS.map((u) => new Request(u, { cache: 'reload' })))));
});
self.addEventListener('activate', (e) => {
  e.waitUntil(caches.keys().then((ks) => Promise.all(ks.filter((k) => k.startsWith(PREFIXO) && k !== CACHE).map((k) => caches.delete(k)))));
});
self.addEventListener('fetch', (e) => {
  if (e.request.method !== 'GET') return;
  const url = new URL(e.request.url); url.search = ''; url.hash = '';
  const alvo = url.href.replace(/\/index\.html$/, '/');
  if (!MEUS.has(alvo)) return; // o que não é deste app (outras pastas) segue direto para a rede
  e.respondWith(caches.open(CACHE).then((c) => c.match(alvo)).then((r) => r || fetch(e.request)));
});
