package it.dona70778.neurotron;

import android.os.Bundle;
import android.content.Context;
import android.content.SharedPreferences;
import java.time.ZonedDateTime;
import android.speech.RecognitionListener;
import static android.os.Handler.advance;
import static android.speech.SpeechRecognizer.*;
import java.util.*;

class Main extends Context implements LocalSpeech.Host, SharedPreferences, SharedPreferences.Editor {
 boolean ttsBusy;
 int prompts,confirmations,tones;
 boolean voiceAvailable=true;
 List<String> sent=new ArrayList<>();
 String candidate="";
 Map<String,Object> preferences=new HashMap<>();
 int ended,questions,permission;
 public Context context(){return this;}
 public boolean speaking(){return ttsBusy;}
 public void requestMic(){throw new AssertionError();}
 public int checkSelfPermission(String p){return permission;}
 public void ended(String s){ended++;}
 public void questionReady(){questions++;}
 public Main voicePrefs(){return this;}
 public Main edit(){return this;}
 public boolean commit(){return true;}
 public Main putString(String k,String s){preferences.put(k,s);return this;}
 public Main remove(String k){preferences.remove(k);return this;}
 public Main putBoolean(String k,boolean v){preferences.put(k,v);return this;}
 public String getString(String k,String def){return (String)preferences.getOrDefault(k,def);}
 public boolean getBoolean(String k,boolean def){return (boolean)preferences.getOrDefault(k,def);}
 public void event(String kind,String text){
  if(kind.equals("aliasCandidate"))candidate=text;
  if(Arrays.asList("dict","wakeCommand","wakeLocal","sessionQuestion").contains(kind))sent.add(kind+" "+text);
 }
 public boolean wakePrompt(boolean test){
  if(!voiceAvailable)return false;
  if(test)confirmations++;else prompts++;ttsBusy=true;return true;
 }
 public void wakeTone(){tones++;}
 public void stopVoice(){ttsBusy=false;}
}

