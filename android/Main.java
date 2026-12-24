package it.dona70778.neurotron;
import android.webkit.*;
import javax.net.ssl.*;
import java.security.cert.X509Certificate;
import java.security.cert.CertificateException;
import android.os.Bundle;
import java.net.*;
import java.io.*;
import org.json.JSONObject;
import android.content.Intent;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;

public class Main extends android.app.Activity {
 WebView w;
 TextToSpeech voice;
 boolean ready;
 static native byte[] generate(String path,byte[] prompt);
 void event(String type,String text){
  w.post(()->{if(!isDestroyed())w.evaluateJavascript("nativeEvent("+JSONObject.quote(type)+","+JSONObject.quote(text)+")",null);});
 }
 File model(){return new File(getFilesDir(),"locale.gguf");}
 protected void onDestroy(){if(voice!=null)voice.shutdown();super.onDestroy();}
 protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
  if(result!=RESULT_OK||data==null)return;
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
  voice=new TextToSpeech(this,status->{if(status==TextToSpeech.SUCCESS)ready=voice.setLanguage(java.util.Locale.ITALY)>=0;});
  w=new WebView(this);
  w.setOnApplyWindowInsetsListener((v,i)->{
   v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());
   return i;
  });
  setContentView(w);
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
  @JavascriptInterface public void action(String op,String text){
   runOnUiThread(()->{
    try{
     if(op.equals("rate"))voice.setSpeechRate(1f+Integer.parseInt(text)*0.1f);
     if(op.equals("dict"))startActivityForResult(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
      .putExtra(RecognizerIntent.EXTRA_LANGUAGE,"it-IT").putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
      .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true),20);
     if(op.equals("speak")){
      if(!ready)event("info","Installa una voce italiana nelle impostazioni di Android.");
      else {
       voice.stop();
       for(int i=0;i<text.length();){
        int end=Math.min(text.length(),i+3000);
        if(end<text.length()){
         int space=text.lastIndexOf(' ',end);
         if(space>i+2000)end=space;
         if(Character.isHighSurrogate(text.charAt(end-1)))end--;
        }
        if(voice.speak(text.substring(i,end),TextToSpeech.QUEUE_ADD,null,"neuro"+i)==TextToSpeech.ERROR){
         event("info","Lettura interrotta. Verifica la voce italiana.");break;
        }
        i=end;
       }
      }
     }
     if(op.equals("stop"))voice.stop();
     if(op.equals("import"))startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),21);
    }catch(Exception e){event("info","Funzione non disponibile sul dispositivo.");}
   });
  }
  private javax.crypto.SecretKey key() throws Exception{
   java.security.KeyStore store=java.security.KeyStore.getInstance("AndroidKeyStore");
   store.load(null);
   if(store.containsAlias("memoria"))return (javax.crypto.SecretKey)store.getKey("memoria",null);
   javax.crypto.KeyGenerator g=javax.crypto.KeyGenerator.getInstance("AES","AndroidKeyStore");
   g.init(new android.security.keystore.KeyGenParameterSpec.Builder("memoria",3)
    .setBlockModes("GCM").setEncryptionPaddings("NoPadding").build());
   return g.generateKey();
  }
  @JavascriptInterface public String archive(String data){return storage(data,"note");}
  @JavascriptInterface public boolean paired(){return storage("","wifi").contains("|");}
  @JavascriptInterface public boolean pair(String data){return storage(data,"wifi").equals(data);}
  private synchronized String storage(String data,String name){
   try{
    android.content.SharedPreferences prefs=getSharedPreferences("archivio",0);
    javax.crypto.Cipher c=javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");
    if(data.length()==0){
     String saved=prefs.getString(name,null);
     if(saved==null)return "[]";
     byte[] bytes=android.util.Base64.decode(saved,2);
     c.init(2,key(),new javax.crypto.spec.GCMParameterSpec(128,bytes,0,12));
     return new String(c.doFinal(bytes,12,bytes.length-12),"UTF-8");
    }
    c.init(1,key());
    ByteArrayOutputStream out=new ByteArrayOutputStream();
    out.write(c.getIV());out.write(c.doFinal(data.getBytes("UTF-8")));
    if(prefs.edit().putString(name,android.util.Base64.encodeToString(out.toByteArray(),2)).commit())return data;
   }catch(Exception ignored){}
   return "errore";
  }
  @JavascriptInterface public void request(String raw){
   new Thread(()->{
    String result="";boolean wifi=false;
    try{JSONObject p=new JSONObject(raw);wifi="wifi".equals(p.getString("url"));result=p.getString("url").equals("phone")?phone(p):p.getString("url").equals("gguf")?infer(p):post(p);}catch(Exception|UnsatisfiedLinkError ignored){}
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
    org.json.JSONArray msgs=new JSONObject(p.getString("body")).getJSONArray("messages");
    reply=pilot.fly(msgs.getJSONObject(msgs.length()-1).getString("content"),java.util.Collections.singletonList(new com.ultron.phone.PilotRoute("http://127.0.0.1:18761/local",p.getString("key"),new JSONObject())));
   }
  }
  return new JSONObject().put("text",reply).toString();
 }
 String post(JSONObject p)throws Exception{
  boolean wifi="wifi".equals(p.getString("url"));
  String[] fields=wifi?new Bridge().storage("","wifi").split("\\|"):null;
  if(wifi){
   if(fields.length!=3||!fields[0].matches("(10\\.|192\\.168\\.|172\\.(1[6-9]|2[0-9]|3[01])\\.)[0-9.]+")
      ||!fields[0].matches("(\\d{1,3}\\.){3}\\d{1,3}")||!fields[2].matches("[A-Za-z0-9_-]{24}"))return "";
   p.put("url","https://"+fields[0]+":18762/sync");p.put("key",fields[2]);
  }
  URL url=new URL(p.getString("url"));
  if(!url.getProtocol().equals("https")&&!url.toString().startsWith("http://127.0.0.1:18761/"))return "";
  HttpURLConnection c=(HttpURLConnection)url.openConnection();
  try{
   if(wifi){
    byte[] pin=android.util.Base64.decode(fields[1],11);
    SSLContext tls=SSLContext.getInstance("TLS");
    tls.init(null,new TrustManager[]{new X509TrustManager(){
     public X509Certificate[] getAcceptedIssuers(){return new X509Certificate[0];}
     public void checkClientTrusted(X509Certificate[] chain,String auth)throws CertificateException{throw new CertificateException();}
     public void checkServerTrusted(X509Certificate[] chain,String auth)throws CertificateException{
      if(chain==null||chain.length==0)throw new CertificateException();
      chain[0].checkValidity();
      try{
       if(!java.security.MessageDigest.isEqual(pin,java.security.MessageDigest.getInstance("SHA-256").digest(chain[0].getEncoded())))throw new CertificateException();
      }catch(java.security.NoSuchAlgorithmException e){throw new CertificateException(e);}
     }
    }},null);
    ((HttpsURLConnection)c).setSSLSocketFactory(tls.getSocketFactory());
   }
   c.setConnectTimeout(wifi?4000:15000);c.setReadTimeout(wifi?6000:360000);
   c.setInstanceFollowRedirects(false);
   c.setDoOutput(true);c.setRequestMethod("POST");
   c.setRequestProperty("Content-Type","application/json");
   if(!p.getString("key").isEmpty())c.setRequestProperty("Authorization","Bearer "+p.getString("key"));
   byte[] body=p.getString("body").getBytes("UTF-8");
   if(wifi)c.setFixedLengthStreamingMode(body.length);
   try(OutputStream o=c.getOutputStream()){o.write(body);}
   if(c.getResponseCode()!=200)return "HTTP "+c.getResponseCode();
   try(BufferedReader r=new BufferedReader(new InputStreamReader(c.getInputStream(),"UTF-8"))){
    StringBuilder s=new StringBuilder();String l;
    while((l=r.readLine())!=null){s.append(l).append('\n');if(l.equals("data: [DONE]"))break;if(s.length()>4000000)return "";}
    return s.toString();
   }
  }finally{c.disconnect();}
 }
}

