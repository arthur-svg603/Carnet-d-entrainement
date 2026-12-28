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

// --- Santé Connect, présenté comme le connecteur d'origine
let der=null;
const mcp={callTool:async(_,outil,i,opt)=>{
  if(outil==='clear_athlete_cache')return{payload:{}};
  if(outil==='get_wellness_data'){if(!A)throw{code:'sans_telephone'};const id='s'+ ++nReq;der=await demande(id,()=>A.sante(id,i.oldest,i.newest,!!opt?.cache?.refresh));return{payload:der.jours}}
  return{payload:(der?.courses||[]).filter(x=>x.date.slice(0,10)>=i.oldest)};
}};
window.claude={use:async n=>n==='mcp'?mcp:n==='db'&&docs?{doc,collection}:null};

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
carte.innerHTML=`<h3>Sauvegarde</h3><p class="soft">Tes données sont seulement dans ce téléphone. Crée une copie de temps en temps, et avant de changer de téléphone.</p>
<div class="two"><button type="button" id="co-s">Sauvegarder</button><button type="button" id="co-r">Restaurer</button></div>
<p class="soft" id="co-m" role="status"></p><div class="two" id="co-c" hidden><button type="button" id="co-non">Annuler</button><button type="button" class="go" id="co-oui">Remplacer</button></div>`;
document.getElementById('dico').before(carte);
const E=i=>document.getElementById(i),dit=t=>E('co-m').textContent=t;let prete=null;
const fin=()=>{prete=null;E('co-c').hidden=true};
if(!A)carte.hidden=true;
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
