import com.ultron.phone.PilotRules;
class ProvaPilot {
 public static void main(String[] args) {
  PilotRules p=PilotRules.INSTANCE;
  com.ultron.phone.PilotSession session=new com.ultron.phone.PilotSession();
  if(session.valid("a",0))throw new AssertionError("senza consenso");
  session.allow("a",100);
  if(!session.valid("a",600099)||session.valid("b",101)||session.valid("a",600100))throw new AssertionError("ambito e scadenza");
  session.allow("b",600200);
  session.clear();
  if(session.valid("b",600201))throw new AssertionError("revoca");
  if(!p.enterIsSafe("Cerca","")||p.enterIsSafe("Scrivi","")||!p.risky("Autorizza","",true)||p.risky("7","",true))throw new AssertionError("controlli");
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
