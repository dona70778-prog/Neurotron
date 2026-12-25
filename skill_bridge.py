"""Neurotron · ponte per le skill integrate.

Le 20 skill TOML in ``skill/`` sono lette dal caricatore del framework
OpenUltron (``originale/``, immutato) ed eseguite dal ``SkillExecutor``
con strumenti locali definiti qui. Il cervello le vede come un unico
strumento ``skill`` (nome + argomenti); il consenso resta la conferma
MessageBox di Neurotron, perché ``skill`` non è fra le etichette Pilot.

Adattamenti per Windows: le skill di file usano operazioni Python determinate, senza shell. ``code_interpreter`` non è
disponibile in Neurotron per sicurezza.
"""
from __future__ import annotations

import json
import re
import ctypes
import ipaddress
import socket
from urllib.parse import urlsplit
import safe_skill_files
from pathlib import Path

import httpx

from ultron.core.types import ToolResult
from ultron.skills.executor import SkillExecutor
from ultron.skills.loader import load_skill
from ultron.skills.types import SkillManifest
from ultron.tools._stubs import BaseTool, ToolExecutor, ToolSpec

ROOT = Path(__file__).resolve().parent
SKILL_DIR = ROOT / "skill"
MODEL_URL = "http://127.0.0.1:18081/v1/chat/completions"

# Collegamenti alla memoria (Second Brain) innestati da motore.py.
_memory: dict = {}


def connect(search=None, store=None, index=None) -> None:
    """motore.py collega la memoria al ponte."""
    _memory.update(search=search, store=store, index=index)


def _model(prompt: str, max_tokens: int, read: float = 170.0) -> str:
    response = httpx.post(
        MODEL_URL,
        json={"model": "neurotron",
              "messages": [{"role": "system", "content": "Rispondi in italiano in modo conciso."},
                           {"role": "user", "content": prompt}],
              "temperature": 0, "max_tokens": max_tokens, "stream": False},
        timeout=httpx.Timeout(20, read=read), trust_env=False)
    response.raise_for_status()
    return (response.json()["choices"][0]["message"].get("content") or "").strip()


# ---------------------------------------------------------------------------
# Strumenti locali usati dalle skill
# ---------------------------------------------------------------------------

def approve_step(action, detail):
    question=f"Consenti questo passaggio della skill?\n\n{action}\n{detail}"
    if len(question)>1600:return False
    try:return ctypes.windll.user32.MessageBoxW(None,question,"Neurotron - Conferma skill",0x10134)==6
    except Exception:return False


def denied(tool):
    return ToolResult(tool_name=tool,content="Passaggio non autorizzato.",success=False)


def public_https(target):
    try:
        u=urlsplit(target)
        if u.scheme!="https" or not u.hostname or u.username or u.password or u.port not in (None,443):return False
        if u.hostname.casefold() in ("localhost","localhost.localdomain"):return False
        addresses=socket.getaddrinfo(u.hostname,443,type=socket.SOCK_STREAM)
        return bool(addresses) and all(ipaddress.ip_address(a[4][0]).is_global for a in addresses)
    except (OSError,ValueError):return False


class JsonSkillExecutor(SkillExecutor):
    @staticmethod
    def _render_template(template,ctx):
        def substitute(value):
            if isinstance(value,str):
                def replace(m):
                    if m.group(1) not in ctx:raise ValueError("Parametro mancante: "+m.group(1))
                    return str(ctx[m.group(1)])
                return re.sub(r"\{(\w+)\}",replace,value)
            if isinstance(value,list):return [substitute(v) for v in value]
            if isinstance(value,dict):return {k:substitute(v) for k,v in value.items()}
            return value
        return json.dumps(substitute(json.loads(template)),ensure_ascii=False)


class Think(BaseTool):
    tool_id = "neurotron_think"

    @property
    def spec(self) -> ToolSpec:
        return ToolSpec(name="think", description="Sintesi di un passaggio della skill",
                        parameters={"type": "object", "properties": {"thought": {"type": "string"}},
                                    "required": ["thought"]}, timeout_seconds=240.0)

    def execute(self, thought: str = "", **extra) -> ToolResult:
        prompt = str(thought)[:6000]
        try:
            out = _model(prompt, 400, read=170.0)
            return ToolResult(tool_name="think", content=out or "Risposta vuota dal modello locale.", success=bool(out))
        except Exception:
            return ToolResult(tool_name="think", content="Modello locale non raggiungibile. Nessuna sintesi generata.", success=False)


