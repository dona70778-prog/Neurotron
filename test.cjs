const assert=require('node:assert/strict')
const code=require('fs').readFileSync(__dirname+'/index.html','utf8').split('<script>')[1].split('</script>')[0]
new Function(code)
const {rank,decode,commands}=new Function(code.slice(code.indexOf('const commands'),code.indexOf('function receive'))+code.slice(code.indexOf('function rank'),code.indexOf('function render'))+';return {rank,decode,commands}')()
assert.equal(commands[2]('Calcola 12 + 30'),'42')
assert.equal(commands[2]('5 / 0'),'Operazione non definita.')
assert.equal(decode('data: {"choices":[{"delta":{"content":"Ciao"}}]}\ndata: [DONE]'),'Ciao')
assert.equal(decode('{"choices":[{"message":{"content":"Sì"}}]}'),'Sì')
const notes=['viaggio','viaggio Roma','musica','Roma centro','Roma nord'].map((text,date)=>({text,date}))
assert.deepEqual(rank(notes,'Viaggio a Roma'),['viaggio Roma','Roma nord','Roma centro'])
assert.deepEqual(rank(notes,'pizza'),[])
const wifiCode=code.slice(code.indexOf("let snapshot="),code.indexOf("if(window.Android){",code.indexOf("function synced")))
const check=new Function('assert','const document={hidden:false},window={},Android={},el=()=>({});let notes=[],tombs=[],busy=false,syncing=false,saved=null;function archive(raw){saved=raw}\n'+wifiCode+`
snapshot=records()
notes.push({id:"n",date:1,text:"Nuova"})
wifiReply('{"records":[]}')
assert.equal(saved,null)
snapshot=records()
wifiReply('HTTP 403')
assert.equal(saved,null)
snapshot=records()
wifiReply('{"records":[{"date":1,"id":"n","deleted":true}]}')
assert.equal(JSON.parse(saved)[0].deleted,true)
`)
check(assert)
const reconcile=new Function(code.slice(code.indexOf('function reconcile'),code.indexOf('function loaded'))+';return reconcile')()
const row={id:'a',text:'pane',date:11},deleted={id:'a',deleted:true,date:11},other={id:'b',text:'olio',date:12}
assert.deepEqual(reconcile([deleted],[row,other]),[other,deleted])
assert.deepEqual(reconcile([other,row],[deleted]),[other,deleted])
assert.throws(()=>reconcile([row],[{...row,text:'sale'}]))
assert.throws(()=>reconcile([],Array.from({length:501},(_,id)=>({...row,id:String(id)}))))
const say=new Function('action',code.slice(code.indexOf('function say'),code.indexOf("el('voices').onchange"))+';return say')
say((op,text)=>assert.equal(text,'Visita Roma codice omesso'))('Visita [Roma](https://esempio.it) ```js alert(1)```')
for(const [input,expected] of [
 ['Ore 09:05 e 12:00','Ore 9 e 5 e 12 in punto'],
 ['30% a 20 °C, 70 km/h','30 per cento a 20 gradi Celsius, 70 chilometri orari'],
 ['PC, USB e IA. € 7,50','pi ci, u esse bi e intelligenza artificiale. 7,50 euro'],
 ['12:22:05, 29:70','12:22:05, 29:70']
])say((op,text)=>{assert.equal(op,'speak');assert.equal(text,expected)})(input)
console.log('Quattro prove di lettura italiana superate')
console.log("Quattordici verifiche superate")

// Avvio completo della pagina con ponte Android simulato.
const controls={},get=id=>controls[id]??={value:'',options:Array.from({length:7},()=>({})),form:{},replaceChildren(){},append(){},focus(){}}
const doc={hidden:false,getElementById:get,querySelectorAll:()=>[],createElement:()=>({}),addEventListener(k,f){this[k]=f}}
let enabled=false,request,visibleData='[]',permit=false
const Android={action(){},paired:()=>true,enabled:()=>enabled,lastSync:()=>0,background:on=>{enabled=on;return true},
 archive:data=>visibleData=data||visibleData,request:raw=>{request=JSON.parse(raw)}}
