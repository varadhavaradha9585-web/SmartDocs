const $=id=>document.getElementById(id);
const esc=s=>(s||'').replace(/[&<>"]/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;'}[c]));
const COL={Finance:'#16a34a',Legal:'#9333ea',Technical:'#2563eb',HR:'#ea580c',General:'#64748b',Auto:'#94a3b8'};
const ICON={pdf:'📕',docx:'📘',txt:'📝',md:'📑',csv:'📊',json:'🧩',html:'🌐',htm:'🌐',xml:'🌐',log:'📜'};
let cat='',fav=false,timer,me;
async function api(p,o){const r=await fetch('/api/'+p,o);if(r.status==401){location='/login.html';throw 0}return r}
(async()=>{const r=await fetch('/api/me');if(!r.ok){location='/login.html';return}me=await r.json();
  $('who').textContent='👤 '+me.username+(me.role=='ADMIN'?' · Admin':'');if(me.role=='ADMIN')$('reidx').classList.remove('hide');refresh()})();
async function logout(){await fetch('/api/logout',{method:'POST'});location='/login.html'}
async function reindex(){await api('reindex',{method:'POST'});refresh()}
function debounce(){clearTimeout(timer);timer=setTimeout(()=>refresh(),250)}
function setCat(c){cat=c;refresh()}
function toggleFav(){fav=!fav;refresh()}
function hl(t,terms){let s=esc(t);terms.forEach(w=>{if(w.length>1)s=s.replace(new RegExp('('+w.replace(/[.*+?^${}()|[\]\\]/g,'\\$&')+')','gi'),'<mark>$1</mark>')});return s}
const ago=t=>{const m=Math.round((Date.now()-t)/60000);return m<1?'just now':m<60?m+'m ago':m<1440?Math.round(m/60)+'h ago':Math.round(m/1440)+'d ago'};

async function refresh(log){
  const q=$('q').value.trim(),terms=q.toLowerCase().split(/\s+/);
  const [docs,s,act]=await Promise.all([
    api('docs?q='+encodeURIComponent(q)+'&cat='+encodeURIComponent(cat)+'&fav='+fav+(log?'&log=true':'')).then(r=>r.json()),
    api('stats').then(r=>r.json()),api('activity').then(r=>r.json())]);
  const S=[['📚','Documents',s.docs,'#eef2ff'],['🔤','Total words',s.words.toLocaleString(),'#fce7f3'],['🗂️','Indexed terms',s.terms.toLocaleString(),'#dcfce7'],['⏳','Processing',s.pending,'#fef3c7']];
  $('stats').innerHTML=S.map(x=>`<div class="card stat"><div class="ic" style="background:${x[3]}">${x[0]}</div><div><b>${x[2]}</b><span class="mu">${x[1]}</span></div></div>`).join('');
  const max=Math.max(1,...Object.values(s.byCategory));
  $('cats').innerHTML=`<button class="${cat==''?'on':''}" onclick="setCat('')"><span>All documents</span><span>${s.docs}</span></button>`+
    Object.entries(s.byCategory).map(([c,n])=>`<button class="${cat==c?'on':''}" onclick="setCat('${c}')"><span>● ${esc(c)}</span><span>${n}</span></button><div class="bar" style="margin-top:-2px"><i style="width:${n/max*100}%;background:${COL[c]||'#64748b'}"></i></div>`).join('');
  $('favbtn').classList.toggle('on',fav);$('favn').textContent=s.favorites;
  $('act').innerHTML=act.length?act.map(a=>`<div class="act"><b>${a.action.toLowerCase()}</b> ${esc(a.detail)}<br>${ago(a.time)}</div>`).join(''):'Nothing yet';
  $('list').innerHTML=docs.length?docs.map(d=>`<div class="doc"><div class="fi">${ICON[d.format]||'📄'}</div><div class="body">
    <h4 onclick="view(${d.id})">${hl(d.name,terms)}</h4>
    <span class="tag ${d.status=='INDEXED'?'ok':d.status=='FAILED'?'bad':'st'}">${d.status=='PROCESSING'?'⏳ processing':d.status.toLowerCase()}</span>
    <span class="tag" style="background:${COL[d.category]||'#64748b'}">${esc(d.category)}${d.auto?' · auto':''}</span>
    <span class="mu">${d.words} words · ${(d.size/1024).toFixed(1)} KB · ${ago(d.time)}${q?' · relevance '+d.score:''}</span>
    <div class="mu" style="margin:4px 0">${hl(d.snippet,terms)}</div>
    ${d.keywords.map(k=>`<span class="tag kw" onclick="$('q').value='${esc(k)}';refresh()">#${esc(k)}</span>`).join('')}</div>
    <button class="star ${d.favorite?'on':''}" onclick="star(${d.id},${!d.favorite})">★</button></div>`).join(''):'<p class="mu" style="text-align:center;padding:24px">No documents found. Upload some above ✨</p>';
  if(s.pending>0)setTimeout(refresh,1200)}

async function upload(files){
  $('uerr').textContent='';const bad=[];
  for(const f of files){
    const r=await(await api('docs?name='+encodeURIComponent(f.name)+'&category='+encodeURIComponent($('ucat').value),{method:'POST',body:f})).json();
    if(r.rejected&&r.rejected.length)bad.push(f.name)}
  if(bad.length)$('uerr').textContent='Unsupported format skipped: '+bad.join(', ');
  $('file').value='';refresh()}
const dz=$('drop');['dragover','dragenter'].forEach(e=>dz.addEventListener(e,x=>{x.preventDefault();dz.classList.add('over')}));
['dragleave','drop'].forEach(e=>dz.addEventListener(e,x=>{x.preventDefault();dz.classList.remove('over')}));
dz.addEventListener('drop',e=>upload(e.dataTransfer.files));

async function star(id,v){await api('docs/'+id+'?favorite='+v,{method:'PATCH'});refresh()}
function closeM(){$('modal').style.display='none'}
async function view(id){
  const d=await(await api('docs/'+id)).json(),terms=$('q').value.toLowerCase().split(/\s+/);
  $('mbody').innerHTML=`<div class="row" style="justify-content:space-between"><h3 style="margin:0">${ICON[d.format]||'📄'} ${esc(d.name)}</h3><button class="ghost" onclick="closeM()">✕</button></div>
  <p class="mu">${d.words} words · uploaded by ${esc(d.owner)} · Category:
  <select onchange="recat(${id},this.value)">${['Finance','Legal','Technical','HR','General'].map(c=>`<option ${c==d.category?'selected':''}>${c}</option>`).join('')}</select></p>
  <div>${d.keywords.map(k=>`<span class="tag kw">#${esc(k)}</span>`).join('')}</div>
  <pre>${hl(d.text||'(still processing…)',terms)}</pre>
  ${d.similar.length?`<p><b>Similar documents</b><br>${d.similar.map(s=>`<a href="#" onclick="view(${s.id});return false">${esc(s.name)}</a>`).join(' · ')}</p>`:''}
  <div class="row"><a href="/api/docs/${id}/download"><button class="ghost" type="button">⬇ Download original</button></a><button class="danger" onclick="del(${id})">Delete</button></div>`;
  $('modal').style.display='flex'}
async function recat(id,c){await api('docs/'+id+'?category='+c,{method:'PATCH'});refresh()}
async function del(id){if(!confirm('Delete this document?'))return;await api('docs/'+id,{method:'DELETE'});closeM();refresh()}