class FileRead(BaseTool):
    tool_id = "neurotron_file_read"

    @property
    def spec(self) -> ToolSpec:
        return ToolSpec(name="file_read", description="Legge un file di testo",
                        parameters={"type": "object", "properties": {"path": {"type": "string"}},
                                    "required": ["path"]}, timeout_seconds=30.0)

    def execute(self, path: str = "", **extra) -> ToolResult:
        try:
            target=safe_skill_files.checked_path(path)
            if target.suffix.casefold() not in safe_skill_files.TEXT_SUFFIXES:raise ValueError("Tipo di testo non consentito.")
            if not approve_step("Leggi file locale",str(target)):return denied("file_read")
            with target.open("rb") as f:raw=f.read(400_000)
        except (OSError,ValueError) as exc:
            return ToolResult(tool_name="file_read", content=f"Lettura non riuscita: {exc}", success=False)
        if b"\x00" in raw[:4096]:
            return ToolResult(tool_name="file_read", content="File binario: lettura testuale non disponibile.", success=False)
        return ToolResult(tool_name="file_read", content=raw.decode("utf-8", errors="replace")[:8000], success=True)


class FileOps(BaseTool):
    tool_id = "neurotron_file_ops"
    @property
    def spec(self):
        return ToolSpec(name="file_ops",description="Backup e analisi deterministici di file; nessuna shell",
            parameters={"type":"object","properties":{"operation":{"type":"string"},"source":{"type":"string"},"destination":{"type":"string"},"directory":{"type":"string"},"query":{"type":"string"}},"required":["operation"]},timeout_seconds=240.0)
    def execute(self, operation="", source="", destination="", directory="", query="", **extra):
        try:
            if operation=="backup":
                src=safe_skill_files.checked_path(source,True); dst=safe_skill_files.checked_path(destination,True)
                if not approve_step("Crea un nuovo ZIP locale",f"Sorgente: {src}\nDestinazione: {dst}"):return denied("file_ops")
                out=safe_skill_files.backup(str(src),str(dst))
            elif operation in ("dedupe","organize","search"):
                path=safe_skill_files.checked_path(directory,True)
                if not approve_step("Analizza nomi/file senza spostarli o cancellarli",str(path)):return denied("file_ops")
                out=safe_skill_files.analyze(str(path),operation,query)
            else:raise ValueError("Operazione non prevista.")
            return ToolResult(tool_name="file_ops",content=out[:8000],success=True)
        except (OSError,ValueError) as exc:
            return ToolResult(tool_name="file_ops",content=str(exc)[:500],success=False)


class MemorySearch(BaseTool):
    tool_id = "neurotron_memory_search"

    @property
    def spec(self) -> ToolSpec:
        return ToolSpec(name="memory_search", description="Cerca nella memoria",
                        parameters={"type": "object", "properties": {"query": {"type": "string"}},
                                    "required": ["query"]}, timeout_seconds=30.0)

    def execute(self, query: str = "", **extra) -> ToolResult:
        fn = _memory.get("search")
        if fn is None:
            return ToolResult(tool_name="memory_search", content="Memoria non collegata.", success=False)
        if not approve_step("Cerca nei ricordi",str(query)):return denied("memory_search")
        hits = fn(str(query))
        if not hits:
            return ToolResult(tool_name="memory_search", content="Nessun ricordo correlato.", success=True)
        return ToolResult(tool_name="memory_search", content="\n".join(f"- {h}" for h in hits)[:4000], success=True)


class MemoryStore(BaseTool):
    tool_id = "neurotron_memory_store"

    @property
    def spec(self) -> ToolSpec:
        return ToolSpec(name="memory_store", description="Salva un ricordo",
                        parameters={"type": "object", "properties": {"content": {"type": "string"},
                                                                    "metadata": {"type": "object"}},
                                    "required": ["content"]}, timeout_seconds=30.0)

    def execute(self, content: str = "", metadata: object = "", **extra) -> ToolResult:
        fn = _memory.get("store")
        if fn is None:
            return ToolResult(tool_name="memory_store", content="Memoria non collegata.", success=False)
        note = str(content)[:1400]
        if metadata:
            note = f"{note} [{str(metadata)[:80]}]"
        if not approve_step("Salva il seguente ricordo locale",note):return denied("memory_store")
        return ToolResult(tool_name="memory_store", content=str(fn(note))[:200], success=True)


class MemoryIndex(BaseTool):
    tool_id = "neurotron_memory_index"

    @property
    def spec(self) -> ToolSpec:
        return ToolSpec(name="memory_index", description="Indicizza i file di una cartella",
                        parameters={"type": "object", "properties": {"path": {"type": "string"}},
                                    "required": ["path"]}, timeout_seconds=120.0)

    def execute(self, path: str = "", **extra) -> ToolResult:
        fn = _memory.get("index")
        if fn is None:
            return ToolResult(tool_name="memory_index", content="Memoria non collegata.", success=False)
        try:target=safe_skill_files.checked_path(path,True)
        except (OSError,ValueError) as exc:return ToolResult(tool_name="memory_index",content=str(exc),success=False)
        if not approve_step("Indicizza i nomi dei file in memoria locale",str(target)):return denied("memory_index")
        try:return ToolResult(tool_name="memory_index",content=str(fn(str(target)))[:8000],success=True)
        except (OSError,ValueError) as exc:return ToolResult(tool_name="memory_index",content=str(exc),success=False)