let prompt
let expires
const bridge={crypto:require('node:crypto').webcrypto,clearTimeout(){},document:doc,window:{Android},Android,confirm:text=>{prompt=text;return permit},setInterval(){},setTimeout(fn,ms){if(ms===600000)expires=fn}}
require('node:vm').runInNewContext(code,bridge)
assert.equal(get('mode').options[6].disabled,false)
get('mode').value='offline'
get('mode').onchange()
assert.equal(get('pc').hidden,true)
assert.equal(get('import').hidden,false)
get('token').value='codice-di-prova'
const sendMessage=()=>get('q').form.onsubmit({preventDefault(){}})
get('q').value='a'.repeat(501)
sendMessage()
assert.equal(prompt,undefined)
assert.equal(request,undefined)
assert.match(get('status').textContent,/500 caratteri/)
get('q').value='Apri la Calcolatrice'
sendMessage()
assert.equal(prompt,undefined)
permit=true
const firstId=JSON.parse(request.body).pilotId
assert.match(firstId,/^[a-f0-9]{32}$/)
bridge.receive('{"text":"Aperta","pilotActive":true}')
assert.equal(get('endPilot').hidden,false)
get('q').value='Apri Calcolatrice'
sendMessage()
assert.equal(JSON.parse(request.body).pilotId,firstId)
bridge.receive('{"text":"Aperta","pilotActive":true}')
get('endPilot').onclick()
assert.equal(get('endPilot').hidden,true)
get('q').value='Apri la Calcolatrice'
sendMessage()
assert.notEqual(JSON.parse(request.body).pilotId,firstId)
bridge.receive('{"text":"Annullato"}')
assert.equal(get('endPilot').hidden,true)
assert.equal(request.url,'offline')
assert.equal(request.key,'')
assert.equal(JSON.parse(request.body).messages.at(-1).content,'Apri la Calcolatrice')
get('mode').value='pilot'
get('mode').onchange()
get('q').value='Apri Calcolatrice'
sendMessage()
const pcId=JSON.parse(request.body).pilotId
assert.notEqual(firstId,pcId)
bridge.receive('{"text":"OK","pilotActive":true}')
expires()
assert.match(request.url,/pilot\/end$/)
assert.equal(JSON.parse(request.body).pilotId,pcId)
assert.equal(get('endPilot').hidden,true)
get('mode').value='offline'
get('mode').onchange()
get('background').checked=true
get('background').onchange()
assert.equal(enabled,true)
visibleData=JSON.stringify([row])
doc.visibilitychange()
assert.equal(request.url,'wifi')
assert.deepEqual(JSON.parse(request.body).records,[row])
get('background').checked=false
get('background').onchange()
assert.equal(enabled,false)
console.log("Ponte Android simulato verificato")

// Gli eventi del sintetizzatore aggiornano i comandi del nucleo, anche se mancano gli intervalli delle parole.
let active=false,refreshes=0
const hint={}
doc.body={classList:{toggle(name,on){assert.equal(name,'speaking');active=on},remove(){}}}
doc.querySelector=()=>hint
get('core').setAttribute=(name,text)=>{get('core')[name]=text}
const voiceEvent=new Function('document','el','dispatchEvent','Event','performance',
 code.slice(code.indexOf('let speaking='),code.indexOf('function action('))+';return nativeEvent'
)(doc,get,()=>refreshes++,class {},{now:()=>123})
voiceEvent('speech','start')
assert.equal(active,true)
assert.doesNotMatch(code,/portrait|volto/)
assert.match(get('core')['aria-label'],/nucleo/)
assert.match(get('core')['aria-label'],/fermare/)
voiceEvent('speech','word')
assert.equal(refreshes,1)
voiceEvent('speech','end')
assert.equal(active,false)
assert.match(hint.textContent,/nucleo/)
assert.equal(refreshes,2)
console.log('Avvio, avanzamento e fine della lettura verificati')
