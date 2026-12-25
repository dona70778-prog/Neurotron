const assert=require('node:assert/strict')
const code=require('fs').readFileSync(__dirname+'/index.html','utf8').split('<script>')[1].split('</script>')[0]
new Function(code)
const {rank,decode,commands}=new Function(code.slice(code.indexOf('const commands'),code.indexOf('function receive'))+code.slice(code.indexOf('function rank'),code.indexOf('function render'))+';return {rank,decode,commands}')()
assert.equal(commands[2]('Calcola 12 + 30'),'42')
assert.equal(commands[2]('5 / 0'),'Operazione non definita.')
assert.ok(String(commands[3]('skill')).includes('backup-files'))
assert.equal(commands[3]('parola non collegata'),false)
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
const controls={},get=id=>controls[id]??={value:'',options:Array.from({length:9},()=>({})),form:{},replaceChildren(){},append(){},focus(){},setAttribute(){}}
const doc={hidden:false,getElementById:get,querySelector:()=>({}),querySelectorAll:()=>[],createElement:()=>({}),addEventListener(k,f){this[k]=f}}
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
const selects={}
const fakeEl=id=>selects[id]??={value:'',checked:false,replaceChildren(...opts){this.options=opts}}
const voicesEvent=new Function('document','el','dispatchEvent','Event','Option',code.slice(code.indexOf('let speaking='),code.indexOf('function action('))+';return nativeEvent')({},fakeEl,()=>{},class{},class{constructor(label,value){this.label=label;this.value=value}})
voicesEvent('voices',JSON.stringify({names:[],chosen:'it-voce-b',rate:2,read:true}))
assert.equal(fakeEl('voices').value,'')
assert.equal(fakeEl('rate').value,'2')
assert.equal(fakeEl('read').checked,true)
voicesEvent('voices',JSON.stringify({names:['it-voce-a','it-voce-b'],chosen:'it-voce-b',rate:2,read:true}))
assert.equal(fakeEl('voices').value,'it-voce-b')
voicesEvent('voices',JSON.stringify({names:['it-voce-a'],chosen:'it-voce-b',rate:-2,read:false}))
assert.equal(fakeEl('voices').value,'')
assert.equal(fakeEl('rate').value,'-2')
assert.equal(fakeEl('read').checked,false)
voicesEvent('voices',JSON.stringify({names:['it-voce-a'],chosen:'it-voce-a',rate:99,read:false}))
assert.equal(fakeEl('rate').value,'0')
console.log('Ripristino preferenze, inizializzazione ritardata, voce assente e rate non valido verificati')
doc.body=undefined
Android.saveFreeKey=key=>key==='CHIAVE-FITTIZIA'
Android.clearFreeKey=()=>true
request=undefined
get('mode').value='free';get('mode').onchange()
get('q').value='Ciao Neurotron';sendMessage()
assert.equal(request,undefined)
get('freeKey').value='CHIAVE-FITTIZIA';get('freeSave').onclick()
assert.equal(get('freeKey').value,'')
assert.equal(get('share').disabled,true)
get('share').checked=true
get('q').value='Ciao Neurotron';sendMessage()
assert.equal(request.url,'free')
assert.equal(request.key,'')
const freePacket=JSON.parse(request.body)
assert.equal(freePacket.model,'openrouter/free')
assert.equal(freePacket.stream,false)
assert.equal(freePacket.messages.length,2)
assert.equal(freePacket.messages.at(-1).content,'Ciao Neurotron')
assert.equal(request.body.includes('CHIAVE-FITTIZIA'),false)
bridge.receive('{"choices":[{"message":{"content":"Ciao Dona!"}}]}')
get('autoDict').checked=true
bridge.nativeEvent('dict','Come stai oggi?')
assert.equal(JSON.parse(request.body).messages.at(-1).content,'Come stai oggi?')
bridge.receive('HTTP 429')
get('freeForget').onclick()
assert.equal(get('autoDict').checked,false)
request=undefined
get('q').value='Altra domanda';sendMessage()
assert.equal(request,undefined)
console.log('Chat gratuita, chiave esclusa dal payload JS, ricordi esclusi, invio dettatura esplicito, limite e revoca verificati')
let trialKey=null
Android.nvidiaTrial=key=>{trialKey=key;return true}
Android.checkFreeQuota=()=>true
get('nvKey').value='CHIAVE-FITTIZIA'
get('nvTest').onclick()
assert.equal(trialKey,'CHIAVE-FITTIZIA')
assert.equal(get('nvKey').value,'')
assert.equal(get('nvTest').disabled,true)
bridge.nativeEvent('nvidia',JSON.stringify({ok:true,text:'Che pasticcio! Rifai il caffè.',ms:650}))
assert.match(get('nvResult').textContent,/0.65 s/)
assert.equal(get('nvListen').disabled,false)
bridge.nativeEvent('nvidia',JSON.stringify({ok:false,error:'NVIDIA HTTP 429'}))
assert.equal(get('nvListen').disabled,true)
get('freeQuota').onclick()
assert.equal(get('freeQuota').disabled,true)
bridge.nativeEvent('quota','Richieste gratuite residue oggi: 49 su 50.')
assert.equal(get('freeQuota').disabled,false)
assert.match(get('quotaStatus').textContent,/49 su 50/)
console.log('Pannello NVIDIA: chiave effimera, risultato separato, tempo, errore e contatore verificati con dati fittizi')
Android.saveGroqKey=(key,free)=>key==='GROQ-FITTIZIA'&&free===true
Android.clearGroqKey=()=>true
request=undefined
get('mode').value='groq';get('mode').onchange()
get('groqKey').value='GROQ-FITTIZIA';get('groqFree').checked=false;get('groqSave').onclick()
assert.match(get('status').textContent,/Conferma prima/)
get('groqFree').checked=true;get('groqSave').onclick()
assert.equal(get('groqKey').value,'')
assert.equal(get('share').disabled,true)
get('share').checked=true;get('q').value='Test gatto';sendMessage()
assert.equal(request.url,'groq')
assert.equal(request.key,'')
const g=JSON.parse(request.body)
assert.equal(g.model,'openai/gpt-oss-20b')
assert.equal(g.stream,false)
assert.equal(g.messages.length,2)
assert.equal(request.body.includes('GROQ-FITTIZIA'),false)
bridge.receive('{"text":"Luna"}')
get('groqAutoDict').checked=true
bridge.nativeEvent('dict','Prova numero due')
assert.equal(JSON.parse(request.body).messages.at(-1).content,'Prova numero due')
bridge.receive('HTTP 429')
get('groqForget').onclick()
assert.equal(get('groqAutoDict').checked,false)
console.log('Modalità Groq: conferma piano Free, chiave esclusa dal payload JS, ricordi separati e revoca verificati.')