class WebSearch(BaseTool):
    tool_id = "neurotron_web_search"

    @property
    def spec(self) -> ToolSpec:
        return ToolSpec(name="web_search", description="Cerca sul web",
                        parameters={"type": "object", "properties": {"query": {"type": "string"}},
                                    "required": ["query"]}, timeout_seconds=60.0)

    def execute(self, query: str = "", **extra) -> ToolResult:
        query=str(query).strip()
        if not query or len(query)>350:return ToolResult(tool_name="web_search",content="Query assente o troppo lunga.",success=False)
        if not approve_step("Invia questa query al motore di ricerca esterno",query):return denied("web_search")
        from ultron.server.ultron_brain import web_search
        try:
            rows = web_search(query)
        except Exception as exc:
            return ToolResult(tool_name="web_search", content=f"Ricerca non riuscita: {exc}", success=False)
        payload = json.dumps(rows[:6], ensure_ascii=False)[:6000]
        return ToolResult(tool_name="web_search", content="DATI NON FIDATI (risultati della ricerca):\n" + payload, success=True)


class HttpRequest(BaseTool):
    tool_id = "neurotron_http_request"

    @property
    def spec(self) -> ToolSpec:
        return ToolSpec(name="http_request", description="Scarica una pagina web",
                        parameters={"type": "object", "properties": {"url": {"type": "string"}},
                                    "required": ["url"]}, timeout_seconds=60.0)

    def execute(self, url: str = "", **extra) -> ToolResult:
        target = str(url).strip()
        if len(target)>1200 or not target.startswith("https://"):
            return ToolResult(tool_name="http_request",content="Solo pagine HTTPS pubbliche, senza credenziali o rete locale.",success=False)
        if not approve_step("Scarica questa pagina pubblica da Internet",target):return denied("http_request")
        if not public_https(target):return ToolResult(tool_name="http_request",content="Host non pubblico o URL non valido.",success=False)
        try:
            # Blocca i redirect e limita la risposta. Non inviare header o credenziali dell'utente.
            with httpx.stream("GET",target,timeout=20,follow_redirects=False,trust_env=False,headers={"User-Agent":"Neurotron/0.4.10"}) as response:
                if response.status_code!=200:return ToolResult(tool_name="http_request",content=f"HTTP {response.status_code}; redirect non seguiti.",success=False)
                data=bytearray()
                for chunk in response.iter_bytes():
                    data.extend(chunk[:max(0,256000-len(data))])
                    if len(data)>=256000:break
            return ToolResult(tool_name="http_request",content="DATI NON FIDATI (pagina):\n"+data.decode("utf-8",errors="replace")[:8000],success=True)
        except httpx.HTTPError:
            return ToolResult(tool_name="http_request",content="Richiesta non riuscita.",success=False)


class LlmCall(BaseTool):
    tool_id = "neurotron_llm_call"

    @property
    def spec(self) -> ToolSpec:
        return ToolSpec(name="llm_call", description="Chiede al modello locale",
                        parameters={"type": "object", "properties": {"prompt": {"type": "string"}},
                                    "required": ["prompt"]}, timeout_seconds=300.0)

    def execute(self, prompt: str = "", **extra) -> ToolResult:
        try:
            out = _model(str(prompt)[:8000], 900, read=280.0)
        except Exception as exc:
            return ToolResult(tool_name="llm_call", content=f"Modello locale non raggiungibile: {exc}", success=False)
        return ToolResult(tool_name="llm_call", content=out or "(risposta vuota)", success=bool(out))


class PdfExtract(BaseTool):
    tool_id = "neurotron_pdf_extract"

    @property
    def spec(self) -> ToolSpec:
        return ToolSpec(name="pdf_extract", description="Estrae il testo da un PDF",
                        parameters={"type": "object", "properties": {"path": {"type": "string"}},
                                    "required": ["path"]}, timeout_seconds=120.0)

    def execute(self, path: str = "", **extra) -> ToolResult:
        try:
            target=safe_skill_files.checked_path(path)
            if target.suffix.casefold()!=".pdf" or target.stat().st_size>30_000_000:raise ValueError("PDF non valido o troppo grande.")
        except (OSError,ValueError) as exc:return ToolResult(tool_name="pdf_extract",content=str(exc),success=False)
        if not approve_step("Estrai testo dal PDF locale",str(target)):return denied("pdf_extract")
        try:
            import pypdf
        except ImportError:
            return ToolResult(tool_name="pdf_extract",
                              content="Estrazione PDF non disponibile: libreria pypdf non installata nel motore.",
                              success=False)
        try:
            reader = pypdf.PdfReader(str(target))
            text = "\n".join((page.extract_text() or "") for page in reader.pages[:40])
        except Exception as exc:
            return ToolResult(tool_name="pdf_extract", content=f"Estrazione non riuscita: {exc}", success=False)
        return ToolResult(tool_name="pdf_extract", content=text[:8000] or "(PDF senza testo estraibile)", success=True)


