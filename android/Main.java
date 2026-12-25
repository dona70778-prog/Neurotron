package it.dona70778.neurotron;
import android.webkit.*;



import android.os.Bundle;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import java.net.*;
import java.io.*;
import org.json.JSONObject;
import android.content.Intent;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import android.speech.tts.UtteranceProgressListener;

public class Main extends android.app.Activity implements LocalSpeech.Host {
 final Memory memory=new Memory(this);
 WebView w;
 protected void onStart(){super.onStart();synchronized(Memory.class){Memory.visible++;}}
 protected void onStop(){requestedMinutes=0;synchronized(Memory.class){Memory.visible--;}super.onStop();}
 TextToSpeech voice;
 final LocalSpeech localSpeech=new LocalSpeech(this);
 boolean ttsBusy;
 private int requestedMinutes;
 private boolean resumed,sessionOwner,permissionReturned;
 @Override public android.content.Context context(){return this;}
 @Override public boolean speaking(){return ttsBusy;}
 @Override public void requestMic(){requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},42);}
 protected void onResume(){
  super.onResume();resumed=true;
  WakeService.attach(this);
  localSpeech.foreground(!WakeService.active());
  if(permissionReturned)completeRequest();
 }
 protected void onPause(){
  resumed=false;WakeService.detach(this);
  localSpeech.foreground(false);super.onPause();
 }
 public void onRequestPermissionsResult(int code,String[] perms,int[] results){
  super.onRequestPermissionsResult(code,perms,results);
  if(code==42)localSpeech.permission(results.length>0&&results[0]==android.content.pm.PackageManager.PERMISSION_GRANTED);
  if(code==43){permissionReturned=true;if(resumed)completeRequest();}
 }
 private void requestSession(String duration){
  if(!resumed||WakeService.active()||requestedMinutes!=0||!duration.matches("15|60|120"))return;
  if(!localSpeech.available()){WakeService.cancel("Serve Android 12 o successivo con italiano offline.");return;}
  java.util.List<String> missing=new java.util.ArrayList<>();
  if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=android.content.pm.PackageManager.PERMISSION_GRANTED)
   missing.add(android.Manifest.permission.RECORD_AUDIO);
  if(android.os.Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)
   missing.add(android.Manifest.permission.POST_NOTIFICATIONS);
  requestedMinutes=Integer.parseInt(duration);
  if(!missing.isEmpty())requestPermissions(missing.toArray(new String[0]),43);
  else completeRequest();
 }
 private void completeRequest(){
  permissionReturned=false;
  int minutes=requestedMinutes;requestedMinutes=0;
  if(!resumed||minutes==0||WakeService.active())return;
  if(!WakeService.allowed(this)){
   WakeService.cancel("Consenti microfono e notifiche nelle impostazioni Android di Neurotron, poi riprova.");return;
  }
  WakeService.start(this,minutes);
 }
 void sessionState(boolean active,boolean ready,String label){
  if(active!=sessionOwner){
   sessionOwner=active;
   if(active){
    localSpeech.suspend();localSpeech.foreground(false);
    if(ttsBusy)stopVoice();
   }else{
    localSpeech.foreground(resumed);
    localSpeech.stop(label);
   }
  }
  try{event("wakeSession",new JSONObject().put("active",active).put("ready",ready).put("label",label).toString());}
  catch(org.json.JSONException ignored){}
 }
 boolean ready,ttsInitialized;
 int reading;
 final java.util.List<Voice> italian=new java.util.ArrayList<>();
 void initItalian(){
  if(isDestroyed())return;
  java.util.Set<Voice> voices=voice.getVoices();
  if(voices!=null)for(Voice v:voices){
   if("it".equals(v.getLocale().getLanguage())&&!v.isNetworkConnectionRequired()
     &&(v.getFeatures()==null||!v.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)))italian.add(v);
  }
  italian.sort(java.util.Comparator.comparing((Voice v)->!java.util.Locale.ITALY.equals(v.getLocale()))
    .thenComparing(java.util.Comparator.comparingInt(Voice::getQuality).reversed())
    .thenComparingInt(Voice::getLatency).thenComparing(Voice::getName));
  voice.setOnUtteranceProgressListener(new UtteranceProgressListener(){
   void signal(String id,String phase){
    runOnUiThread(()->{
     if(isDestroyed()||id==null||!id.startsWith(reading+"/"))return;
     if(id.endsWith("/richiamo")&&("end".equals(phase)||"error".equals(phase))){
      reading++;ttsBusy=false;
      event("speech","end");
      if("error".equals(phase))voiceProblem();
      localSpeech.afterPrompt();
     }else if("error".equals(phase)){
      stopVoice();localSpeech.resume();
      voiceProblem();
     }else if("end".equals(phase)){
      reading++;ttsBusy=false;localSpeech.resume();
      event("speech","end");
     }else event("speech",phase);
    });
   }
   public void onStart(String id){signal(id,"start");}
   public void onRangeStart(String id,int start,int end,int frame){signal(id,"word");}
   public void onDone(String id){if(id!=null&&(id.endsWith("/fine")||id.endsWith("/richiamo")))signal(id,"end");}
   public void onStop(String id,boolean interrupted){signal(id,"end");}
   public void onError(String id){signal(id,"error");}
  });
  ttsInitialized=true;
  String selected=voicePrefs().getString("chosen","");
  ready=selectItalian(selected);
  if(!ready&&!selected.isEmpty())ready=selectItalian("");
  voice.setSpeechRate(1f+savedRate()*0.1f);
  sendVoicePrefs();
  if(!selected.isEmpty()&&!hasVoice(selected))event("info","Voce salvata non disponibile: uso la voce predefinita.");
 }
 public android.content.SharedPreferences voicePrefs(){return getSharedPreferences("voce",MODE_PRIVATE);}
 int savedRate(){return Math.max(-2,Math.min(2,voicePrefs().getInt("rate",0)));}
 boolean hasVoice(String name){
  for(Voice v:italian)if(v.getName().equals(name))return true;
  return false;
 }
 boolean selectItalian(String name){
  for(Voice v:italian)if((name.isEmpty()||v.getName().equals(name))&&voice.setVoice(v)==TextToSpeech.SUCCESS)return true;
  return false;
 }
 void sendVoicePrefs(){
  android.content.SharedPreferences pref=voicePrefs();
  org.json.JSONArray list=new org.json.JSONArray();
  if(ttsInitialized)for(Voice v:italian)list.put(v.getName());
  try{event("voices",new JSONObject().put("names",list).put("chosen",pref.getString("chosen","")).put("rate",savedRate()).put("read",pref.getBoolean("read",false)).toString());}
  catch(org.json.JSONException e){event("info","Impossibile leggere le preferenze vocali.");}
 }
 void voiceSaved(boolean ok){sendVoicePrefs();if(!ok)event("info","Impossibile salvare le preferenze vocali.");}
 public void wakeTone(){
  try{
   android.media.ToneGenerator tone=new android.media.ToneGenerator(android.media.AudioManager.STREAM_MUSIC,45);
   tone.startTone(android.media.ToneGenerator.TONE_PROP_BEEP,100);
   new android.os.Handler(getMainLooper()).postDelayed(tone::release,180);
  }catch(RuntimeException ignored){}
 }
 void voiceProblem(){
  event("voiceWarning",ready?"Lettura interrotta. Prova un’altra voce italiana.":"Installa o seleziona una voce italiana offline.");
 }
 public boolean wakePrompt(boolean test){
  if(!ready||ttsBusy){voiceProblem();return false;}
  int id=++reading;
  ttsBusy=true;
  try{
   if(voice.speak(test?"Ti ho sentito.":"Sì, dimmi.",TextToSpeech.QUEUE_FLUSH,null,id+(test?"/fine":"/richiamo"))==TextToSpeech.SUCCESS){
    event("voiceWarning","");return true;
   }
  }catch(RuntimeException ignored){}
  stopVoice();voiceProblem();
  return false;
 }
 public void stopVoice(){
  reading++;ttsBusy=false;
  event("speech","end");
  voice.stop();
 }
 static native byte[] generate(String path,byte[] prompt);
 public void event(String type,String text){
  if(w!=null)w.post(()->{
   if(isDestroyed())return;
   if(WakeService.active()&&("wake".equals(type)||"dict".equals(type)||"wakeMiss".equals(type)||"wakeCommand".equals(type)||"wakeLocal".equals(type)))return;
   w.evaluateJavascript("if(typeof nativeEvent==='function')nativeEvent("+JSONObject.quote(type)+","+JSONObject.quote(text)+")",null);
  });
 }
 File model(){return new File(getFilesDir(),"locale.gguf");}
 private final android.content.BroadcastReceiver screenOff=new android.content.BroadcastReceiver(){
  public void onReceive(android.content.Context c,Intent intent){
   if(Intent.ACTION_SCREEN_OFF.equals(intent.getAction())){
    stopPilot();
    if(!WakeService.active())localSpeech.stop("Ascolto locale interrotto: schermo spento.");
    if(w!=null)w.evaluateJavascript("if(typeof endPilot==='function')endPilot()",null);
   }
  }
 };
 private void stopPilot(){
  if(android.os.Build.VERSION.SDK_INT>=30){
   com.ultron.phone.PilotService pilot=com.ultron.phone.PilotService.Companion.getOn();
   if(pilot!=null)pilot.halt("Sessione Pilot terminata.");
  }
 }
 protected void onDestroy(){localSpeech.stop("Ascolto locale terminato.");unregisterReceiver(screenOff);stopPilot();reading++;if(voice!=null){voice.stop();voice.shutdown();}super.onDestroy();}
 protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
  if(request==23){
   if(result!=RESULT_OK||data==null||data.getData()==null){skillFileError("Selezione annullata.");return;}
   android.net.Uri uri=data.getData();
   if(!"content".equals(uri.getScheme())){skillFileError("File non valido.");return;}
   new Thread(()->{
    try(InputStream in=getContentResolver().openInputStream(uri)){
     if(in==null)throw new IOException();
     ByteArrayOutputStream buf=new ByteArrayOutputStream();
     byte[] chunk=new byte[2048];int n;
     while((n=in.read(chunk))!=-1){if(buf.size()+n>12000)throw new IOException();buf.write(chunk,0,n);}
     String value=java.nio.charset.StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(buf.toByteArray())).toString();
     if(value.length()>3000||value.indexOf((char)0)>=0||value.trim().isEmpty())throw new IOException();
     event("skillFile",new JSONObject().put("ok",true).put("text",value).toString());
    }catch(Exception e){skillFileError("File non leggibile: scegli testo UTF-8 fino a 3000 caratteri.");}
   }).start();return;
  }
  if(result!=RESULT_OK||data==null){if(request==20)event("info","Dettatura annullata.");return;}
  if(request==20){
   java.util.List<String> a=data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
   if(a!=null&&!a.isEmpty())event("dict",a.get(0));
  }else if(request==21){
   new Thread(()->{
    File tmp=new File(getFilesDir(),"nuovo.tmp");
    try(InputStream in=getContentResolver().openInputStream(data.getData());FileOutputStream o=new FileOutputStream(tmp)){
     if(new DataInputStream(in).readInt()!=0x47475546)throw new IOException();
     o.write(new byte[]{71,71,85,70});
     byte[] b=new byte[65536];int n;
     while((n=in.read(b))>0)o.write(b,0,n);
     o.getFD().sync();
     if(tmp.length()<1000000||!tmp.renameTo(model()))throw new IOException();
     event("info","Modello importato.");
    }catch(Exception e){tmp.delete();event("info","Importazione non riuscita. Controlla file e spazio libero.");}
   }).start();
  }
 }
 void skillFileError(String message){
  try{event("skillFile",new JSONObject().put("ok",false).put("error",message).toString());}catch(Exception ignored){}
 }
 String infer(JSONObject p)throws Exception{
  if(!model().isFile()||model().length()<1000000)return new JSONObject().put("text","Nessun modello GGUF sul telefono. Apri Impostazioni, seleziona GGUF su Android e importa un modello ChatML compatibile.").toString();
  System.loadLibrary("neuro");
  org.json.JSONArray a=new JSONObject(p.getString("body")).getJSONArray("messages");
  StringBuilder prompt=new StringBuilder();
  for(int i=0;i<a.length();i++){
   JSONObject m=a.getJSONObject(i);
   prompt.append("<|im_start|>").append(m.getString("role")).append("\n").append(m.getString("content")).append("<|im_end|>\n");
  }
  prompt.append("<|im_start|>assistant\n");
  byte[] result=generate(model().getPath(),prompt.toString().getBytes("UTF-8"));
  return new JSONObject().put("text",result==null?"Verifica il modello GGUF o avvia una conversazione più breve.":new String(result,"UTF-8")).toString();
 }
 public void onCreate(Bundle b){
  super.onCreate(b);
  registerReceiver(screenOff,new android.content.IntentFilter(Intent.ACTION_SCREEN_OFF));
  voice=new TextToSpeech(this,status->{if(status==TextToSpeech.SUCCESS)runOnUiThread(this::initItalian);});
  w=new WebView(this);
  // Ridimensiona la WebView stessa. Il padding interno non riduce il viewport HTML.
  FrameLayout frame=new FrameLayout(this);
  frame.setBackgroundColor(0xff120722);
  w.setBackgroundColor(0xff120722);
  if(android.os.Build.VERSION.SDK_INT>=30){
   getWindow().setDecorFitsSystemWindows(false);
   frame.setOnApplyWindowInsetsListener((v,i)->{
    android.graphics.Insets area=i.getInsets(WindowInsets.Type.systemBars()
      |WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
    v.setPadding(area.left,area.top,area.right,area.bottom);
    return WindowInsets.CONSUMED;
   });
  } // Android 8–10 usa adjustResize e le barre gestite dal sistema.
  frame.addView(w,FrameLayout.LayoutParams.MATCH_PARENT,FrameLayout.LayoutParams.MATCH_PARENT);
  setContentView(frame);
  frame.requestApplyInsets();
  w.getSettings().setJavaScriptEnabled(true);
  w.getSettings().setAllowFileAccess(false);
  w.getSettings().setAllowContentAccess(false);
  w.getSettings().setBlockNetworkLoads(true);
  w.setWebChromeClient(new WebChromeClient());
  w.setWebViewClient(new WebViewClient(){
   public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return true;}
  });
  w.addJavascriptInterface(new Bridge(),"Android");
  w.loadUrl("file:///android_asset/index.html");
 }
 final java.util.concurrent.atomic.AtomicBoolean updateRunning=new java.util.concurrent.atomic.AtomicBoolean();
 void checkUpdate(){
  if(!updateRunning.compareAndSet(false,true)){event("update","Verifica già in corso.");return;}
  new Thread(()->{
   javax.net.ssl.HttpsURLConnection c=null;
   try{
    int current=getPackageManager().getPackageInfo(getPackageName(),0).versionCode;
    c=(javax.net.ssl.HttpsURLConnection)new URL(UpdateRelease.API).openConnection();
    c.setInstanceFollowRedirects(false);c.setConnectTimeout(12000);c.setReadTimeout(12000);
    c.setRequestProperty("Accept","application/vnd.github+json");c.setRequestProperty("User-Agent","Neurotron-Android");
    int status=c.getResponseCode();
    if(status!=200){event("update",status==404?"Nessun aggiornamento disponibile.":"GitHub non disponibile (HTTP "+status+"). Riprova.");return;}
    ByteArrayOutputStream data=new ByteArrayOutputStream();
    try(InputStream in=c.getInputStream()){byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1){if(data.size()+n>1000000)throw new IOException("release troppo grande");data.write(buf,0,n);}}
    JSONObject release=new JSONObject(data.toString("UTF-8"));
    if(release.optBoolean("draft")||release.optBoolean("prerelease")){event("update","Nessuna versione stabile disponibile.");return;}
    String tag=release.optString("tag_name","");int next=UpdateRelease.code(tag);
    if(next<0){event("update","La release non dichiara una versione compatibile.");return;}
    if(next<=current){event("update","Neurotron è già aggiornato.");return;}
    String expected=UpdateRelease.asset(tag);
    org.json.JSONArray assets=release.optJSONArray("assets");boolean valid=false;
    if(assets!=null)for(int i=0;i<assets.length();i++){JSONObject a=assets.optJSONObject(i);if(a!=null&&"Neurotron-Android.apk".equals(a.optString("name"))&&(expected.equals(a.optString("browser_download_url"))||expected.replace("%2B","+").equals(a.optString("browser_download_url")))&&"uploaded".equals(a.optString("state"))&&a.optLong("size")>0){valid=true;break;}}
    if(!valid){event("update","APK ufficiale non disponibile.");return;}
    event("update","Aggiornamento disponibile: "+tag);
    runOnUiThread(()->{
     if(isDestroyed()||isFinishing()||!hasWindowFocus())return;
     new android.app.AlertDialog.Builder(this).setTitle("Aggiornamento Neurotron")
      .setMessage("È disponibile "+tag+". Apri il download ufficiale GitHub e conferma l'installazione Android. Non disinstallare Neurotron.")
      .setNegativeButton("Annulla",null).setPositiveButton("Scarica APK",(d,which)->{
       try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(expected)));}catch(Exception e){event("update","Impossibile aprire il browser.");}
      }).show();
    });
   }catch(Exception e){event("update","Controllo aggiornamento non riuscito. Riprova con Internet.");}
   finally{if(c!=null)c.disconnect();updateRunning.set(false);}
  },"neurotron-update").start();
 }
 public class Bridge{
  @JavascriptInterface public void endPilot(){stopPilot();}
  @JavascriptInterface public void action(String op,String text){
   runOnUiThread(()->{
    try{
     if(op.equals("checkUpdate")){checkUpdate();return;}
     if(op.equals("wakeSessionStart")){requestSession(text);return;}
     if(op.equals("wakeSessionStop")){requestedMinutes=0;WakeService.cancel("Ascolto a schermo spento fermato.");return;}
     if(op.equals("wakeInit"))WakeService.publish();
     if(WakeService.active()){
      if(op.equals("wakeDisable"))WakeService.cancel("Ascolto fermato.");
      else if(op.equals("dict")||op.equals("wakeDiagStart")||op.equals("wakeDownload")||op.equals("speak")){
       WakeService.cancel("Sessione terminata per usare la voce nell’app.");
      }else if(op.startsWith("wake")&&!op.equals("wakeAlias"))return;
     }
     if(op.equals("voices"))sendVoicePrefs();
     if(op.equals("choose")){
      if(ttsInitialized&&selectItalian(text)){
       ready=true;
       boolean ok=voicePrefs().edit().putString("chosen",text).commit();
       if(!ok){ready=selectItalian(voicePrefs().getString("chosen",""));if(!ready)ready=selectItalian("");}
       voiceSaved(ok);
      }else{sendVoicePrefs();event("info","Voce non disponibile. Seleziona un'altra voce italiana.");}
     }
     if(op.equals("rate")){
      int rate=Integer.parseInt(text);if(rate<-2||rate>2)return;
      boolean ok=voicePrefs().edit().putInt("rate",rate).commit();
      if(ttsInitialized)voice.setSpeechRate(1f+savedRate()*0.1f);
      voiceSaved(ok);
     }
     if(op.equals("read")){
      if(!text.equals("true")&&!text.equals("false"))return;
      voiceSaved(voicePrefs().edit().putBoolean("read",Boolean.parseBoolean(text)).commit());
     }
     if(op.equals("dict"))localSpeech.manual();
     if(op.equals("wakeToggle"))localSpeech.toggle();
     if(op.equals("wakeEnable"))localSpeech.enable(text);
     if(op.equals("wakeAlias"))localSpeech.saveAlias(text);
     if(op.equals("wakeDisable"))localSpeech.disable();
     if(op.equals("wakeInit"))localSpeech.initialize(text);
     if(op.equals("wakeSuspend"))localSpeech.suspend();
     if(op.equals("wakeDiagStart"))localSpeech.diagnosticStart();
     if(op.equals("wakeDiagStop"))localSpeech.diagnosticStop();
     if(op.equals("wakeDownload"))localSpeech.download();
     if(op.equals("wakePause"))localSpeech.pause();
     if(op.equals("wakeReady")&&!ttsBusy)localSpeech.resume();
     if(op.equals("speak")){
      if(!ready)voiceProblem();
      else {
       event("voiceWarning","");
       localSpeech.pause();stopVoice();ttsBusy=true;
       for(int i=0;i<text.length();){
        int end=Math.min(text.length(),i+3000);
        if(end<text.length()){
         int space=text.lastIndexOf(' ',end);
         int sentence=Math.max(text.lastIndexOf(". ",end-1),Math.max(text.lastIndexOf("? ",end-1),text.lastIndexOf("! ",end-1)));
         if(sentence>i+1500)end=sentence+1;
         else if(space>i)end=space;
         if(Character.isHighSurrogate(text.charAt(end-1)))end--;
        }
        String id=reading+"/"+i+(end==text.length()?"/fine":"");
        if(voice.speak(text.substring(i,end),TextToSpeech.QUEUE_ADD,null,id)==TextToSpeech.ERROR){
         stopVoice();localSpeech.resume();
         voiceProblem();break;
        }
        i=end;
       }
      }
     }
     if(op.equals("stop")){localSpeech.cancelPrompt();stopVoice();localSpeech.resume();}
     if(op.equals("skillFile")){
      localSpeech.pause();
      Intent picker=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("text/*").addCategory(Intent.CATEGORY_OPENABLE);
      picker.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"text/plain","text/csv","text/markdown","application/json","text/x-markdown"});
      startActivityForResult(picker,23);
     }
     if(op.equals("import"))startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),21);
    }catch(Exception e){event("info","Funzione non disponibile sul dispositivo.");}
   });
  }
  @JavascriptInterface public boolean nvidiaTrial(String key){
   if(key==null||!key.matches("nvapi-[A-Za-z0-9._-]{16,174}")||!nvRunning.compareAndSet(false,true))return false;
   new Thread(()->{long start=android.os.SystemClock.elapsedRealtime();try{event("nvidia",runNvidiaTrial(key).toString());}
   catch(java.net.SocketTimeoutException e){event("nvidia",failure("NVIDIA: tempo di risposta scaduto dopo "+((android.os.SystemClock.elapsedRealtime()-start)/1000)+" s. Nessun nuovo tentativo."));}
   catch(java.net.UnknownHostException e){event("nvidia",failure("NVIDIA: nome del server non risolto (DNS)."));}
   catch(javax.net.ssl.SSLException e){event("nvidia",failure("NVIDIA: connessione TLS non riuscita."));}
   catch(org.json.JSONException e){event("nvidia",failure("NVIDIA: risposta ricevuta ma formato JSON/stream non riconosciuto."));}
   catch(IOException e){event("nvidia",failure("NVIDIA: errore di rete "+e.getClass().getSimpleName()+". Nessun nuovo tentativo."));}
   catch(Exception e){event("nvidia",failure("NVIDIA: errore locale "+e.getClass().getSimpleName()+"."));}
   finally{nvRunning.set(false);}}).start();
   return true;
  }
  @JavascriptInterface public boolean checkFreeQuota(){
   String key=freeKey();
   if(!key.matches("sk-or-v1-[A-Za-z0-9_-]{20,128}")||!quotaRunning.compareAndSet(false,true))return false;
   new Thread(()->{try{event("quota",readFreeQuota(key));}catch(Exception e){event("quota","Contatore non disponibile. Nessun messaggio inviato.");}finally{quotaRunning.set(false);}}).start();
   return true;
  }
  @JavascriptInterface public boolean groqConfigured(){return groqKey().matches("gsk_[A-Za-z0-9_-]{20,128}");}
  @JavascriptInterface public boolean saveGroqKey(String key,boolean freeConfirmed){return freeConfirmed&&key!=null&&key.matches("gsk_[A-Za-z0-9_-]{20,128}")&&memory.storage(key,"groq_free_key").equals(key);}
  @JavascriptInterface public boolean clearGroqKey(){return getSharedPreferences("archivio",MODE_PRIVATE).edit().remove("groq_free_key").commit();}
  @JavascriptInterface public boolean freeConfigured(){return freeKey().matches("sk-or-v1-[A-Za-z0-9_-]{20,128}");}
  @JavascriptInterface public boolean saveFreeKey(String key){return key!=null&&key.matches("sk-or-v1-[A-Za-z0-9_-]{20,128}")&&memory.storage(key,"openrouter_free_key").equals(key);}
  @JavascriptInterface public boolean clearFreeKey(){return getSharedPreferences("archivio",MODE_PRIVATE).edit().remove("openrouter_free_key").commit();}
  @JavascriptInterface public String archive(String data){return memory.archive(data);}
  @JavascriptInterface public boolean paired(){return memory.storage("","wifi").contains("|");}
  @JavascriptInterface public boolean pair(String data){if(!memory.storage(data,"wifi").equals(data))return false;
   Background.configure(Main.this,false);
   return true;
  }
  @JavascriptInterface public boolean background(boolean on){return Background.configure(Main.this,on);}
  @JavascriptInterface public boolean enabled(){return Background.enabled(Main.this);}
  @JavascriptInterface public long lastSync(){return getSharedPreferences("archivio",0).getLong("ultimo",0);}
  @JavascriptInterface public void request(String raw){
   new Thread(()->{
    String result="";boolean wifi=false,closing=false;
    try{JSONObject p=new JSONObject(raw);closing="http://127.0.0.1:18761/pilot/end".equals(p.getString("url"));wifi="wifi".equals(p.getString("url"));result=p.getString("url").matches("phone|offline")?phone(p):p.getString("url").equals("gguf")?infer(p):p.getString("url").equals("free")?freeChat(p):p.getString("url").equals("groq")?groqChat(p):memory.post(p,null,null);}catch(Exception|UnsatisfiedLinkError ignored){}
    if(closing)return;
    String js=(wifi?"wifiReply(":"receive(")+JSONObject.quote(result)+")";
    w.post(()->{if(!isDestroyed())w.evaluateJavascript(js,null);});
   }).start();
  }
 }
 final java.util.concurrent.atomic.AtomicBoolean nvRunning=new java.util.concurrent.atomic.AtomicBoolean(),quotaRunning=new java.util.concurrent.atomic.AtomicBoolean();
 String failure(String why){try{return new JSONObject().put("ok",false).put("error",why).toString();}catch(Exception e){return "{}";}}
 JSONObject runNvidiaTrial(String key)throws Exception{
  long start=android.os.SystemClock.elapsedRealtime();
  org.json.JSONArray messages=new org.json.JSONArray()
   .put(new JSONObject().put("role","system").put("content","Sei Neurotron, assistente virtuale. Rispondi in italiano naturale, in una o due frasi, senza fingere di aver compiuto azioni."))
   .put(new JSONObject().put("role","user").put("content","Ciao, oggi ho combinato un piccolo pasticcio: ho messo il sale nel caffè. Cosa mi consigli?"));
  JSONObject body=new JSONObject().put("model","nvidia/nemotron-3.5-bolt-e4b").put("messages",messages).put("max_tokens",150).put("temperature",0.6).put("stream",false).put("chat_template_kwargs",new JSONObject().put("enable_thinking",false).put("conversational_mode",true));
  HttpURLConnection c=(HttpURLConnection)new URL("https://integrate.api.nvidia.com/v1/chat/completions").openConnection();
  try{
   c.setConnectTimeout(15000);c.setReadTimeout(45000);c.setInstanceFollowRedirects(false);
   c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Authorization","Bearer "+key);c.setRequestProperty("Content-Type","application/json");c.setRequestProperty("Accept","application/json");
   byte[] data=body.toString().getBytes("UTF-8");c.setFixedLengthStreamingMode(data.length);
   try(OutputStream o=c.getOutputStream()){o.write(data);}
   int status=c.getResponseCode();
   if(status!=200)return new JSONObject(failure("NVIDIA HTTP "+status+" dopo "+((android.os.SystemClock.elapsedRealtime()-start)/1000.0)+" s. Nessun nuovo tentativo."));
   StringBuilder raw=new StringBuilder();try(BufferedReader r=new BufferedReader(new InputStreamReader(c.getInputStream(),"UTF-8"))){
    String line;while((line=r.readLine())!=null){raw.append(line).append("\n");if(line.equals("data: [DONE]"))break;if(raw.length()>250000)throw new IOException("Risposta troppo grande");}
   }
   String text=raw.toString().trim();String answer="";
   if(text.startsWith("data:")){
    StringBuilder joined=new StringBuilder();boolean completed=false;
    for(String line:text.split("\n"))if(line.startsWith("data:")){
     String part=line.substring(5).trim();if(part.equals("[DONE]")){completed=true;break;}
     JSONObject obj=new JSONObject(part);if(obj.has("error"))return new JSONObject(failure("NVIDIA ha segnalato un errore nello stream."));
     org.json.JSONArray choices=obj.optJSONArray("choices");if(choices==null||choices.length()==0)continue;
     JSONObject item=choices.getJSONObject(0),msg=item.optJSONObject("delta");
     if("length".equals(item.optString("finish_reason")))return new JSONObject(failure("Risposta NVIDIA troncata."));
     if(msg!=null){if(msg.optJSONArray("tool_calls")!=null&&msg.optJSONArray("tool_calls").length()>0)return new JSONObject(failure("Risposta non conversazionale."));if(!msg.isNull("content"))joined.append(msg.optString("content",""));}
    }
    if(!completed)return new JSONObject(failure("Stream NVIDIA incompleto."));
    answer=joined.toString().trim();
   }else{
    JSONObject obj=new JSONObject(text);if(obj.has("error"))return new JSONObject(failure("NVIDIA ha segnalato un errore nel corpo della risposta."));
    JSONObject item=obj.getJSONArray("choices").getJSONObject(0),msg=item.getJSONObject("message");
    if("length".equals(item.optString("finish_reason"))||msg.optJSONArray("tool_calls")!=null&&msg.optJSONArray("tool_calls").length()>0)return new JSONObject(failure("Risposta NVIDIA incompleta o non conversazionale."));
    if(!msg.isNull("content"))answer=msg.optString("content","").trim();
   }
   if(answer.isEmpty())return new JSONObject(failure("NVIDIA HTTP 200: nessuna risposta testuale utile."));
   return new JSONObject().put("ok",true).put("text",answer).put("ms",android.os.SystemClock.elapsedRealtime()-start);
  }finally{c.disconnect();}
 }
 String readFreeQuota(String key)throws Exception{
  HttpURLConnection c=(HttpURLConnection)new URL("https://openrouter.ai/api/v1/key").openConnection();
  try{
   c.setConnectTimeout(12000);c.setReadTimeout(12000);c.setInstanceFollowRedirects(false);
   c.setRequestMethod("GET");c.setRequestProperty("Authorization","Bearer "+key);c.setRequestProperty("Accept","application/json");
   int code=c.getResponseCode();if(code!=200)return "Contatore non disponibile: HTTP "+code+".";
   StringBuilder b=new StringBuilder();try(BufferedReader r=new BufferedReader(new InputStreamReader(c.getInputStream(),"UTF-8"))){
    String line;while((line=r.readLine())!=null){b.append(line);if(b.length()>250000)throw new IOException();}
   }
   JSONObject d=new JSONObject(b.toString()).getJSONObject("data");JSONObject quota=d.optJSONObject("free_model_daily_requests");
   if(quota==null)return "Chiave riconosciuta; contatore giornaliero non fornito dal servizio.";
   int count=quota.optInt("remaining",-1),limit=quota.optInt("limit",-1);
   if(count<0||limit<0)return "Chiave riconosciuta; contatore giornaliero non fornito dal servizio.";
   return "Richieste gratuite residue oggi: "+count+" su "+limit+". "+(count==0?"Quota esaurita; attesa del prossimo giorno UTC.":"Se compare 429, possibile limite temporaneo o saturazione del provider.");
  }finally{c.disconnect();}
 }
 String groqKey(){return memory.storage("","groq_free_key");}
 String groqChat(JSONObject p)throws Exception{
  String key=groqKey();
  if(!key.matches("gsk_[A-Za-z0-9_-]{20,128}"))return "HTTP 401";
  org.json.JSONArray source=new JSONObject(p.getString("body")).getJSONArray("messages"),messages=new org.json.JSONArray();
  messages.put(new JSONObject().put("role","system").put("content","Sei Neurotron, assistente virtuale. Parla in italiano naturale, rispondi in modo chiaro e conciso come in una conversazione, senza inventare azioni o accessi. Fai domande solo se servono."));
  for(int i=Math.max(0,source.length()-9);i<source.length();i++){
   JSONObject m=source.getJSONObject(i);
   String role=m.getString("role"),content=m.getString("content");
   if(!role.equals("user")&&!role.equals("assistant"))continue;
   if(content.length()>4000)return "HTTP 400 Groq: messaggio troppo lungo.";
   messages.put(new JSONObject().put("role",role).put("content",content));
  }
  JSONObject body=new JSONObject().put("model","openai/gpt-oss-20b").put("messages",messages).put("max_completion_tokens",512).put("temperature",0.6).put("stream",false).put("reasoning_effort","low").put("include_reasoning",false);
  HttpURLConnection c=(HttpURLConnection)new URL("https://api.groq.com/openai/v1/chat/completions").openConnection();
  try{
   c.setConnectTimeout(12000);c.setReadTimeout(25000);c.setInstanceFollowRedirects(false);
   c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Authorization","Bearer "+key);c.setRequestProperty("Content-Type","application/json");c.setRequestProperty("Accept","application/json");
   byte[] data=body.toString().getBytes("UTF-8");c.setFixedLengthStreamingMode(data.length);
   try(OutputStream o=c.getOutputStream()){o.write(data);}
   int status=c.getResponseCode();
   if(status!=200){
    if(status==400){try(InputStream in=c.getErrorStream()){if(in!=null){ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buf=new byte[2048];int n;while((n=in.read(buf))>0){b.write(buf,0,n);if(b.size()>16000)break;}JSONObject error=new JSONObject(b.toString("UTF-8")).optJSONObject("error");if(error!=null){String param=error.optString("param",""),code=error.optString("code","");if(param.matches("[A-Za-z0-9_.-]{1,60}")&&code.matches("[A-Za-z0-9_.-]{1,60}"))return "HTTP 400 Groq: "+param+" ("+code+").";}}}catch(Exception ignored){}}
    return "HTTP "+status;
   }
   StringBuilder b=new StringBuilder();try(BufferedReader r=new BufferedReader(new InputStreamReader(c.getInputStream(),"UTF-8"))){String line;while((line=r.readLine())!=null){b.append(line);if(b.length()>250000)throw new IOException();}}
   JSONObject obj=new JSONObject(b.toString()),item=obj.getJSONArray("choices").getJSONObject(0),msg=item.getJSONObject("message");String answer=msg.isNull("content")?"":msg.optString("content","").trim();
   if(answer.isEmpty()||"length".equals(item.optString("finish_reason"))||msg.optJSONArray("tool_calls")!=null&&msg.optJSONArray("tool_calls").length()>0)return "HTTP 502";
   return new JSONObject().put("text",answer).toString();
  }finally{c.disconnect();}
 }
 String freeKey(){return memory.storage("","openrouter_free_key");}
 String freeChat(JSONObject p)throws Exception{
  String key=freeKey();
  if(!key.matches("sk-or-v1-[A-Za-z0-9_-]{20,128}"))return new JSONObject().put("text","Salva una chiave OpenRouter nelle impostazioni.").toString();
  org.json.JSONArray source=new JSONObject(p.getString("body")).getJSONArray("messages"),messages=new org.json.JSONArray();
  messages.put(new JSONObject().put("role","system").put("content","Sei Neurotron, assistente personale virtuale. Rispondi in italiano naturale, con frasi chiare e concise, senza inventare azioni o accessi. Fai domande solo se servono."));
  for(int i=Math.max(0,source.length()-13);i<source.length();i++){
   JSONObject m=source.getJSONObject(i);
   String role=m.getString("role"),content=m.getString("content");
   if(!role.equals("user")&&!role.equals("assistant"))continue;
   if(content.length()>6000)return new JSONObject().put("text","Messaggio troppo lungo. Riduci il testo o avvia una nuova chat.").toString();
   messages.put(new JSONObject().put("role",role).put("content",content));
  }
  JSONObject provider=new JSONObject().put("data_collection","deny").put("zdr",true).put("max_price",new JSONObject().put("prompt",0).put("completion",0).put("request",0));
  JSONObject body=new JSONObject().put("model","openrouter/free").put("messages",messages).put("max_tokens",350).put("stream",false).put("provider",provider);
  return memory.post(new JSONObject().put("url","https://openrouter.ai/api/v1/chat/completions").put("key",key).put("body",body.toString()),null,null);
 }
 String phone(JSONObject p)throws Exception{
  String reply="Pilot richiede Android 11 o successivo.";
  if(android.os.Build.VERSION.SDK_INT>=30){
   com.ultron.phone.PilotService pilot=com.ultron.phone.PilotService.Companion.getOn();
   if(pilot==null)reply="Attiva Neurotron Pilot nelle impostazioni di Accessibilità di Android e riprova.";
   else{
    JSONObject data=new JSONObject(p.getString("body"));
    String id=data.optString("pilotId","");
    org.json.JSONArray msgs=data.getJSONArray("messages");
    boolean offline="offline".equals(p.getString("url"));
    String task=msgs.getJSONObject(msgs.length()-1).getString("content").trim();
    if(task.length()>500)return new JSONObject().put("text","Riduci il comando Pilot a 500 caratteri.").toString();
    com.ultron.phone.PilotRoute route=new com.ultron.phone.PilotRoute(offline?"offline":"usb",offline?"":p.getString("key"),new JSONObject(),offline?(system,user)->{
      if(!model().isFile())return null;
      System.loadLibrary("neuro");
      String prompt="<|im_start|>system\n"+system+"<|im_end|>\n<|im_start|>user\n"+user.replace("<|","< |")+"<|im_end|>\n<|im_start|>assistant\n";
      byte[] out=generate(model().getPath(),prompt.getBytes(java.nio.charset.StandardCharsets.UTF_8));
      return out==null?null:new String(out,java.nio.charset.StandardCharsets.UTF_8);
    }:null);
    reply=pilot.fly(task,java.util.Collections.singletonList(route),id);
    return new JSONObject().put("text",reply).put("pilotActive",pilot.authorized(id,route)).toString();
   }
  }
  return new JSONObject().put("text",reply).toString();
 }

}
