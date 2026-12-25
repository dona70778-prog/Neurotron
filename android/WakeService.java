package it.dona70778.neurotron;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.*;
import android.speech.tts.*;
import java.lang.ref.WeakReference;
import java.time.ZonedDateTime;
import java.util.*;
import org.json.JSONObject;

/** Solo su richiesta dall'Activity visibile. Sessione volatile, senza riavvio. */
public final class WakeService extends Service implements LocalSpeech.Host {
 private static final String CHANNEL="neuro_ascolto", STOP="it.dona70778.neurotron.STOP_WAKE";
 private static final int NOTICE=418;
 // Coordinamento sul thread principale del processo. Nessun riferimento forte all'Activity.
 private static WeakReference<Main> screen=new WeakReference<>(null);
 private static WakeService current;
 private static int pending;
 private static String label="Ascolto a schermo spento disattivato.";
 private static boolean ready;

 static boolean active(){return pending!=0||current!=null;}
 static void attach(Main activity){screen=new WeakReference<>(activity);publish();}
 static void detach(Main activity){if(screen.get()==activity)screen.clear();}
 static void publish(){
  Main m=screen.get();
  if(m!=null&&!m.isDestroyed())m.sessionState(active(),ready,label);
 }
 private static void status(String text,boolean listening){
  label=text;ready=listening;publish();
 }
 static boolean allowed(Context c){
  if(c.checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)return false;
  NotificationManager nm=c.getSystemService(NotificationManager.class);
  NotificationChannel channel=nm.getNotificationChannel(CHANNEL);
  return nm.areNotificationsEnabled()&&(channel==null||channel.getImportance()!=NotificationManager.IMPORTANCE_NONE);
 }
 static void start(Main activity,int minutes){
  if(active()||screen.get()!=activity||Build.VERSION.SDK_INT<31||!allowed(activity))return;
  if(minutes!=15&&minutes!=60&&minutes!=120)return;
  pending=minutes;
  status("Preparazione della sessione locale…",false);
  try{activity.startForegroundService(new Intent(activity,WakeService.class));}
  catch(RuntimeException e){cancel("Android non ha consentito l’avvio. Riprova con Neurotron aperto.");}
 }
 static void cancel(String reason){
  pending=0;
  if(current!=null)current.finishSession(reason);
  else status(reason,false);
 }

 private final Handler timer=new Handler(Looper.getMainLooper());
 private final LocalSpeech speech=new LocalSpeech(this);
 private PowerManager.WakeLock cpu;
 private TextToSpeech voice;
 private ToneGenerator tone;
 private long deadline;
 private int utterance;
 private boolean busy,closed,started;
 private final Runnable expiry=()->finishSession("Tempo scaduto. Avvia un’altra sessione dalle impostazioni.");
 private final Runnable ttsTimeout=()->finishSession("La voce italiana non risponde. Verifica le impostazioni vocali.");
 private final Runnable check=new Runnable(){
  public void run(){
   if(closed)return;
   if(SystemClock.elapsedRealtime()>=deadline){expiry.run();return;}
   if(!allowed(WakeService.this)){finishSession("Autorizza microfono e notifiche per continuare.");return;}
   timer.postDelayed(this,5000);
  }
 };