public class WakeFlow {
 static void background(){
  Main host=new Main();
  host.preferences.put("wake_alias","Assistente");
  host.preferences.put("wake_on_open",true);
  LocalSpeech service=new LocalSpeech(host);
  service.startSession(android.os.SystemClock.elapsedRealtime()+900000);ready();
  assert !intent.get("names").toString().contains("Assistente");
  for(String wrong:new String[]{"Assistente","Neutro","neurotrasmettitore","prenoto il neurologo"}){
   listener.onResults(new Bundle(wrong,"Neuro"));ready();
  }
  listener.onPartialResults(new Bundle("Neuro, che ore sono?"));
  advance(900);listener.onError(ERROR_NO_MATCH);ready();
  assert host.sent.isEmpty()&&host.prompts==0;
  for(int n=0;n<50;n++){advance(5700);listener.onError(ERROR_SPEECH_TIMEOUT);ready();}
  assert service.armed();
  listener.onResults(new Bundle("Ehi Neuro!"));advance(300);
  assert host.prompts==1&&host.ttsBusy&&listener==null;
  host.stopVoice();service.afterPrompt();ready();assert host.questions==1;
  listener.onResults(new Bundle("Che ore sono?"));
  assert host.sent.remove(0).equals("sessionQuestion Che ore sono?");
  service.resume();ready();listener.onResults(new Bundle("Neuro, che giorno è?"));
  assert host.sent.remove(0).equals("sessionQuestion che giorno è?");
  service.resume();ready();
  RecognitionListener stale=listener;
  service.stop("Stop");service.stop("Stop");
  stale.onResults(new Bundle("Neuro leggi la chat"));advance(5000);
  assert listener==null&&host.ended==1&&host.sent.isEmpty()&&host.preferences.size()==2;
  service=new LocalSpeech(host);service.startSession(android.os.SystemClock.elapsedRealtime()+1000);
  ready();listener.onResults(new Bundle("Neuro"));advance(600);
  assert !host.ttsBusy&&!service.armed()&&listener==null&&host.ended==2;
  service=new LocalSpeech(host);service.startSession(android.os.SystemClock.elapsedRealtime()+60000);
  ready();host.permission=-1;advance(1200);listener.onError(ERROR_SPEECH_TIMEOUT);advance(600);
  assert !service.armed()&&listener==null&&host.ended==3;
  host.permission=0;
  service=new LocalSpeech(host);service.startSession(android.os.SystemClock.elapsedRealtime()+60000);
  ready();for(int i=1;i<=4;i++){listener.onError(ERROR_NO_MATCH);advance(i*1500L+50);}
  assert !service.armed()&&listener==null&&host.ended==4;
  ZonedDateTime time=ZonedDateTime.parse("2026-12-25T18:37:00+01:00");
  assert WakeAnswer.answer("Che ore sono?",time).equals("Sono le 18 e 37.");
  assert WakeAnswer.answer("Che giorno è oggi?",time).contains("25 dicembre 2026");
  assert WakeAnswer.answer("Calcola 12 più 30",time).equals("Il risultato è 42.");
  assert WakeAnswer.answer("quanto fa 5 per 2,5?",time).equals("Il risultato è 12,5.");
  assert WakeAnswer.answer("3 diviso 0",time).contains("zero");
  for(String t:new String[]{"Apri la banca","Pilot","ricorda: casa","leggi le note","ora e apri il browser","1 + 1 e poi apri"})
   assert WakeAnswer.answer(t,time).equals(WakeAnswer.HELP);
  assert WakeAnswer.stop("Smetti di ascoltare.")&&WakeAnswer.stop("Ferma l’ascolto")&&!WakeAnswer.stop("non smettere");
  System.out.println("Sessione locale simulata, scadenza, revoca, errori, esclusioni e risposte verificate.");
 }
 static void ready(){
  advance(500);
  assert listener!=null;
  listener.onReadyForSpeech(new Bundle());
 }
 public static void main(String[] args){
  Main app=new Main();
  LocalSpeech mic=new LocalSpeech(app);
  app.preferences.put("wake_alias","neutro Che ore sono");
  mic.foreground(true);mic.initialize("groq");advance(1000);
  assert !app.preferences.containsKey("wake_alias");
  assert starts==0;
  mic.enable("groq");ready();
  assert "it-IT".equals(intent.get("lang"))&&Boolean.TRUE.equals(intent.get("offline"));
  assert Boolean.TRUE.equals(intent.get("partials"))&&intent.get("names").toString().contains("Neurotron");
  RecognitionListener old=listener;
  old.onResults(new Bundle("Neurotron"));
  assert !app.ttsBusy&&listener==null;
  advance(260);
  assert app.prompts==1&&app.ttsBusy&&listener==null;
  advance(800);assert listener==null;
  app.stopVoice();mic.afterPrompt();ready();
  old.onResults(new Bundle("Neurotron comando tardivo"));
  assert app.sent.isEmpty();
  listener.onResults(new Bundle("che ora è"));
  assert app.sent.remove(0).equals("wakeCommand che ora è");
  mic.resume();ready();
  listener.onResults(new Bundle("Neutro, che ore sono?"));
  assert app.sent.remove(0).equals("wakeCommand che ore sono?");
  mic.resume();ready();
  listener.onResults(new Bundle("Ehi Neuro Tron, che giorno è"));
  assert app.sent.remove(0).equals("wakeCommand che giorno è");
  mic.resume();ready();
  listener.onPartialResults(new Bundle("Neurotron domanda provvisoria"));
  listener.onResults(new Bundle("neurologia"));
  assert app.prompts==1&&app.sent.isEmpty();
  ready();
  listener.onPartialResults(new Bundle("Neurotron domanda provvisoria"));
  listener.onError(ERROR_NO_MATCH);
  advance(260);
  assert app.prompts==2&&app.sent.isEmpty();
  app.stopVoice();mic.afterPrompt();ready();
  listener.onResults(new Bundle("Solo locale"));
  assert app.sent.remove(0).equals("wakeLocal Solo locale");
  mic.resume();ready();
  mic.saveAlias("Ehi assistente");ready();
  listener.onResults(new Bundle("Ehi assistente, prova"));
  assert app.sent.remove(0).equals("wakeLocal prova");
  mic.resume();ready();
  listener.onResults(new Bundle("altro","Neurotron altro"));
  assert app.sent.remove(0).equals("wakeLocal altro");
  mic.resume();ready();
  listener.onPartialResults(new Bundle("Neurotron"));
  listener.onEndOfSpeech();advance(6300);
  assert app.prompts==3&&app.sent.isEmpty();
  mic.foreground(false);advance(6000);assert !mic.armed()&&!app.ttsBusy&&listener==null;
  mic.foreground(true);advance(1000);assert listener!=null;
  mic.initialize("local");advance(2000);assert listener==null;
  mic.enable("local");ready();
  listener.onBeginningOfSpeech();
  listener.onEndOfSpeech();advance(1000);listener.onEndOfSpeech();advance(3000);
  assert listener!=null;
  listener.onResults(new Bundle("Neurotron che ore sono"));
  assert app.sent.remove(0).equals("wakeLocal che ore sono");
  mic.resume();ready();
  listener.onPartialResults(new Bundle("Neurotron"));
  advance(1300);listener.onPartialResults(new Bundle("Neurotron che ore"));
  advance(1200);assert flushes==0;
  advance(1200);assert flushes==1&&app.sent.isEmpty();
  listener.onResults(new Bundle("Neurotron che ore sono?"));
  assert app.sent.remove(0).equals("wakeLocal che ore sono?");
  mic.resume();ready();
  listener.onPartialResults(new Bundle("Neurotron"));
  mic.foreground(false);advance(4000);assert listener==null&&flushes==1&&!app.ttsBusy;
  mic.foreground(true);advance(1100);assert listener!=null;
  ready();
  listener.onResults(new Bundle("Neurotron"));
  advance(4200);assert listener!=null&&!app.ttsBusy;
  listener.onResults(new Bundle("Neurotron"));
  mic.disable();advance(500);assert listener==null&&!app.ttsBusy;
  mic.disable();advance(2000);assert listener==null;
  mic.diagnosticStart();ready();
  listener.onResults(new Bundle("Neurotron che ore sono"));
  assert app.sent.isEmpty()&&!mic.armed();
  advance(300);assert app.confirmations==1&&listener==null;
  // Riattivazione prima che il sintetizzatore concluda la conferma del test.
  mic.enable("local");ready();assert !app.ttsBusy;
  listener.onResults(new Bundle("Neurotron, che ore sono?"));
  assert app.sent.remove(0).equals("wakeLocal che ore sono?");
  mic.resume();ready();
  app.voiceAvailable=false;
  listener.onResults(new Bundle("Neurotron"));
  advance(460);assert app.tones==1&&listener==null&&!app.ttsBusy;
  ready();listener.onResults(new Bundle("Che ore sono?"));
  assert app.sent.remove(0).equals("wakeLocal Che ore sono?");
  mic.resume();ready();
  app.voiceAvailable=true;
  listener.onResults(new Bundle("Neurotron"));
  advance(280);assert app.ttsBusy;
  app.stopVoice();mic.afterPrompt();ready();
  listener.onResults(new Bundle("Che ore sono?"));
  assert app.sent.remove(0).equals("wakeLocal Che ore sono?");
  mic.resume();ready();
  assert mic.armed()&&!app.ttsBusy;
  mic.diagnosticStart();ready();
  listener.onResults(new Bundle("Prova nome."));
  assert !mic.armed()&&app.sent.isEmpty()&&app.candidate.equals("Prova nome");
  assert !app.ttsBusy&&app.confirmations==1;
  assert app.preferences.get("wake_alias").equals("Ehi assistente");
  mic.foreground(false);mic.foreground(true);
  assert app.candidate.isEmpty();
  mic.enable("local");ready();
  for(int n=0;n<45;n++){listener.onError(ERROR_SPEECH_TIMEOUT);advance(400);}
  assert listener==null&&!mic.armed();
  mic.enable("local");advance(65000);
  assert listener==null&&!mic.armed();
  mic.enable("local");ready();
  for(int n=0;n<30&&listener!=null;n++){
   listener.onBeginningOfSpeech();advance(21000);
  }
  assert listener==null&&!mic.armed()&&app.sent.isEmpty();
  System.out.println("Ciclo di ascolto simulato superato. Conferma vocale, ritardi, limiti, consenso e isolamento verificati.");
  background();
 }
}
