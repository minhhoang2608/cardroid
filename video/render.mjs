// node render.mjs check            -> a contact sheet frame per moment in ./out
// node render.mjs <file.mp4>       -> the video (Chrome draws and encodes; no other tools)
import {spawn} from 'node:child_process';import fs from 'node:fs';import path from 'node:path';import os from 'node:os';import {pathToFileURL,fileURLToPath} from 'node:url';
const here=path.dirname(fileURLToPath(import.meta.url)),arg=process.argv[2],outDir=process.argv[3]||here,FPS=+(process.env.FPS||25),W=+(process.env.W||1920),H=+(process.env.H||1080),PAGE=process.env.PAGE||'huong-dan.html';
const prof=fs.mkdtempSync(path.join(os.tmpdir(),'cdv'));
const ch=spawn('C:/Program Files/Google/Chrome/Application/chrome.exe',['--headless=new','--remote-debugging-port=0','--user-data-dir='+prof,'--no-first-run','--hide-scrollbars','--allow-file-access-from-files','--window-size='+W+','+H+'','about:blank'],{stdio:'ignore'});
let port;for(let i=0;i<100&&!port;i++){await new Promise(r=>setTimeout(r,200));try{port=fs.readFileSync(path.join(prof,'DevToolsActivePort'),'utf8').split('\n')[0]}catch{}}
async function open(url){const j=await(await fetch(`http://127.0.0.1:${port}/json/new?${encodeURIComponent(url)}`,{method:'PUT'})).json();const ws=new WebSocket(j.webSocketDebuggerUrl);await new Promise(r=>ws.onopen=r);let id=0,w=new Map;ws.onmessage=e=>{const m=JSON.parse(e.data);if(w.has(m.id)){const[a,b]=w.get(m.id);w.delete(m.id);m.error?b(Error(JSON.stringify(m.error))):a(m.result)}};
 const c=(method,params={})=>new Promise((a,b)=>{w.set(++id,[a,b]);ws.send(JSON.stringify({id,method,params}))});
 c.ev=async x=>{const r=await c('Runtime.evaluate',{expression:x,awaitPromise:true,returnByValue:true});if(r.exceptionDetails)throw Error(JSON.stringify(r.exceptionDetails).slice(0,800));return r.result.value};return c}
