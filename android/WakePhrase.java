package it.dona70778.neurotron;
import java.util.regex.*;
import java.util.Locale;
final class WakePhrase {
 private static final Pattern WORD=Pattern.compile("^(?:ehi[ ,!]+)?neuro\\s*tr[oò]n(?=$|[\\s,.:;!?])([\\s,.:;!?]*)(.*)$",Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE);
 static String command(String input){
  if(input==null)return null;
  Matcher m=WORD.matcher(input.trim());
  return m.matches()?m.group(2).trim():null;
 }
 public static void main(String[] args){
  check("Neurotron","");
  check("Ehi Neuro Tron, che ore sono?","che ore sono?");
  check("NEUROTRON accendi la luce","accendi la luce");
  check("Neurotròn!","");
  check("parlo di Neurotron",null);
  check("neurotronico",null);
  check("neutron",null);
  check("oggi piove",null);
  System.out.println("Otto controlli parola di attivazione superati.");
 }
 static void check(String in,String expected){if(!java.util.Objects.equals(command(in),expected))throw new AssertionError(in);}
}
