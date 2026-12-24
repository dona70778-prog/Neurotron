import com.ultron.phone.PilotRules;
class ProvaPilot {
 public static void main(String[] args) {
  PilotRules p=PilotRules.INSTANCE;
  if(!"Calcolatrice".equals(p.firstApp("Apri Calcolatrice e poi continua",java.util.Arrays.asList("Calcolatrice"))))throw new AssertionError("apri");
  if(!p.blocked("Banca")||!p.blocked("postepay"))throw new AssertionError("blocco");
  if(p.redact("codice 123456").contains("123456"))throw new AssertionError("codice");
  System.out.println("Regole Pilot verificate");
 }
}
