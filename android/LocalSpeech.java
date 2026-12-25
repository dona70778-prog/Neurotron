package it.dona70778.neurotron;
import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.*;
import android.speech.*;
import java.util.*;
import org.json.JSONObject;

// Un solo proprietario per volta. La sessione opzionale usa il servizio nativo
// anche a schermo spento. Nessun riconoscitore di rete o file audio.
final class LocalSpeech {
 interface Host {
  android.content.Context context();
  android.content.SharedPreferences voicePrefs();
  boolean speaking();
  boolean wakePrompt(boolean test);
  void stopVoice();
  void event(String type,String value);
  default void wakeTone(){}
  default void requestMic(){}
  default void ended(String why){}
  default void questionReady(){}
 }
 private static final int WAKE=1,COMMAND=2,MANUAL=3;
 private final Host app;
 private boolean session;
 private long lastStart;
 private final Handler h=new Handler(Looper.getMainLooper());
 private SpeechRecognizer rec;
 private boolean foreground,armed,waiting,requesting;
 private int pending,generation,attempts,turn;
 private long endAt;
 private boolean pageReady;
 private int transientErrors;
 private boolean diagnostic;
 private int diagReady,diagStart,diagEnd,diagPartial,diagResults,diagErrors;
 private String diagLast="";
 void diagnosticStart(){
  if(!foreground)return;
  pageReady=false;stop("Preparazione test locale.");
  if(app.speaking())app.stopVoice();
  if(!permitted()){app.event("wakeDiag","Prima autorizza il microfono tramite il tasto di dettatura manuale.");return;}
  diagnostic=true;diagReady=diagStart=diagEnd=diagPartial=diagResults=diagErrors=0;diagLast="";
  app.event("aliasCandidate","");
  diagReport("Pronuncia solo «Neurotron».");
  request(WAKE);
 }
 void diagnosticStop(){if(diagnostic)stop("Test terminato.");}
 private void diagReport(String stage){
  if(!diagnostic)return;
  String report=stage+"\nPronto: "+diagReady+" · Voce rilevata: "+diagStart+" · Fine frase: "+diagEnd+"\nParziali: "+diagPartial+" · Risultati: "+diagResults+" · Errori: "+diagErrors;
  if(!diagLast.isEmpty())report+="\nUltima trascrizione locale: "+diagLast;
  app.event("wakeDiag",report);
  android.util.Log.i("NeurotronWake","ready="+diagReady+" start="+diagStart+" end="+diagEnd+" partial="+diagPartial+" results="+diagResults+" errors="+diagErrors);
 }
 private boolean cloud,prompting,localTurn,ready;
 private String alias(){
  if(session)return "";
  String value=app.voicePrefs().getString("wake_alias","");
  if(value.isEmpty()||WakePhrase.validAlias(value))return value;
  // Le grafie non più valide (per esempio una proposta che includeva la domanda) non devono restare attive.
  app.voicePrefs().edit().remove("wake_alias").commit();
  return "";
 }
 private String preference(){return cloud?"wake_on_open":"wake_local_on_open";}
 private boolean enabled(){return !session&&app.voicePrefs().getBoolean(preference(),false);}
 void saveAlias(String value){
  String name=value.trim().replaceAll("\\s+"," ");
  if(!name.isEmpty()&&!WakePhrase.validAlias(name)){
   app.event("aliasStatus","Scegli da 6 a 32 lettere e spazi, fino a quattro parole diverse dal richiamo principale.");return;
  }
  if(!app.voicePrefs().edit().putString("wake_alias",name).commit()){
   app.event("aliasStatus","Salvataggio non riuscito.");return;
  }
  app.event("wakeAlias",name);
  app.event("aliasStatus",name.isEmpty()?"Pronuncia aggiuntiva rimossa.":"Pronuncia salvata per i comandi locali.");
  if(armed&&!diagnostic&&!waiting)schedule(WAKE,200);
 }
 LocalSpeech(Host app){this.app=app;}
 private boolean permitted(){return app.context().checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED;}
 // Solo WakeService, già promosso in primo piano e con permessi verificati.
 void startSession(long deadline){
  if(armed||diagnostic||session)throw new IllegalStateException();
  session=foreground=armed=true;
  cloud=pageReady=false;
  endAt=deadline;
  schedule(WAKE,350);
 }
 void foreground(boolean on){
  foreground=on;
  if(!on){stop("Ascolto locale interrotto: app non visibile.");app.event("aliasCandidate","");if(!requesting)pending=0;}
  else if(pageReady)startSaved();
 }
 void initialize(String scope){
  if(diagnostic)return;
  boolean next="groq".equals(scope);
  if(next!=cloud){pageReady=false;cloud=next;stop("Modalità di ascolto cambiata.");}
  pageReady=true;
  app.event("wakeAlias",alias());
  if(!armed)state(enabled()?"Avvio del richiamo…":"Richiamo disattivato.");
  startSaved();
 }
 void suspend(){pageReady=false;stop("Richiamo in pausa.");}
 void startSaved(){
  final int g=generation;
  h.postDelayed(()->{if(g==generation&&pageReady&&foreground&&enabled()&&!armed&&!requesting&&!app.speaking()){
   if(permitted())request(WAKE);
   else state("Consenti l’uso del microfono per riattivare il richiamo.");
  }},450);
 }
 void enable(String scope){
  if(diagnostic)diagnosticStop();
  cloud="groq".equals(scope);
  if(!app.voicePrefs().edit().putBoolean(preference(),true).commit()){state("Impossibile salvare la preferenza.");return;}
  pageReady=true;
  if(app.speaking())app.stopVoice();
  request(WAKE);
 }
 void disable(){
  pageReady=false;
  boolean ok=app.voicePrefs().edit().putBoolean("wake_on_open",false).putBoolean("wake_local_on_open",false).commit();
  stop(ok?"Ascolto Neurotron disattivato.":"Ascolto fermato. Verifica la preferenza alla riapertura.");
 }
 boolean armed(){return armed;}
 // Solo esiti tecnici. Mai trascrizioni, nomi impostati o testo delle risposte.
 private void stage(String code){
  if(armed&&!session&&!diagnostic&&turn!=MANUAL)android.util.Log.i("NeurotronWake","stage="+code);
 }
 void state(String label){
  try{app.event("wake",new JSONObject().put("armed",armed&&!diagnostic).put("enabled",enabled())
    .put("cloud",cloud).put("restricted",localTurn).put("ready",ready).put("phase",prompting?"prompt":turn==COMMAND?"question":turn==MANUAL?"dict":"name")
    .put("label",label).toString());}catch(Exception ignored){}
 }
 Intent intent(int kind){
  Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
   .putExtra(RecognizerIntent.EXTRA_LANGUAGE,"it-IT")
   .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
   .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true)
   .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,kind==WAKE)
   .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,kind==WAKE?5:1);
  if(kind==WAKE&&Build.VERSION.SDK_INT>=33){
   ArrayList<String> names=new ArrayList<>(Arrays.asList("Neuro","Ehi Neuro","Neurotron","Ehi Neurotron","Neuro Tron"));
   if(!alias().isEmpty())names.add(alias());
   i.putStringArrayListExtra(RecognizerIntent.EXTRA_BIASING_STRINGS,names);
  }
  return i;
 }
 boolean available(){return Build.VERSION.SDK_INT>=31&&SpeechRecognizer.isOnDeviceRecognitionAvailable(app.context());}
 void toggle(){if(armed){disable();return;}enable(cloud?"groq":"local");}
 void manual(){if(diagnostic){diagnosticStop();return;}request(MANUAL);}
 private void request(int kind){
  if(!foreground)return;
  if(!available()){stop("Riconoscimento offline non disponibile su questo dispositivo. Nessun microfono online avviato.");return;}
  if(!permitted()){
   pending=kind;requesting=true;state("Autorizza il microfono per l'ascolto locale.");
   app.requestMic();return;
  }
  begin(kind);
 }
 void permission(boolean granted){
  requesting=false;int kind=pending;pending=0;
  if(!granted){disable();state("Permesso microfono negato.");return;}
  h.postDelayed(()->{if(foreground&&kind!=0&&(kind!=WAKE||diagnostic||(pageReady&&enabled())))begin(kind);},500);
 }
 private void begin(int kind){
  if(!foreground||!available())return;
  waiting=false;
  if(kind==WAKE){
   armed=true;attempts=transientErrors=0;
   endAt=SystemClock.elapsedRealtime()+(diagnostic?60000:300000);
  }
  schedule(kind,100);
 }
 void pause(){waiting=true;clear();if(armed)state("Ascolto in pausa.");}
 void cancelPrompt(){
  if(prompting){prompting=false;waiting=true;clear();}
 }
 void resume(){
  if(!armed||!foreground||prompting||app.speaking()||!waiting)return;
  waiting=false;schedule(WAKE,450);
 }
 void stop(String why){
  if(diagnostic){diagReport(why);diagnostic=false;diagLast="";}
  boolean notify=session&&armed;
  armed=false;waiting=false;clear();state(why);
  if(notify)app.ended(why);
 }
 void download(){
  if(!foreground||!available()){state("Riconoscimento offline non disponibile.");return;}
  if(Build.VERSION.SDK_INT<33){state("Installa la lingua italiana offline dalle impostazioni Android.");return;}
  stop("Richiesta installazione italiano offline.");
  try{
   SpeechRecognizer temp=SpeechRecognizer.createOnDeviceSpeechRecognizer(app.context());
   try{temp.triggerModelDownload(intent(MANUAL));}finally{new Handler(Looper.getMainLooper()).postDelayed(temp::destroy,2000);}
  }catch(Exception e){state("Download non disponibile: verifica la lingua italiana offline nelle impostazioni Android.");}
 }
 private void clear(){
  generation++;h.removeCallbacksAndMessages(null);ready=false;
  if(prompting){prompting=false;app.stopVoice();}
  SpeechRecognizer current=rec;rec=null;
  if(current!=null){
   try{current.cancel();}catch(Exception ignored){}
   try{current.destroy();}catch(Exception ignored){}
  }
 }
 private void release(){
  generation++;h.removeCallbacksAndMessages(null);ready=false;
  SpeechRecognizer current=rec;rec=null;
  if(current!=null)try{current.destroy();}catch(Exception ignored){}
 }
 private boolean expired(){return SystemClock.elapsedRealtime()>=endAt;}
 private void finish(){stop(session?"Sessione a schermo spento terminata.":"Sessione terminata. Tocca Riattiva per continuare.");}
 private void schedule(int kind,long delay){
  clear();int g=generation;
  turn=kind;
  if(kind==WAKE)localTurn=false;
  if(kind!=MANUAL){
   if(!armed||expired()||(!session&&attempts>=(diagnostic?12:45))){finish();return;}
   h.postDelayed(()->{if(g==generation)finish();},Math.max(1,endAt-SystemClock.elapsedRealtime()));
  }
  state(kind==WAKE?"Avvio del microfono…":kind==COMMAND?"Preparo la domanda…":"Avvio dettatura…");
  h.postDelayed(()->{if(g==generation&&foreground&&!waiting)start(kind,g);},delay);
 }
 private void prompt(boolean localOnly){
  if(!armed||!foreground||diagnostic||expired()){finish();return;}
  clear();int g=generation;
  localTurn=localOnly;prompting=true;waiting=true;
  h.postDelayed(()->{if(g==generation)finish();},Math.max(1,endAt-SystemClock.elapsedRealtime()));
  stage("prompt");state("Ti ho sentito. Attendi «Parla ora».");
  // Lascia al servizio di riconoscimento il tempo di rilasciare l'audio.
  h.postDelayed(()->{
   if(g!=generation||!prompting||!foreground)return;
   if(expired()){finish();return;}
   if(!app.wakePrompt(false)){
    app.wakeTone();
    h.postDelayed(()->{if(g==generation)afterPrompt();},200);
   }
  },250);
  h.postDelayed(()->{
   if(g==generation&&prompting){app.stopVoice();afterPrompt();}
  },3750);
 }
 void afterPrompt(){
  if(!prompting)return;
  prompting=false;waiting=false;
  if(armed&&foreground&&!diagnostic)schedule(COMMAND,200);
 }
 private static ArrayList<String> words(Bundle b){return b==null?null:b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);}
 private void start(int kind,int g){
  if(!foreground||g!=generation||waiting)return;
  if(app.speaking()){pause();return;}
  if(kind!=MANUAL){
   if(!armed||expired()){finish();return;}
   attempts++;
  }
  if(!permitted()){stop("Microfono non disponibile.");return;}
  try{
   if(!available()){stop("Riconoscimento offline non disponibile.");return;}
   lastStart=SystemClock.elapsedRealtime();
   rec=SpeechRecognizer.createOnDeviceSpeechRecognizer(app.context());
   final String alternative=alias();
   class Listener implements RecognitionListener {
    boolean partialWake,heard,ended,flushed;
    String previous="";
    // Chiedi ad Android di chiudere una frase stabile anche se manca onEndOfSpeech.
    // Continua ad attendere il risultato definitivo, senza inviare il provvisorio.
    final Runnable flush=()->{
     if(g!=generation||ended||flushed||rec==null||!partialWake)return;
     try{
      flushed=true;ready=false;stage("flush");guard(6000);
      state("Attendo la conferma del nome…");rec.stopListening();
     }catch(RuntimeException ignored){if(g==generation){clear();noMatch();}}
    };
    final Runnable timeout=()->{
     if(g!=generation)return;
     if(!ready&&!heard){
      clear();retry("Il microfono non risponde");return;
     }
     if(heard)stage("timeout");
     clear();noMatch();
    };
    void guard(long millis){h.removeCallbacks(timeout);h.postDelayed(timeout,millis);}
    void retry(String why){
     if(armed&&++transientErrors<=3){
      schedule(WAKE,1500L*transientErrors);state(why+". Nuovo tentativo "+transientErrors+"/3.");
     }else stop(why+". Controlla il microfono e l’italiano offline.");
    }
    void noMatch(){
     if(session&&!heard&&SystemClock.elapsedRealtime()-lastStart<800){
      retry("Il riconoscitore si è fermato subito");return;
     }
     transientErrors=0;
     if(!session&&partialWake&&kind==WAKE){
      if(diagnostic){stop("Richiamo riconosciuto solo nella trascrizione provvisoria. Nessun invio.");return;}
      // Un parziale non può mai autorizzare l'invio a un servizio esterno.
      prompt(true);return;
     }
     if(armed){
      if((heard||kind==COMMAND)&&!diagnostic)app.event("wakeMiss",kind==COMMAND?"Domanda non capita. Ripeti il nome e la domanda.":"Ho sentito una frase senza riconoscere «Neuro».");
      schedule(WAKE,350);
      if(armed&&heard)state("Frase non riconosciuta. Verifica la pronuncia in Impostazioni.");
     }else state("Nessuna frase riconosciuta. Riprova.");
    }
    public void onReadyForSpeech(Bundle p){
     if(g!=generation)return;
     if(ended||flushed)return;
     ready=true;guard(15000);
     if(kind==COMMAND){stage("question");app.questionReady();}
     state(kind==WAKE?"Di’ «Neuro»":kind==COMMAND?"Parla ora. Fai la domanda.":"Dettatura locale pronta.");
     if(diagnostic){diagReady++;diagReport("Microfono pronto. Pronuncia la frase.");}
    }
    public void onBeginningOfSpeech(){
     if(g!=generation)return;
     if(flushed)return;
     heard=true;ended=false;guard(kind==WAKE?20000:45000);
     state(kind==WAKE?"Voce rilevata…":"Ti ascolto…");
     if(diagnostic){diagStart++;diagReport("Voce rilevata.");}
    }
    public void onRmsChanged(float v){}
    public void onBufferReceived(byte[] b){}
    public void onEndOfSpeech(){
     if(g!=generation)return;
     if(ended)return;
     ended=true;ready=false;guard(6000);state("Riconoscimento in corso…");
     if(diagnostic){diagEnd++;diagReport("Fine frase.");}
    }
    public void onPartialResults(Bundle b){
     if(g!=generation||kind!=WAKE)return;
     ArrayList<String> list=words(b);
     if(list!=null&&!list.isEmpty()&&list.get(0)!=null&&!list.get(0).trim().isEmpty()){
      heard=true;
      partialWake=session?WakePhrase.sessionCommand(list.get(0))!=null:WakePhrase.find(list,alternative)!=null;
      if(!ended&&!flushed&&!previous.equals(list.get(0))){
       previous=list.get(0);h.removeCallbacks(flush);
       if(partialWake)h.postDelayed(flush,2200);
      }
      if(partialWake)state("Neurotron riconosciuto…");
      if(diagnostic)remember(list.get(0));
     }
     if(diagnostic){diagPartial++;diagReport("Riconoscimento in corso.");}
    }
    public void onEvent(int e,Bundle b){}
    public void onError(int e){
     if(g!=generation)return;
     if(heard)stage("error"+e);
     release();
     if(diagnostic){diagErrors++;diagReport("Errore di riconoscimento "+e+".");}
     if(e==SpeechRecognizer.ERROR_NO_MATCH||e==SpeechRecognizer.ERROR_SPEECH_TIMEOUT){noMatch();}
     else if(e==SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED||e==SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE)
      stop("Italiano offline non disponibile. Tocca Scarica italiano offline.");
     else if(e==SpeechRecognizer.ERROR_RECOGNIZER_BUSY||e==SpeechRecognizer.ERROR_SERVER_DISCONNECTED
      ||e==SpeechRecognizer.ERROR_CLIENT||e==SpeechRecognizer.ERROR_TOO_MANY_REQUESTS)retry("Riconoscitore occupato ("+e+")");
     else stop("Riconoscimento locale interrotto (codice "+e+"). Controlla il microfono.");
    }
    void remember(String first){diagLast=first.substring(0,Math.min(first.length(),120));}
    public void onResults(Bundle b){
     if(g!=generation)return;
     release();
     ArrayList<String> list=words(b);
     String first=list==null||list.isEmpty()||list.get(0)==null?"":list.get(0).trim();
     if(!first.isEmpty())transientErrors=0;
     if(diagnostic){
      diagResults++;
      if(!first.isEmpty())remember(first);
      if(WakePhrase.find(list,alternative)!=null){
       stop("Richiamo riconosciuto. Test riuscito. Tocca «Riattiva» per fare una domanda.");
       int token=generation;
       h.postDelayed(()->{if(token==generation&&foreground&&!armed&&!app.speaking()&&!app.wakePrompt(true))app.wakeTone();},250);
       return;
      }
      String name=first.replaceAll("[.,:;!?…]+$","").replaceAll("[\\s\\p{Z},-]+"," ").trim();
      if(WakePhrase.validAlias(name)){
       app.event("aliasCandidate",name);
       stop("Nome diverso. Se è il tuo richiamo, puoi confermarlo qui sotto.");return;
      }
      diagReport("Richiamo non riconosciuto. Controlla la trascrizione o riprova.");
      schedule(WAKE,600);return;
     }
     if(kind!=MANUAL&&expired()){finish();return;}
     if(kind==WAKE){
      String command=session?WakePhrase.sessionCommand(first):WakePhrase.find(list,alternative);
      if(command==null){
       if(!first.isEmpty()){stage("miss");heard=true;partialWake=false;}
       noMatch();return;
      }
      // Solo un richiamo principale definitivo in prima posizione può usare Groq.
      boolean restricted=session||WakePhrase.command(first)==null;
      if(command.isEmpty()){prompt(restricted);return;}
      localTurn=restricted;
      deliver(command,true);return;
     }
     if(first.isEmpty()){noMatch();return;}
     String rest=session?WakePhrase.sessionCommand(first):WakePhrase.command(first);
     if(kind==COMMAND&&rest!=null){
      if(rest.isEmpty()){prompt(localTurn);return;}
      first=rest;
     }
     deliver(first,kind==COMMAND);
    }
   }
   Listener listener=new Listener();
   rec.setRecognitionListener(listener);
   listener.guard(8000);
   rec.startListening(intent(kind));
  }catch(Exception e){stop("Riconoscimento locale non avviato: "+e.getClass().getSimpleName());}
 }
 private void deliver(String text,boolean fromWake){
  if(!foreground||diagnostic||app.speaking()){stop("Ascolto interrotto senza invio.");return;}
  if(fromWake)stage("delivery");
  waiting=true;state("Frase riconosciuta. Microfono in pausa.");
  app.event(session?"sessionQuestion":!fromWake?"dict":cloud&&!localTurn?"wakeCommand":"wakeLocal",text.trim());
 }
}
