#!/usr/bin/env python3
"""Local browser preview of tablet controls. Library storage is a test double;
use PackStoreTest and an Android device to test native storage/downloads.
"""
from http.server import ThreadingHTTPServer, SimpleHTTPRequestHandler
from pathlib import Path
from urllib.parse import urlparse, parse_qs
import json, os
ROOT=Path(__file__).resolve().parents[2]
CAT=json.loads((ROOT/'catalog.json').read_text())
IDS={p['id'] for p in CAT['packs']}
class Preview(SimpleHTTPRequestHandler):
 def __init__(self,*args,**kwargs):super().__init__(*args,directory=str(ROOT),**kwargs)
 def send(self,text):
  body=text.encode();self.send_response(200);self.send_header('Content-Type','text/html; charset=utf-8');self.send_header('Content-Length',str(len(body)));self.end_headers();self.wfile.write(body)
 def do_GET(self):
  url=urlparse(self.path)
  if url.path=='/rating-regression':
   self.send((Path(os.environ['CRAVAN_COMPAT_DIR'])/'rating-regression.html').read_text());return
  if url.path=='/tablet':
   game=parse_qs(url.query).get('game',['golden-crane'])[0]
   if game not in IDS:self.send_error(404);return
   buttons=''.join('<button data-key="'+key+'">'+label+'</button>' for key,label in [('map','Map'),('ArrowLeft','←'),('ArrowUp','↑'),('ArrowDown','↓'),('ArrowRight','→'),('Enter','OK')])
   self.send('<!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1"><style>html,body{margin:0;width:100%;height:100%;background:#101d2c}iframe{width:100%;height:calc(100% - 68px);border:0;display:block}nav{height:68px;display:flex;align-items:center;gap:8px;padding:0 12px}button{flex:1;height:52px;font:600 16px system-ui;background:#243f50;border:1px solid #5c7583;color:white;border-radius:8px}</style></head><body><iframe title="'+game+'" src="/tablet-pack/'+game+'/index.html?tv=1&tablet=1"></iframe><nav><button id="library">Library</button>'+buttons+'</nav><script>document.querySelector("nav").onclick=e=>{if(e.target.id==="library"){location.href="/library";return;}const key=e.target.dataset.key;if(!key)return;const f=document.querySelector("iframe");if(key==="map"){const r=f.contentWindow.cravanOpenMap();if(r==="locked"){e.target.textContent="Find the map first";setTimeout(()=>e.target.textContent="Map",2500);}return;}let d=f.contentDocument;d.dispatchEvent(new KeyboardEvent("keydown",{key,bubbles:true,cancelable:true}));};</script></body></html>');return
  if url.path=='/library':
   html=(ROOT/'android/app/src/main/assets/library/index.html').read_text()
   fixture='''window.fixtureInstalled=JSON.parse(localStorage.fixtureInstalled||"{}");const fixtureSave=()=>{localStorage.fixtureInstalled=JSON.stringify(fixtureInstalled);};window.CravanApp={device:()=>"tablet",base:()=>"/",cached:()=>JSON.stringify(CATALOG),installed:()=>JSON.stringify({packs:fixtureInstalled,busy:[],free:8e9}),offerDefault:()=>!localStorage.fixtureAsked&&fixtureInstalled['golden-crane']==null,declineDefault:()=>{localStorage.fixtureAsked=1;},downloadDefault:()=>{localStorage.fixtureAsked=1;CravanApp.download('golden-crane');},transfers:()=>"{}",nativeGames:()=>"{}",importedGames:()=>"{}",coverUrl:id=>"/packs/"+id+"/cover.jpg",refresh:()=>setTimeout(()=>shelf.onCatalog(CATALOG,true),0),play:id=>location.href="/tablet?game="+id,download:id=>{fixtureInstalled[id]=CATALOG.packs.find(p=>p.id===id).version;fixtureSave();shelf.onDone(id,fixtureInstalled[id]);},remove:id=>{delete fixtureInstalled[id];fixtureSave();setTimeout(()=>shelf.refreshState(),0)},cancel:()=>{},exit:()=>{}};'''.replace('CATALOG',json.dumps(CAT))
   mode=parse_qs(url.query).get('billing',['owned'])[0]
   bill={'configured':mode!='unconfigured','message':'TEST PREVIEW — no real purchases or charges.','games':{id:{'owned':mode=='owned','pending':mode=='pending','available':mode not in ['pending','unconfigured'],'price':'$1.00' if mode!='unconfigured' else ''} for id in ['moon-rescue','paper-peak']}}
   fixture+='window.fixtureBilling='+json.dumps(bill)+';CravanApp.billing=()=>JSON.stringify(fixtureBilling);CravanApp.buy=id=>{window.fixtureLastPurchase=id;fixtureBilling.message="TEST ONLY: Google Play checkout requested for "+id+". No charge was made.";shelf.refreshState();};CravanApp.restorePurchases=()=>{fixtureBilling.message="TEST ONLY: purchase restore requested. No Google account was contacted.";shelf.refreshState();};'
   fixture+='CravanApp.access=()=>localStorage.fixtureCode||"{}";CravanApp.accessCode=()=>{if(localStorage.fixtureCode){if(confirm("PREVIEW: turn the access code off?"))delete localStorage.fixtureCode;}else if(prompt("PREVIEW: type anything to pretend a correct access code was entered"))localStorage.fixtureCode=JSON.stringify({held:true,until:Date.now()+6048e5});shelf.refreshState();};'
   html=html.replace('<head>','<head><base href="/android/app/src/main/assets/library/"><script>'+fixture+'</script>')
   html=html.replace('<body>','<body><aside style="padding:8px 20px;background:#f3d689;color:#14201b;font:700 14px system-ui">Developer preview — simulated storage and billing; no payments</aside>')
   self.send(html);return
  if url.path.startswith('/tablet-pack/'):
   parts=url.path.split('/');game=parts[2]
   if game not in IDS:self.send_error(404);return
   rel='/'.join(parts[3:]);path=(ROOT/'packs'/game/'files'/rel).resolve()
   if not path.is_relative_to(ROOT/'packs'/game/'files'):self.send_error(403);return
   if rel=='index.html':
    compat=Path(os.environ.get('CRAVAN_COMPAT_DIR','/nonexistent'))/(game+'.html')
    html=(compat.read_text() if compat.is_file() else path.read_text()).replace('<head>','<head><script>window.PaperPeakApp={close:()=>parent.location.href="/library"};</script>',1)
    html += '<script src="/android/app/src/main/assets/tablet.js"></script><script src="/android/app/src/main/assets/tablet-map-pan.js"></script>'
    self.send(html);return
   self.path='/packs/'+game+'/files/'+rel
  super().do_GET()
if __name__=='__main__':
 print('Tablet preview: http://127.0.0.1:8766/library',flush=True)
 ThreadingHTTPServer(('127.0.0.1',8766),Preview).serve_forever()
