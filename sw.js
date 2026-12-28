// Garde l'app dans le téléphone : elle s'ouvre sans réseau. Une nouvelle version s'installe d'un bloc, à l'ouverture suivante
const V='carnet-57ca160823b2',F=["./", "icone-180.png", "icone-512.png", "local.js", "manifest.webmanifest", "prompt-latin-300-normal.woff2", "prompt-latin-400-normal.woff2", "prompt-latin-500-normal.woff2", "prompt-latin-600-normal.woff2", "tuto.js", "web.js"];
self.addEventListener('install',e=>e.waitUntil(caches.open(V).then(c=>c.addAll(F.map(f=>new Request(f,{cache:'reload'}))))));
self.addEventListener('activate',e=>e.waitUntil(caches.keys().then(l=>Promise.all(l.filter(k=>k.startsWith('carnet-')&&k!==V).map(k=>caches.delete(k))))));
self.addEventListener('fetch',e=>{if(e.request.method==='GET')e.respondWith(caches.open(V).then(c=>c.match(e.request,{ignoreSearch:true})).then(r=>r||fetch(e.request)))});
