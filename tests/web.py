"""Parcours de la version iPhone. NAVIGATEUR=webkit la fait tourner dans le moteur de Safari."""
import asyncio,functools,http.server,json,os,pathlib,threading
from playwright.async_api import async_playwright
SITE=pathlib.Path(__file__).parent.parent/'site'
class H(http.server.SimpleHTTPRequestHandler):
    log_message=lambda *a:None
    extensions_map={**http.server.SimpleHTTPRequestHandler.extensions_map,'.webmanifest':'application/manifest+json'}
S=http.server.ThreadingHTTPServer(('127.0.0.1',0),functools.partial(H,directory=SITE));threading.Thread(target=S.serve_forever,daemon=True).start()
U=f'http://127.0.0.1:{S.server_port}/';net=lambda t:t.replace('\n',' ').replace('\u202f',' ').replace('\xa0',' ')
async def main():
  nom=os.environ.get('NAVIGATEUR','chromium')
  async with async_playwright() as p:
    b=await getattr(p,nom).launch();tel={k:v for k,v in p.devices['iPhone 15'].items() if k!='default_browser_type'}
    # dans Safari : installation proposée d'abord
    c=await b.new_context(**tel,locale='fr-FR');g=await c.new_page();await g.goto(U)
    await g.locator('#installer').wait_for();assert "Sur l'écran d'accueil" in await g.inner_text('#installer');await g.screenshot(path='/tmp/web-1.png')
    await g.click('#installer button');assert await g.is_hidden('#installer');assert await g.is_hidden('#tuto');await c.close()
    # depuis l'icône
    c=await b.new_context(**tel,locale='fr-FR',color_scheme='dark',accept_downloads=True);await c.add_init_script("Object.defineProperty(navigator,'standalone',{value:true});navigator.canShare=undefined")
    g=await c.new_page();pannes=[];ext=[];g.on('pageerror',lambda e:pannes.append(str(e)));g.on('request',lambda r:r.url.startswith((U,'blob:')) or ext.append(r.url))
    await g.goto(U);assert not await g.locator('#installer').count();assert '1 sur 6' in await g.inner_text('#tuto');await g.click('#tu-oui');await g.click('#tu-oui');await g.click('#tu-non');assert await g.is_hidden('#tuto');assert await g.is_hidden('#t-journee .g-maj') and await g.is_hidden('#etat')
    await g.click('#roue');assert await g.is_hidden('#garmin') and await g.is_visible('#copie');await g.click('#r-const [data-k=score]');await g.click('#re-x')
    await g.click('#j-tuiles [data-k=score]');await g.fill('#sa-v','87');await g.click('#sa-ok');await g.locator('#j-tuiles',has_text='87 / 100').wait_for()
    await g.click('#j-tuiles [data-k=pas]');await g.fill('#sa-v','8 200');await g.click('#sa-ok');await g.locator('#j-tuiles',has_text='200').wait_for();await g.screenshot(path='/tmp/web-2.png')
    await g.click('nav [data-t=seance]');await g.click('[data-choix=""]');await g.fill('#ch-q','tuck planche');await g.click('#res [data-nom="Planche groupée"]');await g.fill('#n0-0','12');await g.click('#f-ok')
    petits=await g.eval_on_selector_all('input,textarea,select',"l=>l.filter(e=>parseFloat(getComputedStyle(e).fontSize)<16).map(e=>e.id)");assert not petits,petits # Safari zoomerait
    for t in('journee','semaine','seance','progres','corps'):
        await g.click(f'nav [data-t={t}]');l=await g.evaluate('document.documentElement.scrollWidth-innerWidth');assert l<=0,(t,l)
    assert await g.input_value('#c-score')=='87'
    # rechargement, puis sans réseau
    await g.wait_for_timeout(1500);await g.reload();x=net(await g.inner_text('#j-tuiles'));print(x);assert '87 / 100' in x and '8 200' in x
    if nom=='chromium':
        await g.evaluate('navigator.serviceWorker.ready');await g.reload();await c.set_offline(True);await g.reload();assert '87 / 100' in net(await g.inner_text('#j-tuiles'));assert await g.evaluate("document.fonts.load('600 20px Prompt').then(l=>l.length)");await c.set_offline(False)
    # sauvegarde et restauration par fichier
    await g.click('#roue')
    async with g.expect_download() as d: await g.click('#co-s')
    f=await (await d.value).path();o=json.loads(pathlib.Path(f).read_text());print((await d.value).suggested_filename);assert any(k.startswith('seances/') for k in o['docs'])
    o['docs']['seances/z']={'type':'mma','date':next(iter(v['date'] for k,v in o['docs'].items() if k.startswith('corps/')))}
    async with g.expect_file_chooser() as fc: await g.click('#co-r')
    await (await fc.value).set_files(dict(name='s.json',mimeType='application/json',buffer=json.dumps(o).encode()));await g.locator('#co-m',has_text='2 séances').wait_for();await g.click('#co-oui')
    await g.locator('#j-titre',has_text='MMA').wait_for()
    assert not pannes and not ext,(pannes,ext);print('OK web',nom);await b.close()
asyncio.run(main())
