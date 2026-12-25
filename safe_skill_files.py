"""Operazioni skill deterministiche. Nessuna shell o esecuzione di codice generato."""
from pathlib import Path
import collections, hashlib, os, stat, zipfile
from datetime import datetime

MAX_FILES = 500
MAX_BYTES = 250 * 1024 * 1024
BLOCK_NAMES = {'.git','.ssh','.gnupg','.codex','.aws','.azure','.config','appdata','windows','program files','program files (x86)','programdata','system volume information','$recycle.bin'}
SECRET_SUFFIXES = {'.key','.pem','.p12','.pfx','.jks','.keystore','.kdbx','.dpapi','.cred'}
TEXT_SUFFIXES = {'.txt','.md','.csv','.json','.toml','.yaml','.yml','.xml','.html','.css','.js','.ts','.py','.java','.kt','.cs','.c','.cpp','.h','.sql','.log','.ini'}

def protected(p):
    for part in p.parts[1:]:
        n=part.casefold()
        if n.startswith('.') or n in BLOCK_NAMES or 'credential' in n or 'password' in n:
            return True
    return p.suffix.casefold() in SECRET_SUFFIXES

def reparse(p):
    s=p.lstat()
    return p.is_symlink() or bool(getattr(s,'st_file_attributes',0) & getattr(stat,'FILE_ATTRIBUTE_REPARSE_POINT',0))

def checked_path(text, directory=False):
    if not isinstance(text,str) or not text or len(text)>500 or text.startswith(('\\\\','//')):
        raise ValueError('Indica un percorso locale assoluto, non una rete.')
    p=Path(text)
    if not p.is_absolute() or p==Path(p.anchor) or p==Path.home() or '..' in p.parts:
        raise ValueError('Indica un file o una sottocartella precisa.')
    if protected(p) or any(reparse(q) for q in (p,*p.parents) if q!=Path(q.anchor)):
        raise ValueError('Percorso protetto, collegamento o cartella non consentita.')
    q=p.resolve(strict=True)
    if q==Path(q.anchor) or q==Path.home() or protected(q):
        raise ValueError('Percorso protetto.')
    if directory and not q.is_dir():raise ValueError('Cartella non trovata.')
    if not directory and not q.is_file():raise ValueError('File non trovato.')
    return q

def collect(root,recursive=True):
    rows=[]; total=0; visited=0
    walk=os.walk(root,followlinks=False)
    for folder,dirs,files in walk:
        visited+=1
        if visited>1000:raise ValueError('Troppo grande: scegli una cartella più piccola.')
        base=Path(folder)
        dirs[:]=[d for d in dirs if not protected(base/d) and not reparse(base/d)] if recursive else []
        for name in sorted(files):
            p=base/name
            if protected(p) or reparse(p) or not p.is_file():continue
            if len(rows)>=MAX_FILES:raise ValueError('Oltre 500 file: restringi la cartella.')
            size=p.stat().st_size;total+=size
            if total>MAX_BYTES:raise ValueError('Oltre 250 MiB: restringi la cartella.')
            rows.append(p)
    return rows

def analyze(directory,operation,query=''):
    root=checked_path(directory,True)
    items=collect(root,recursive=operation!='organize')
    if operation=='dedupe':
        groups=collections.defaultdict(list)
        for p in items:
            h=hashlib.sha256()
            with p.open('rb') as f:
                for chunk in iter(lambda:f.read(1024*1024),b''):h.update(chunk)
            groups[h.hexdigest()].append(p)
        dup=[g for g in groups.values() if len(g)>1]
        reclaim=sum(sum(p.stat().st_size for p in g[1:]) for g in dup)
        lines=[f'Gruppi duplicati: {len(dup)}. Spazio potenziale {reclaim} byte. Nessun file eliminato.']
        for g in dup[:30]:lines.append(' | '.join(str(p.relative_to(root)) for p in g)[:600])
        return '\n'.join(lines)
    if operation=='organize':
        groups=collections.defaultdict(list)
        for p in items:
            s=p.suffix.lower()
            group=('immagini' if s in {'.png','.jpg','.jpeg','.gif','.webp'} else 'documenti' if s in {'.pdf','.txt','.docx','.xlsx','.md','.csv'} else 'codice' if s in TEXT_SUFFIXES else 'archivi' if s in {'.zip','.7z','.rar'} else 'media' if s in {'.mp3','.mp4','.wav'} else 'altro')
            groups[group].append(p.name)
        return 'Anteprima organizzazione, nessun file spostato:\n'+'\n'.join(f'{key}: {len(rows)}; '+', '.join(rows[:15]) for key,rows in sorted(groups.items()))
    if operation=='search':
        q=str(query).strip().casefold()
        if not q:raise ValueError('Specifica la query.')
        found=[str(p.relative_to(root)) for p in items if q in p.name.casefold() and p.suffix.lower() in TEXT_SUFFIXES|{'.pdf'}]
        return f'{len(found)} nomi corrispondenti (nessun contenuto letto):\n'+'\n'.join(found[:50])
    raise ValueError('Operazione non disponibile.')

def backup(source,destination):
    src=checked_path(source,True); dst=checked_path(destination,True)
    if src==dst or src in dst.parents:raise ValueError('La destinazione deve essere fuori dalla cartella sorgente.')
    rows=collect(src)
    if not rows:raise ValueError('Non ci sono file consentiti da copiare.')
    target=dst/('neurotron_backup_'+datetime.now().strftime('%Y%m%d_%H%M%S_%f')+'.zip')
    created=False
    try:
        with zipfile.ZipFile(target,'x',compression=zipfile.ZIP_DEFLATED) as z:
            created=True
            for p in rows:z.write(p,p.relative_to(src))
        with zipfile.ZipFile(target,'r') as z:
            if z.testzip() is not None or len(z.namelist())!=len(rows):raise ValueError('Verifica archivio non riuscita.')
    except Exception:
        if created and target.is_file() and target.parent==dst:target.unlink()
        raise
    return f'Backup verificato: {target}; {len(rows)} file. Esclusi file protetti e collegamenti.'