assert.match(code,/el\('checkUpdate'\)\.onclick/)
assert.match(code,/action\('checkUpdate'\)/)
assert.match(code,/if\(k==='update'\)/)
console.log('Pulsante Aggiorna: bridge ed evento di stato presenti.')

// Skills: one explicit activation and consent, no PC, no history.
get('groqKey').value='GROQ-FITTIZIA';get('groqFree').checked=true;get('groqSave').onclick()
request=undefined
get('q').value='skill';sendMessage()
assert.equal(get('settings').open,true)
assert.equal(request,undefined)
get('q').value='skill email-draft Invito fittizio';sendMessage()
assert.equal(get('skillInput').value,'Invito fittizio')
assert.equal(request,undefined)
permit=false;get('skillRun').onclick()
assert.equal(request,undefined)
assert.match(get('skillStatus').textContent,/Annullato/)
permit=true;get('skillRun').onclick()
assert.equal(request.url,'groq')
const skillBody=JSON.parse(request.body)
assert.equal(skillBody.messages.length,1)
assert.match(skillBody.messages[0].content,/Invito fittizio/)
assert.match(skillBody.messages[0].content,/non inviare nulla/)
assert.equal(request.key,'')
bridge.receive('{"text":"Bozza fittizia"}')
request=undefined
get('q').value='skill backup-files';sendMessage()
assert.equal(request,undefined)
get('q').value='skill code-test-gen';sendMessage()
get('skillInput').value='x'.repeat(3001);get('skillRun').onclick()
assert.equal(request,undefined)
get('skillInput').value='A'
bridge.nativeEvent('skillFile',JSON.stringify({ok:true,text:'B'}))
assert.equal(get('skillInput').value,'A\n\nB')
assert.equal(request,undefined)
bridge.nativeEvent('skillFile',JSON.stringify({ok:true,text:'x'.repeat(3000)}))
assert.equal(get('skillInput').value,'A\n\nB')
bridge.nativeEvent('skillFile',JSON.stringify({ok:false,error:'File non leggibile'}))
assert.match(get('skillStatus').textContent,/File non leggibile/)
assert.equal(request,undefined)
const names=require('node:vm').runInNewContext('Object.keys(mobileSkills)',bridge)
assert.equal(names.length,16)
for(const name of names){
 const p=bridge.buildMobileSkill(name,'Dati fittizi')
 assert.equal(p.url,'groq')
 assert.equal(JSON.parse(p.body).messages.length,1)
}
assert.equal(bridge.buildMobileSkill('__proto__','abc'),null)
console.log('16 skill mobili: isolamento, selezione, consenso, blocchi, importazione simulata e limiti verificati.')

