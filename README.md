# Neurotron · 0.2.0 in anteprima

Assistente italiano per Windows x64 con AVX2 e Android ARM64 8 o successivo. [Scarica i pacchetti](https://github.com/dona70778-prog/Neurotron/releases).

Su Windows estrai tutto lo ZIP e apri Neurotron.exe. Servono .NET Framework 4.8 e Microsoft Edge WebView2. L'eseguibile non ha firma Authenticode. Su Android usa l'APK firmato e una WebView aggiornata.

## Prima conversazione

- Prova «Che ore sono?», «Che giorno è?» o «Calcola 12 + 30» senza rete.
- Scrivi «Ricorda: per il progetto orto preferisco il basilico». In Second Brain puoi cercare o eliminare il ricordo. Fino a 500 note di 1500 caratteri ciascuna. Nuova chat mantiene le note.
- Per usare la modalità Server personale configura un server compatibile con POST /v1/chat/completions, modello ed eventuale chiave. Ad esempio, con un server OpenUltron già avviato su Windows prova http://127.0.0.1:8001 e il nome del modello installato. Android richiede HTTPS. Il servizio può addebitare costi.
- Seleziona l'invio dei ricordi e chiedi «Cosa pianto nel mio orto?». Controlla l'anteprima prima di confermare. La selezione usa parole comuni alla domanda e alle note, con priorità alle più recenti a parità di punteggio. Il turno con ricordi è escluso dai successivi invii automatici. Il server può conservare ciò che riceve.

La memoria cresce con le tue annotazioni e correzioni esplicite. È cifrata localmente tramite DPAPI su Windows e Android Keystore su Android. La sincronizzazione è manuale. Eliminare i dati può causare la perdita dei ricordi. Non salvare segreti. Il modello non viene riaddestrato.

## Avvio dei modelli

1. Su Windows installa [uv](https://github.com/astral-sh/uv) e apri **Avvia motore.cmd**. Al primo avvio scarica Python 3.13 e le dipendenze tramite Internet. Copia il codice temporaneo nel pannello **Configura l’intelligenza artificiale**. Tieni aperta la finestra.
2. Trascina un modello GGUF Instruct compatibile con llama.cpp su **Avvia modello.cmd**. In alternativa metti modello.gguf nella cartella estratta. I pesi vanno procurati separatamente da una fonte affidabile. Per gli strumenti scegli un modello con supporto alle chiamate di funzione e contesto di almeno 16.384 token. Per la sola memoria il modello non serve.
3. Prova **Modello locale sul PC** per una domanda, poi **Assistente OpenUltron sul PC** per gli strumenti. Il motore e llama-server ascoltano su 127.0.0.1, porte 18761 e 18081. Il secondo è accessibile ai processi locali senza codice. Usa un PC fidato.
4. Su Android puoi scegliere **GGUF su Android** e importare un GGUF ChatML senza collegare il PC. Usa un modello piccolo compatibile con la RAM disponibile. Il motore CPU ricarica il modello per ogni risposta e usa un contesto di 2048 token. Se lo superi seleziona Nuova chat.

## Second Brain via USB

Sul PC installa Android SDK Platform Tools con adb nel PATH o nella cartella standard di Android Studio. Attiva il debug USB sul telefono e autorizza esclusivamente il tuo PC. Apri **Collega Android.cmd** con un solo telefono connesso. Inserisci il codice del motore anche nell’app Android.

In **Second Brain** premi **Sincronizza via USB** sul PC, poi sul telefono e ancora sul PC. Verifica le note su entrambi prima di chiudere. Il motore conserva una copia in RAM fino alla chiusura. Le eliminazioni prevalgono e lasciano un identificatore senza contenuto. Le note 0.1 ricevono un identificatore basato sulla data. Conflitti sullo stesso identificatore o oltre 500 note attive o 5000 voci totali bloccano la fusione. Il codice dà accesso all’intero archivio sincronizzato. A fine uso premi un tasto nella finestra del collegamento, chiudi il motore e disattiva il debug USB.

## Voce e Pilot

Usa la dettatura italiana, controlla il testo e invialo. La lettura vocale usa l’ultima risposta. Servono un microfono e le funzioni vocali italiane installate nel sistema. Il riconoscitore Android può usare la rete.

- **Pilot · controlla il PC** usa OpenUltron per leggere i controlli e agire su Windows. Per gli strumenti gestiti da ultron_brain compare anche una finestra con nome e parametri. Il controllo diretto di Pilot può compiere più gesti per richiesta. Conferma la richiesta sul PC solo se ne comprendi gli effetti. Premi Esc due volte per interrompere.
- **Pilot · controlla Android** richiede Android 11+, il collegamento USB e il modello sul PC. Abilita Neurotron Pilot in Accessibilità. Durante il compito invia il testo delle schermate al PC. Può aprire app e scorrere. Chiede conferma per tocchi, scrittura e Invio. Premi STOP o due volte Volume giù per fermarlo. Disabilita il servizio dopo l’uso.
- Pilot e gli strumenti sono sperimentali. Possono sbagliare, modificare dati o contattare servizi esterni. Evita schermate sensibili e sorveglia ogni operazione. Un timeout della chat potrebbe lasciare in esecuzione il compito. OpenUltron può mantenere registri locali in %LOCALAPPDATA%/Neurotron/OpenUltron separati dalle note cifrate.

## Origine e stato al 25 dicembre 2026

[OpenUltron d492fb9](https://github.com/codeWithNitish01/OpenUltron/tree/d492fb980e44c7df794d026116f9314883711cb0), data Git 25 dicembre 2026. La cartella originale conserva i sorgenti anche in inglese, LICENSE e NOTICE. Neurotron adatta il protocollo di frontend/src/lib/sse.ts in una nuova interfaccia comune con due contenitori nativi. Il motore usa ultron_brain e pilot_mode. Il servizio Android deriva da PilotService e PilotRules. Non tutte le funzionalità originali sono portate. Restano fuori l’attivazione vocale continua e la fotocamera. Alcuni messaggi interni possono essere in inglese.

Motore [llama.cpp b5401](https://github.com/ggml-org/llama.cpp/tree/bc098c3cf0aac93e57e9bda9d95e2456acf88894), data Git 15 maggio 2025. Prova Windows con [Qwen2.5 0.5B Instruct GGUF Q4_K_M](https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF), data del file non verificata. Questo modello ha sbagliato un calcolo e ha proposto uno scorrimento non richiesto in una prova simulata e non è consigliato per Pilot. Vedi AGENTS.md per le verifiche e i limiti.