try{
const pg=await open(pathToFileURL(path.join(here,PAGE)).href);await pg('Emulation.setDeviceMetricsOverride',{width:W,height:H,deviceScaleFactor:1,mobile:false});
await new Promise(r=>setTimeout(r,1500));await pg.ev('Promise.all([document.fonts.load("20px B"),document.fonts.load("20px V"),document.fonts.load("600 20px V")]).then(()=>1)');
const total=await pg.ev('TOTAL');console.log('seconds',total);
const shot=async(t,q=92)=>(await pg.ev(`render(${t});1`),(await pg('Page.captureScreenshot',{format:'jpeg',quality:q})).data);
if(arg==='check'){fs.mkdirSync(outDir,{recursive:true});const ds=await pg.ev('S.map(s=>s.d)');let a=0,k=0;for(const d of ds){for(const f of [.08,.2,.32,.44,.56,.68,.8,.92]){fs.writeFileSync(path.join(outDir,`c${String(k++).padStart(3,'0')}.jpg`),Buffer.from(await shot(a+d*f,85),'base64'))}a+=d}
 console.log('overflow',await pg.ev(`(()=>{let a=0,r=[];for(const s of S){for(const f of [.5,.8]){render(a+s.d*f);const x=document.querySelector('.txt');if(x&&x.scrollHeight>1010)r.push(s.h+x.scrollHeight);document.querySelectorAll('.pg').forEach(p=>{if(p.scrollHeight>p.clientHeight+1)r.push('phone '+s.h+p.scrollHeight)})}a+=s.d}return r.join()})()`))}
else{
const en=await open(pathToFileURL(path.join(here,PAGE)).href);await new Promise(r=>setTimeout(r,1000));await pg('Page.bringToFront');
await en.ev(`window.chunks=[];window.desc=null;window.err='';window.enc=new VideoEncoder({output:(c,m)=>{if(m.decoderConfig&&m.decoderConfig.description)desc=new Uint8Array(m.decoderConfig.description);const b=new Uint8Array(c.byteLength);c.copyTo(b);chunks.push([b,c.type=='key'])},error:e=>err=String(e)});
enc.configure({codec:'avc1.640028',width:${W},height:${H},bitrate:${process.env.BR||4e6},contentHint:'text',bitrateMode:'variable',framerate:${FPS},avc:{format:'avc'},latencyMode:'quality'});
window.yuv=d=>{const W=${W},H=${H},o=new Uint8Array(W*H*1.5);let k=0,u=W*H,v=u+W*H/4;for(let y=0;y<H;y++)for(let x=0;x<W;x++){const i=k*4,r=d[i],g=d[i+1],b=d[i+2];o[k++]=16.5+.18259*r+.61423*g+.06201*b;if(!(y&1)&&!(x&1)){o[u++]=128.5-.10064*r-.33857*g+.43922*b;o[v++]=128.5+.43922*r-.39894*g-.04027*b}}return o};
window.add=async(b64,n)=>{const bm=await createImageBitmap(await(await fetch('data:image/jpeg;base64,'+b64)).blob());window.g2=window.g2||Object.assign(document.createElement('canvas'),{width:${W},height:${H}}).getContext('2d',{willReadFrequently:true});g2.drawImage(bm,0,0);const px=g2.getImageData(0,0,${W},${H});const f=new VideoFrame(yuv(px.data),{format:'I420',codedWidth:${W},codedHeight:${H},colorSpace:{primaries:'bt709',transfer:'bt709',matrix:'bt709',fullRange:false},timestamp:Math.round(n*1e6/${FPS})});enc.encode(f,{keyFrame:n%${process.env.GOP||50}==0});f.close();bm.close();while(enc.encodeQueueSize>4)await new Promise(r=>setTimeout(r,2));return err};1`);
const N=process.argv[4]?+process.argv[4]:Math.round(total*FPS);const t0=Date.now();
for(let n=0;n<N;n++){const e=await en.ev(`add('${await shot(n/FPS)}',${n})`);if(e)throw Error(e);if(n%250==0)console.log(n,N,Math.round((Date.now()-t0)/1000)+'s')}
await en.ev('enc.flush().then(()=>1)');
const toB=`(u=>{let s='';for(let i=0;i<u.length;i+=32768)s+=String.fromCharCode.apply(0,u.subarray(i,i+32768));return btoa(s)})`;
const avcC=Buffer.from(await en.ev(toB+'(desc)'),'base64');const sizes=JSON.parse(await en.ev('JSON.stringify(chunks.map(c=>[c[0].length,c[1]?1:0]))'));const data=[];
for(let i=0;i<sizes.length;i++)data.push(Buffer.from(await en.ev(toB+`(chunks[${i}][0])`),'base64'));
let aac=null;
if(process.env.AUDIO){const w=fs.readFileSync(process.env.AUDIO);const pcm=w.subarray(44);
 await en.ev('window.pcm=[];1');for(let i=0;i<pcm.length;i+=960000)await en.ev(`pcm.push(Uint8Array.from(atob('${pcm.subarray(i,i+960000).toString('base64')}'),c=>c.charCodeAt(0)));1`);
 await en.ev(`window.ac=[];window.ad=null;(async()=>{const e=new AudioEncoder({output:(c,m)=>{if(m&&m.decoderConfig&&m.decoderConfig.description)ad=new Uint8Array(m.decoderConfig.description);const b=new Uint8Array(c.byteLength);c.copyTo(b);ac.push(b)},error:x=>err=String(x)});e.configure({codec:'mp4a.40.2',sampleRate:48000,numberOfChannels:2,bitrate:192000});
 let n=0;for(const p of pcm){const f=p.byteLength/4;e.encode(new AudioData({format:'s16',sampleRate:48000,numberOfFrames:f,numberOfChannels:2,timestamp:Math.round(n*1e6/48000),data:p}));n+=f}await e.flush();return 1})()`);
 const er=await en.ev('err');if(er)throw Error(er);const k=await en.ev('ac.length');aac={asc:Buffer.from(await en.ev(toB+'(ad)'),'base64'),f:[]};for(let i=0;i<k;i++)aac.f.push(Buffer.from(await en.ev(toB+`(ac[${i}])`),'base64'));console.log('audio frames',k)}
const u32=(...a)=>{const b=Buffer.alloc(a.length*4);a.forEach((x,i)=>b.writeUInt32BE(x>>>0,i*4));return b},u16=(...a)=>{const b=Buffer.alloc(a.length*2);a.forEach((x,i)=>b.writeUInt16BE(x,i*2));return b};
const box=(t,...p)=>{const d=Buffer.concat(p);return Buffer.concat([u32(d.length+8),Buffer.from(t),d])};const fb=(t,...p)=>box(t,u32(0),...p);
const M=[u32(0x10000,0,0,0,0x10000,0,0,0,0x40000000)];const ts=FPS*512,dur=N*512,ms=Math.round(N/FPS*1000);
const ftyp=box('ftyp',Buffer.from('isom'),u32(512),Buffer.from('isomavc1mp41'));
const d=(t,b)=>Buffer.concat([Buffer.from([t,b.length]),b]);const esds=()=>d(3,Buffer.concat([u16(2),Buffer.from([0]),d(4,Buffer.concat([Buffer.from([0x40,0x15,0,0,0]),u32(192000,192000),d(5,aac.asc)])),d(6,Buffer.from([2]))]));
const ac=[];if(aac){let k=0;const secs=Math.ceil(N/FPS);for(let q=0;q<secs;q++){const to=q==secs-1?aac.f.length:Math.min(aac.f.length,Math.ceil((q+1)*48000/1024));if(to>k)ac.push(to-k);k=to}}
const moov=(vo,ao)=>box('moov',fb('mvhd',u32(0,0,1000,ms,0x10000),u16(0x100,0),u32(0,0),...M,u32(0,0,0,0,0,0,3)),
 box('trak',box('tkhd',u32(3),u32(0,0,1,0,ms,0,0),u16(0,0,0,0),...M,u32(W<<16,H<<16)),
 box('mdia',fb('mdhd',u32(0,0,ts,dur),u16(0x55c4,0)),fb('hdlr',u32(0),Buffer.from('vide'),u32(0,0,0),Buffer.from('Video\0')),
 box('minf',box('vmhd',u32(1),u16(0,0,0,0)),box('dinf',fb('dref',u32(1),box('url ',u32(1)))),
 box('stbl',fb('stsd',u32(1),box('avc1',u32(0),u16(0,1),u32(0,0,0,0),u16(W,H),u32(0x480000,0x480000,0),u16(1),Buffer.alloc(32),u16(24,0xffff),box('avcC',avcC),box('colr',Buffer.from('nclx'),u16(1,1,1),Buffer.from([0])))),
 fb('stts',u32(1,N,512)),fb('stss',u32(sizes.filter(s=>s[1]).length,...sizes.map((s,i)=>s[1]?i+1:0).filter(Boolean))),fb('stsc',N%FPS?u32(2,1,FPS,1,vo.length,N%FPS,1):u32(1,1,FPS,1)),fb('stsz',u32(0,N,...sizes.map(s=>s[0]))),fb('stco',u32(vo.length,...vo)))))),...(aac?[box('trak',box('tkhd',u32(3),u32(0,0,2,0,ms,0,0),u16(0,0,0x100,0),...M,u32(0,0)),
 box('mdia',fb('mdhd',u32(0,0,48000,aac.f.length*1024),u16(0x55c4,0)),fb('hdlr',u32(0),Buffer.from('soun'),u32(0,0,0),Buffer.from('Audio ')),
 box('minf',box('smhd',u32(0,0)),box('dinf',fb('dref',u32(1),box('url ',u32(1)))),
 box('stbl',fb('stsd',u32(1),box('mp4a',u32(0),u16(0,1),u32(0,0),u16(2,16),u32(0),u32(48000*65536),fb('esds',esds()))),
 fb('stts',u32(1,aac.f.length,1024)),fb('stsc',u32(ac.length,...ac.flatMap((c,i)=>[i+1,c,1]))),fb('stsz',u32(0,aac.f.length,...aac.f.map(x=>x.length))),fb('stco',u32(ao.length,...ao))))))]:[]));
if(sizes.length!==N)throw Error('frames '+sizes.length+' '+N);
const vc=Math.ceil(N/FPS),zero=n=>Array(n).fill(0);const base=ftyp.length+moov(zero(vc),zero(ac.length)).length+8;
const vo=[],ao=[],md=[];let pos=base,k=0;const add=b=>{md.push(b);pos+=b.length};
for(let q=0;q<vc;q++){vo.push(pos);data.slice(q*FPS,(q+1)*FPS).forEach(add);if(q<ac.length){ao.push(pos);aac.f.slice(k,k+ac[q]).forEach(add);k+=ac[q]}}
fs.writeFileSync(arg,Buffer.concat([ftyp,moov(vo,ao),box('mdat',...md)]));console.log('done',fs.statSync(arg).size)}
}finally{ch.kill();setTimeout(()=>{try{fs.rmSync(prof,{recursive:true,force:true})}catch{}process.exit()},1000)}
