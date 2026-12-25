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

public class Main extends android.app.Activity {
 final Memory memory=new Memory(this);
 WebView w;
 protected void onStart(){super.onStart();synchronized(Memory.class){Memory.visible++;}}
 protected void onStop(){synchronized(Memory.class){Memory.visible--;}super.onStop();}
 TextToSpeech voice;
 boolean ready;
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
     if("error".equals(phase)){
      stopVoice();
      event("info","Lettura interrotta. Verifica la voce italiana.");
     }else if("end".equals(phase)){
      reading++;
      event("speech","end");
     }else event("speech",phase);
    });
   }
   public void onStart(String id){signal(id,"start");}
   public void onRangeStart(String id,int start,int end,int frame){signal(id,"word");}
   public void onDone(String id){if(id!=null&&id.endsWith("/fine"))signal(id,"end");}
   public void onStop(String id,boolean interrupted){signal(id,"end");}
   public void onError(String id){signal(id,"error");}
  });
  for(Voice v:italian)if(voice.setVoice(v)==TextToSpeech.SUCCESS){ready=true;break;}
  new Bridge().action("voices","");
 }
 void stopVoice(){
  reading++;
  event("speech","end");
  voice.stop();
 }
 static native byte[] generate(String path,byte[] prompt);
 void event(String type,String text){
  w.post(()->{if(!isDestroyed())w.evaluateJavascript("nativeEvent("+JSONObject.quote(type)+","+JSONObject.quote(text)+")",null);});
 }
 File model(){return new File(getFilesDir(),"locale.gguf");}
 private final android.content.BroadcastReceiver screenOff=new android.content.BroadcastReceiver(){
  public void onReceive(android.content.Context c,Intent intent){
   if(Intent.ACTION_SCREEN_OFF.equals(intent.getAction())){
    stopPilot();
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
 protected void onDestroy(){unregisterReceiver(screenOff);stopPilot();reading++;if(voice!=null){voice.stop();voice.shutdown();}super.onDestroy();}
 protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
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
 String infer(JSONObject p)throws Exception{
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
 public class Bridge{
  @JavascriptInterface public void endPilot(){stopPilot();}
  @JavascriptInterface public void action(String op,String text){
   runOnUiThread(()->{
    try{
     if(op.equals("voices")){
      org.json.JSONArray list=new org.json.JSONArray();
      if(ready)for(Voice v:italian)list.put(v.getName());
      event("voices",list.toString());
     }
     if(op.equals("choose")){
      ready=false;
      for(Voice v:italian)if((text.isEmpty()||v.getName().equals(text))&&voice.setVoice(v)==TextToSpeech.SUCCESS){ready=true;break;}
      if(!ready)event("info","Voce non disponibile. Seleziona un’altra voce italiana.");
     }
     if(op.equals("rate"))voice.setSpeechRate(1f+Integer.parseInt(text)*0.1f);
     if(op.equals("dict"))startActivityForResult(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
      .putExtra(RecognizerIntent.EXTRA_LANGUAGE,"it-IT").putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
      .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true),20);
     if(op.equals("speak")){
      if(!ready)event("info","Installa una voce italiana nelle impostazioni di Android.");
      else {
       stopVoice();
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
         stopVoice();
         event("info","Lettura interrotta. Verifica la voce italiana.");break;
        }
        i=end;
       }
      }
     }
     if(op.equals("stop"))stopVoice();
     if(op.equals("import"))startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),21);
    }catch(Exception e){event("info","Funzione non disponibile sul dispositivo.");}
   });
  }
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
    try{JSONObject p=new JSONObject(raw);closing="http://127.0.0.1:18761/pilot/end".equals(p.getString("url"));wifi="wifi".equals(p.getString("url"));result=p.getString("url").matches("phone|offline")?phone(p):p.getString("url").equals("gguf")?infer(p):memory.post(p,null,null);}catch(Exception|UnsatisfiedLinkError ignored){}
    if(closing)return;
    String js=(wifi?"wifiReply(":"receive(")+JSONObject.quote(result)+")";
    w.post(()->{if(!isDestroyed())w.evaluateJavascript(js,null);});
   }).start();
  }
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