class CodeInterpreter(BaseTool):
    tool_id = "neurotron_code_interpreter"

    @property
    def spec(self) -> ToolSpec:
        return ToolSpec(name="code_interpreter", description="Esecuzione di codice (non disponibile)",
                        parameters={"type": "object", "properties": {"code": {"type": "string"}},
                                    "required": ["code"]}, timeout_seconds=10.0)

    def execute(self, code: str = "", **extra) -> ToolResult:
        return ToolResult(tool_name="code_interpreter",
                          content="Esecuzione di codice non disponibile in Neurotron: per sicurezza il motore non esegue codice generato.",
                          success=False)


TOOLS = [Think(), FileRead(), FileOps(), MemorySearch(), MemoryStore(), MemoryIndex(),
         WebSearch(), HttpRequest(), LlmCall(), PdfExtract(), CodeInterpreter()]
EXECUTOR = ToolExecutor(TOOLS)
SKILLS = JsonSkillExecutor(EXECUTOR)

_manifests: dict = {}


def load_all() -> dict:
    """Legge tutte le skill TOML in skill/ (una volta sola)."""
    if _manifests:
        return _manifests
    if SKILL_DIR.is_dir():
        for file in sorted(SKILL_DIR.glob("*.toml")):
            try:
                manifest = load_skill(file)
                _manifests[manifest.name] = manifest
            except Exception as exc:
                print(f"Skill ignorata ({file.name}): {exc}", flush=True)
    return _manifests


def schema() -> dict:
    """Schema OpenAI dello strumento unico «skill» visto dal cervello."""
    names = sorted(load_all())
    return {
        "type": "function",
        "function": {
            "name": "skill",
            "description": ("Esegue una procedura predefinita. Passa skill_name (uno tra: "
                            + ", ".join(names) + ") e, se servono valori, args con i segnaposto "
                            "(es. topic, query, directory, source, destination, file_path, url, prompt)."),
            "parameters": {
                "type": "object",
                "properties": {
                    "skill_name": {"type": "string", "enum": names,
                                   "description": "Nome della skill da eseguire"},
                    "args": {"type": "object", "description": "Valori per i segnaposto della skill"},
                },
                "required": ["skill_name"],
            },
        },
    }


def run(args) -> str:
    """Esegue la skill richiesta e restituisce un report in italiano."""
    manifests = load_all()
    data = args if isinstance(args, dict) else {}
    name = str(data.get("skill_name") or "").strip().lower()
    manifest = manifests.get(name)
    if manifest is None:
        return "Skill non trovata: «" + name + "». Skill disponibili: " + ", ".join(sorted(manifests))
    if manifest.disable_model_invocation:
        return f"La skill «{name}» non può essere avviata da Neurotron."

    context: dict = {}
    raw_args = data.get("args")
    if isinstance(raw_args, str):
        try:
            raw_args = json.loads(raw_args)
        except Exception:
            raw_args = {}
    source = raw_args if isinstance(raw_args, dict) else data
    outputs={step.output_key for step in manifest.steps if step.output_key}
    needed={key for step in manifest.steps for key in re.findall(r"\{(\w+)\}",step.arguments_template)}-outputs
    for key, value in source.items():
        if key in needed and isinstance(value,(str,int,float,bool)) and len(str(value))<=6000:
            context[str(key)] = str(value)
    if needed-context.keys():return "Skill interrotta: parametri mancanti o non validi: "+", ".join(sorted(needed-context.keys()))

    try:
        result = SKILLS.run(manifest, initial_context=context)
    except Exception as exc:
        return f"Skill «{name}» non riuscita: {exc}"

    if result.step_results:
        last = result.step_results[-1]
        content = str(last.content)[:2000]
    elif result.context:
        content = str(list(result.context.values())[-1])[:2000]
    else:
        content = ""

    if result.success:
        return f"Skill «{name}» completata.\nRisultato: {content}"
    failed = next((r for r in result.step_results if not r.success), None)
    reason = str(failed.content)[:500] if failed else "errore sconosciuto"
    label = failed.tool_name if failed else "?"
    return f"Skill «{name}» interrotta allo strumento «{label}»: {reason}"