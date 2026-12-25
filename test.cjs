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
console.log("Quattordici verifiche superate")

// Avvio completo della pagina con ponte Android simulato.
const controls={},get=id=>controls[id]??={value:'',options:Array.from({length:7},()=>({})),form:{},replaceChildren(){},append(){},focus(){}}
const doc={hidden:false,getElementById:get,querySelectorAll:()=>[],createElement:()=>({}),addEventListener(k,f){this[k]=f}}
let enabled=false,request,visibleData='[]',permit=false
const Android={action(){},paired:()=>true,enabled:()=>enabled,lastSync:()=>0,background:on=>{enabled=on;return true},
 archive:data=>visibleData=data||visibleData,request:raw=>{request=JSON.parse(raw)}}
let prompt
require('node:vm').runInNewContext(code,{document:doc,window:{Android},Android,confirm:text=>{prompt=text;return permit},setInterval(){},setTimeout(){}})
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
assert.match(prompt,/Apri la Calcolatrice/)
assert.equal(get('q').value,'Apri la Calcolatrice')
assert.equal(request,undefined)
permit=true
sendMessage()
assert.equal(request.url,'offline')
assert.equal(request.key,'')
assert.equal(JSON.parse(request.body).messages.at(-1).content,'Apri la Calcolatrice')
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
