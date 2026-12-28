"""Parcours complet de la page avec un téléphone simulé."""
import asyncio,json,pathlib,datetime as D
from playwright.async_api import async_playwright
T=D.date.today();d=lambda n:(T-D.timedelta(n)).isoformat()
jours=[dict(id=d(i),steps=9000+i*300,kcal=2500+i*20,trou=0,sleepSecs=27000-i*300,restingHR=52,weight=80.5) for i in range(1,10)]+[dict(id=d(0),steps=3210,kcal=1400,trou=7200,sleepSecs=26000)]
R=dict(jours=jours,courses=[dict(id='u1',type='Run',date=d(2)+'T18:00',start_date_local=d(2)+'T18:00',duration_sec=1800,distance_m=5100,calories=430)])
GD=dict(resumes=dict(data=[dict(calendarDate=d(0),movement=dict(steps=dict(value=3300)),calories=dict(burnedTotal=1111),heartRate=dict(restingValue=49)),dict(calendarDate=d(1),calories=dict(burnedTotal=2374),heartRate=None)]),
  sommeil=[[dict(calendarDate=d(0),sleepTimeSeconds=26000,sleepScores=dict(overall=dict(value=87)))],None],vfc=[dict(hrvSummaries=[dict(calendarDate=d(0),lastNightAvg=61)])])
