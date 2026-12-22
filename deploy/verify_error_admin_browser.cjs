// Run with Node 22+ and Chrome against a fresh loopback Argus fixture.
const assert = require('node:assert/strict');
const {spawn} = require('node:child_process');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const [port, chrome, fixture] = process.argv.slice(2);
const base = 'http://127.0.0.1:' + Number(port);
const packet = JSON.parse(fs.readFileSync(fixture, 'utf8'));
const env = 'browser-uat';
const headers = {'X-API-Key':process.env.BROWSER_UAT_KEY, 'X-Asset-User':'writer',
  'X-Asset-Token':process.env.BROWSER_UAT_TOKEN, 'Content-Type':'application/json'};
const sleep = ms => new Promise(resolve => setTimeout(resolve, ms));
async function request(route, status, body, method = 'GET', auth = headers) {
  const r = await fetch(base + route, {method, headers:auth, body:body === undefined ? undefined : JSON.stringify(body)});
  const text = await r.text();
  assert.equal(r.status, status, route + ' ' + text);
  return /text\/event-stream/.test(r.headers.get('content-type') || '') ? text : text ? JSON.parse(text) : null;
}
async function main() {
  async function save(id, kind, extra = {}, expected = 0) {
    return request('/api/assets?env='+env+'&expected='+expected, 200, {id,kind,name:id,active:true,...extra}, 'PUT');
  }
  await save('fixture-host','HOST');
  await save('fixture-service','SERVICE',{aliases:['秒杀系统']});
  const links = {host:'fixture-host',service:'fixture-service'};
  const revision = await save('fixture-deployment','DEPLOYMENT',links);
  const profile = fs.mkdtempSync(path.join(os.tmpdir(),'argus-chrome-'));
  const proc = spawn(chrome,['--headless=new','--disable-background-networking','--no-first-run',
    '--remote-debugging-port=0','--user-data-dir='+profile,'about:blank'], {stdio:'ignore',windowsHide:true});
  let socket;
  try {
    const active = path.join(profile,'DevToolsActivePort');
    for(let i=0; i<100 && !fs.existsSync(active); ++i) await sleep(100);
    const debug = fs.readFileSync(active,'utf8').split(/\r?\n/)[0];
    const [tab] = await (await fetch('http://127.0.0.1:'+debug+'/json/list')).json();
    socket = new WebSocket(tab.webSocketDebuggerUrl);
    await new Promise((resolve,reject) => {socket.onopen=resolve;socket.onerror=reject;});
    let id=0;
    const pending=new Map();
    socket.onmessage=event=>{
      const value=JSON.parse(event.data), entry=pending.get(value.id);
      if(entry){pending.delete(value.id);value.error?entry.reject(value.error):entry.resolve(value.result);}
      if(value.method==='Page.javascriptDialogOpening') void send('Page.handleJavaScriptDialog',{accept:true});
    };
    function send(method,params={}) {
      return new Promise((resolve,reject)=>{
        pending.set(++id,{resolve,reject});
        socket.send(JSON.stringify({id,method,params}));
      });
    }
    async function evaluate(expression){
      const result=await send('Runtime.evaluate',{expression,returnByValue:true});
      if(result.exceptionDetails) throw Error('Browser evaluation failed');
      return result.result.value;
    }
    await send('Page.enable');
    await send('Page.navigate',{url:base+'/assets-admin.html'});
    for(let i=0; i<100 && !await evaluate('!!document.querySelector("#errorPacket")'); ++i) await sleep(100);
    async function fill(fields) {
      await evaluate('Object.entries('+JSON.stringify(fields)+').forEach(([id,value])=>document.getElementById(id).value=value)');
    }
    async function click(action) {
      const selector=JSON.stringify('[data-action="'+action+'"]');
      await evaluate('document.querySelector("#result").textContent=""; setTimeout(()=>document.querySelector('+selector+').click(),0)');
      for(let i=0; i<100; ++i) {
        const result=await evaluate('document.querySelector("#result").textContent');
        if(result) return result;
        await sleep(100);
      }
      throw Error('UI action timed out: '+action);
    }
    const dictionary = packet.dictionary || packet;
    await fill({key:headers['X-API-Key'],user:'writer',token:headers['X-Asset-Token'],env,
      assetId:'fixture-deployment',errorPacket:JSON.stringify({revision,artifactSha256:'a'.repeat(64),dictionary})});
    assert.match(JSON.parse(await click('errorSubmit')),/^[a-f0-9-]{36}$/);
    assert.equal(JSON.parse(await click('errorList'))[0].decision,'PENDING');
    const lookup='/api/assets/fixture-deployment/error-codes/40400?env='+env;
    await request(lookup,404);
    await fill({user:'reader',token:process.env.BROWSER_UAT_READER});
    assert.match(await click('errorApprove'),/^HTTP 403/);
    await fill({user:'writer',token:headers['X-Asset-Token']});
    assert.match(await click('errorApprove'),/已批准/);
    const code=await request(lookup,200);
    assert.equal(code.commit,dictionary.commit);
    assert.equal(code.definition.symbol,'NOT_FOUND');
    const question={question:'秒杀系统的 40400 是什么意思？'};
    const chat=await request('/api/chat',200,question,'POST');
    assert.match(chat.data.answer,/NOT_FOUND/);
    assert.ok(chat.data.answer.includes(dictionary.commit));
    const stream=await request('/api/chat_stream',200,question,'POST');
    assert.deepEqual(stream.split(/\r?\n/).filter(l=>l.startsWith('data:')).map(l=>JSON.parse(l.slice(5)).type),
      ['session','content','done']);
    assert.ok(stream.includes(dictionary.commit));
    const time=new Date().toISOString();
    await fill({errorRevision:String(revision),errorReason:'browser verification'});
    assert.equal(JSON.parse(await click('errorRevoke')).actor,'writer');
    await request(lookup,404);
    await request(lookup+'&at='+encodeURIComponent(time),404);
    await fill({errorPacket:JSON.stringify({revision,artifactSha256:'b'.repeat(64),dictionary})});
    await click('errorSubmit');
    await save('fixture-deployment','DEPLOYMENT',links,revision);
    assert.match(await click('errorApprove'),/^HTTP 409/);
    assert.match(await click('errorReject'),/已拒绝/);
    console.log(JSON.stringify({status:'PASS',browser:'Chrome',commit:code.commit,definition:code.definition,
      checks:['pending invisible','reader denied','approval','chat','SSE','current and historical revocation','stale approval rejected']}));
  } finally {
    if(socket) socket.close();
    proc.kill();
    await sleep(350);
    try { fs.rmSync(profile,{recursive:true,force:true}); } catch { /* Chrome may still hold files on Windows */ }
  }
}
main().catch(error=>{console.error(error);process.exitCode=1;});
