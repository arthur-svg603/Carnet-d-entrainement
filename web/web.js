// Version iPhone : joue le rôle du téléphone Android avec ce que Safari sait faire.
{
const CLE='carnet-donnees',iOS=/iPhone|iPad|iPod/.test(navigator.userAgent)||/Mac/.test(navigator.userAgent)&&navigator.maxTouchPoints>1;
const telecharge=f=>{const a=document.createElement('a');a.href=URL.createObjectURL(f);a.download=f.name;a.click();setTimeout(()=>URL.revokeObjectURL(a.href),6e4)};
window.Android={
  charger:()=>{try{return localStorage.getItem(CLE)||'absent'}catch{return'illisible'}},
  ecrire:s=>{try{localStorage.setItem(CLE,s);return true}catch{return false}},
  sante:id=>setTimeout(()=>carnetReponse(id,{erreur:'web'})), // Apple Santé n'est pas accessible aux pages web
  garminLie:()=>false,
  sauver:(s,nom)=>{
    const f=new File([s],nom,{type:'application/json'}),fin=o=>carnetReponse('sauver',o);
    if(iOS&&navigator.canShare?.({files:[f]}))navigator.share({files:[f]}).then(()=>fin({}),e=>{if(e.name==='AbortError')fin({erreur:'annule'});else{telecharge(f);fin({})}});
    else{telecharge(f);fin({})}
  },
  ouvrir:()=>{
    const i=document.createElement('input'),fin=o=>carnetReponse('ouvrir',o);i.type='file';i.accept='.json,application/json';
    i.onchange=()=>i.files[0].text().then(texte=>fin({texte}),()=>fin({erreur:'lecture'}));i.oncancel=()=>fin({erreur:'annule'});i.click();
  }
};
navigator.storage?.persist?.().catch(()=>{}); // demande à Safari de ne jamais effacer les données
if('serviceWorker'in navigator)navigator.serviceWorker.register('sw.js').catch(()=>{});
if(!CSS.supports('color','light-dark(#fff,#000)'))alert('Le carnet demande iOS 17.5 ou plus récent. Mets ton iPhone à jour dans Réglages > Général > Mise à jour logicielle.');
// Dans Safari, les données sont séparées de celles de l'icône : on fait installer d'abord
else if(iOS&&!navigator.standalone&&!matchMedia('(display-mode:standalone)').matches){
  const d=document.createElement('dialog');d.id='installer';d.setAttribute('aria-labelledby','in-t');
  d.innerHTML=`<div style="padding:max(28px,env(safe-area-inset-top,0px)) 22px 28px;display:grid;gap:18px"><h2 id="in-t" tabindex="-1" autofocus style="outline:0">Installe le carnet</h2>
<p>Il s'ouvrira comme une app, même sans réseau.</p>
<ol style="margin:0;padding-left:22px;display:grid;gap:14px"><li>Appuie sur <b>Partager</b>, le carré avec une flèche vers le haut. S'il n'est pas visible, ouvre d'abord le menu <b>…</b> de Safari.</li>
<li>Choisis <b>Sur l'écran d'accueil</b>, puis <b>Ajouter</b>. Si une option propose de l'ouvrir comme une app, laisse-la activée.</li>
<li>Ferme Safari et ouvre <b>Carnet</b> depuis ton écran d'accueil.</li></ol>
<p class="soft">Passe toujours par l'icône : ce que tu notes dans Safari ne se retrouve pas dans l'app. Si tu as ouvert ce lien depuis Instagram ou une autre app, ouvre-le d'abord dans Safari.</p>
<button type="button">Juste regarder</button></div>`;
  d.querySelector('button').onclick=()=>d.close();document.body.append(d);d.showModal();
}
}
