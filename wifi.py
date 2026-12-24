"""Solo sincronizzazione. Nessun accesso agli strumenti o alle conversazioni."""
import base64, datetime as dt, ipaddress, json, os, secrets, socket, tempfile, threading
from pathlib import Path
import uvicorn
from fastapi import FastAPI
from fastapi.responses import JSONResponse
from cryptography import x509
from cryptography.hazmat.primitives import hashes, serialization as ser
from cryptography.hazmat.primitives.asymmetric import ec
import win32crypt

def addresses():
    ranges = [ipaddress.ip_network(n) for n in ('10.0.0.0/8','172.16.0.0/12','192.168.0.0/16')]
    return sorted({a for a in socket.gethostbyname_ex(socket.gethostname())[2]
                   if any(ipaddress.ip_address(a) in n for n in ranges)})

def identity(ip, path):
    now = dt.datetime.now(dt.timezone.utc)
    if path.exists():
        data = json.loads(win32crypt.CryptUnprotectData(path.read_bytes(),None,None,None,1)[1])
        cert = x509.load_pem_x509_certificate(data['cert'].encode())
        if data['ip']==ip and now < cert.not_valid_after_utc:
            return data, cert
    key = ec.generate_private_key(ec.SECP256R1())
    name = x509.Name([x509.NameAttribute(x509.NameOID.COMMON_NAME, 'Neurotron')])
    cert = (x509.CertificateBuilder().subject_name(name).issuer_name(name)
            .public_key(key.public_key()).serial_number(x509.random_serial_number())
            .not_valid_before(now-dt.timedelta(minutes=5)).not_valid_after(now+dt.timedelta(days=365))
            .add_extension(x509.SubjectAlternativeName([x509.IPAddress(ipaddress.ip_address(ip))]),False)
            .sign(key,hashes.SHA256()))
    data = dict(ip=ip,token=secrets.token_urlsafe(18),cert=cert.public_bytes(ser.Encoding.PEM).decode(),
                key=key.private_bytes(ser.Encoding.PEM,ser.PrivateFormat.PKCS8,ser.NoEncryption()).decode())
    path.parent.mkdir(parents=True,exist_ok=True)
    with tempfile.NamedTemporaryFile(dir=path.parent,delete=False) as tmp:
        tmp.write(win32crypt.CryptProtectData(json.dumps(data).encode(),None,None,None,None,1))
    os.replace(tmp.name,path)
    return data,cert

def service(sync, token):
    app=FastAPI(openapi_url=None,docs_url=None,redoc_url=None,redirect_slashes=False)
    @app.middleware('http')
    async def guard(req, call_next):
        if ('origin' in req.headers or not secrets.compare_digest(
                req.headers.get('authorization','').encode(),('Bearer '+token).encode())):
            return JSONResponse({},403)
        size=req.headers.get('content-length','')
        if not size.isdigit() or len(size)>7 or int(size)>3800000:
            return JSONResponse({},413)
        return await call_next(req)
    app.post('/sync')(sync)
    return app

def start(sync):
    options=addresses()
    if not options:
        raise RuntimeError('Collega il PC a una rete privata IPv4.')
    ip=options[0] if len(options)==1 else input('Indirizzo del PC sulla rete privata ('+', '.join(options)+'): ').strip()
    if ip not in options:
        raise ValueError('Indirizzo non disponibile')
    data,cert=identity(ip,Path(os.environ['LOCALAPPDATA'])/'Neurotron'/'wifi.dat')
    with tempfile.TemporaryDirectory() as folder:
        pem=Path(folder)/'tls.pem'
        password=secrets.token_urlsafe(32)
        key=ser.load_pem_private_key(data['key'].encode(),password=None)
        pem.write_bytes(key.private_bytes(ser.Encoding.PEM,ser.PrivateFormat.PKCS8,
                        ser.BestAvailableEncryption(password.encode()))+data['cert'].encode())
        config=uvicorn.Config(service(sync,data['token']),host=ip,port=18762,
             ssl_certfile=str(pem),ssl_keyfile=str(pem),ssl_keyfile_password=password,
             access_log=False,proxy_headers=False,limit_concurrency=8,log_level='warning')
        config.load()
    server=uvicorn.Server(config)
    worker=threading.Thread(target=server.run,daemon=True)
    worker.start()
    while not server.started:
        worker.join(.1)
        if not worker.is_alive():
            raise RuntimeError('Servizio Wi-Fi non disponibile')
    pin=base64.urlsafe_b64encode(cert.fingerprint(hashes.SHA256())).decode().rstrip('=')
    print('Codice privato per Second Brain su Android (non condividerlo):')
    print(ip+'|'+pin+'|'+data['token'],flush=True)
    return data['token']


def persist(merge, incoming):
    """Aggiorna l'archivio DPAPI anche quando Neurotron.exe è chiuso."""
    import win32file
    import time
    folder=Path(os.environ["LOCALAPPDATA"])/"Neurotron"
    path=folder/"memoria.dat"
    for attempt in range(25):
        try:
            handle=win32file.CreateFile(str(folder/"memoria.lock"),win32file.GENERIC_WRITE,0,
                        None,win32file.OPEN_ALWAYS,win32file.FILE_ATTRIBUTE_NORMAL,None)
            break
        except win32file.error as exc:
            if exc.winerror!=32 or attempt==24:
                raise
            time.sleep(.02)
    try:
        current=json.loads(win32crypt.CryptUnprotectData(path.read_bytes(),None,None,None,1)[1]) if path.exists() else []
        local=merge({},current)
        combined=merge(local,incoming)
        rows=sorted(combined.values(),key=lambda x:-x["date"])
        if rows!=current:
            raw=json.dumps(rows,ensure_ascii=False,separators=(",",":")).encode()
            encrypted=win32crypt.CryptProtectData(raw,None,None,None,None,1)
            with tempfile.NamedTemporaryFile(dir=folder,delete=False) as tmp:
                tmp.write(encrypted)
                tmp.flush()
                os.fsync(tmp.fileno())
            os.replace(tmp.name,path)
        return rows
    finally:
        handle.Close()