// Hands-free Groq: explicit opt-in, dedicated recognized wake event, no autoDict dependency.
const ops=[]
delete doc.body
Android.action=(op,text)=>ops.push([op,text])
get('mode').value='groq';get('mode').onchange()
get('groqKey').value='GROQ-FITTIZIA';get('groqFree').checked=true;get('groqSave').onclick()
request=undefined;ops.length=0;permit=false;get('wakeQuick').onclick()
assert.ok(!ops.some(([op])=>op==='wakeEnable'))
permit=true;get('wakeQuick').onclick()
assert.ok(ops.some(([op])=>op==='wakeEnable'))
bridge.nativeEvent('wake',JSON.stringify({armed:true,enabled:true,cloud:true,ready:true,label:'Ascolto locale'}))
get('q').value=''
get('groqAutoDict').checked=false;get('read').checked=false
bridge.nativeEvent('wakeCommand','Parola di prova')
assert.equal(request.url,'groq')
assert.equal(JSON.parse(request.body).messages.at(-1).content,'Parola di prova')
bridge.receive('{"text":"Risposta di prova"}')
assert.ok(ops.some(([op,text])=>op==='speak'&&text==='Risposta di prova'))
assert.ok(ops.some(([op])=>op==='wakeReady'))
request=undefined;bridge.nativeEvent('dict','Dettatura manuale')
assert.equal(request,undefined)
doc.hidden=true;bridge.nativeEvent('wakeCommand','Non inviare')
assert.equal(request,undefined);doc.hidden=false
get('wakeQuick').onclick();assert.ok(ops.some(([op])=>op==='wakeDisable'))
bridge.nativeEvent('wake',JSON.stringify({armed:false,enabled:false,label:'Disattivato'}))
bridge.nativeEvent('wakeCommand','Non inviare')
assert.equal(request,undefined)
console.log('Attivazione vocale: consenso, auto-invio dedicato, risposta TTS, stop e background verificati con bridge simulato.')

// Diagnostics panel never calls the Groq bridge.
ops.length=0;request=undefined;permit=false;get('wakeDiagStart').onclick()
assert.ok(!ops.some(([op])=>op==='wakeDiagStart'))
permit=true;get('wakeDiagStart').onclick()
assert.ok(ops.some(([op])=>op==='wakeDiagStart'))
bridge.nativeEvent('wakeDiag','Microfono pronto: prova locale.')
assert.match(get('wakeDiagResult').textContent,/prova locale/)
assert.equal(request,undefined)
get('wakeDiagStop').onclick();assert.ok(ops.some(([op])=>op==='wakeDiagStop'))
assert.equal(request,undefined)
console.log('Pannello diagnostico: consenso e nessun invio al modello verificati.')

