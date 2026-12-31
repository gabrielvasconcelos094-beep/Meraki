// Tudo aqui é só desta pasta. Os outros sites da conta dividem o mesmo armazenamento:
// nunca apagar um cache que não comece com PREFIXO.
const PREFIXO = 'meraki-teste-';
const TIPO = new URL(self.location.href).searchParams.get('tipo') === 'js' ? 'js' : 'wasmJs';
const CACHE = PREFIXO + '1d3704290ddd' + '-' + TIPO;
const ARQUIVOS = ["./", "icone-180.png", "icone-192.png", "icone-512.png", "letras/figtree_400.ttf", "letras/figtree_500.ttf", "letras/figtree_600.ttf", "letras/figtree_700.ttf", "letras/fraunces_500.ttf", "letras/fraunces_600.ttf", "letras/jersey15.ttf", "manifest.webmanifest"].concat(TIPO === 'js' ? ["js/6c56c39d16176f79727d.wasm", "js/app.js"] : ["wasmJs/6c56c39d16176f79727d.wasm", "wasmJs/84c40a3036b4b9b3bfd7.wasm", "wasmJs/app.js"]);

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
