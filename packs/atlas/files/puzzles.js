/* Original puzzle layouts and deterministic solvers; shared by game and verification. */
(function(root){
const D=[[0,-1],[1,0],[0,1],[-1,0]], clone=x=>JSON.parse(JSON.stringify(x));
function bfs(start,key,next,goal,limit=200000){let q=[start],seen=new Set([key(start)]),prev=[null],moves=[null];for(let i=0;i<q.length&&i<limit;i++){if(goal(q[i])){let a=[];for(let k=i;prev[k]!==null;k=prev[k])a.push(moves[k]);return a.reverse()}for(const [s,m] of next(q[i])){let k=key(s);if(!seen.has(k)){seen.add(k);q.push(s);prev.push(i);moves.push(m)}}}return null}
const sokRows=[
['#######','#     #','# @$ .#','#     #','#     #','#     #','#######'],
['#######','#     #','# . . #','# $ $ #','#  @  #','#     #','#######'],
['#######','# .   #','# $ # #','#  @  #','# # $ #','#   . #','#######'],
['#######','#  .  #','#  $  #','# . $ #','#  @. #','#     #','#######'],
['#######','# . . #','# $ $ #','#  #  #','# @$ .#','#     #','#######']];
function sok(i){let rows=sokRows[i],walls=[],goals=[],boxes=[],p;rows.forEach((r,y)=>[...r].forEach((c,x)=>{let n=y*7+x;if(c==='#')walls.push(n);if(c==='.')goals.push(n);if(c==='$')boxes.push(n);if(c==='@')p=n}));return {kind:'sok',w:7,h:7,walls,goals,boxes,p}}
function sokMove(s,d){let t=clone(s),off=D[d][0]+D[d][1]*s.w,n=s.p+off;if(s.walls.includes(n))return null;let bi=s.boxes.indexOf(n);if(bi>=0){let nn=n+off;if(s.walls.includes(nn)||s.boxes.includes(nn))return null;t.boxes[bi]=nn}t.p=n;return t}
const sokDone=s=>s.boxes.every(n=>s.goals.includes(n));
function sokSolve(s){return bfs(s,s=>s.p+'|'+[...s.boxes].sort((a,b)=>a-b),s=>D.flatMap((_,d)=>{let t=sokMove(s,d);return t?[[t,d]]:[]}),sokDone)}
function feedback(code,guess){let exact=0,a=[],b=[];code.forEach((v,i)=>{if(v===guess[i])exact++;else{a.push(v);b.push(guess[i])}});let near=0;for(let v of a){let k=b.indexOf(v);if(k>=0){near++;b.splice(k,1)}}return {exact,near}}
function code(i){const codes=[[0,2,1],[3,0,2],[1,4,2,0],[4,1,4,2],[5,2,0,5]];return{kind:'code',secret:codes[i],colors:i===4?6:5,guess:codes[i].map(()=>0),history:[]}}
function codeCandidates(s){let out=[];function f(a){if(a.length===s.secret.length){if(s.history.every(h=>JSON.stringify(feedback(a,h.guess))===JSON.stringify(h.score)))out.push(a);return}for(let j=0;j<s.colors;j++)f([...a,j])}f([]);return out}
const slideBase=[
{p:12,len:2,axis:'h',name:'Rover'}, {p:3,len:3,axis:'v',name:'Longneck'}, {p:4,len:2,axis:'v',name:'Fernback'}, {p:24,len:2,axis:'h',name:'Supply cart'}, {p:28,len:2,axis:'h',name:'Sleeping twins'}, {p:0,len:2,axis:'h',name:'Scout cart'}, {p:19,len:2,axis:'v',name:'Leaf eater'}];
function occupied(s,except=-1){let a={};s.pieces.forEach((v,i)=>{if(i===except)return;for(let j=0;j<v.len;j++)a[v.p+j*(v.axis==='h'?1:6)]=i});return a}
function slideMove(s,i,sign){let t=clone(s),v=t.pieces[i],step=v.axis==='h'?1:6,n=v.p+sign*step,edge=sign<0?n:n+(v.len-1)*step;if(n<0||edge>=36||Math.floor(n/6)!==Math.floor((n+(v.len-1))/6)&&v.axis==='h')return null;if(v.axis==='h'&&Math.floor(n/6)!==Math.floor(v.p/6))return null;let occ=occupied(s,i);for(let j=0;j<v.len;j++)if(occ[n+j*step]!==undefined)return null;v.p=n;return t}
const slideDone=s=>s.pieces[0].p===16;
function slideSolve(s){return bfs(s,s=>s.pieces.map(p=>p.p).join(','),s=>s.pieces.flatMap((v,i)=>[-1,1].flatMap(d=>{let t=slideMove(s,i,d);return t?[[t,[i,d]]]:[]})),slideDone,250000)}
function slide(i){let s={kind:'slide',w:6,h:6,pieces:clone(slideBase)};if(i===0)s.pieces=s.pieces.slice(0,3);if(i===1)s.pieces=s.pieces.slice(0,5);if(i===3)s.pieces[3].p=25;if(i===4){s.pieces[5].p=1;s.pieces[4].p=27}return s}
const paths=[
[0,1,2,7,12,13,14,19,24],
[0,5,10,11,12,7,8,9,14,19,24],
[0,1,6,11,10,15,20,21,22,17,18,19,24],
[0,5,6,7,2,3,4,9,14,13,12,17,22,23,24],
[0,1,2,3,8,7,6,11,10,15,20,21,22,17,18,19,24]];
const rot=m=>((m<<1)&15)|(m>>3);
function pipe(i){let path=paths[i],target=Array(25).fill(5);for(let j=0;j<path.length;j++){let n=path[j],m=0;for(let v of [path[j-1],path[j+1]])if(v!==undefined){let dx=v%5-n%5,dy=Math.floor(v/5)-Math.floor(n/5);m|=1<<D.findIndex(([x,y])=>x===dx&&y===dy)}if(j===0)m|=8;if(j===path.length-1)m|=2;target[n]=m}let tiles=target.map((v,n)=>{for(let k=0;k<(n*3+i+1)%4;k++)v=rot(v);return v});return{kind:'pipe',w:5,h:5,tiles,target,path,pods:[path[Math.floor(path.length/3)],path[Math.floor(path.length*2/3)]]}}
function pipeFlow(s){let seen=new Set(),queue=[];if(s.tiles[0]&8){seen.add(0);queue.push(0)}for(let n of queue){for(let d=0;d<4;d++){if(!(s.tiles[n]&(1<<d)))continue;let x=n%5+D[d][0],y=Math.floor(n/5)+D[d][1],v=y*5+x;if(x>=0&&x<5&&y>=0&&y<5&&(s.tiles[v]&(1<<((d+2)%4)))&&!seen.has(v)){seen.add(v);queue.push(v)}}}return [...seen]}
function pipeDone(s){let flow=pipeFlow(s);return flow.includes(24)&&(s.tiles[24]&2)!==0&&s.pods.every(n=>flow.includes(n))}
function pipeHint(s){for(let n of s.path)if(s.tiles[n]!==s.target[n])return n;return null}
const rescuePaths=[
[14,15,16,17,18,19,20],
[14,15,16,9,10,11,18,19,20],
[14,15,8,9,10,17,24,25,26,19,20],
[14,7,8,9,16,23,24,25,18,19,20],
[14,15,22,23,16,9,10,11,18,25,26,27,20]];
function rescue(i){let path=rescuePaths[i],terrain=Array(35).fill('tree');path.forEach(n=>terrain[n]='trail');let hazards={};for(let k=2;k<path.length-1;k+=3){terrain[path[k]]=k%2?'rock':'water';hazards[path[k]]=terrain[path[k]]==='water'?'bridge':'clear'}let bends={};for(let j=1;j<path.length-1;j++){let a=path[j]-path[j-1],b=path[j+1]-path[j];if(a!==b){bends[path[j]]=D.findIndex(([x,y])=>x+y*7===b)}}for(let n of Object.keys(bends)){if(hazards[n]){delete hazards[n];terrain[n]='trail'}}let signs=Object.keys(bends).map(Number);let budget=Object.keys(hazards).length+signs.length;return {kind:'rescue',w:7,h:5,path,terrain,hazards,bends,budget,tools:{},start:path[0],end:path.at(-1)}}
function rescueRun(s){let n=s.start,d=D.findIndex(([x,y])=>x+y*s.w===s.path[1]-s.path[0]),route=[n],seen=new Set();for(let step=0;step<100;step++){if(n===s.end)return {win:true,route};let k=n+','+d;if(seen.has(k))return{win:false,route,reason:'They are walking in a circle. Turn one of the signs.'};seen.add(k);let t=s.tools[n];if(typeof t==='number')d=t;let x=n%s.w+D[d][0],y=Math.floor(n/s.w)+D[d][1],next=y*s.w+x;if(x<0||x>=s.w||y<0||y>=s.h)return{win:false,route,reason:'The trail ends here. A direction sign can turn them.'};let tile=s.terrain[next],tool=s.tools[next];if(tile==='tree')return{win:false,route,reason:'The trees block the route. Place a sign before this turn.'};if(tile==='water'&&tool!=='bridge')return{win:false,route,reason:'They need a bridge before crossing the stream.'};if(tile==='rock'&&tool!=='clear')return{win:false,route,reason:'Clear the fallen stones before they reach them.'};n=next;route.push(n)}return{win:false,route,reason:'Try another route.'}}
function rescueSolution(s){return {...s.hazards,...s.bends}}
function hanoi(){return{kind:'hanoi',pegs:[[5,4,3,2,1],[],[]]}}
function hanoiMove(s,a,b){if(a===b||!s.pegs[a].length)return null;let v=s.pegs[a].at(-1),top=s.pegs[b].at(-1);if(top&&top<v)return null;let t=clone(s);t.pegs[a].pop();t.pegs[b].push(v);return t}
const hanoiDone=s=>s.pegs[2].length===5;
function hanoiSolve(s){return bfs(s,s=>JSON.stringify(s.pegs),s=>[0,1,2].flatMap(a=>[0,1,2].flatMap(b=>{let t=hanoiMove(s,a,b);return t?[[t,[a,b]]]:[]})),hanoiDone)}
const A={D,clone,sok,sokMove,sokDone,sokSolve,feedback,code,codeCandidates,slide,slideMove,slideDone,slideSolve,pipe,rot,pipeFlow,pipeDone,pipeHint,rescue,rescueRun,rescueSolution,hanoi,hanoiMove,hanoiDone,hanoiSolve,make:(world,i)=>root.AtlasLayouts&&world===0?clone(root.AtlasLayouts.soks[i]):root.AtlasLayouts&&world===2?clone(root.AtlasLayouts.slides[i]):[sok,code,slide,pipe,rescue][world](i)};
if(typeof module!=='undefined')module.exports=A;root.AtlasPuzzles=A;
})(typeof window!=='undefined'?window:globalThis);