get('mode').value='offline';get('mode').onchange()
assert.equal(get('wakeQuick').hidden,false)
assert.deepEqual(ops.at(-1),['wakeInit','local'])
get('wakeQuick').onclick()
assert.deepEqual(ops.at(-1),['wakeEnable','local'])
bridge.nativeEvent('wake',JSON.stringify({armed:true,enabled:true,cloud:false,ready:true,label:'Parla'}))
assert.match(get('wakeQuick').textContent,/In ascolto · Locale/)
ops.length=0;get('q').value='bozza'
bridge.nativeEvent('wakeLocal','Che ore sono?')
assert.ok(ops.find(([op,t])=>op==='speak'&&/^(Sono le|È )/.test(t)))
assert.equal(get('q').value,'bozza')
for(const t of ['Apri Calcolatrice','ricorda: prova','skill backup-files','Calcola 3 + 9','che giorno è oggi?','mi senti?']){
 bridge.nativeEvent('wakeLocal',t)
 assert.equal(request,undefined)
}
assert.ok(ops.find(([op,t])=>op==='speak'&&t==='12'))
bridge.nativeEvent('wakeCommand','Evento di una richiesta precedente')
assert.equal(request,undefined)
get('wakeAlias').value=' Ehi assistente ';get('saveAlias').onclick()
assert.deepEqual(ops.at(-1),['wakeAlias','Ehi assistente'])
get('mode').value='groq';get('mode').onchange()
assert.deepEqual(ops.at(-1),['wakeInit','groq'])
bridge.nativeEvent('wake',JSON.stringify({armed:true,enabled:true,cloud:true,ready:true,label:'Parla'}))
bridge.nativeEvent('wakeCommand','Non cancellare la bozza')
assert.equal(get('q').value,'bozza')
get('q').value=''
bridge.nativeEvent('wakeLocal','Prova di un nome alternativo')
bridge.nativeEvent('wakeCommand','Che ora è.')
assert.equal(request,undefined)
ops.length=0;doc.hidden=true
bridge.nativeEvent('wakeLocal','Che ore sono?')
assert.ok(!ops.some(([op])=>op==='speak'))
doc.hidden=false
console.log('Richiamo senza chiave, isolamento da Pilot e Groq, bozza e risposte locali verificati.')
ops.length=0
bridge.nativeEvent('aliasCandidate','Ehi assistente')
assert.equal(get('useCandidate').hidden,false)
assert.match(get('useCandidate').textContent,/Ehi assistente/)
permit=false;get('useCandidate').onclick();assert.deepEqual(ops,[])
permit=true;get('useCandidate').onclick();assert.deepEqual(ops,[['wakeAlias','Ehi assistente']])
assert.equal(get('useCandidate').hidden,true)
bridge.nativeEvent('aliasCandidate','')
get('useCandidate').onclick();assert.equal(ops.length,1)
assert.equal(request,undefined)
console.log('Scelta della pronuncia rilevata solo con conferma esplicita verificata.')
bridge.nativeEvent('wake',JSON.stringify({armed:true,enabled:true,cloud:true,ready:true,phase:'question',label:'Parla ora.'}))
assert.match(get('wakeQuick').textContent,/Parla ora · Groq/)
assert.equal(get('wakeFeedback').textContent,'Parla ora.')
bridge.nativeEvent('wake',JSON.stringify({armed:true,enabled:true,cloud:true,restricted:true,ready:true,phase:'question',label:'Parla ora.'}))
assert.match(get('wakeQuick').textContent,/Parla ora · Locale/)
bridge.nativeEvent('wakeMiss','Ripeti la domanda.')
assert.equal(get('wakeFeedback').hidden,false)
for(const t of ['Che  ore  sono ?','Mi dici che ore sono, per favore?','Che ora è adesso…']){
 ops.length=0;bridge.nativeEvent('wakeCommand',t)
 assert.equal(get('wakeFeedback').hidden,true)
 assert.ok(ops.find(([op,s])=>op==='speak'&&/^(Sono le|È )/.test(s)))
 assert.equal(request,undefined)
}
bridge.nativeEvent('voiceWarning','Voce non disponibile')
assert.equal(get('voiceWarning').hidden,false)
bridge.nativeEvent('voiceWarning','')
assert.equal(get('voiceHelp').hidden,true)
console.log('Passaggio alla domanda, indicazione del consenso e risposte orarie locali verificati.')
ops.length=0;request=undefined
get('sessionMinutes').value='60'
permit=false;get('sessionToggle').onclick()
assert.ok(!ops.some(([op])=>op==='wakeSessionStart'))
permit=true;get('sessionToggle').onclick()
assert.deepEqual(ops.at(-1),['wakeSessionStart','60'])
bridge.nativeEvent('wakeSession',JSON.stringify({active:true,ready:true,label:'Di’ «Neuro»'}))
assert.equal(get('sessionMinutes').disabled,true)
assert.match(get('wakeQuick').textContent,/Background · Ferma/)
ops.length=0
for(const op of ['wakeCommand','wakeLocal','dict'])bridge.nativeEvent(op,'ignora')
assert.equal(request,undefined);assert.equal(ops.length,0)
get('wakeQuick').onclick();get('sessionToggle').onclick()
assert.deepEqual(ops,[['wakeSessionStop',''],['wakeSessionStop','']])
bridge.nativeEvent('wakeSession',JSON.stringify({active:false,ready:false,label:'Terminata'}))
assert.equal(get('sessionMinutes').disabled,false)
assert.equal(get('sessionStatus').textContent,'Terminata')
assert.doesNotMatch(get('wakeQuick').textContent,/Background/)
console.log('Sessione a schermo spento, consenso separato, arresto e blocco di eventi tardivi verificati.')
