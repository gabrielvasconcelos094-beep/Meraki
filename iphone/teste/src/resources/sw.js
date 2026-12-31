// Tudo aqui é só desta pasta. Os outros sites da conta dividem o mesmo armazenamento:
// nunca apagar um cache que não comece com PREFIXO.
const PREFIXO = 'meraki-teste-';
const TIPO = new URL(self.location.href).searchParams.get('tipo') === 'js' ? 'js' : 'wasmJs';
const CACHE = PREFIXO + '__VERSAO__' + '-' + TIPO;
const ARQUIVOS = __COMUM__.concat(TIPO === 'js' ? __JS__ : __WASM__);

self.addEventListener('install', (e) => {
  // 'reload' fura o cache do navegador, para não guardar arquivo da versão anterior.
  // Sem skipWaiting: a versão nova só entra quando a antiga estiver fechada.
  e.waitUntil(caches.open(CACHE).then((c) => c.addAll(ARQUIVOS.map((u) => new Request(u, { cache: 'reload' })))));
});
self.addEventListener('activate', (e) => {
  e.waitUntil(caches.keys().then((ks) => Promise.all(ks.filter((k) => k.startsWith(PREFIXO) && k !== CACHE).map((k) => caches.delete(k)))));
});
self.addEventListener('fetch', (e) => {
  if (e.request.method !== 'GET' || !e.request.url.startsWith(self.registration.scope)) return;
  const alvo = e.request.mode === 'navigate' ? './' : e.request;
  e.respondWith(caches.open(CACHE).then((c) => c.match(alvo, { ignoreSearch: true })).then((r) => r || fetch(e.request)));
});
