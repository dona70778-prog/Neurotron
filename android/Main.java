package it.dona70778.neurotron;
import android.webkit.*;
import android.os.Bundle;
import java.net.*;
import java.io.*;
import org.json.JSONObject;

public class Main extends android.app.Activity {
 WebView w;
 public void onCreate(Bundle b){
  super.onCreate(b);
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
  private javax.crypto.SecretKey key() throws Exception{
   java.security.KeyStore store=java.security.KeyStore.getInstance("AndroidKeyStore");
   store.load(null);
   if(store.containsAlias("memoria"))return (javax.crypto.SecretKey)store.getKey("memoria",null);
   javax.crypto.KeyGenerator g=javax.crypto.KeyGenerator.getInstance("AES","AndroidKeyStore");
   g.init(new android.security.keystore.KeyGenParameterSpec.Builder("memoria",3)
    .setBlockModes("GCM").setEncryptionPaddings("NoPadding").build());
   return g.generateKey();
  }
  @JavascriptInterface public synchronized String archive(String data){
   try{
    android.content.SharedPreferences prefs=getSharedPreferences("archivio",0);
    javax.crypto.Cipher c=javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");
    if(data.length()==0){
     String saved=prefs.getString("note",null);
     if(saved==null)return "[]";
     byte[] bytes=android.util.Base64.decode(saved,2);
     c.init(2,key(),new javax.crypto.spec.GCMParameterSpec(128,bytes,0,12));
     return new String(c.doFinal(bytes,12,bytes.length-12),"UTF-8");
    }
    c.init(1,key());
    ByteArrayOutputStream out=new ByteArrayOutputStream();
    out.write(c.getIV());out.write(c.doFinal(data.getBytes("UTF-8")));
    if(prefs.edit().putString("note",android.util.Base64.encodeToString(out.toByteArray(),2)).commit())return data;
   }catch(Exception ignored){}
   return "errore";
  }
  @JavascriptInterface public void request(String raw){
   new Thread(()->{
    String result="";
    try{result=post(new JSONObject(raw));}catch(Exception ignored){}
    String js="receive("+JSONObject.quote(result)+")";
    w.post(()->{if(!isDestroyed())w.evaluateJavascript(js,null);});
   }).start();
  }
 }
 String post(JSONObject p)throws Exception{
  URL url=new URL(p.getString("url"));
  if(!url.getProtocol().equals("https"))return "";
  HttpURLConnection c=(HttpURLConnection)url.openConnection();
  try{
   c.setConnectTimeout(15000);c.setReadTimeout(90000);
   c.setInstanceFollowRedirects(false);
   c.setDoOutput(true);c.setRequestMethod("POST");
   c.setRequestProperty("Content-Type","application/json");
   if(!p.getString("key").isEmpty())c.setRequestProperty("Authorization","Bearer "+p.getString("key"));
   try(OutputStream o=c.getOutputStream()){o.write(p.getString("body").getBytes("UTF-8"));}
   if(c.getResponseCode()!=200)return "HTTP "+c.getResponseCode();
   try(BufferedReader r=new BufferedReader(new InputStreamReader(c.getInputStream(),"UTF-8"))){
    StringBuilder s=new StringBuilder();String l;
    while((l=r.readLine())!=null){s.append(l).append('\n');if(l.equals("data: [DONE]"))break;if(s.length()>4000000)return "";}
    return s.toString();
   }
  }finally{c.disconnect();}
 }
}

