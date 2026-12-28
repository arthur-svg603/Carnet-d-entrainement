"""Fabrique la page de l'app à partir de celle du carnet. Chaque texte à changer doit exister : sinon la fabrication s'arrête."""
import pathlib, re, shutil, sys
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
r("Synchronise ta montre avec Garmin Connect.", "Synchronise ta montre, puis appuie sur Actualiser.")
r("'Total Garmin de la journée (kcal)'", "'Total de la journée (kcal)'")
r("' · Garmin'", "' · montre'")
r("quand tu recopies le total de Garmin", "avec les totaux de ta montre")
r("'Garmin : reconnecte AskMyCoach dans les connecteurs de Claude.'", "'Santé Connect est introuvable sur ce téléphone.'")
r("'Garmin : indisponible ici. Ouvre le carnet depuis Claude.'", "'Santé Connect est introuvable sur ce téléphone.'")
r(":c==='cancelled'?", ":c==='version'?'La lecture automatique demande Android 14 ou plus récent. Tu peux tout saisir à la main.':c==='cancelled'?")
r("Garmin : connectée, mais aucune mesure reçue.", "Santé Connect n\\'a encore aucune mesure. Active le partage vers Santé Connect dans l\\'app de ta montre.")
r("Données indisponibles ici. Ouvre cette page depuis ton compte Claude.", "Tes données sont illisibles. Restaure une sauvegarde depuis les paramètres.")
r("Ta saisie est gardée, réessaie avec du réseau.", "Ta saisie est gardée, réessaie.")
r("Réglage non enregistré. Réessaie avec du réseau.", "Réglage non enregistré. Réessaie.")
s = s.replace('Garmin : ', 'Santé Connect : ')
visible = re.sub(r'//[^\n]*|/\*.*?\*/', '', s, flags=re.S)
for mot in ('Garmin', 'AskMyCoach', 'https://'):
    if mot in visible: sys.exit(f'Reste à remplacer « {mot} » : ' + visible[max(0, visible.index(mot) - 60):][:140])
sortie = ici / 'assets'; shutil.rmtree(sortie, ignore_errors=True); sortie.mkdir()
(sortie / 'index.html').write_text(s)
for f in [*(ici / 'web').glob('*.woff2'), ici / 'web/local.js', ici / 'web/LICENCE-police-Prompt.txt']: shutil.copy(f, sortie)
print('assets prêts')