 private Notification notification(int minutes){
  NotificationManager nm=getSystemService(NotificationManager.class);
  NotificationChannel channel=new NotificationChannel(CHANNEL,"Richiamo a schermo spento",NotificationManager.IMPORTANCE_LOW);
  channel.setShowBadge(false);
  nm.createNotificationChannel(channel);
  Intent home=new Intent(this,Main.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
  PendingIntent open=PendingIntent.getActivity(this,0,home,PendingIntent.FLAG_IMMUTABLE);
  PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,WakeService.class).setAction(STOP),PendingIntent.FLAG_IMMUTABLE);
  return new Notification.Builder(this,CHANNEL)
   .setSmallIcon(android.R.drawable.ic_btn_speak_now)
   .setContentTitle("Neuro · Microfono attivo")
   .setContentText("Ascolto locale anche a schermo spento")
   .setWhen(System.currentTimeMillis()+minutes*60000L).setUsesChronometer(true).setChronometerCountDown(true)
   .setOngoing(true).setOnlyAlertOnce(true).setCategory(Notification.CATEGORY_SERVICE)
   .setContentIntent(open).setDeleteIntent(stop)
   .addAction(new Notification.Action.Builder((android.graphics.drawable.Icon)null,"Ferma ascolto",stop).build())
   .build();
 }
 @Override public int onStartCommand(Intent intent,int flags,int id){
  if(intent==null||STOP.equals(intent.getAction())||closed){
   finishSession("Ascolto a schermo spento fermato.");return START_NOT_STICKY;
  }
  if(current==this)return START_NOT_STICKY;
  if(pending==0||Build.VERSION.SDK_INT<31){stopSelf();return START_NOT_STICKY;}
  int minutes=pending;
  pending=0;current=this;
  try{
   if(!allowed(this)||!speech.available()){finishSession("Verifica microfono, notifiche e italiano offline.");return START_NOT_STICKY;}
   startForeground(NOTICE,notification(minutes),ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
   long duration=minutes*60000L;
   deadline=SystemClock.elapsedRealtime()+duration;
   cpu=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"Neurotron:Richiamo");
   cpu.acquire(duration);
   timer.postDelayed(expiry,duration);
   timer.postDelayed(check,5000);
   timer.postDelayed(ttsTimeout,10000);
   voice=new TextToSpeech(this,result->timer.post(()->initVoice(result)));
  }catch(RuntimeException e){finishSession("Avvio non riuscito. Verifica i permessi e la voce offline.");}
  return START_NOT_STICKY;
 }
 private void initVoice(int result){
  if(closed||started)return;
  timer.removeCallbacks(ttsTimeout);
  try{
   if(result!=TextToSpeech.SUCCESS)throw new IllegalStateException();
   Set<Voice> voices=voice.getVoices();
   List<Voice> offline=new ArrayList<>();
   if(voices!=null)for(Voice v:voices){
    if("it".equals(v.getLocale().getLanguage())&&!v.isNetworkConnectionRequired()&&
      (v.getFeatures()==null||!v.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)))offline.add(v);
   }
   String chosen=voicePrefs().getString("chosen","");
   offline.sort(Comparator.comparing((Voice v)->!v.getName().equals(chosen))
     .thenComparing(v->!Locale.ITALY.equals(v.getLocale()))
     .thenComparing(Comparator.comparingInt(Voice::getQuality).reversed()).thenComparingInt(Voice::getLatency));
   boolean ok=false;
   for(Voice v:offline)if(voice.setVoice(v)==TextToSpeech.SUCCESS){ok=true;break;}
   if(!ok)throw new IllegalStateException();
   voice.setSpeechRate(1f+Math.max(-2,Math.min(2,voicePrefs().getInt("rate",0)))*0.1f);
   voice.setOnUtteranceProgressListener(new UtteranceProgressListener(){
    public void onStart(String id){}
    public void onDone(String id){timer.post(()->spoken(id,true));}
    public void onError(String id){timer.post(()->spoken(id,false));}
    public void onStop(String id,boolean interrupted){timer.post(()->spoken(id,false));}
   });
   started=true;
   speech.startSession(deadline);
  }catch(RuntimeException e){finishSession("Installa una voce italiana offline per il richiamo a schermo spento.");}
 }
 private boolean speak(String text,boolean prompt){
  if(closed||busy||SystemClock.elapsedRealtime()>=deadline)return false;
  busy=true;
  String id=(++utterance)+(prompt?"/nome":"/risposta");
  try{
   if(voice.speak(text,TextToSpeech.QUEUE_FLUSH,null,id)==TextToSpeech.SUCCESS){
    timer.postDelayed(ttsTimeout,15000);return true;
   }
  }catch(RuntimeException ignored){}
  busy=false;return false;
 }
 private void spoken(String id,boolean ok){
  if(closed||!busy||id==null||!id.startsWith(utterance+"/"))return;
  timer.removeCallbacks(ttsTimeout);
  busy=false;
  if(!ok){finishSession("Lettura interrotta. Verifica la voce italiana.");return;}
  if(id.endsWith("/nome"))speech.afterPrompt();else speech.resume();
 }
 @Override public Context context(){return this;}
 @Override public SharedPreferences voicePrefs(){return getSharedPreferences("voce",MODE_PRIVATE);}
 @Override public boolean speaking(){return busy;}
 @Override public boolean wakePrompt(boolean test){return speak("Sì, dimmi.",true);}
 @Override public void questionReady(){wakeTone();}
 @Override public void wakeTone(){
  try{
   if(tone==null)tone=new ToneGenerator(AudioManager.STREAM_MUSIC,35);
   tone.startTone(ToneGenerator.TONE_PROP_BEEP,90);
  }catch(RuntimeException ignored){}
 }
 @Override public void stopVoice(){
  timer.removeCallbacks(ttsTimeout);utterance++;busy=false;
  if(voice!=null)try{voice.stop();}catch(RuntimeException ignored){}
 }
 @Override public void ended(String why){finishSession(why);}
 @Override public void event(String type,String value){
  if(closed)return;
  if("wake".equals(type)){
   try{
    JSONObject s=new JSONObject(value);
    if(s.optBoolean("armed"))status(s.getString("label"),s.optBoolean("ready"));
   }catch(Exception ignored){}
  }else if("sessionQuestion".equals(type)){
   if(WakeAnswer.stop(value)){finishSession("Ascolto fermato a voce.");return;}
   status("Risposta vocale locale…",false);
   if(!speak(WakeAnswer.answer(value,ZonedDateTime.now()),false))finishSession("Voce italiana non disponibile.");
  }
 }
 private void finishSession(String why){
  if(closed)return;
  closed=true;
  timer.removeCallbacksAndMessages(null);
  speech.stop(why);
  stopVoice();
  if(voice!=null)try{voice.shutdown();}catch(RuntimeException ignored){}
  if(tone!=null)tone.release();
  if(cpu!=null&&cpu.isHeld())cpu.release();
  if(current==this){current=null;status(why,false);}
  stopForeground(STOP_FOREGROUND_REMOVE);
  stopSelf();
 }
 @Override public void onTaskRemoved(Intent root){finishSession("Neurotron chiuso. Ascolto fermato.");}
 @Override public void onDestroy(){finishSession("Servizio di ascolto terminato.");super.onDestroy();}
 @Override public IBinder onBind(Intent intent){return null;}
}
