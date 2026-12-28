"""Fabrique la page de l'app Android (assets) et la version iPhone (site) à partir de celle du carnet. Chaque texte à changer doit exister : sinon la fabrication s'arrête."""
import hashlib, json, pathlib, re, shutil, sys
ici = pathlib.Path(__file__).parent
s = (ici / 'web/source.html').read_text()
def r(a, b, n=1):
    global s
    if s.count(a) != n: sys.exit(f'Texte introuvable ou en double ({s.count(a)}) : {a[:80]}')
    s = s.replace(a, b)
s, n = re.subn(r'<meta name="claude:search"[^>]*>\n', '', s); assert n == 1
polices = ''.join(f"@font-face{{font-family:Prompt;font-weight:{w};src:url(prompt-latin-{w}-normal.woff2)}}" for w in (300, 400, 500, 600))
s, n = re.subn(r'<link rel="stylesheet" href="https://fonts\.googleapis[^>]*>', f'<style>{polices}</style>', s); assert n == 1
r('<script>\n{\nconst $=', '<script src="local.js"></script>\n<script>\n{\nconst $=')
# Santé Connect fournit aussi le total de calories
r("if(nb(x.sleepScore,1,100))o.score=x.sleepScore;", "if(nb(x.sleepScore,1,100))o.score=x.sleepScore;if(nb(x.kcal,1,15000)&&nb(x.trou,0,9e4)){o.kcal=x.kcal;o.trou=x.trou}")
# Heures sans relevé : comptées au repos de la personne, ou d'un adulte moyen si le profil est vide. Une saisie manuelle est complète
r("  const repos=10*kg+6.25*R.taille-5*(+o.id.slice(0,4)-R.naissance)+(R.sexe==='h'?5:-161); // Mifflin-St Jeor", "  const repos=auRepos(o,kg);")
r("function depenses(l){", """const auRepos=(o,kg)=>kg&&R.taille&&R.naissance&&R.sexe?10*kg+6.25*R.taille-5*(+o.id.slice(0,4)-R.naissance)+(R.sexe==='h'?5:-161):1550; // Mifflin-St Jeor
function depenses(l){""")
r("if(o.poids)kg=o.poids;return{o,", "if(o.poids)kg=o.poids;if(o.trou)o={...o,kcal:o.kcal+auRepos(o,kg)*1.2*o.trou/86400};return{o,")
r("m.set(o.id,{...m.get(o.id),...o});", "m.set(o.id,{...m.get(o.id),...(o.kcal!=null?{trou:0}:{}),...o});")
r("$('sa-a').textContent=(k==='kcal'?(", "const g=k==='kcal'&&x==null&&G.corps.find(o=>o.id===j);$('sa-a').textContent=(g?.trou?`Ta montre a noté ${fr(g.kcal,0)} kcal. Les ${hm(Math.round(g.trou/60))} sans relevé sont comptées au repos. `:'')+(k==='kcal'?(")
# Santé Connect n'a pas de score de sommeil : proposé seulement si Garmin est relié
r("score:'Score de sommeil',", "...(claude.lie?{score:'Score de sommeil'}:{}),")
r("`Garmin : lu à ${h}, ", "`Mesures lues à ${h}, ")
r("${force&&!vide?' Cette copie peut dater d\\'une heure.':''}", "${claude.souci}")
r("'Garmin, sans doute incomplet':mma?'Garmin + MMA estimé':'total Garmin saisi'", "'sans doute incomplet':(corpsM.some(c=>c.id===o.id&&c.kcal!=null)?'total saisi':o.id===a?'ta montre, jusqu\\'ici':'ta montre')+(mma?' + MMA estimé':'')")
r('<label>Calories Garmin<', '<label>Calories du jour<')
r("Calories Garmin : recopie le total de la journée, une fois qu'elle est finie. Chaque saisie rend les estimations suivantes plus justes.", "Calories du jour : à remplir seulement si ta montre ne les envoie pas, une fois la journée finie.")
r("Synchronise ta montre avec Garmin Connect.", "Appuie sur Actualiser. Sans montre, le téléphone compte tes pas à partir du moment où tu l\\'autorises.")
r("'Total Garmin de la journée (kcal)'", "'Total de la journée (kcal)'")
r("' · Garmin'", "' · montre'")
r("quand tu recopies le total de Garmin", "avec les totaux de ta montre")
r("'Garmin : reconnecte AskMyCoach dans les connecteurs de Claude.'", "'Santé Connect est introuvable sur ce téléphone.'")
r("'Garmin : indisponible ici. Ouvre le carnet depuis Claude.'", "'Santé Connect est introuvable sur ce téléphone.'")
r(":c==='cancelled'?", ":c==='version'?'La lecture automatique demande Android 14 ou plus récent. Tu peux tout saisir à la main.':c==='cancelled'?")
r("Garmin : connectée, mais aucune mesure reçue.", "Aucune mesure pour l\\'instant. Sans montre, le téléphone compte tes pas à partir de maintenant : reviens dans quelques minutes. Avec une montre, active le partage vers Santé Connect dans son app.")
r("Données indisponibles ici. Ouvre cette page depuis ton compte Claude.", "Tes données sont illisibles. Restaure une sauvegarde depuis les paramètres.")
r("Ta saisie est gardée, réessaie avec du réseau.", "Ta saisie est gardée, réessaie.")
r("Réglage non enregistré. Réessaie avec du réseau.", "Réglage non enregistré. Réessaie.")
s = s.rstrip() + '\n<script src="tuto.js"></script>\n'
s = s.replace('Garmin : ', 'Santé Connect : ')
visible = re.sub(r'//[^\n]*|/\*.*?\*/', '', s, flags=re.S)
for mot in ('Garmin', 'AskMyCoach', 'https://'):
    if mot in visible: sys.exit(f'Reste à remplacer « {mot} » : ' + visible[max(0, visible.index(mot) - 60):][:140])