# Le disque simulé est window.name : il survit au rechargement et s'écrit aussitôt, contrairement à localStorage. L'autorisation donnée survit aussi
FAUX='''window.J=[];window.PERMIS=!!window.name;window.VER=34;window.KO=false;
window.Android={charger:()=>window.name||'absent',ecrire:s=>{if(KO)return false;window.name=s;return true},
sante:(id,a,b,q)=>{J.push([a,b,q]);if(q)PERMIS=true;setTimeout(()=>carnetReponse(id,VER<34?{erreur:'version'}:PERMIS?%s:{erreur:'refus'}),5)},
garminLie:()=>!!sessionStorage.G,garminRetirer:()=>{delete sessionStorage.G},garminPage:()=>{window.PAGE=1},
garminConnecter:(id,c)=>setTimeout(()=>{if(c==='bonne')sessionStorage.G=1;carnetReponse(id,c==='bonne'?{}:{erreur:'cle'})},5),
garminLire:(id,fin)=>setTimeout(()=>carnetReponse(id,sessionStorage.G==='2'?{erreur:'cle'}:GD),5),
pas:(id,q)=>{window.JP=(window.JP||[]).concat(q);setTimeout(()=>carnetReponse(id,window.MARCHE||{actif:false,jours:{}}),5)},
sauver:(s,n)=>{window.FICHIER=s;window.NOM=n;setTimeout(()=>carnetReponse('sauver',{}),5)},ouvrir:()=>setTimeout(()=>carnetReponse('ouvrir',window.CHOIX?{texte:CHOIX}:{erreur:'annule'}),5)};window.GD=%s;'''%(json.dumps(R),json.dumps(GD))
async def main():
  async with async_playwright() as p:
    b=await p.chromium.launch();c=await b.new_context(viewport=dict(width=390,height=844),locale='fr-FR',color_scheme='dark');g=await c.new_page()
    g.on('pageerror',lambda e:print('PAGEERROR',e));res=[];g.on('request',lambda r:res.append(r.url))
    await g.add_init_script(FAUX);U=(pathlib.Path(__file__).parent.parent/'assets/index.html').as_uri()
    await g.goto(U);await g.wait_for_timeout(200)
    assert await g.is_hidden('#etat');x=await g.inner_text('#t-journee .g-etat');print(x);assert 'non autorisée' in x
    # premier lancement : tutoriel, puis autorisations demandées sans rien chercher
    assert await g.evaluate('J.every(x=>!x[2])');dedans="(()=>{const b=document.querySelector('#tu-bulle').getBoundingClientRect(),t=document.querySelector('#tu-trou').getBoundingClientRect();return b.left>=0&&b.right<=innerWidth&&b.top>=0&&b.bottom<=innerHeight&&(t.width<20||b.top>=t.bottom||b.bottom<=t.top)})()"
    for i in range(7):
        assert f'{i+1} sur 7' in await g.inner_text('#tuto') and await g.evaluate(dedans),i;await g.screenshot(path=f'/tmp/tuto-{i+1}.png');await g.click('#tu-oui')
    await g.locator('#t-journee .g-etat',has_text='210 pas').wait_for();assert await g.is_hidden('#tuto') and await g.evaluate('J[J.length-1][2]')==True;x=await g.inner_text('#t-journee .g-etat');print(x)
    await g.click('#roue');await g.click('#tu-revoir');assert await g.is_visible('#tuto');k=await g.evaluate('J.length');await g.click('#tu-non');await g.wait_for_timeout(300);assert await g.evaluate('J.length')==k
    x=(await g.inner_text('#j-tuiles')).replace('\n',' ');print(x);assert 'ta montre' in x and '7 h 13' in x

    # 2 h sans relevé : comptées au repos (1550 x 1,2 / 12 = 155), et expliquées
    assert '1 560 kcal' in x.replace('\u202f',' ').replace('\xa0',' '),x
    await g.click('#j-tuiles [data-k=kcal]');x=await g.inner_text('#sa-a');print(x);assert '2 h' in x and 'au repos' in x;await g.click('#sa-x')
    # séance, puis redémarrage : rien n'est perdu
    await g.click('nav [data-t=seance]');await g.click('[data-choix=""]');await g.fill('#ch-q','dips');await g.click('#res [data-nom="Dips lestés"]');await g.fill('#k0-0','10');await g.fill('#n0-0','8');await g.click('#f-ok');await g.wait_for_timeout(80)
    await g.goto(U);await g.wait_for_timeout(150);await g.click('nav [data-t=semaine]');x=await g.inner_text('#liste');assert 'Dips lestés' in x and '5,1 km' in x and 'montre' in x,x
    # calisthénie : trouvée dans les deux langues, sans doublon, figures tenues en secondes
    await g.click('nav [data-t=seance]');await g.click('[data-choix=""]');n=await g.eval_on_selector_all('#res button','l=>l.map(b=>b.dataset.nom)')
    double={x for x in n if n.count(x)>1}-{'Dips lestés'};assert not double and len(n)>400,(double,len(n))
    for q,nom in(('handstand push up','Handstand push-up'),('hspu','Handstand push-up'),('pompes équilibre','Handstand push-up'),('tuck planche','Planche groupée'),('front lever','Front lever'),('drapeau','Human flag'),('l-sit','L-sit')):
        await g.fill('#ch-q',q);assert await g.locator(f'#res [data-nom="{nom}"]').count()==1,q
    await g.fill('#ch-q','back lever');await g.click('#res [data-nom="Back lever groupé"]');assert await g.get_attribute('#n0-0','placeholder')=='sec.'
    await g.click('[data-vide]');await g.wait_for_timeout(50)
    # écriture impossible : saisie gardée
    await g.evaluate('KO=true');await g.click('nav [data-t=seance]');await g.click('[data-type=mma]');await g.click('#f-ok');await g.wait_for_timeout(50);assert 'gardée' in await g.inner_text('#f-err');await g.evaluate('KO=false')
    # sauvegarde, fichier refusé, restauration
    await g.click('#roue');await g.click('#co-s');await g.wait_for_timeout(50);assert 'créée' in await g.inner_text('#co-m');f=await g.evaluate('FICHIER');print(await g.evaluate('NOM'))
    for mauvais in('{}','pas du json','{"format":"carnet-entrainement","version":1,"docs":{"seances/a":{"type":"muscu","date":"2026-01-01"}}}'):
        await g.evaluate('x=>CHOIX=x',mauvais);await g.click('#co-r');await g.wait_for_timeout(50);assert "n'est pas une sauvegarde" in await g.inner_text('#co-m')
    n=json.loads(f);n['docs']['seances/z']={'type':'mma','date':d(1)};await g.evaluate('x=>CHOIX=x',json.dumps(n));await g.click('#co-r');await g.wait_for_timeout(50);x=await g.inner_text('#co-m');print(x);assert '2 séances' in x
    await g.locator('#copie').scroll_into_view_if_needed();await g.click('#co-oui');await g.wait_for_timeout(250);await g.click('nav [data-t=semaine]');assert 'MMA' in await g.inner_text('#liste')
    # fichier abîmé : l'app n'écrase rien
    await g.evaluate("window.name='{abime'");await g.goto(U);await g.wait_for_timeout(150);print(await g.inner_text('#etat'));assert 'illisibles' in await g.inner_text('#etat')
    await g.click('nav [data-t=seance]');await g.click('[data-type=mma]');await g.click('#f-ok');await g.wait_for_timeout(50);assert await g.evaluate("window.name")=='{abime'
    await g.click('#roue');await g.evaluate('x=>CHOIX=x',f);await g.click('#co-r');await g.wait_for_timeout(50);await g.click('#co-oui');await g.wait_for_timeout(250);assert await g.is_hidden('#etat')
    # Garmin : clé refusée, puis acceptée, puis expirée, puis retirée
    net=lambda t:t.replace('\n',' ').replace('\u202f',' ').replace('\xa0',' ')
    await g.goto(U);await g.click('#roue');assert not await g.locator('[data-k=score]').count();await g.click('#ga-page');assert await g.evaluate('PAGE')==1
    await g.fill('#ga-cle','123456789');await g.dispatch_event('#ga-cle','change');await g.click('#ga-ok');await g.locator('#ga-m',has_text='refuse cette clé').wait_for()
    await g.fill('#ga-cle',' bon\tne ');await g.click('#ga-ok');await g.locator('#ga-non').wait_for(state='attached')
    await g.locator('#j-tuiles',has_text='87 / 100').wait_for();x=net(await g.inner_text('#j-tuiles'));print(x);assert '61 ms' in x and '3 300' in x and '1 560 kcal' in x
    await g.click('#j-prec');x=net(await g.inner_text('#j-tuiles'));print(x);assert '2 370 kcal' in x
    await g.click('#roue');await g.click('#co-s');await g.wait_for_timeout(50);x=await g.evaluate('FICHIER');assert 'bonne' not in x and '123456789' not in x and 'cle"' not in x and 'bonne' not in await g.content(),x
    await g.evaluate("sessionStorage.G='2'");await g.click('#re-x');await g.click('#j-suiv');await g.click('#t-journee .g-maj');await g.locator('#t-journee .g-etat',has_text='ta clé a expiré').wait_for();assert '87 / 100' in net(await g.inner_text('#j-tuiles'))
    await g.click('#roue');await g.click('#ga-non');await g.locator('#ga-ok').wait_for(state='attached');await g.wait_for_timeout(200);assert '87' not in await g.inner_text('#j-tuiles')
    # avec une montre, jamais de demande pour le compteur du téléphone
    await g.click('#t-journee .g-maj');await g.wait_for_timeout(100);assert await g.evaluate('JP.length>0&&JP.every(x=>x===false)')
    # Android 13
    await g.evaluate('VER=33');await g.click('#t-journee .g-maj');await g.wait_for_timeout(80);print(await g.inner_text('#t-journee .g-etat'))
    # sans montre : le téléphone compte
    await g.evaluate("JP=[];MARCHE={actif:true,jours:{'"+d(0)+"':4321,'"+d(1)+"':7000}}");await g.click('#t-journee .g-maj');await g.locator('#t-journee .g-etat',has_text='321 pas').wait_for();assert await g.evaluate('JP[0]')==True
    await g.evaluate("MARCHE={actif:true,jours:{}}");await g.click('#t-journee .g-maj');await g.locator('#t-journee .g-etat',has_text='à partir de maintenant').wait_for()
    # records, et plus de poids total
    await g.click('nav [data-t=progres]');x=net(await g.inner_text('#prs'));print(x);assert 'Dips lestés' in x and '10 kg × 8' in x
    await g.evaluate('''()=>{const o=JSON.parse(window.name),e=(nom,...s)=>({nom,sets:s.map(([kg,reps])=>({kg,reps}))});
      o.docs['seances/r1']={type:'muscu',date:'2026-01-05',exos:[e('Développé couché',[100,1],[80,10]),e('Front lever groupé',[0,12]),e('Pompes',[0,30])]};
      o.docs['seances/r2']={type:'muscu',date:'2026-02-05',exos:[e('Développé couché',[100,3],[90,8]),e('Front lever groupé',[0,9]),e('Pompes',[0,30]),e('Squat',[120,5]),e('Curl barre',[30,10])]};window.name=JSON.stringify(o)}''')
    await g.goto(U);await g.click('nav [data-t=semaine]');assert ' t' not in net(await g.inner_text('#pistes')).replace(' tes','')
    await g.click('nav [data-t=progres]');await g.click('#prs button');x=net(await g.inner_text('#prs'));print(x)
    for r in('Développé couché 5 févr. 100 kg × 3','Front lever groupé 5 janv. 12 s','Pompes 5 janv. 30 rép.','Squat 5 févr. 120 kg × 5'):assert r in x,r
    dehors=[u for u in res if not u.startswith('file:')];assert not dehors,dehors;assert await g.evaluate("document.fonts.check('600 20px Prompt')")
    print('OK');await b.close()
asyncio.run(main())
