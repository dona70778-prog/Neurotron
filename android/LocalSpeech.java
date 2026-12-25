package it.dona70778.neurotron;
import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.*;
import android.speech.*;
import java.util.*;
import org.json.JSONObject;

// Foreground-only, bounded experimentation with Android's on-device service.
// No audio files, no network recognizer, no background hotword service.
final class LocalSpeech {
 private static final int WAKE=1,COMMAND=2,MANUAL=3;
 private final Main app;
 private final Handler h=new Handler(Looper.getMainLooper());
 private SpeechRecognizer rec;
 private boolean foreground,armed,waiting,requesting;
 private int pending,generation,attempts;
 private long endAt;
 private boolean languageChecked;
 LocalSpeech(Main app){this.app=app;}
 void foreground(boolean on){
  foreground=on;
  if(!on){stop("Ascolto locale interrotto: app non visibile.");if(!requesting)pending=0;}
 }
 boolean armed(){return armed;}
 void state(String label){
  try{app.event("wake",new JSONObject().put("armed",armed).put("label",label).toString());}catch(Exception ignored){}
 }
 Intent intent(){
  return new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
   .putExtra(RecognizerIntent.EXTRA_LANGUAGE,"it-IT")
   .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
   .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true)
   .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,false)
   .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,3);
 }
 boolean available(){return Build.VERSION.SDK_INT>=31&&SpeechRecognizer.isOnDeviceRecognitionAvailable(app);}
 void toggle(){if(armed){stop("Ascolto Neurotron disattivato.");return;}request(WAKE);}
 void manual(){request(MANUAL);}
 private void request(int kind){
  if(!foreground)return;
  if(!available()){stop("Riconoscimento offline non disponibile su questo dispositivo. Nessun microfono online avviato.");return;}
  if(app.checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
   pending=kind;requesting=true;state("Autorizza il microfono per l'ascolto locale.");
   app.requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},42);return;
  }
  begin(kind);
 }
 void permission(boolean granted){
  requesting=false;int kind=pending;pending=0;
  if(!granted){stop("Permesso microfono negato.");return;}
  h.postDelayed(()->{if(foreground&&kind!=0)begin(kind);},500);
 }
 private void begin(int kind){
  if(!foreground||!available())return;
  if(kind==WAKE){armed=true;waiting=false;attempts=0;endAt=SystemClock.elapsedRealtime()+300000;state("Ascolto locale: di' Neurotron. Si ferma dopo 5 minuti.");}
  else {waiting=false;state("Dettatura locale: parla ora.");}
  schedule(kind,200);
 }
 void pause(){waiting=true;clear();if(armed)state("Ascolto locale in pausa.");}
 void resume(){
  if(!armed||!foreground)return;
  waiting=false;schedule(WAKE,900);
 }
 void stop(String why){armed=false;waiting=false;clear();state(why);}
 void download(){
  if(!foreground||!available()){state("Riconoscimento offline non disponibile.");return;}
  if(Build.VERSION.SDK_INT<33){state("Installa la lingua italiana offline dalle impostazioni Android.");return;}
  stop("Richiesta installazione italiano offline.");
  try{SpeechRecognizer temp=SpeechRecognizer.createOnDeviceSpeechRecognizer(app);temp.triggerModelDownload(intent());h.postDelayed(()->temp.destroy(),1500);}
  catch(Exception e){state("Download non disponibile: verifica la lingua italiana offline nelle impostazioni Android.");}
 }
 private void clear(){
  generation++;h.removeCallbacksAndMessages(null);
  if(rec!=null){try{rec.cancel();rec.destroy();}catch(Exception ignored){}rec=null;}
 }
 private void release(){if(rec!=null){try{rec.destroy();}catch(Exception ignored){}rec=null;}}
 private void schedule(int kind,long delay){
  clear();int g=generation;
  h.postDelayed(()->{if(g==generation&&foreground&&!waiting)start(kind,g);},delay);
 }
 private void start(int kind,int g){
  if(!foreground||g!=generation||waiting)return;
  if(kind!=MANUAL){
   if(!armed)return;
   if(SystemClock.elapsedRealtime()>=endAt||attempts>=24){stop("Sessione di ascolto terminata. Riattivala se desideri.");return;}
   attempts++;
  }
  if(!available()||app.checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){stop("Microfono o riconoscimento offline non disponibile.");return;}
  try{
   rec=SpeechRecognizer.createOnDeviceSpeechRecognizer(app);
   rec.setRecognitionListener(new RecognitionListener(){
    public void onReadyForSpeech(Bundle p){if(g==generation)state(kind==WAKE?"In ascolto locale: di' Neurotron.":"In ascolto locale: parla ora.");}
    public void onBeginningOfSpeech(){}
    public void onRmsChanged(float v){}
    public void onBufferReceived(byte[] b){}
    public void onEndOfSpeech(){}
    public void onPartialResults(Bundle b){}
    public void onEvent(int e,Bundle b){}
    public void onError(int e){if(g!=generation)return;release();if(e==SpeechRecognizer.ERROR_NO_MATCH||e==SpeechRecognizer.ERROR_SPEECH_TIMEOUT){if(armed)schedule(WAKE,1500);else state("Nessuna frase riconosciuta. Riprova.");}
     else if(e==SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED||e==SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE){languageChecked=false;stop("Italiano offline non disponibile. Usa Scarica italiano.");}
     else stop("Riconoscimento locale interrotto (codice "+e+"). Riattiva manualmente per riprovare.");}
    public void onResults(Bundle b){
     if(g!=generation)return;release();
     ArrayList<String> words=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
     if(words==null||words.isEmpty()){if(armed)schedule(WAKE,1500);else state("Nessuna frase riconosciuta.");return;}
     if(kind==WAKE){
      String command=null;for(String word:words){command=WakePhrase.command(word);if(command!=null)break;}
      if(command==null){schedule(WAKE,1100);return;}
      if(command.isEmpty()){state("Neurotron attivato. Parla ora.");schedule(COMMAND,300);return;}
      deliver(command);return;
     }
     deliver(words.get(0));
    }
   });
   if(Build.VERSION.SDK_INT>=33&&!languageChecked){
    rec.checkRecognitionSupport(intent(),app.getMainExecutor(),new RecognitionSupportCallback(){
     public void onSupportResult(RecognitionSupport info){
      if(g!=generation||rec==null)return;
      boolean installed=false;for(String lang:info.getInstalledOnDeviceLanguages())if(lang.equalsIgnoreCase("it")||lang.toLowerCase(Locale.ROOT).startsWith("it-"))installed=true;
      if(!installed&&!info.getSupportedOnDeviceLanguages().isEmpty()){stop("Italiano offline non scaricato. Usa Scarica italiano.");return;}
      languageChecked=true;listen(g);
     }
     public void onError(int err){if(g==generation){if(err==SpeechRecognizer.ERROR_CANNOT_CHECK_SUPPORT){languageChecked=true;listen(g);}else stop("Verifica italiano offline non riuscita (codice "+err+").");}}
    });
   }else listen(g);
  }catch(Exception e){stop("Riconoscimento locale non avviato: "+e.getClass().getSimpleName());}
 }
 private void listen(int g){if(g!=generation||rec==null||!foreground)return;try{rec.startListening(intent());}catch(Exception e){stop("Riconoscimento offline non avviato.");}}
 private void deliver(String text){
  waiting=true;state("Frase riconosciuta. Microfono in pausa.");
  // Only after activation or manual tap; ambient non-wake speech was discarded.
  if(text!=null&&!text.trim().isEmpty())app.event("dict",text.trim());
  else if(armed)resume();
 }
}
