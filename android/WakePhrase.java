package it.dona70778.neurotron;
import java.util.regex.*;
import java.util.List;
final class WakePhrase {
 private static final int FLAGS=Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE;
 private static final String SEP="[\\s\\p{Z},.:;!?…–—-]";
 // Il riconoscimento italiano offline dell'inventato «Neurotron» restituisce spesso «neuro» o «neutro».
 private static final Pattern WORD=Pattern.compile("^(?:(?:ehi|hey|ei|ciao)"+SEP+"+)?(?:n[eè]uro[\\s\\p{Z}-]*tr[oòó]n|n[eè]uro|n[eè]utro)(?=$|"+SEP+")"+SEP+"*(.*)$",FLAGS);
 // In background evita «neutro», parola di uso comune, e gli alias personali.
 private static final Pattern SESSION=Pattern.compile("^(?:(?:ehi|hey|ei|ciao)"+SEP+"+)?n[eè]uro(?:[\\s\\p{Z}-]*tr[oòó]n)?(?=$|"+SEP+")"+SEP+"*(.*)$",FLAGS);
 static String sessionCommand(String input){
  if(input==null)return null;
  Matcher m=SESSION.matcher(input.trim());
  return m.matches()?m.group(1).trim():null;
 }
 static String command(String input){
  if(input==null)return null;
  Matcher m=WORD.matcher(input.trim());
  return m.matches()?m.group(1).trim():null;
 }
 // Una seconda pronuncia viene accettata solo se scelta esplicitamente.
 static boolean validAlias(String alias){
  return alias!=null && alias.length()>=6 && alias.length()<=32 &&
   alias.matches("\\p{L}+(?: \\p{L}+){0,3}") && command(alias)==null;
 }
 static String find(List<String> words,String alias){
  if(words==null)return null;
  for(String word:words){String result=command(word);if(result!=null)return result;}
  if(validAlias(alias)){
   Pattern p=Pattern.compile("^"+Pattern.quote(alias).replace(" ","\\E"+SEP+"+\\Q")+"(?=$|"+SEP+")"+SEP+"*(.*)$",FLAGS);
   for(String word:words)if(word!=null){
    Matcher m=p.matcher(word.trim());
    if(m.matches())return m.group(1).trim();
   }
  }
  return null;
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
  check("Ehi, Neuro-Tron!","");
  check("Ciao Neurotron… che ora è?", "che ora è?");
  check("NEURO\u00a0TRON.","");
  check("Hey neurotron: ci sei?", "ci sei?");
  check("neu rotondo",null);
  check("neurotrasmettitore",null);
  check("Neurotron2",null);
  check("Neuro","");
  check("Neutro","");
  check("Neuro, che ora è?","che ora è?");
  check("Ehi, neutro! che ore sono?","che ore sono?");
  check("NEUTRO: accendi la luce","accendi la luce");
  check("neuro tronco","tronco");
  check("neuroni",null);
  check("neutroni",null);
  check(null,null);
  if(!"che ore sono".equals(find(java.util.Arrays.asList("rumore",null,"Neurotron che ore sono"),""))
    ||!"".equals(find(java.util.Arrays.asList("neuro"),""))
    ||!"che ore sono?".equals(find(java.util.Arrays.asList("neutro che ore sono?"),""))
    ||find(java.util.Arrays.asList("neutron"),"")!=null
    ||!"".equals(find(java.util.Arrays.asList("neutron"),"Neutron"))
    ||!"come stai".equals(find(java.util.Arrays.asList("Ehi, assistente! come stai"),"Ehi assistente"))
    ||find(java.util.Arrays.asList("ehi assistentevirtuale"),"Ehi assistente")!=null
    ||validAlias(".*")||validAlias("Ciao")||validAlias("Neurotron")||validAlias("che ore sono?")
    ||validAlias("neutro")||validAlias("neutro Che ore sono"))throw new AssertionError();
  System.out.println("Richiamo principale, alternative, pronuncia aggiuntiva e falsi positivi verificati.");
 }
 static void check(String in,String expected){if(!java.util.Objects.equals(command(in),expected))throw new AssertionError(in);}
}
