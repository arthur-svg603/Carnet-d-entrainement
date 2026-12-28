// Tutoriel du premier lancement, puis demande des autorisations
{
const q=s=>document.querySelector(s),android=!!window.Android?.garminConnecter;
const ETAPES=[
  [null,'journee','Bienvenue dans ton carnet',`Un tour rapide en ${android?7:6} bulles, pour savoir où tout se trouve.`],
  ['#j-tuiles button','journee','Ta journée','Tes mesures du jour sont ici. Appuie sur une case pour saisir ou corriger une valeur.'],
  ['nav [data-t=seance]','journee','Ajouter une séance','Muscu, MMA ou course. Plus de 400 exercices t\'attendent, calisthénie comprise, et tu peux créer les tiens.'],
  ['#barre','semaine','Ta semaine','Chaque séance faite ajoute un disque à la barre. Tes séances passées sont juste en dessous.'],
  ['#prs','progres','Tes progrès','Tes records se remplissent tout seuls. Plus bas, tu suis tes charges et tes courses.'],
  ['#roue','journee','Les paramètres','Complète ton profil pour estimer tes calories, et choisis tes objectifs. '+(android?'Tu peux aussi y relier Garmin et créer une sauvegarde.':'Pense à y créer une sauvegarde de temps en temps : tes données sont seulement dans ce téléphone.')],
  ...(android?[['#t-journee .g-maj','journee','Tes pas et ton sommeil','Le téléphone va te demander l\'accès à tes données de santé, puis parfois à ton activité physique. Accepte pour qu\'elles se remplissent toutes seules. Le bouton Actualiser les relit quand tu veux.']]:[])];
const d=document.createElement('dialog');d.id='tuto';d.setAttribute('aria-labelledby','tu-t');d.setAttribute('aria-describedby','tu-p');
d.innerHTML=`<style>#tuto{position:fixed;inset:0;width:100vw;max-width:none;height:100dvh;max-height:none;background:none;overflow:hidden;touch-action:none}#tuto::backdrop{background:none}
#tu-trou{position:absolute;border-radius:22px;box-shadow:0 0 0 200vmax #0a040ad9;outline:3px solid var(--accent)}#tu-trou.rien{outline:0}
#tu-bulle{position:absolute;width:min(340px,calc(100vw - 28px));background:var(--accent);color:var(--nuit);border-radius:24px;padding:18px}#tu-bulle p{margin-top:6px}
#tu-fleche{position:absolute;width:22px;height:22px;background:var(--accent);transform:rotate(45deg);border-radius:4px}
#tu-bulle .bas{display:flex;align-items:center;gap:10px;margin-top:14px}#tu-bulle .bas span{margin-right:auto;font-size:14px}#tu-bulle button{min-height:48px;box-shadow:none}#tu-non{background:none;color:inherit;text-decoration:underline}#tu-oui{background:var(--nuit);color:#fff}</style>
<div id="tu-trou"></div><div id="tu-bulle"><i id="tu-fleche"></i><h2 id="tu-t" style="margin:0"></h2><p id="tu-p"></p><div class="bas"><span id="tu-n"></span><button type="button" id="tu-non">Passer</button><button type="button" id="tu-oui"></button></div></div>`;
document.body.append(d);
let n=0,premier=false;
function place(){
  const c=ETAPES[n][0]&&q(ETAPES[n][0]),b=q('#tu-bulle'),t=q('#tu-trou'),f=q('#tu-fleche'),W=innerWidth,H=innerHeight;
  t.className=c?'':'rien';f.hidden=!c;
  if(!c){Object.assign(t.style,{left:W/2+'px',top:H/2+'px',width:0,height:0});b.style.left=(W-b.offsetWidth)/2+'px';b.style.top=(H-b.offsetHeight)/2+'px';return}
  c.scrollIntoView({block:'center'});
  const r=c.getBoundingClientRect(),m=6,sous=H-r.bottom>r.top,mil=r.left+r.width/2,x=Math.max(14,Math.min(W-14-b.offsetWidth,mil-b.offsetWidth/2));
  Object.assign(t.style,{left:r.left-m+'px',top:r.top-m+'px',width:r.width+2*m+'px',height:r.height+2*m+'px'});
  b.style.left=x+'px';b.style.top=Math.max(14,Math.min(H-14-b.offsetHeight,sous?r.bottom+m+20:r.top-m-20-b.offsetHeight))+'px';
  f.style.left=Math.max(22,Math.min(b.offsetWidth-44,mil-x-11))+'px';f.style.top=sous?'-9px':'auto';f.style.bottom=sous?'auto':'-9px';
}
function montre(i){
  n=i;const[,onglet,titre,texte]=ETAPES[n],fin=n===ETAPES.length-1;
  if(q(`#t-${onglet}`).hidden)q(`nav [data-t=${onglet}]`).click();
  q('#tu-t').textContent=titre;q('#tu-p').textContent=texte;q('#tu-n').textContent=`${n+1} sur ${ETAPES.length}`;q('#tu-non').hidden=fin;q('#tu-oui').textContent=fin?(android&&premier?'Continuer':'Terminer'):'Suivant';
  place();q('#tu-oui').focus();
}
function lance(p){premier=p;d.showModal();montre(0);document.fonts?.ready.then(()=>d.open&&place())}
q('#tu-oui').onclick=()=>n<ETAPES.length-1?montre(n+1):d.close();
q('#tu-non').onclick=()=>d.close();
addEventListener('resize',()=>d.open&&place());
// Fini, passé ou fermé avec la touche retour : les autorisations sont demandées dans tous les cas, une fois la première lecture terminée
d.onclose=()=>{
  try{localStorage.setItem('carnet-tuto','1')}catch{}
  q('nav [data-t=journee]').click();
  if(android&&premier){const b=q('#t-journee .g-maj'),t=setInterval(()=>{if(!b.disabled){clearInterval(t);b.click()}},100)}
};
const c=document.createElement('div');c.className='carte';c.innerHTML='<h3>Aide</h3><button type="button" id="tu-revoir">Revoir le tutoriel</button>';q('#dico').before(c);
q('#tu-revoir').onclick=()=>{q('#re-x').click();lance(false)};
let vu=false;try{vu=!!localStorage.getItem('carnet-tuto')}catch{}
// Seulement sur un carnet vide : une mise à jour ou une restauration ne le relance pas
if(claude.neuf&&!vu&&!q('#installer'))lance(true);
}
