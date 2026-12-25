package it.dona70778.neurotron;

import android.content.Context;
import javax.net.ssl.*;
import java.security.cert.X509Certificate;
import java.security.cert.CertificateException;
import java.net.*;
import java.io.*;
import org.json.JSONObject;

final class Memory {
 static int visible;
 private final Context context;
 private String seen;
 Memory(Context context){this.context=context;}
 String archive(String data){
  synchronized(Memory.class){
   String current=storage("","note");
   if("errore".equals(current))return current;
   if(!data.isEmpty()&&!current.equals(seen)){seen=current;return "stale:"+current;}
   if(data.isEmpty())return seen=current;
   String result=storage(data,"note");
   if(result.equals(data))seen=result;
   return result;
  }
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
  String storage(String data,String name){synchronized(Memory.class){
   try{
    android.content.SharedPreferences prefs=context.getSharedPreferences("archivio",0);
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
  }
 String post(JSONObject p,String pairing,android.net.Network network)throws Exception{
  boolean wifi="wifi".equals(p.getString("url"));
  String[] fields=wifi?(pairing==null?storage("","wifi"):pairing).split("\\|"):null;
  if(wifi){
   if(fields.length!=3||!fields[0].matches("(10\\.|192\\.168\\.|172\\.(1[6-9]|2[0-9]|3[01])\\.)[0-9.]+")
      ||!fields[0].matches("(\\d{1,3}\\.){3}\\d{1,3}")||!fields[2].matches("[A-Za-z0-9_-]{24}"))return "";
   p.put("url","https://"+fields[0]+":18762/sync");p.put("key",fields[2]);
  }
  URL url=new URL(p.getString("url"));
  if(!url.getProtocol().equals("https")&&!url.toString().startsWith("http://127.0.0.1:18761/"))return "";
  HttpURLConnection c=(HttpURLConnection)(network==null?url.openConnection():network.openConnection(url));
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
   c.setConnectTimeout(wifi?4000:15000);c.setReadTimeout(wifi?6000:(url.toString().equals("https://openrouter.ai/api/v1/chat/completions")||url.toString().equals("https://integrate.api.nvidia.com/v1/chat/completions"))?45000:360000);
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
