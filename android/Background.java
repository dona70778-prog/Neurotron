package it.dona70778.neurotron;

import android.app.job.*;
import android.content.*;
import android.net.*;
import android.os.Build;
import org.json.*;

public final class Background extends JobService {
 private static final int ID=404;
 private volatile JobParameters running;

 static boolean enabled(Context c){
  return c.getSystemService(JobScheduler.class).getPendingJob(ID)!=null;
 }

 static boolean configure(Context c,boolean on){
  try{
   JobScheduler scheduler=c.getSystemService(JobScheduler.class);
   if(!on){
    scheduler.cancel(ID);
    c.getSharedPreferences("archivio",0).edit().remove("ultimo").apply();
    return true;
   }
   if(!new Memory(c).storage("","wifi").contains("|"))return false;
   JobInfo.Builder b=new JobInfo.Builder(ID,new ComponentName(c,Background.class))
     .setPersisted(true).setPeriodic(15*60*1000L);
   if(Build.VERSION.SDK_INT>=28)b.setRequiredNetwork(new NetworkRequest.Builder()
     .addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build());
   else b.setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY);
   return scheduler.schedule(b.build())==JobScheduler.RESULT_SUCCESS;
  }catch(RuntimeException e){return false;}
 }

 @Override public boolean onStartJob(JobParameters job){
  running=job;
  new Thread(()->{
   try{exchange(job);}catch(Exception ignored){/* Al prossimo ciclo, senza registrare i dati. */}
   finally{
    new android.os.Handler(getMainLooper()).post(()->{
     if(running==job){running=null;jobFinished(job,false);}
    });
   }
  },"SecondBrain").start();
  return true;
 }

 @Override public boolean onStopJob(JobParameters job){
  if(running==job)running=null;
  return false;
 }

 private void exchange(JobParameters job)throws Exception{
  ConnectivityManager cm=getSystemService(ConnectivityManager.class);
  Network network=Build.VERSION.SDK_INT>=28?job.getNetwork():cm.getActiveNetwork();
  NetworkCapabilities caps=cm.getNetworkCapabilities(network);
  if(caps==null||!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI))return;
  Memory m=new Memory(this);
  String pair,notes;
  synchronized(Memory.class){
   if(Memory.visible!=0||running!=job)return;
   pair=m.storage("","wifi");
   notes=m.storage("","note");
  }
  if(!pair.contains("|")||running!=job)return;
  JSONObject body=new JSONObject().put("records",new JSONArray(notes));
  String raw=m.post(new JSONObject().put("url","wifi").put("body",body.toString()),pair,network);
  JSONArray result=new JSONObject(raw).getJSONArray("records");
  if(result.length()>5000)return;
  int active=0;
  for(int i=0;i<result.length();i++){
   JSONObject n=result.getJSONObject(i);
   n.getLong("date");
   if(n.getString("id").isEmpty())return;
   if(!n.optBoolean("deleted")&&(n.getString("text").length()>1500||++active>500))return;
  }
  synchronized(Memory.class){
   if(running!=job||Memory.visible!=0||!enabled(this)||!pair.equals(m.storage("","wifi"))
       ||!notes.equals(m.storage("","note")))return;
   String next=result.toString();
   if(next.equals(notes)||next.equals(m.storage(next,"note")))
    getSharedPreferences("archivio",0).edit().putLong("ultimo",System.currentTimeMillis()).apply();
  }
 }
}
