package it.dona70778.neurotron;

import android.os.Bundle;
import android.speech.RecognitionListener;
import static android.os.Handler.advance;
import static android.speech.SpeechRecognizer.*;
import java.util.*;

class Main {
 boolean ttsBusy;
 int prompts,confirmations,tones;
 boolean voiceAvailable=true;
 List<String> sent=new ArrayList<>();
 String candidate="";
 Map<String,Object> preferences=new HashMap<>();
 int checkSelfPermission(String perm){return 0;}
 void requestPermissions(String[] p,int id){throw new AssertionError();}
 Main voicePrefs(){return this;}
 Main edit(){return this;}
 boolean commit(){return true;}
 Main putString(String k,String s){preferences.put(k,s);return this;}
 Main remove(String k){preferences.remove(k);return this;}
 Main putBoolean(String k,boolean v){preferences.put(k,v);return this;}
 String getString(String k,String def){return (String)preferences.getOrDefault(k,def);}
 boolean getBoolean(String k,boolean def){return (boolean)preferences.getOrDefault(k,def);}
 void event(String kind,String text){
  if(kind.equals("aliasCandidate"))candidate=text;
  if(Arrays.asList("dict","wakeCommand","wakeLocal").contains(kind))sent.add(kind+" "+text);
 }
 boolean wakePrompt(boolean test){
  if(!voiceAvailable)return false;
  if(test)confirmations++;else prompts++;ttsBusy=true;return true;
 }
 void wakeTone(){tones++;}
 void stopVoice(){ttsBusy=false;}
}

public class WakeFlow {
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
 }
}
