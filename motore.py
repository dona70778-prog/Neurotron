"""Neurotron. Ponte locale per OpenUltron e Second Brain."""
import os, sys, secrets, threading, ctypes, json, time, re
from pathlib import Path
os.environ["OPENJARVIS_HOME"]=str(Path(os.environ["LOCALAPPDATA"])/"Neurotron"/"OpenUltron")
sys.path.insert(0,str(Path(__file__).resolve().parent/'originale'/'src'))
os.environ.update(OMNIROUTE_URL="http://127.0.0.1:18081", ULTRON_PROVIDER="",
                  OMNIROUTE_API_KEY="", ULTRON_BRAIN_MODEL="neurotron",
                  ULTRON_PILOT_MODEL="neurotron", ULTRON_DISABLE_BUGBOUNTY="1")
from fastapi import FastAPI, Request, HTTPException
from fastapi.responses import JSONResponse
from ultron.server import ultron_brain as brain, pilot_mode
import httpx, uvicorn

app=FastAPI(docs_url=None,redoc_url=None,openapi_url=None)
wifi_token=None
token=secrets.token_hex(10)
records={}
lock=threading.Lock()
drive=threading.Lock()
pilot_context=threading.local()
pilot_grant=None
PILOT_IDLE=600
brain._GUARD_OUTRO+=" Rispondi in italiano. Ti chiami Neurotron. Lo strumento «skill» avvia le procedure predefinite integrate."
pilot_mode.PROMPT+=" Mantieni i nomi dei comandi in inglese. Scrivi in italiano tutte le risposte e i riepiloghi."

# llama.cpp b5401 accetta gli strumenti soltanto senza streaming.
def completion(messages, own_browser=True, **kwargs):
    with httpx.Client(timeout=300,trust_env=False) as client:
        response=client.post("http://127.0.0.1:18081/v1/chat/completions",
            json={"model":"neurotron","messages":[*messages,{"role":"system","content":"Rispondi in italiano. Usa gli strumenti solo se richiesti. Per ripetere una parola rispondi direttamente."}],"tools":brain._tools(own_browser),
                  "temperature":0,"max_tokens":700,"stream":False})
        response.raise_for_status()
        message=response.json()["choices"][0]["message"]
    if message.get("content"):
        yield message["content"]
    return message

brain._chat_stream=completion

original_tool=brain._run_tool
declined=threading.Event()

def confirm_tool(conv,name,args,said=""):
    detail=json.dumps(args,ensure_ascii=False,indent=2)
    labels={"desktop_click":"Fai clic","desktop_elements":"Leggi gli elementi della finestra",
            "desktop_point":"Sposta il puntatore","desktop_type":"Scrivi testo","desktop_keys":"Premi tasti",
            "desktop_scroll":"Scorri la finestra","open_app":"Apri applicazione","open_website":"Apri sito"}
    if (getattr(pilot_context,"running",False) and name in labels
            and not declined.is_set() and len(detail)<=1500):
        return original_tool(conv,name,args,said)
    action=labels.get(name,"Esegui strumento") + " (" + name + ")"
    question=f"Consenti questa operazione?\n\n{action}\n{detail}"
    if (declined.is_set() or len(question)>1600 or
            ctypes.windll.user32.MessageBoxW(None,question,"Neurotron · Conferma strumento",0x10134)!=6):
        declined.set()
        return "Operazione negata. Interrompi la procedura."
    return original_tool(conv,name,args,said)

brain._run_tool=confirm_tool

# Una richiesta alla rotta Pilot può essere una semplice domanda all’assistente.
# Limita il consenso agli strumenti invocati dal ciclo di controllo effettivo.
original_pilot=pilot_mode.run
def run_pilot(*args,**kwargs):
    pilot_context.running=getattr(pilot_context,"active",False)
    try:
        yield from original_pilot(*args,**kwargs)
    finally:
        pilot_context.running=False
pilot_mode.run=run_pilot

