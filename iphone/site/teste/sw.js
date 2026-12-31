// O teste acabou: este arquivo substitui o antigo, apaga só o que era do teste e se desliga.
self.addEventListener('install', () => self.skipWaiting());
self.addEventListener('activate', (e) => e.waitUntil((async () => {
  for (const k of await caches.keys()) if (k.startsWith('meraki-teste-')) await caches.delete(k);
  await self.registration.unregister();
  for (const c of await self.clients.matchAll({ type: 'window' })) if (new URL(c.url).pathname.includes('/teste/')) c.navigate(c.url).catch(() => {});
})()));
