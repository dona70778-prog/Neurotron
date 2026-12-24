# Neurotron · 0.1.0 in anteprima

Assistente italiano per Windows x64 e Android 8 o successivo. [Scarica i pacchetti](https://github.com/dona70778-prog/Neurotron/releases).

Su Windows estrai tutto lo ZIP e apri Neurotron.exe. Servono .NET Framework 4.8 e Microsoft Edge WebView2. L'eseguibile non ha firma Authenticode. Su Android usa l'APK firmato e una WebView aggiornata.

## Prima conversazione

- Prova «Che ore sono?», «Che giorno è?» o «Calcola 12 + 30» senza rete.
- Scrivi «Ricorda: per il progetto orto preferisco il basilico». In Second Brain puoi cercare o eliminare il ricordo. Fino a 500 note di 1500 caratteri ciascuna. Nuova chat mantiene le note.
- Per la chat IA configura un server compatibile con POST /v1/chat/completions, modello ed eventuale chiave. Ad esempio, con un server OpenUltron già avviato su Windows prova http://127.0.0.1:8001 e il nome del modello installato. Android richiede HTTPS. Il servizio può addebitare costi.
- Seleziona l'invio dei ricordi e chiedi «Cosa pianto nel mio orto?». Controlla l'anteprima prima di confermare. La selezione usa parole comuni alla domanda e alle note, con priorità alle più recenti a parità di punteggio. Il turno con ricordi è escluso dai successivi invii automatici. Il server può conservare ciò che riceve.

La memoria cresce con le tue annotazioni e correzioni esplicite. È cifrata localmente tramite DPAPI su Windows e Android Keystore su Android. Non si sincronizza e può andare persa eliminando i dati. Non salvare segreti. Il modello non viene riaddestrato.

## Origine e stato

[OpenUltron d492fb9](https://github.com/codeWithNitish01/OpenUltron/tree/d492fb980e44c7df794d026116f9314883711cb0), data Git 25 dicembre 2026. La cartella originale conserva i sorgenti anche in inglese, LICENSE e NOTICE. Neurotron adatta il protocollo di frontend/src/lib/sse.ts in una nuova interfaccia comune con due contenitori nativi. La compilazione di questa anteprima esclude il server, Pilot, voce, modelli integrati e gli altri moduli originali. Vedi AGENTS.md per sviluppo e verifiche.
