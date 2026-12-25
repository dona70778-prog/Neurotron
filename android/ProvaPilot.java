import com.ultron.phone.PilotRules;
class ProvaPilot {
 public static void main(String[] args) {
  PilotRules p=PilotRules.INSTANCE;
  for(String phrase:new String[]{"Puoi aprire la Calcolatrice?", "Aprimi l’app Calcolatrice, per favore!", "Per favore, avvia la Calcolatrice", "Avviami Calcolatrice"}){
   if(!"Calcolatrice".equals(p.firstApp(phrase,java.util.Arrays.asList("Calcolatrice")))||!p.justOpen(phrase,"Calcolatrice"))throw new AssertionError(phrase);
  }
  kotlin.Pair<String,String> a=new kotlin.Pair<>("Calcolatrice","calc.a"), b=new kotlin.Pair<>("Calcolatrice","calc.b");
  if(p.exactPackage("Calcolatrice",java.util.Arrays.asList(a,b))!=null||p.exactPackage("Calc",java.util.Arrays.asList(a))!=null)throw new AssertionError("nome ambiguo");
  if(!"calc.a".equals(p.exactPackage("calcolatrice",java.util.Arrays.asList(a,a))))throw new AssertionError("pacchetto esatto");
  if(p.firstApp("Non aprire la Calcolatrice",java.util.Arrays.asList("Calcolatrice"))!=null)throw new AssertionError("negazione");
  if(!"Calcolatrice".equals(p.firstApp("Apri Calcolatrice e poi continua",java.util.Arrays.asList("Calcolatrice"))))throw new AssertionError("apri");
  if(!p.justOpen("Per favore apri la Calcolatrice!","Calcolatrice")||p.justOpen("Apri Calcolatrice e poi continua","Calcolatrice"))throw new AssertionError("solo apertura");
  if(!p.risky("Elimina","",false)||p.parse("click #3")==null)throw new AssertionError("azioni");
  if(!p.blocked("Banca")||!p.blocked("postepay"))throw new AssertionError("blocco");
  if(p.redact("codice 123456").contains("123456"))throw new AssertionError("codice");
  if(!"Calcolatrice".equals(p.firstApp("Per favore apri la Calcolatrice!",java.util.Arrays.asList("Calcolatrice"))))throw new AssertionError("articolo");
  if(!p.listed("#1 pulsante \"Avanti\"").equals("pulsante \"Avanti\""))throw new AssertionError("etichetta italiana");
  System.out.println("Regole Pilot verificate");
 }
}
