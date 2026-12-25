# Neurotron — 0.4.18

## «Neuro» a schermo spento su Android

1. Apri **Impostazioni → Neuro a schermo spento**. Scegli 15 minuti, 1 ora o 2 ore e tocca **Avvia ascolto in background**. Conferma e autorizza microfono e notifiche. Serve Android 12 o successivo con riconoscimento e voce italiani offline.
2. Quando compare **Di’ «Neuro»**, puoi passare a un’altra app o spegnere lo schermo. Di’ **«Neuro»**, aspetta «Sì, dimmi» e il bip, poi chiedi **«Che ore sono?»**. Puoi anche dire «Neuro, che giorno è oggi?» o «Neuro, calcola 12 più 30». Controlla il volume multimediale.
3. Per interrompere, scegli **Ferma ascolto** nella notifica oppure di’ **«Neuro, smetti di ascoltare»**. Il conto alla rovescia è nella notifica. Alla scadenza, alla rimozione dell’app dalle recenti o dopo un riavvio devi avviare un’altra sessione con l’app aperta.

La sessione è facoltativa e sospende il richiamo ordinario. Risponde ad alta voce a chiunque sia vicino, anche con telefono bloccato. Usa solo ora, data, calcoli semplici e «mi senti?». Non sblocca il telefono e non accede a chat, Groq, Pilot o Second Brain. Non archivia audio né trascrizioni. Per ridurre i falsi richiami considera il primo risultato definitivo con «Neuro» o «Neurotron». Le pronunce aggiuntive e «neutro» restano disponibili con il richiamo ordinario.

Tra i tentativi di riconoscimento ci sono brevi pause. L’ascolto consuma batteria e può essere interrotto dal sistema, da un altro uso del microfono o da ripetuti errori del riconoscitore. Dettatura, test microfono, download dell’italiano e lettura dall’app chiudono la sessione. In caso di difficoltà riapri le impostazioni e verifica lo stato del servizio e le autorizzazioni. Su Windows resta la dettatura manuale.

