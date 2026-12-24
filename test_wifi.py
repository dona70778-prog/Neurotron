import contextlib, io, os, ssl, tempfile, unittest
from pathlib import Path
from unittest.mock import patch
import httpx
from fastapi.testclient import TestClient
import wifi
import motore as m

class Rete(unittest.TestCase):
    def test_https(self):
        m.records={}
        with tempfile.TemporaryDirectory() as tmp, patch.dict(os.environ,LOCALAPPDATA=tmp), patch.object(wifi,'addresses',return_value=['127.0.0.1']):
            with contextlib.redirect_stdout(io.StringIO()):
                token=wifi.start(m.sync)
            path=Path(tmp)/'Neurotron'/'wifi.dat'
            data,cert=wifi.identity('127.0.0.1',path)
            self.assertEqual(data['token'],token)
            self.assertNotIn(token.encode(),path.read_bytes())
            ctx=ssl.create_default_context(cadata=data['cert'])
            h={'Authorization':'Bearer '+token}
            with httpx.Client(base_url='https://127.0.0.1:18762',verify=ctx,trust_env=False) as phone, patch.object(m,'wifi_token',token):
                pc=TestClient(m.app,base_url='http://127.0.0.1:18761',headers=h)
                self.assertEqual(phone.post('/sync',json={},headers={'Authorization':'Bearer x'}).status_code,403)
                self.assertEqual(phone.post('/sync',json={},headers=dict(h,Origin='https://example.org')).status_code,403)
                for url in ('/pilot','/assistente','/local'):
                    self.assertEqual(phone.post(url,json={},headers=h).status_code,404)
                    self.assertEqual(pc.post(url,json={}).status_code,403)
                a={'date':1,'id':'a','text':'Città'}
                b={'date':2,'id':'b','text':'Telefono'}
                self.assertEqual(pc.post('/sync',json={'records':[a]}).status_code,200)
                disk=path.with_name("memoria.dat")
                self.assertNotIn("Città".encode(),disk.read_bytes())
                m.records={}
                self.assertEqual(wifi.persist(m.merge,[]),[a])
                self.assertEqual(phone.post('/sync',json={'records':[b]},headers=h).json()['records'],[b,a])
                self.assertEqual(pc.post('/sync',json={'records':[a]}).json()['records'],[b,a])
                phone.post('/sync',json={'records':[dict(b,deleted=True)]},headers=h).raise_for_status()
                self.assertTrue(wifi.persist(m.merge,[])[0]['deleted'])
                saved=disk.read_bytes()
                self.assertEqual(phone.post('/sync',json={'records':[dict(a,text='Altro')]},headers=h).status_code,409)
                self.assertEqual(saved,disk.read_bytes())
                self.assertTrue(pc.post('/sync',json={'records':[b]}).json()['records'][0]['deleted'])

if __name__=='__main__':
    unittest.main()
