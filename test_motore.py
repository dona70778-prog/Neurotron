import unittest,sys,time,subprocess
from unittest.mock import patch
import os,tempfile
profile=tempfile.TemporaryDirectory()
os.environ["LOCALAPPDATA"]=profile.name
import motore as m
from fastapi.testclient import TestClient

class Prove(unittest.TestCase):
 def setUp(self):
    self.c=TestClient(m.app,base_url="http://127.0.0.1:18761")
    self.h={"Authorization":"Bearer "+m.token}
    m.records={}
 def test_sync(self):
    def sync(items):
        return self.c.post("/sync",headers=self.h,json={"records":items})
    a={"date":1,"text":"Vecchia nota"}
    b={"date":2,"id":"b","text":"Telefono"}
    self.assertEqual(self.c.post("/sync",json={"records":[]}).status_code,403)
    self.assertEqual(sync([a]).status_code,200)
    self.assertEqual(len(sync([b]).json()["records"]),2)
    self.assertEqual(sync([dict(a,text="Conflitto")]).status_code,409)
    self.assertEqual(sync([{"date":1,"deleted":True}]).status_code,200)
    self.assertTrue(sync([a,b]).json()["records"][1]["deleted"])
    self.assertEqual(sync([None]).status_code,409)
 def test_comando_italiano(self):
    first=m.pilot_mode._OPEN_FIRST.match("Per favore apri Calcolatrice e poi somma 2 e 3")
    self.assertEqual(first.groups(),("Calcolatrice","somma 2 e 3"))
 def test_conferma(self):
    m.declined.clear()
    with patch.object(m.ctypes.windll.user32,"MessageBoxW",return_value=7), patch.object(m,"original_tool") as execute:
        m.confirm_tool("test","desktop_scroll",{})
        self.assertTrue(m.declined.is_set())
        execute.assert_not_called()
    m.declined.clear()
 def test_proposta(self):
    draft={"kind":"pc","action":"test","args":{"nota":"esempio"}}
    self.assertIn("esempio",m.announce(draft))
    with patch.object(m,"original_approved") as run, patch.object(m.ctypes.windll.user32,"MessageBoxW",return_value=7):
        self.assertIn("annullata",m.approve("test",draft,"confermo"))
        self.assertIsNone(m.approve("test",draft,"confermo forse"))
        run.assert_not_called()
 def test_pilot(self):
    body={"messages":[{"role":"user","content":"Apri Calcolatrice e poi verifica la finestra"}],"session":"test"}
    with patch.object(m.ctypes.windll.user32,"MessageBoxW",return_value=7):
        self.assertIn("annullata",self.c.post("/pilot",headers=self.h,json=body).json()["text"])
    with patch.object(m.ctypes.windll.user32,"MessageBoxW",return_value=6), \
         patch.object(m.pilot_mode,"_screen",return_value="Finestra di prova"), \
         patch.object(m.pilot_mode,"_cursor"), \
         patch.object(m.pilot_mode,"_stream",return_value=iter(['done "Prova riuscita"\n'])), \
         patch.object(m.brain,"_run_tool",return_value="Test"):
        res=self.c.post("/pilot",headers=self.h,json=body)
        self.assertIn("Prova riuscita",res.json()["text"])
        self.assertFalse(m.pilot_mode.active())
 def test_sessione(self):
    body={"messages":[{"role":"user","content":"Apri Calcolatrice"}],"session":"test","pilotId":"a"*32}
    def send():
        return self.c.post("/pilot",headers=self.h,json=body).json()
    with patch.object(m.ctypes.windll.user32,"MessageBoxW",return_value=6) as ask, \
         patch.object(m,"original_tool",return_value="ok") as run, \
         patch.object(m.pilot_mode,"_cursor"), patch.object(m.pilot_mode,"_Stop"):
        self.assertTrue(send()["pilotActive"])
        self.assertTrue(send()["pilotActive"])
        self.assertEqual(ask.call_count,1)
        self.assertEqual(run.call_count,2)
        with patch.object(m,"PILOT_IDLE",0):
            send()
        send()
        self.assertEqual(ask.call_count,2)
        self.assertEqual(self.c.post("/pilot/end",json=body).status_code,403)
        self.c.post("/pilot/end",headers=self.h,json=body)
        send()
        self.assertEqual(ask.call_count,3)
        body["pilotId"]="b"*32
        ask.return_value=7
        self.assertIn("annullata",send()["text"])
        self.assertIn("annullata",send()["text"])
        self.assertEqual(ask.call_count,5)
        self.assertEqual(run.call_count,5)
        self.assertIsNone(m.pilot_grant)
        ask.return_value=6
        with patch.object(m.brain,"ultron_reply",side_effect=lambda *a:{"text":m.confirm_tool("assistente","desktop_click",{})}):
            send()
            self.assertEqual(ask.call_count,7)
        with patch.object(m.brain,"ultron_reply",side_effect=lambda *a:m.pilot_mode.STATE.update(status="stopped") or {"text":"STOP"}):
            self.assertNotIn("pilotActive",send())
            self.assertIsNone(m.pilot_grant)
        body["pilotId"]="invalido"
        self.assertEqual(self.c.post("/pilot",headers=self.h,json=body).status_code,400)
 def test_locale(self):
    if not m.os.getenv("GGUF_TEST"): self.skipTest("Imposta GGUF_TEST e LLAMA_TEST")
    proc=subprocess.Popen([m.os.environ["LLAMA_TEST"],"-m",m.os.environ["GGUF_TEST"],"--host","127.0.0.1","--port","18081","--alias","neurotron","-c","16384","-t","4","-tb","4","--jinja","--no-webui"],stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL,creationflags=subprocess.CREATE_NO_WINDOW)
    try:
        for i in range(80):
            self.assertIsNone(proc.poll())
            try:
                if m.httpx.get("http://127.0.0.1:18081/health",timeout=1,trust_env=False).status_code==200:break
            except m.httpx.HTTPError:pass
            time.sleep(.25)
        body={"messages":[{"role":"user","content":"Ripeti esattamente questa parola: Roma"}]}
        res=self.c.post("/local",headers=self.h,json=body)
        self.assertIn("Roma",res.json()["choices"][0]["message"]["content"])
        with patch.object(m.ctypes.windll.user32,"MessageBoxW",return_value=6), patch.object(m.brain,"_run_tool",return_value="Test"):
            body["session"]="locale"
            reply=self.c.post("/assistente",headers=self.h,json=body)
            self.assertEqual(reply.status_code,200)
            self.assertTrue(reply.json()["text"].strip())
    finally:
        if proc.poll() is None:proc.terminate()
        proc.wait()

if __name__=="__main__":unittest.main()