sortie = ici / 'assets'; shutil.rmtree(sortie, ignore_errors=True); sortie.mkdir()
(sortie / 'index.html').write_text(s)
for f in [*(ici / 'web').glob('*.woff2'), ici / 'web/local.js', ici / 'web/tuto.js', ici / 'web/LICENCE-police-Prompt.txt']: shutil.copy(f, sortie)

# --- Version iPhone : même page, tout se saisit à la main
r('<script src="local.js"></script>', '<script src="web.js"></script>\n<script src="local.js"></script>')
r('<meta name="viewport" content="width=device-width,initial-scale=1">', """<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover">
<meta name="apple-mobile-web-app-capable" content="yes"><meta name="apple-mobile-web-app-title" content="Carnet">
<meta name="theme-color" content="#fff" media="(prefers-color-scheme:light)"><meta name="theme-color" content="#120811" media="(prefers-color-scheme:dark)">
<link rel="manifest" href="manifest.webmanifest"><link rel="apple-touch-icon" href="icone-180.png"><link rel="icon" href="icone-180.png">
<style>.row:has(>.g-maj){display:none}</style>""")
r("Appuie sur Actualiser. Sans montre, le téléphone compte tes pas à partir du moment où tu l\\'autorises.", "Appuie sur une case pour la remplir.")
r("Calories du jour : à remplir seulement si ta montre ne les envoie pas, une fois la journée finie.", "Calories du jour : recopie le total de ta montre, une fois la journée finie.")
r("...(claude.lie?{score:'Score de sommeil'}:{}),", "score:'Score de sommeil',")
r("const MES={", "const MES={score:['Score de sommeil','sur 100',1,100],")
r('<label>VFC de nuit (ms)<', '<label>Score de sommeil<input id="c-score" inputmode="numeric"></label>\n        <label>VFC de nuit (ms)<')
site = ici / 'site'; shutil.rmtree(site, ignore_errors=True); site.mkdir()
(site / 'index.html').write_text(s)
for f in (ici / 'web').iterdir():
    if f.name not in ('source.html', 'sw.js'): shutil.copy(f, site)
fichiers = sorted(f.name for f in site.iterdir() if f.suffix != '.txt' and f.name != 'index.html')
version = hashlib.sha256(b''.join((site / f).read_bytes() for f in ['index.html', *fichiers])).hexdigest()[:12]
(site / 'sw.js').write_text((ici / 'web/sw.js').read_text().replace('VERSION', version).replace('FICHIERS', json.dumps(['./', *fichiers])))
print('assets et site prêts')
