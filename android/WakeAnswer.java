package it.dona70778.neurotron;

import java.math.BigDecimal;
import java.math.MathContext;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// In background non è disponibile il ponte della WebView. Nessun comando dinamico,
// dato personale o ripetizione del testo ricevuto sulla schermata di blocco.
final class WakeAnswer {
 static final String HELP="Posso dirti l’ora, la data o fare un calcolo. Per il resto, apri Neurotron.";
 private static final String NUMBER="([+-]?[0-9]{1,9}(?:[.,][0-9]{1,6})?)";
 private static final Pattern CALC=Pattern.compile("(?:(?:calcola|quanto (?:fa|fanno|è)) )?"+NUMBER+
   " *(più|piu|meno|per|diviso|diviso per|[+x×*/÷−-]) *"+NUMBER);
 static String clean(String input){
  return input.toLowerCase(Locale.ITALY).replaceAll("[\\p{Z}\\s]+"," ").trim()
    .replaceAll("^[,.:;!?… ]+|[,.:;!?… ]+$","");
 }
 static boolean stop(String text){
  return clean(text).matches("ferma (?:l['’]?)?ascolto|smetti di ascoltare|interrompi (?:l['’]?)?ascolto");
 }
 static String answer(String text,ZonedDateTime time){
  if(text.length()>128)return HELP;
  String q=clean(text).replaceFirst("^(?:mi dici|sai|dimmi|puoi dirmi) ","").replaceFirst(",? per favore$","");
  if(q.matches("(?:che ore sono|che ora [eè]|l['’]ora|ora|orario)(?: adesso| ora)?")){
   int hour=time.getHour(), minute=time.getMinute();
   String start=hour==0?"È mezzanotte":hour==1?"È l’una":"Sono le "+hour;
   return start+(minute==0?" in punto.":" e "+minute+".");
  }
  if(q.matches("(?:che (?:giorno|data) [eè]|data|che giorno abbiamo)(?: oggi)?"))
   return "Oggi è "+time.format(DateTimeFormatter.ofPattern("EEEE d MMMM uuuu",Locale.ITALY))+".";
  if(q.matches("ci sei|mi senti|mi ascolti"))return "Sì, ti ascolto.";
  Matcher m=CALC.matcher(q);
  if(!m.matches())return HELP;
  BigDecimal a=new BigDecimal(m.group(1).replace(',','.')), b=new BigDecimal(m.group(3).replace(',','.'));
  BigDecimal value;
  switch(m.group(2)){
   case "+":case "più":case "piu":value=a.add(b);break;
   case "-":case "−":case "meno":value=a.subtract(b);break;
   case "/":case "÷":case "diviso":case "diviso per":
    if(b.signum()==0)return "Non posso dividere per zero.";
    value=a.divide(b,MathContext.DECIMAL64);break;
   default:value=a.multiply(b);
  }
  return "Il risultato è "+value.stripTrailingZeros().toPlainString().replace('.',',')+".";
 }
}
