(function () {
  'use strict';
  const app = window.CravanApp;
  const $ = id => document.getElementById(id);
  const states = new Map();
  const available = ['golden-crane', 'moon-rescue', 'paper-peak'];
  let packs = [], native = {}, imported = {}, online = false, filter = 'all', dialog = null, previousFocus = '';
  let billing = {configured:false,games:{}};
  let code = {held:false,until:0};      // an access code on this device; the app itself decides what it opens
  const esc = value => String(value).replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
  const size = n => n >= 1073741824 ? (n / 1073741824).toFixed(1) + ' GB' : Math.max(0, Math.ceil(n / 1048576)) + ' MB';
  const state = id => { if (!states.has(id)) states.set(id, {have:-1,busy:false,done:0,total:0,error:'',cancelled:false}); return states.get(id); };
  const pack = id => packs.find(p => p.id === id);
  const access = id => {
    if(id==='golden-crane')return {owned:true,free:true};
    const a=billing.games?.[id]||{owned:false,available:false};
    const bought=a.owned&&a.expiresAt!=null&&a.expiresAt<=Date.now()?{...a,owned:false,available:false}:a;
    return !bought.owned&&code.held&&code.until>Date.now()?{...bought,owned:true,byCode:true}:bought;
  };
  function priceLine(id) {
    const a=access(id);
    return a.free?'Free starter game':a.byCode?'Open with an access code':a.owned?'Purchased · Re-downloads are free':a.pending?'Purchase pending · Awaiting Google Play confirmation':a.price?a.price+' one-time · Free re-downloads':billing.configured?'One-time unlock · Price unavailable':'US$1.00 one-time · Coming soon';
  }
  function focusSaved(key) { const b = [...document.querySelectorAll('[data-focus]')].find(x => x.dataset.focus === key); if (b && !b.disabled) b.focus({preventScroll:true}); }
  function pull() {
    try { billing=typeof app.billing==='function'?JSON.parse(app.billing()):{configured:false,games:{}}; } catch(e) { billing={configured:false,games:{}}; }
    try { code=typeof app.access==='function'?{held:false,until:0,...JSON.parse(app.access())}:{held:false,until:0}; } catch(e) { code={held:false,until:0}; }
    $('access-code').hidden=typeof app.accessCode!=='function';
    $('access-code').textContent=code.held?'Access code is on':'Have an access code?';
    $('billing-status').textContent=code.held&&code.until<=Date.now()?'Connect to the internet, then choose Refresh library, to check your access code.':billing.message||'Golden Crane is free. Moon Rescue and Paper Peak will each be a one-time US$1 purchase.';
    try {
      const data = JSON.parse(app.installed()), transfers = JSON.parse(app.transfers());
      native = JSON.parse(app.nativeGames()); imported = JSON.parse(app.importedGames());
      packs.forEach(p => { const s=state(p.id); s.have=(data.packs||{})[p.id]??-1; s.busy=(data.busy||[]).includes(p.id); if (transfers[p.id]) Object.assign(s,transfers[p.id]); });
      $('storage').textContent = typeof data.free === 'number' ? size(data.free) + ' available' : '';
    } catch (e) { $('connection').textContent='Could not read device storage. Try reopening the app.'; }
  }
  function actions(p) {
    const s=state(p.id), result=[];
    if(s.busy) return [['cancel','Cancel download']];
    const a=access(p.id);
    if(!a.owned) {
      result.push(a.pending?['pending','Awaiting purchase confirmation']:a.available&&a.price?['buy','Unlock · '+a.price]:['unavailable',billing.configured?'Purchases unavailable':'Coming soon · US$1.00']);
      if(s.have>=0)result.push(['remove','Remove']);
      return result;
    }
    if(s.have>=0) result.push(['play','Play']);
    else if(native[p.id]!=null&&!imported[p.id]) result.push(['native','Play installed']);
    if(s.have<0||p.version>s.have) {
      const label=s.have>=0?'Update':s.cancelled?'Resume':'Download';
      const estimate=(s.have>=0||s.cancelled?'up to ':'')+size(p.bytes);
      result.push(['download',label+' · '+estimate]);
    }
    if(s.have>=0||native[p.id]!=null) result.push(['remove','Remove']);
    result.push(['rate',window.CravanRating.read(p.id)?window.CravanRating.read(p.id)+' ★':'☆']);
    return result;
  }
  function badge(p) { const s=state(p.id); return s.busy?'Downloading':!access(p.id).owned?(access(p.id).pending?'Purchase pending':size(p.bytes)+' · Unlock to play'):s.have>=0?(p.version>s.have?'Update available':'Ready to play'):native[p.id]!=null?'Installed separately':size(p.bytes)+' download'; }
  function render() {
    const focus=document.activeElement?.dataset.focus;
    $('all-count').textContent=packs.length;
    $('downloaded-count').textContent=packs.filter(p=>state(p.id).have>=0).length;
    $('all').setAttribute('aria-pressed',filter==='all'); $('downloaded').setAttribute('aria-pressed',filter==='downloaded');
    const shown=packs.filter(p=>filter==='all'||state(p.id).have>=0||state(p.id).busy);
    $('empty').hidden=shown.length>0;
    $('games').innerHTML=shown.map(p=>{
      const s=state(p.id); let art='covers/'+p.id+'.jpg'; try { art=app.coverUrl(p.id)||art; } catch(e) {}
      return '<article class="card" data-game="'+p.id+'" aria-labelledby="title-'+p.id+'"><div class="art"><img src="'+esc(art)+'" alt="" loading="lazy"><span class="badge">'+badge(p)+'</span></div><div class="card-content"><h3 id="title-'+p.id+'">'+esc(p.title)+'</h3><p class="blurb">'+esc(p.blurb||'')+'</p><p class="price">'+esc(priceLine(p.id))+'</p><p class="meta">'+p.levels+' levels · '+p.pages+' places to explore · v'+esc(p.versionName||p.version)+'</p><div class="download-status" '+(s.busy?'':'hidden')+'><progress max="100" value="0" aria-label="Download '+esc(p.title)+'"></progress><span></span></div><p class="error" role="status">'+esc(s.error)+'</p>'+(s.cancelled?'<p class="cancel-note">Download paused. Completed files are kept for next time.</p>':'')+'<div class="actions">'+actions(p).map(([a,label],i)=>'<button data-id="'+p.id+'" data-action="'+a+'" data-focus="'+p.id+'-'+a+'" class="'+(a==='rate'?'rate':i===0?'primary':'quiet')+'" '+(a==='pending'||a==='unavailable'?'disabled':a==='download'&&!online?'disabled title="Connect to the internet and refresh the library"':'')+' aria-label="'+esc(a==='rate'?'Rate '+p.title:label+' '+p.title)+'">'+esc(label)+'</button>').join('')+'</div></div></article>';
    }).join('');
    document.querySelectorAll('.card .art img').forEach(img => {
      img.onerror = () => {
        img.onerror = null;
        img.src = 'covers/' + img.closest('[data-game]').dataset.game + '.jpg';
      };
    });
    shown.forEach(p=>updateProgress(p.id));
    if(focus)focusSaved(focus);
  }
  function updateProgress(id) {
    const el=document.querySelector('[data-game="'+id+'"] .download-status'); if(!el)return;
    const s=state(id); el.hidden=!s.busy;
    el.querySelector('progress').value=s.total?Math.max(0,Math.min(100,100*s.done/s.total)):0;
    el.querySelector('span').textContent=s.total?size(s.done)+' / '+size(s.total):'Waiting to download…';
  }
  // Shown once, on the first online visit. Nothing large is downloaded until someone agrees to it.
  function offerStarter(p) {
    dialog='starter';previousFocus='golden-crane-download';
    $('dialog-eyebrow').textContent='YOUR FREE STARTER GAME';
    $('dialog-title').textContent='Download '+p.title+'?';
    $('dialog-text').textContent='It is free and takes '+size(p.bytes)+'. Wi-Fi is best. After it downloads you can play without internet.';
    $('keep').textContent='Not now';$('remove').textContent='Download';
    $('keep').className='quiet';$('remove').className='primary';
    openDialog($('remove'));
  }
  function openDialog(first) {
    $('veil').hidden=false;document.querySelector('main').inert=true;document.querySelector('header').inert=true;first.focus();
  }
  function closeDialog(remove) {
    if(!dialog)return;const id=dialog;dialog=null;$('veil').hidden=true;
    document.querySelector('main').inert=false;document.querySelector('header').inert=false;
    if(id==='starter'){if(remove)app.downloadDefault();else app.declineDefault();}
    else if(remove){state(id).error='';app.remove(id);}
    pull();render();focusSaved(previousFocus);
  }
  function act(id,action) {
    const p=pack(id);if(!p||dialog)return;const s=state(id);
    if(action==='buy'&&access(id).available&&!access(id).owned){app.buy(id);}
    else if(action==='play'&&access(id).owned&&!s.busy)app.play(id);
    else if(action==='native')app.playNative(id);
    else if(action==='download'&&access(id).owned&&online&&!s.busy){Object.assign(s,{busy:true,error:'',cancelled:false,done:0,total:0});app.download(id,p.path);render();focusSaved(id+'-cancel');}
    else if(action==='cancel'){app.cancel(id);}
    else if(action==='rate')CravanRating.open(id,p.title,()=>{render();focusSaved(id+'-rate');});
    else if(action==='remove'&&!s.busy){
      dialog=id;previousFocus=id+'-remove';
      $('dialog-title').textContent='Remove '+p.title+'?';
      $('dialog-text').textContent='This frees the game’s storage. Your saved progress and ratings stay on this device. Any purchased unlock stays yours; re-download using the same Google Play account at no extra charge.';
      $('dialog-eyebrow').textContent='MAKE ROOM FOR MORE';$('keep').textContent='Keep game';$('remove').textContent='Remove game';
      $('keep').className='primary';$('remove').className='danger';
      openDialog($('keep'));
    }
  }
  window.shelf={
    onCatalog(text,isOnline){
      try { const c=typeof text==='string'?JSON.parse(text):text;
        if(!c||!Array.isArray(c.packs))throw Error('catalog');
        const valid=c.packs.filter(p=>p&&available.includes(p.id)&&typeof p.title==='string'&&p.path==='packs/'+p.id+'/'&&Number.isInteger(p.version)&&p.version>=0&&Number.isFinite(p.bytes)&&p.bytes>=0&&Number.isInteger(p.levels)&&Number.isInteger(p.pages));
        if(!valid.length||new Set(valid.map(p=>p.id)).size!==valid.length)throw Error('empty catalog');
        packs=valid.sort((a,b)=>available.indexOf(a.id)-available.indexOf(b.id));online=!!isOnline;
        $('connection').textContent=online?'Library up to date':'Offline · Downloaded games are ready';
      } catch(e) {online=false;$('connection').textContent='Library unavailable. Check your connection and refresh.';}
      $('refresh').disabled=false;pull();render();
      if(online&&!dialog&&!CravanRating.active()&&pack('golden-crane')&&typeof app.offerDefault==='function'&&app.offerDefault())offerStarter(pack('golden-crane'));
    },
    onProgress(id,done,total){const s=state(id);const wasBusy=s.busy;Object.assign(s,{busy:true,done,total});if(!wasBusy)render();else updateProgress(id);},
    onDone(id,v){Object.assign(state(id),{busy:false,have:v,error:'',cancelled:false});pull();render();},
    onError(id,message){Object.assign(state(id),{busy:false,error:message});pull();render();},
    onCancelled(id){Object.assign(state(id),{busy:false,cancelled:true});pull();render();},
    refreshState(){pull();render();},
    back(){if(CravanRating.active()){window.ppBack();return true;}if(dialog){closeDialog(false);return true;}if(filter!=='all'){filter='all';render();$('all').focus();return true;}return false;}
  };
  document.addEventListener('click',e=>{
    if(CravanRating.active())return;
    const b=e.target.closest('button');if(!b)return;
    if(b.id==='keep')closeDialog(false);else if(b.id==='remove')closeDialog(true);
    else if(dialog)return;
    else if(b.id==='refresh'){$('connection').textContent='Checking for updates…';b.disabled=true;app.refresh();}
    else if(b.id==='privacy'){if(typeof app.privacy==='function')app.privacy();else location.href='privacy.html';}
    else if(b.id==='access-code'){if(typeof app.accessCode==='function')app.accessCode();}
    else if(b.id==='restore-purchases'){if(typeof app.restorePurchases==='function')app.restorePurchases();}
    else if(b.id==='all'||b.id==='downloaded'){filter=b.id;render();}
    else if(b.dataset.action)act(b.dataset.id,b.dataset.action);
  });
  // Remote / keyboard support remains available alongside touch.
  document.addEventListener('keydown',e=>{
    if(CravanRating.active())return;
    if(e.key==='Escape'||e.key==='Backspace'){e.preventDefault();if(!shelf.back())app.exit();return;}
    const candidates=[...(dialog?$('veil'):document).querySelectorAll('button:not(:disabled)')].filter(b=>b.getClientRects().length&&(!b.closest('.veil')||dialog));
    if(dialog&&e.key==='Tab'){e.preventDefault();const i=candidates.indexOf(document.activeElement);candidates[(i+(e.shiftKey?-1:1)+candidates.length)%candidates.length]?.focus();return;}
    if(e.key==='Enter'||e.key===' '){e.preventDefault();if(e.repeat)return;(document.activeElement?.tagName==='BUTTON'?document.activeElement:candidates[0])?.click();return;}
    if(!['ArrowLeft','ArrowRight','ArrowUp','ArrowDown'].includes(e.key))return;e.preventDefault();
    const current=document.activeElement;if(!candidates.includes(current)){candidates[0]?.focus();return;}
    // Left and right stay on the same row, or go to the card beside this one; otherwise they stay put. Up and down go to the nearest row.
    const horizontal=e.key==='ArrowLeft'||e.key==='ArrowRight',sign=e.key==='ArrowLeft'||e.key==='ArrowUp'?-1:1;
    const box=b=>{const r=b.getBoundingClientRect();return{b,top:r.top,bottom:r.bottom,x:r.left+r.width/2,y:r.top+r.height/2};};
    const sameRow=(p,q)=>p.top<q.bottom&&q.top<p.bottom,card=b=>b.closest('[data-game]');
    const beside=b=>{const c=card(b),d=card(current);return !!c&&!!d&&c!==d&&sameRow(c.getBoundingClientRect(),d.getBoundingClientRect());};
    const from=box(current),off=t=>(horizontal?t.x-from.x:t.y-from.y)*sign,cross=t=>Math.abs(horizontal?t.y-from.y:t.x-from.x);
    let choices=candidates.filter(b=>b!==current).map(box).filter(t=>off(t)>4&&(horizontal?sameRow(t,from)||beside(t.b):!sameRow(t,from)));
    if(horizontal){const row=choices.filter(t=>sameRow(t,from));if(row.length)choices=row;}
    else if(choices.length){const near=choices.reduce((a,t)=>off(t)<off(a)?t:a);choices=choices.filter(t=>sameRow(t,near));}
    const best=choices.reduce((a,t)=>!a||off(t)+cross(t)*3<off(a)+cross(a)*3?t:a,null)?.b;
    best?.focus();
  });
  if(!app){$('connection').textContent='Open this library in the Cravan Adventures app.';return;}
  if(app.device()==='tv'){document.body.classList.add('tv');$('hint').textContent='Arrows to browse · OK to choose · Back to return';}
  try{shelf.onCatalog(app.cached(),false);}catch(e){}
  app.refresh();
})();
