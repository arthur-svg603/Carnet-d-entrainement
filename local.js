// Version téléphone : remplace le stockage et le connecteur de Claude par ceux de l'appareil.
{
const A=window.Android,FORMAT='carnet-entrainement',CLE='carnet-donnees';
// Codes d'erreur attendus par la page
const CODES={refus:'approval_required',absente:'server_not_connected'},attend={};let nReq=0;
window.carnetReponse=(id,o)=>{const f=attend[id];delete attend[id];f?.(o)};
const demande=(id,lance)=>new Promise((ok,ko)=>{attend[id]?.({erreur:'annule'});attend[id]=o=>o.erreur?ko({code:CODES[o.erreur]||o.erreur}):ok(o);lance()});

// --- Stockage : un seul fichier dans l'app
const brut=A?A.charger():localStorage.getItem(CLE)||'absent';
let docs=null;
try{docs=brut==='absent'?{}:lisDocs(brut)}catch{} // illisible : docs reste nul, et rien ne sera écrasé
const abos=[];
const fige=(p,d)=>({id:p.split('/')[1],exists:!!d,data:()=>d,metadata:{fromCache:false}});
const liste=c=>({docs:Object.keys(docs).filter(p=>p.startsWith(c+'/')).map(p=>fige(p,docs[p])).sort((a,b)=>a.data().date<b.data().date?1:-1),metadata:{fromCache:false}});
const texte=d=>JSON.stringify({format:FORMAT,version:1,docs:d});
function ecris(neuf){
  if(A){if(!A.ecrire(texte(neuf)))throw{code:'unavailable'}}else localStorage.setItem(CLE,texte(neuf));
  docs=neuf;for(const f of abos)f();
}
const abonne=lis=>f=>{const g=()=>f(lis());abos.push(g);queueMicrotask(g);return()=>abos.splice(abos.indexOf(g),1)};
const doc=p=>({id:p.split('/')[1],onSnapshot:abonne(()=>fige(p,docs[p])),
  set:async d=>ecris({...docs,[p]:JSON.parse(JSON.stringify(d))}),
  delete:async()=>{const n={...docs};delete n[p];ecris(n)}});
const collection=c=>{const q={orderBy:()=>q,limit:()=>q,doc:()=>doc(c+'/'+crypto.randomUUID()),onSnapshot:abonne(()=>liste(c))};return q};

// --- Garmin, facultatif : complète Santé Connect avec la clé personnelle de l'utilisateur
const GAR='carnet-garmin-direct',lie=!!A?.garminLie();let garVu=0,gar={};
try{gar=JSON.parse(localStorage.getItem(GAR))||{}}catch{}
const SOUCI={cle:'ta clé a expiré ou a été supprimée. Remplace-la dans les paramètres.',reseau:'pas de connexion Internet.',limite:'trop de lectures. Réessaie plus tard.'};
async function lisGarmin(fin,force){ // garde les anciennes valeurs : hors ligne, rien ne disparaît
  if(!force&&Date.now()-garVu<6e5)return;
  const id='g'+ ++nReq,o=await demande(id,()=>A.garminLire(id,fin)),n={},pose=(d,v)=>{if(/^\d{4}-\d\d-\d\d$/.test(d))for(const k in v)if(typeof v[k]==='number')(n[d]??={})[k]=v[k]};
  const l=x=>Array.isArray(x)?x:[];
  for(const x of l(o.resumes?.data))pose(x.calendarDate,{steps:x.movement?.steps?.value,kcal:x.calories?.burnedTotal,restingHR:x.heartRate?.restingValue});
  for(const x of l(o.sommeil).flatMap(l))pose(x.calendarDate,{sleepSecs:x.sleepTimeSeconds,sleepScore:x.sleepScores?.overall?.value});
  for(const x of l(o.vfc).flatMap(y=>l(y?.hrvSummaries)))pose(x.calendarDate,{hrv:x.lastNightAvg});
  gar={...gar,...n};garVu=Date.now();try{localStorage.setItem(GAR,JSON.stringify(gar))}catch{}
}
async function mesures(i,force){
  if(!A)throw{code:'sans_telephone'};
  let refus=null;const id='s'+ ++nReq;der=null;claude.souci='';
  try{der=await demande(id,()=>A.sante(id,i.oldest,i.newest,force))}catch(x){refus=x}
  if(lie)try{await lisGarmin(i.newest,force)}catch(x){claude.souci=' Garmin : '+(SOUCI[x.code]||'lecture impossible pour l\'instant.')}
  const jours=new Map((der?.jours||[]).map(x=>[x.id,x]));
  if(lie)for(const[d,g]of Object.entries(gar)){
    const h=jours.get(d);
    // Jour en cours : le total de Garmin s'arrête à la dernière synchronisation, celui de Santé Connect est complété jusqu'à maintenant
    jours.set(d,{id:d,...h,...g,...(d===i.newest&&h?.kcal!=null?{kcal:h.kcal}:g.kcal!=null?{trou:0}:{})});
  }
  // Ni montre ni app de santé : pas comptés par le téléphone. L'autorisation n'est demandée que si aucun pas n'est arrivé d'ailleurs
  const [y,mo,j]=i.newest.split('-'),il7=new Date(Date.UTC(y,mo-1,j-7)).toISOString().slice(0,10),recus=[...jours.values()].some(x=>x.steps>0&&x.id>=il7);let tel={};
  if(A.pas)try{const p='p'+ ++nReq;tel=await demande(p,()=>A.pas(p,force&&!recus))}catch{}
  for(const[d,n]of Object.entries(tel.jours||{}))if(n>0&&!jours.get(d)?.steps)jours.set(d,{id:d,...jours.get(d),steps:n});
  if(refus&&!jours.size&&!tel.actif)throw refus;
  return[...jours.values()];
}

// --- Santé Connect, présenté comme le connecteur d'origine
let der=null;
const mcp={callTool:async(_,outil,i,opt)=>{
  if(outil==='clear_athlete_cache')return{payload:{}};
  if(outil==='get_wellness_data')return{payload:await mesures(i,!!opt?.cache?.refresh)};
  return{payload:(der?.courses||[]).filter(x=>x.date.slice(0,10)>=i.oldest)};
}};
window.claude={lie,neuf:!!docs&&!Object.keys(docs).length,souci:'',use:async n=>n==='mcp'?mcp:n==='db'&&docs?{doc,collection}:null};

// --- Sauvegarde et restauration
function lisDocs(t){
  const o=JSON.parse(t),nombre=v=>typeof v==='number'&&Number.isFinite(v),jour=v=>/^\d{4}-\d\d-\d\d$/.test(v),faux=()=>{throw Error('format')};
  if(o?.format!==FORMAT||o.version!==1||!o.docs||typeof o.docs!=='object')faux();
  for(const[p,d]of Object.entries(o.docs)){
    if(!/^(seances|corps|reglages)\/[\w.~:@+-]+$/.test(p)||!d||typeof d!=='object'||Array.isArray(d))faux();
    if(p.startsWith('reglages/'))continue;
    if(!jour(d.date))faux();
    if(p.startsWith('corps/')){for(const k in d)if(!['date','douleur'].includes(k)&&!nombre(d[k]))faux();continue}
    if(!['muscu','mma','course'].includes(d.type)||d.type==='course'&&!(d.km>0&&d.sec>0))faux();
    if(d.type==='muscu'&&!(Array.isArray(d.exos)&&d.exos.every(e=>typeof e?.nom==='string'&&Array.isArray(e.sets)&&e.sets.every(x=>nombre(x?.kg)&&nombre(x.reps)))))faux();
  }
  return o.docs;
}
const carte=document.createElement('div');carte.className='carte';carte.id='copie';
carte.innerHTML=`<h3>Sauvegarde</h3><p class="soft">Tes données sont seulement dans ce téléphone. Crée une copie de temps en temps, et avant de changer de téléphone${A?.garminConnecter?'':' ou de retirer l\'icône de l\'écran d\'accueil'}.</p>
<div class="two"><button type="button" id="co-s">Sauvegarder</button><button type="button" id="co-r">Restaurer</button></div>
<p class="soft" id="co-m" role="status"></p><div class="two" id="co-c" hidden><button type="button" id="co-non">Annuler</button><button type="button" class="go" id="co-oui">Remplacer</button></div>`;
document.getElementById('dico').before(carte);
const cg=document.createElement('div');cg.className='carte';cg.id='garmin';cg.hidden=!A?.garminConnecter;
cg.innerHTML=`<h3>Garmin (facultatif)</h3>`+(lie?`<p class="soft">Ton compte est relié. Score de sommeil, VFC et fréquence cardiaque de repos viennent directement de Garmin.</p><button type="button" id="ga-non">Retirer ma clé</button>`
:`<p class="soft">Ajoute ton score de sommeil, ta VFC et ta fréquence cardiaque de repos, que Garmin n'envoie pas à Santé Connect.</p>
<ol class="soft" style="margin:0;padding-left:20px;display:grid;gap:6px"><li>Ouvre la page de Garmin et connecte-toi.</li><li>Choisis <b>Create Key</b>, lis les conditions, puis choisis une durée. Un an est le maximum.</li><li>Copie la clé. Garmin ne l'affiche qu'une fois.</li><li>Colle-la ici.</li></ol>
<button type="button" id="ga-page">Ouvrir la page de Garmin</button>
<label>Ma clé Garmin<input id="ga-cle" type="password" autocomplete="off" autocapitalize="off" spellcheck="false"></label>
<button type="button" class="go" id="ga-ok">Relier mon compte</button>`)+`<p class="soft" id="ga-m" role="status"></p>
<p class="soft">Ta clé est personnelle : ne la donne à personne. Elle reste dans ce téléphone, n'est envoyée qu'à Garmin et n'est pas dans tes sauvegardes. Cette app n'est pas liée à Garmin.</p>`;
carte.before(cg);
for(const t of['input','change'])cg.addEventListener(t,e=>e.stopPropagation()); // l'écran des réglages enregistre tout champ qu'il voit : jamais la clé
const E=i=>document.getElementById(i),dit=t=>E('co-m').textContent=t;let prete=null;
const fin=()=>{prete=null;E('co-c').hidden=true};
if(!A)carte.hidden=true;
if(lie)E('ga-non').onclick=()=>{A.garminRetirer();try{localStorage.removeItem(GAR);localStorage.removeItem('carnet-garmin')}catch{}location.reload()};
else if(A){
  const m=t=>E('ga-m').textContent=t;
  E('ga-page').onclick=()=>A.garminPage();
  E('ga-ok').onclick=async()=>{
    const c=E('ga-cle').value.replace(/\s/g,'');if(!c)return m('Colle d\'abord ta clé.');
    E('ga-ok').disabled=true;m('Connexion à Garmin…');
    try{
      await demande('cle',()=>A.garminConnecter('cle',c));E('ga-cle').value='';
      const r=docs?.['reglages/app']||{},k=r.constantes||['sommeil','vfc'];
      if(docs&&!k.includes('score'))try{ecris({...docs,'reglages/app':{...r,constantes:[...k,'score']}})}catch{} // la case reste activable à la main
      location.reload();
    }catch(x){m(x.code==='cle'?'Garmin refuse cette clé. Vérifie que tu l\'as copiée en entier, ou crées-en une nouvelle.':'Connexion impossible : '+(SOUCI[x.code]||'réessaie dans un instant.'))}
    E('ga-ok').disabled=false;
  };
}
E('co-s').onclick=async()=>{
  fin();if(!docs)return dit('Tes données sont illisibles : rien à sauvegarder.');const d=new Date(),nom=`carnet-${d.getFullYear()}-${String(d.getMonth()+1).padStart(2,'0')}-${String(d.getDate()).padStart(2,'0')}.json`;
  try{await demande('sauver',()=>A.sauver(texte(docs),nom));dit('Sauvegarde créée.')}catch(x){dit(x.code==='annule'?'':'La sauvegarde a échoué. Essaie un autre dossier.')}
};
E('co-r').onclick=async()=>{
  fin();dit('');let t;
  try{t=(await demande('ouvrir',()=>A.ouvrir())).texte}catch(x){return dit(x.code==='annule'?'':'Ce fichier ne s\'ouvre pas.')}
  try{prete=lisDocs(t)}catch{return dit('Ce fichier n\'est pas une sauvegarde du carnet.')}
  const n=c=>Object.keys(prete).filter(p=>p.startsWith(c)).length;
  dit(`Cette sauvegarde contient ${n('seances/')} séances et ${n('corps/')} jours de mesures. Elle remplacera tout ce que tu as saisi dans ce téléphone.`);E('co-c').hidden=false;
};
E('co-non').onclick=()=>{fin();dit('')};
E('co-oui').onclick=()=>{try{ecris(prete);localStorage.removeItem('carnet-saisie');location.reload()}catch{fin();dit('La restauration a échoué. Tes données n\'ont pas changé.')}};
}