# Le scorciatoie inglesi a esecuzione diretta saltano le conferme di Neurotron.
brain._instant=lambda conv,said: None
brain._UNVERIFIED="Voce non verificata. Operazione sospesa. Scrivi la richiesta."
brain._switched_off=lambda name: "Strumento disattivato: "+name
def announce(draft):
    if draft.get("kind")=="pc":
        detail="Azione sul PC: "+str(draft.get("action"))+"\n"+json.dumps(draft["args"],ensure_ascii=False)
    else:
        detail=f"Destinatario: {draft['to']}\nOggetto: {draft['subject']}\nMessaggio: {draft['body']}"
    return detail+"\nScrivi «confermo» per procedere o «annulla» per eliminare la proposta."

original_approved=brain._approved
def approve(conv,draft,last):
    choice=last.strip().casefold()
    if choice in ("no","annulla"):
        return "Operazione annullata."
    if choice!="confermo":
        return None
    detail=announce(draft).rsplit("\n",1)[0]
    if len(detail)>1600 or ctypes.windll.user32.MessageBoxW(None,detail+"\n\nProcedere?","Neurotron",0x10134)!=6:
        return "Operazione annullata."
    result=original_approved(conv,draft,"yes")
    return result or "Operazione non confermata."
brain._announce=announce
brain._approved=approve

def merge(old, incoming):
    if not isinstance(incoming,list) or len(incoming)>5000:
        raise ValueError()
    out=old.copy()
    for item in incoming:
        if not isinstance(item,dict) or type(item.get("date")) is not int:
            raise ValueError()
        ident=item.get("id",str(item["date"]))
        if not isinstance(ident,str) or not 1<=len(ident)<=80:
            raise ValueError()
        row={"date":item["date"],"id":ident}
        if item.get("deleted") is True:
            row["deleted"]=True
        else:
            text=item.get("text")
            if not isinstance(text,str) or not 1<=len(text)<=1500:
                raise ValueError()
            row["text"]=text
        prior=out.get(ident)
        if prior and prior.get("deleted"):
            continue
        if prior and not row.get("deleted") and prior!=row:
            raise ValueError()
        out[ident]=row
    if len(out)>5000 or sum("text" in r for r in out.values())>500:
        raise ValueError()
    return out

import skill_bridge

def _mem_search(query):
    q=str(query).casefold()
    with lock:
        rows=[str(r["text"])[:200] for r in records.values() if "text" in r and q in str(r["text"]).casefold()]
    return rows[:12]

def _mem_store(text):
    ident=secrets.token_hex(6)
    with lock:
        if len(records)>=5000 or sum("text" in r for r in records.values())>=500:raise ValueError("Archivio pieno.")
        records[ident]={"date":int(time.time()*1000),"id":ident,"text":str(text)[:1400]}
    return "Ricordo salvato."

def _mem_index(path):
    import safe_skill_files
    target=safe_skill_files.checked_path(path,True)
    files=safe_skill_files.collect(target)
    added=0
    with lock:
        remaining=min(100,max(0,500-sum("text" in r for r in records.values())),max(0,5000-len(records)))
        for f in files[:remaining]:
            ident=secrets.token_hex(6)
            records[ident]={"date":int(time.time()*1000),"id":ident,"text":str(f)[:200]}
            added+=1
    return f"Indicizzati {added} nomi di file da {target}; nessun contenuto copiato."

skill_bridge.connect(search=_mem_search,store=_mem_store,index=_mem_index)
original_tools=brain._tools
brain._tools=lambda own_browser=True: original_tools(own_browser)+[skill_bridge.schema()]
original_run_raw=brain._run_tool_raw
def _run_skill_raw(conv,name,args,said=""):
    if name=="skill":
        return skill_bridge.run(args)
    return original_run_raw(conv,name,args,said)
brain._run_tool_raw=_run_skill_raw

@app.middleware("http")
async def protect(req, call_next):
    if (req.headers.get("host")!="127.0.0.1:18761" or "origin" in req.headers
        or not any(secrets.compare_digest(req.headers.get("authorization","").encode(),("Bearer "+secret).encode())
                   for secret in (token,wifi_token if req.url.path=="/sync" else None) if secret)):
        return JSONResponse({},403)
    if not req.headers.get("content-length","").isdigit() or int(req.headers["content-length"])>3800000:
        return JSONResponse({},413)
    return await call_next(req)

