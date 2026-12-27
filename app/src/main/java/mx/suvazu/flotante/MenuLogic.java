package mx.suvazu.flotante;
import java.util.*;
/** Stable tool IDs keep preferences valid when tools are added. */
public final class MenuLogic {
    public static final String[] IDS={"chrono","timer","calc","notes","lamp","reminders","capture","history","settings"};
    public static final String[] LABELS={"Cronómetro","Temporizador","Calculadora","Notas","Lámpara","Recordatorios","Captura y video","Historial WA/WB","Ajustes"};
    public static final String[] SYMBOLS={"◴","⌛","▦","▤","☀","♧","▧","▣","⚙"};
    public static List<String> order(String saved){
        LinkedHashSet<String> result=new LinkedHashSet<>();List<String> valid=Arrays.asList(IDS);
        if(saved!=null)for(String id:saved.split(","))if(valid.contains(id))result.add(id);
        result.addAll(valid);return new ArrayList<>(result);
    }
    public static Set<String> hidden(String saved){
        Set<String> result=new HashSet<>();if(saved!=null)for(String id:saved.split(","))if(Arrays.asList(IDS).contains(id)&&!"settings".equals(id))result.add(id);return result;
    }
    public static List<String> move(List<String> source,String from,String to){
        List<String> result=new ArrayList<>(source);int start=result.indexOf(from),end=result.indexOf(to);
        if(start>=0&&end>=0&&start!=end){result.remove(start);result.add(end,from);}return result;
    }
    public static int index(String id){return Arrays.asList(IDS).indexOf(id);}
    private MenuLogic(){}
}
