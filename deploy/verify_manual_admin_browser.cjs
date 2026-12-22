// Run with Node 22+ and Chrome against the loopback browser fixture.
const assert = require('node:assert/strict');
const {spawn} = require('node:child_process');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const [port, chrome] = process.argv.slice(2);
const base = 'http://127.0.0.1:' + Number(port);
const env = 'browser-uat';
const key = process.env.BROWSER_UAT_KEY, token = process.env.BROWSER_UAT_TOKEN;
const sleep = ms => new Promise(resolve => setTimeout(resolve, ms));
const reader = {'X-API-Key':key,'X-Asset-User':'reader','X-Asset-Token':process.env.BROWSER_UAT_READER};
async function active(status) {
  const r = await fetch(base+'/api/manuals/pool?env='+env,{headers:reader});
  assert.equal(r.status,status);
  return r.json();
}
async function main() {
  const profile = fs.mkdtempSync(path.join(os.tmpdir(),'argus-manual-chrome-'));
  const chromeProc = spawn(chrome,['--headless=new','--disable-background-networking','--no-first-run',
    '--remote-debugging-port=0','--user-data-dir='+profile,'about:blank'],{stdio:'ignore',windowsHide:true});
  let socket;
  try {
    const debugFile = path.join(profile,'DevToolsActivePort');
    for(let i=0;i<100 && !fs.existsSync(debugFile);i++) await sleep(100);
    const debug = fs.readFileSync(debugFile,'utf8').split(/\r?\n/)[0];
    const [tab] = await (await fetch('http://127.0.0.1:'+debug+'/json/list')).json();
    socket = new WebSocket(tab.webSocketDebuggerUrl);
    await new Promise((resolve,reject)=>{socket.onopen=resolve;socket.onerror=reject;});
    let sequence=0;
    const pending = new Map();
    socket.onmessage=event=>{
      const {id,method,error,result} = JSON.parse(event.data), callback = pending.get(id);
      if(callback){pending.delete(id);error?callback.reject(error):callback.resolve(result);}
      if(method==='Page.javascriptDialogOpening') void send('Page.handleJavaScriptDialog',{accept:true});
    };
    function send(method,params={}) {
      return new Promise((resolve,reject)=>{
        pending.set(++sequence,{resolve,reject});
        socket.send(JSON.stringify({id:sequence,method,params}));
      });
    }
    async function evalJS(expression) {
      const result = await send('Runtime.evaluate',{expression,returnByValue:true});
      if(result.exceptionDetails) throw Error('Browser evaluation failed');
      return result.result.value;
    }
    async function until(check) {
      for(let i=0;i<100;i++){ if(await check()) return; await sleep(100); }
      throw Error('Browser action timed out');
    }
    const text = id => evalJS('document.getElementById('+JSON.stringify(id)+').textContent');
    const value = id => evalJS('document.getElementById('+JSON.stringify(id)+').value');
    const fill = fields => evalJS('Object.entries('+JSON.stringify(fields)+
      ').forEach(([id,value])=>document.getElementById(id).value=value)');
    async function click(id){
      await evalJS('document.getElementById("notice").textContent="";setTimeout(()=>document.getElementById('+
        JSON.stringify(id)+').click(),0)');
      await until(async()=>!await evalJS('document.getElementById("load").disabled'));
    }
    async function action(id,pattern) {
      await evalJS('document.getElementById("notice").textContent="";setTimeout(()=>document.getElementById('+
        JSON.stringify(id)+').click(),0)');
      await until(async()=> (await text('notice')).length > 0);
      assert.match(await text('notice'),pattern);
    }
    await send('Page.enable');
    await send('Page.navigate',{url:base+'/manuals-admin.html'});
    await until(()=>evalJS('!!document.getElementById("load")'));
    await fill({key,user:'reader',token:process.env.BROWSER_UAT_READER,env});
    await action('load',/403/);
    await fill({user:'writer',token});
    await action('load',/已加载/);
    const marker = '<img src=x onerror=window.unsafeManual=true>';
    await fill({manualId:'pool',title:'池管理',markdown:'first '+marker});
    await action('save',/已保存草稿/);
    const v1 = await value('right');
    await active(404);
    await action('publish',/已发布/);
    assert.equal((await active(200)).markdown,'first '+marker);
    await fill({markdown:'second'});
    await action('save',/已保存草稿/);
    const v2 = await value('right');
    assert.notEqual(v1,v2);
    await fill({left:v1,right:v2});
    await click('view');
    await until(async()=> (await text('rightText')).includes('second'));
    assert.match(await text('leftText'),/first/);
    assert.equal(await evalJS('window.unsafeManual === undefined && !document.querySelector("#leftText img")'),true);
    await action('edit',/已复制/);
    assert.equal(await value('markdown'),'second');
    await action('publish',/已发布/);
    assert.equal((await active(200)).markdown,'second');
    await fill({right:v1});
    await action('publish',/已发布/);
    assert.match((await active(200)).markdown,/first/);
    await action('withdraw',/已撤回/);
    await active(404);
    await fill({env:'other'});
    await action('save',/请先加载/);
    await action('load',/403/);
    assert.equal(await value('markdown'),'');
    console.log(JSON.stringify({status:'PASS',browser:'Chrome',checks:[
      'reader cannot load draft history','save draft','publish','side-by-side escaped preview',
      'edit copy','activate new version','rollback','withdraw','environment authorization']}));
  } finally {
    if(socket) socket.close();
    chromeProc.kill();
    await sleep(350);
    try { fs.rmSync(profile,{recursive:true,force:true}); } catch { /* Chrome might still hold the directory. */ }
  }
}
main().catch(error=>{console.error(error);process.exitCode=1;});