@app.post("/sync")
def sync(data:dict):
    global records
    with lock:
        try:
            if wifi_token:
                from wifi import persist
                return {"records":persist(merge,data.get("records"))}
            records=merge(records,data.get("records"))
        except ValueError:
            raise HTTPException(409,"Archivio incompatibile o pieno")
        return {"records":sorted(records.values(),key=lambda x:-x["date"])}

@app.post("/local")
def local(data:dict):
    with httpx.Client(timeout=110,trust_env=False) as client:
        res=client.post("http://127.0.0.1:18081/v1/chat/completions",
            json={"model":"neurotron","messages":data["messages"],"temperature":0,"max_tokens":384,"stream":False})
        if res.status_code!=200:
            raise HTTPException(503)
        return res.json()

@app.post("/pilot/end")
def end_pilot(data:dict):
    global pilot_grant
    with drive:
        if pilot_grant and pilot_grant[0]==data.get("pilotId"):
            pilot_grant=None
    return {"pilotActive":False}

@app.post("/pilot")
@app.post("/assistente")
def act(request:Request,data:dict):
    global pilot_grant
    if not drive.acquire(False):
        raise HTTPException(409)
    try:
        declined.clear()
        pilot=request.url.path=="/pilot"
        messages=data["messages"]
        brain._check(request,json_body=True)
        ident=data.get("pilotId") if pilot else None
        if ident is not None and (not isinstance(ident,str) or not re.fullmatch("[0-9a-f]{32}",ident)):
            raise HTTPException(400)
        scope=(ident,data["session"][:64])
        valid=ident and pilot_grant and pilot_grant[:2]==scope and time.monotonic()<pilot_grant[2]
        # L'autorizzazione si rinnova solo dopo un comando concluso.
        pilot_grant=None
        command=messages[-1]["content"]
        title="Pilot" if pilot else "OpenUltron"
        question=("Autorizzi Pilot per questa sessione sul PC? Può leggere lo schermo, aprire siti e app, "
                  "digitare e modificare dati. Sorveglia le azioni. Premi Esc due volte per interrompere. "
                  "Scade dopo 10 minuti di inattività.\n\nPrimo comando: " if ident else
                  "Autorizzi questa richiesta sul PC? Può leggere lo schermo, usare strumenti e modificare dati.\n\n")
        if len(command)>1200 or (not valid and ctypes.windll.user32.MessageBoxW(None,question+command,title,0x10134)!=6):
            return {"text":"Operazione annullata sul PC."}
        pilot_context.active=bool(ident)
        pilot_mode.set_on(pilot)
        req=brain._ReplyRequest(conversation_id="neurotron-"+data["session"][:64],messages=messages)
        reply=brain.ultron_reply(req,request)
        if declined.is_set():
            return {"text":"Operazione negata o troppo lunga da verificare. Controlla le azioni già autorizzate."}
        if ident and pilot_mode.STATE["status"] not in ("stopped","error") and isinstance(reply,dict):
            pilot_grant=(*scope,time.monotonic()+PILOT_IDLE)
            reply["pilotActive"]=True
        return reply
    finally:
        pilot_context.active=False
        pilot_mode.set_on(False)
        drive.release()

if __name__=="__main__":
    if os.getenv("NEURO_WIFI")=="1":
        print("Il servizio Wi-Fi sincronizza anche a finestra chiusa. Chiudi questa console per fermarlo.",flush=True)
        wifi_token=secrets.token_urlsafe(24)
        import wifi
        wifi_token=wifi.start(sync)
    print("Codice temporaneo per entrambe le app:",token,flush=True)
    print("Lascia aperta la finestra. Ctrl+C termina il collegamento.",flush=True)
    uvicorn.run(app,host="127.0.0.1",port=18761,access_log=False,proxy_headers=False)