Riferimenti tecnici consultati il 25 dicembre 2026 su Android Developers — [servizio microfono](https://developer.android.com/develop/background-work/services/fgs/service-types#microphone), [avvio del servizio](https://developer.android.com/develop/background-work/services/fgs/launch), [limiti del riconoscimento vocale](https://developer.android.com/reference/android/speech/SpeechRecognizer) e [gestione dell’attività del processore](https://developer.android.com/develop/background-work/background-tasks/awake/wakelock/set).

## Novità della 0.4.17

- Richiamo Android più tollerante con il nome inventato «Neurotron»: il riconoscimento offline italiano può trascriverlo come «neuro» o «neutro», ora accettati come varianti predefinite insieme a «Neurotron» e «Neuro Tron». Restano esclusi i falsi positivi come «neutron», «neurotronico», «neuroni» e «neurotrasmettitore».
- Le pronunce aggiuntive non valide rimaste salvate da versioni precedenti vengono rimosse all'avvio; le pronunce aggiuntive esplicitamente confermate e valide restano invariate. Nessun nuovo permesso e nessuna migrazione dei dati.

## Richiamo ordinario con l’app aperta

Con l’app aperta tocca **Attiva «Neuro»** e accetta l’ascolto. Quando compare **In ascolto**, di’ «Neuro». La voce risponde «Sì, dimmi». Aspetta il pulsante verde **Parla ora** e chiedi «Che ore sono?». Puoi anche dire «Neuro, che ore sono?» in una frase. In assenza della voce italiana, segui il segnale e le indicazioni a schermo. Se non senti la risposta, verifica il volume multimediale e usa **Impostazioni → Prova voce**.

Il richiamo locale funziona anche senza chiave per ora, data e calcoli. Per le domande a Groq occorrono la modalità Groq configurata e un consenso separato. L’app conserva la preferenza Groq della 0.4.12. **Ferma** disattiva entrambe le preferenze. L’ascolto è limitato a 5 minuti o 45 tentativi e si interrompe in background o a schermo spento. Tra due tentativi ci sono brevi pause. È necessario il riconoscimento offline di Android 12 o successivo con italiano installato.

Se il richiamo non reagisce, usa **Impostazioni → Test microfono locale** e pronuncia il nome indicato. Se la prova riesce, l’app dice «Ti ho sentito» e ferma il microfono. Il test non risponde alle domande. Per fare una domanda scegli **Riattiva «Neuro»** oppure **Attiva «Neuro»**. Se il telefono trascrive il nome in modo diverso, controlla il nome proposto. Tocca **Usa «…» per il richiamo locale** e conferma solo se contiene il nome che volevi. Puoi anche inserire «Ehi assistente» in **Pronuncia aggiuntiva**. La pronuncia aggiuntiva e il recupero da risultati provvisori consentono solo risposte locali. Non si salvano file audio.

Assistente italiano per Windows x64 con AVX2 e Android ARM64 8 o successivo. [Scarica i pacchetti](https://github.com/dona70778-prog/Neurotron/releases).

Su Windows estrai tutto lo ZIP e apri Neurotron.exe. Servono .NET Framework 4.8 e Microsoft Edge WebView2. L'eseguibile non ha firma Authenticode. Su Android usa l'APK firmato e una WebView aggiornata.

## Novità della 0.4.3

Il nucleo verde fluo resta al centro anche durante la lettura. Toccalo per interrompere la voce. Anteprime della lettura con dati simulati su [Windows](https://github.com/dona70778-prog/Neurotron/blob/v0.4.3/docs/anteprime/Nucleo-Windows.png) e [Android](https://github.com/dona70778-prog/Neurotron/blob/v0.4.3/docs/anteprime/Nucleo-Android.png).

Al primo comando Pilot controlla la richiesta e autorizza la sessione sul dispositivo da controllare. I comandi successivi e i gesti ordinari non richiedono un altro sì. Per revocare il consenso scegli **Termina sessione Pilot**, cambia modalità o inizia una nuova chat. La sessione scade dopo 10 minuti di inattività. Su Android si chiude anche a schermo spento. Il permesso di Accessibilità di Android, la condivisione dei ricordi e le conferme dell’assistente sono separati. Su Windows aggiorna anche il motore e riavvialo.

Apri **Impostazioni**, scegli una voce italiana e una delle cinque velocità, poi seleziona **Prova voce**. Su Android la scelta automatica privilegia le voci locali italiane di qualità più alta dichiarata dal motore. Se mancano, installa i dati vocali italiani e riapri l’app. Orari, percentuali, importi e alcune sigle vengono adattati per la sola lettura.

## Novità della 0.4.1

Il logo riprende il nucleo verde fluo. Guarda le anteprime per [Windows](https://github.com/dona70778-prog/Neurotron/blob/v0.4.1/docs/anteprime/Windows.png) e [Android](https://github.com/dona70778-prog/Neurotron/blob/v0.4.1/docs/anteprime/Android.png) con dati simulati.

L’interfaccia viola con il nucleo verde fluo è comune a Windows e Android. Tocca il nucleo per dettare. Su PC puoi anche premere Spazio fuori dai campi. In alto trovi Nuova chat (+), Second Brain (cervello) e le impostazioni (cursori). Su schermo piccolo il fumetto apre la trascrizione. La scelta di inviare ricordi si trova in Second Brain e vale per una sola domanda. Il pulsante Pilot seleziona la modalità del dispositivo e apre la configurazione.

Su Android la chat si adatta alla tastiera e alle barre di sistema. Puoi inviare dalla tastiera o con **Invia**. Installa l’APK sopra la 0.4.0 senza disinstallare. Il formato del Second Brain rimane invariato.

Con Pilot sul telefono prova «Puoi aprire la Calcolatrice?» o «Aprimi l’app Calcolatrice, per favore». Controlla il primo comando nella barra di Pilot. La barra mostra il tempo rimasto. Dopo 45 secondi senza risposta Pilot annulla l’azione. Se più pacchetti hanno lo stesso nome, apri l’app manualmente. Pilot verifica l’app in primo piano e ricontrolla i controlli prima di toccare, scrivere o inviare.

## Prima conversazione

- Prova «Che ore sono?», «Che giorno è?» o «Calcola 12 + 30» senza rete.
- Scrivi «Ricorda: per il progetto orto preferisco il basilico». In Second Brain puoi cercare o eliminare il ricordo. Fino a 500 note di 1500 caratteri ciascuna. Nuova chat mantiene le note.
- Per usare la modalità Server personale configura un server compatibile con POST /v1/chat/completions, modello ed eventuale chiave. Ad esempio, con un server OpenUltron già avviato su Windows prova http://127.0.0.1:8001 e il nome del modello installato. Android richiede HTTPS. Il servizio può addebitare costi.
- Seleziona l'invio dei ricordi e chiedi «Cosa pianto nel mio orto?». Controlla l'anteprima prima di confermare. La selezione usa parole comuni alla domanda e alle note, con priorità alle più recenti a parità di punteggio. Il turno con ricordi è escluso dai successivi invii automatici. Il server può conservare ciò che riceve.

La memoria cresce con le tue annotazioni e correzioni esplicite. È cifrata localmente tramite DPAPI su Windows e Android Keystore su Android. Puoi abilitare la sincronizzazione automatica sulla rete privata. Eliminare i dati può causare la perdita dei ricordi. Non salvare segreti. Il modello non viene riaddestrato.

## Avvio dei modelli

1. Su Windows installa [uv](https://github.com/astral-sh/uv) e apri **Avvia motore.cmd**. Al primo avvio scarica Python 3.13 e le dipendenze tramite Internet. Copia il codice temporaneo nel pannello **Configura l’intelligenza artificiale**. Tieni aperta la finestra.
2. Trascina un modello GGUF Instruct compatibile con llama.cpp su **Avvia modello.cmd**. In alternativa metti modello.gguf nella cartella estratta. I pesi vanno procurati separatamente da una fonte affidabile. Per gli strumenti scegli un modello con supporto alle chiamate di funzione e contesto di almeno 16.384 token. Per la sola memoria il modello non serve.
3. Prova **Modello locale sul PC** per una domanda, poi **Assistente OpenUltron sul PC** per gli strumenti. Il motore e llama-server ascoltano su 127.0.0.1, porte 18761 e 18081. Il secondo è accessibile ai processi locali senza codice. Usa un PC fidato.
4. Su Android puoi scegliere **GGUF su Android** e importare un GGUF ChatML senza collegare il PC. Usa un modello piccolo compatibile con la RAM disponibile. Il motore CPU ricarica il modello per ogni risposta e usa un contesto di 2048 token. Se lo superi seleziona Nuova chat.

## Second Brain automatico senza USB

1. Collega i dispositivi alla stessa rete privata. Sul PC chiudi il vecchio motore, installa uv se necessario, apri **Avvia WiFi.cmd** e **Neurotron.exe**. Il primo avvio scarica le dipendenze. Se richiesto, scegli l’IPv4 della rete domestica. Consenti TCP 18762 solo sulla rete privata. Non inoltrare porte dal router.
2. In Second Brain su Android inserisci il codice privato completo mostrato nella console, inclusi i due caratteri |. Premi **Abbina al PC** e conferma. Non inviare il codice via chat o email. È una credenziale per leggere e modificare tutti i ricordi.
3. Lascia il PC acceso, con **Avvia WiFi.cmd** in esecuzione. Puoi chiudere Neurotron.exe. In primo piano le app aggiornano i ricordi ogni 20 secondi. Offline le note restano locali.
4. Sul telefono attiva **Sincronizza anche in background tramite Wi-Fi**. Verifica in Second Brain la data dell’ultimo scambio in background. Per disattivarlo togli la spunta. Se cambi abbinamento devi riattivarlo. Per una verifica immediata riapri Neurotron sul telefono.

Android programma lo scambio anche dopo il riavvio. L’intervallo richiesto è di 15 minuti. Risparmio energetico, rete assente e restrizioni di sistema possono ritardarlo. Dopo un arresto forzato riapri l’app e verifica la spunta. Il servizio richiede accesso allo stato della rete e il permesso di ripristinare il lavoro al riavvio. Vedi [Android Developers, JobInfo.Builder](https://developer.android.com/reference/android/app/job/JobInfo.Builder#setPeriodic(long)), consultato il 25 dicembre 2026.

**Dimentica PC** ferma gli scambi successivi sul telefono. Per revocare tutti i codici chiudi il motore ed elimina solo %LOCALAPPDATA%\Neurotron\wifi.dat sul PC. Al riavvio abbina di nuovo. Ripeti anche al cambio di indirizzo del PC o alla scadenza annuale del certificato. Per evitare cambi frequenti prenota l’indirizzo sul router.

Il servizio HTTPS espone solo /sync, con verifica dell’impronta del certificato sul telefono. Le credenziali sono protette da DPAPI e Android Keystore. Il motore Wi-Fi aggiorna direttamente lo stesso archivio cifrato di Neurotron.exe. Chiudi le versioni precedenti prima di aggiornare entrambi i dispositivi. Usa una sola istanza del motore. Con **Avvia motore.cmd** la porta Wi-Fi resta chiusa. Il codice temporaneo per gli strumenti è separato. I limiti e le regole di fusione USB valgono anche per il Wi-Fi.

## Second Brain via USB

Sul PC installa Android SDK Platform Tools con adb nel PATH o nella cartella standard di Android Studio. Attiva il debug USB sul telefono e autorizza esclusivamente il tuo PC. Apri **Collega Android.cmd** con un solo telefono connesso. Inserisci il codice del motore anche nell’app Android.

In **Second Brain** premi **Sincronizza via USB** sul PC, poi sul telefono e ancora sul PC. Verifica le note su entrambi prima di chiudere. Il motore conserva una copia in RAM fino alla chiusura. Le eliminazioni prevalgono e lasciano un identificatore senza contenuto. Le note 0.1 ricevono un identificatore basato sulla data. Conflitti sullo stesso identificatore o oltre 500 note attive o 5000 voci totali bloccano la fusione. Il codice dà accesso all’intero archivio sincronizzato. A fine uso premi un tasto nella finestra del collegamento, chiudi il motore e disattiva il debug USB.

## Voce e Pilot

Usa la dettatura italiana, controlla il testo e invialo. Leggi riproduce l’ultima risposta. Nelle impostazioni puoi scegliere una voce italiana installata, ascoltare un esempio con **Prova voce**, regolare la velocità e attivare la lettura automatica. Voce, velocità e lettura automatica sono preferenze locali salvate; la lettura può essere disattivata in qualsiasi momento. La lettura delle risposte omette i blocchi di codice e gli indirizzi web. Ferma voce e Nuova chat interrompono la coda. Servono un microfono e le funzioni vocali italiane installate nel sistema. Il riconoscitore Android può usare la rete.

- **Pilot · controlla il PC** usa OpenUltron per leggere i controlli e agire su Windows. Il consenso vale per le azioni ordinarie della sessione. Sorveglia ogni gesto. Gli strumenti esterni a Pilot mantengono le proprie conferme. Premi Esc due volte per interrompere.
- **Pilot · Android senza USB** richiede Android 11 o successivo. Abilita Neurotron Pilot in Accessibilità. Seleziona questa modalità nelle impostazioni e prova «Apri la Calcolatrice» usando il nome esatto dell’app installata. Autorizza la sessione alla prima richiesta. Questa scorciatoia funziona senza modello. Per le azioni successive importa un GGUF ChatML sul telefono. Il modello elabora il testo dello schermo sul dispositivo e riceve solo il comando corrente, fino a 500 caratteri. Le app aperte possono usare Internet. Controlla ogni passaggio. Per interrompere premi STOP o due volte Volume giù. Disattiva il servizio dopo l’uso.
- **Pilot · Android via USB** richiede Android 11+, il collegamento USB e il modello sul PC. Abilita Neurotron Pilot in Accessibilità. Durante il compito invia il testo delle schermate al PC. Può aprire app e scorrere. Come nella modalità locale, lascia all’utente le azioni riconosciute come sensibili e gli invii fuori dai campi di ricerca o indirizzo riconosciuti. Premi STOP o due volte Volume giù per fermarlo. Disabilita il servizio dopo l’uso.
- Pilot e gli strumenti sono sperimentali. Possono sbagliare, modificare dati o contattare servizi esterni. Evita schermate sensibili e sorveglia ogni operazione. Un timeout della chat potrebbe lasciare in esecuzione il compito. OpenUltron può mantenere registri locali in %LOCALAPPDATA%/Neurotron/OpenUltron separati dalle note cifrate.

## Origine e stato al 25 dicembre 2026

[OpenUltron d492fb9](https://github.com/codeWithNitish01/OpenUltron/tree/d492fb980e44c7df794d026116f9314883711cb0), data Git 25 dicembre 2026. La cartella originale conserva i sorgenti anche in inglese, LICENSE e NOTICE. Neurotron adatta il protocollo di frontend/src/lib/sse.ts in una nuova interfaccia comune con due contenitori nativi. Il motore usa ultron_brain e pilot_mode. Il servizio Android deriva da PilotService e PilotRules. Non tutte le funzionalità originali sono portate. Restano fuori l’attivazione vocale continua e la fotocamera. Alcuni messaggi interni possono essere in inglese.

Motore [llama.cpp b5401](https://github.com/ggml-org/llama.cpp/tree/bc098c3cf0aac93e57e9bda9d95e2456acf88894), data Git 15 maggio 2025. Prova Windows con [Qwen2.5 0.5B Instruct GGUF Q4_K_M](https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF), data del file non verificata. Questo modello ha sbagliato un calcolo e ha proposto uno scorrimento non richiesto in una prova simulata e non è consigliato per Pilot. Vedi AGENTS.md per le verifiche e i limiti.

## 0.4.10 (build 14) - Integrazione skill e aggiornamenti GitHub
Copia separata da 0.4.8/integrazione Strata e aggiunta Aggiorna di Willo 0.4.9. Android mantiene identificatore, firma, Groq Free, voce italiana, riconoscimento locale e ritmi di ascolto. Aggiornamenti: Impostazioni > Aggiorna; il tag e versionCode devono aumentare, APK ufficiale del repository e conferma Android. Non disinstallare la versione precedente.
- Le 20 skill funzionano nel motore OpenUltron sul PC; sul telefono digitare "skill" per vedere l'elenco, poi utilizzare la modalità Assistente OpenUltron sul PC con il motore collegato. Non sono strumenti autonomi della modalità Groq Free.
- Il ponte accetta solo parametri JSON strutturati e non esegue PowerShell/code generato. Backup ZIP locale verificato senza sovrascrittura, duplicati in sola lettura (SHA-256), organizzazione come anteprima, ricerca/indicizzazione di soli nomi dopo consenso. Percorsi locali espliciti, esclusi collegamenti, file protetti e raccolte estese.
- Consenso specifico sul PC prima di leggere file, estrarre PDF, interrogare/salvare memoria, indicizzare, creare backup o inviare query/URL esterni. HTTPS pubblico soltanto, nessun redirect e risposta limitata; nessun invio di email. Il permesso generale Pilot non vale per le skill. Per motore locale irraggiungibile mostra errore, non spaccia un prompt per risultato; modelli/PDF con dipendenze mancanti restano da collaudare.
- Verificati 20 manifesti, backend con test deterministici, rifiuto, esclusione file protetti, deduplicazione, ZIP, template JSON, URL privati, regressione Groq/lettura/wake/Aggiorna. GGUF reale, prova completa delle skill con modello e Galaxy fisico non eseguiti. La configurazione e gli archivi esistenti non vengono resettati.

- Test Wi-Fi HTTPS non avviato: ambiente engine02 privo della dipendenza cryptography (wifi.py invariato); fusione e controllo autorizzazioni via test_motore superati.

### 0.4.11 — Skill autonome Android (Groq Free)
Apri Impostazioni in modalità Groq oppure scrivi/detta `skill`. Scegli una delle 16 funzioni testuali, incolla dati o scegli un file di testo UTF-8, controlla il contenuto e conferma l'invio a Groq. Nessuna cronologia o nota viene allegata. Si tratta di adattamenti: riepiloghi di PDF e web richiedono testo estratto; ricerca guidata usa fonti fornite, analisi del codice non esegue strumenti. Backup, deduplica, organizzazione e indicizzazione rimangono sul PC. Nessun servizio a pagamento attivato. Limite 3000 caratteri, una richiesta per operazione, soggetta alla quota Free.

## 0.4.12 (build 16) — Attivazione vocale
- In modalità Groq, opt-in esplicito dalla nuova barra Ascolto Neurotron; la preferenza è conservata. Avvio in primo piano e riconoscimento offline, stop a schermo spento/background, massimo 5 minuti e 45 tentativi. Nessuna registrazione o ascolto nascosto. Il comando dopo la parola di attivazione ha un evento distinto dalla dettatura manuale: non richiede il pulsante Invia, riceve risposta vocale anche se la lettura automatica della chat è spenta. Tre retry limitati per errori transitori del riconoscitore. Android SpeechRecognizer non è un motore hotword continuo: collaudare lingua, privacy e riconoscimento sul Galaxy. Nessun nuovo permesso. Test del bridge simulato, verifica firma APK; microfono fisico non verificato.

### Diagnostica privata
Test locale per individuare il punto di guasto; nessuna nuova promessa di wake word. Non invia nulla a Groq durante la prova.
