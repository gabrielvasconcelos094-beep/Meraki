// Tudo aqui é só desta pasta. Os outros sites da conta dividem o mesmo armazenamento:
// nunca apagar um cache que não comece com PREFIXO.
const PREFIXO = 'meraki-app-';
const TIPO = new URL(self.location.href).searchParams.get('tipo') === 'js' ? 'js' : 'wasmJs';
const CACHE = PREFIXO + '__VERSAO__' + '-' + TIPO;
// Cada arquivo com a sua soma: se a rede entregar um de outra versão, a instalação falha inteira e a versão que já funciona continua.
const ARQUIVOS = __COMUM__.concat(TIPO === 'js' ? __JS__ : __WASM__);
const MEUS = new Set(ARQUIVOS.map(([u]) => new URL(u, self.registration.scope).href));

self.addEventListener('install', (e) => {
  // 'reload' fura o cache do navegador, para não guardar arquivo da versão anterior.
  // Sem skipWaiting: a versão nova só entra quando a antiga estiver fechada, e os arquivos nunca se misturam.
  e.waitUntil(caches.open(CACHE).then((c) => c.addAll(ARQUIVOS.map(([u, integrity]) => new Request(u, { cache: 'reload', integrity })))));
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
