package mx.suvazu.flotante;

import java.util.*;
import java.util.regex.*;

final class ReplyLogic {
    private static final Pattern FIELD=Pattern.compile("\\{([\\p{L}\\p{N}_ -]{1,32})\\}");
    static ArrayList<String> fields(String text){
        LinkedHashSet<String> names=new LinkedHashSet<>();
        Matcher m=FIELD.matcher(text==null?"":text);
        while(m.find())names.add(m.group(1));
        return new ArrayList<>(names);
    }
    static String render(String template,Map<String,String> values){
        Matcher m=FIELD.matcher(template==null?"":template);StringBuffer out=new StringBuffer();
        while(m.find()){
            String value=values.get(m.group(1));
            if(value==null||value.trim().isEmpty())throw new IllegalArgumentException("Completa "+m.group(1));
            m.appendReplacement(out,Matcher.quoteReplacement(value));
        }
        m.appendTail(out);return out.toString();
    }
    static String phone(String raw){
        if(raw==null||!raw.matches("[+0-9() .-]*"))return "";
        String n=raw.replaceAll("[^0-9]","");
        return n.matches("[1-9][0-9]{6,14}")?n:"";
    }
    static String explicitInternationalPhone(String raw){return raw!=null&&raw.trim().startsWith("+")?phone(raw.trim()):"";}
    static String initials(String name){
        String[] parts=name.trim().split("\\s+");
        if(parts.length==0||parts[0].isEmpty())return "•";
        String a=parts[0].substring(0,parts[0].offsetByCodePoints(0,1));
        if(parts.length>1&&!parts[1].isEmpty())a+=parts[1].substring(0,parts[1].offsetByCodePoints(0,1));
        else if(parts[0].codePointCount(0,parts[0].length())>1)a=parts[0].substring(0,parts[0].offsetByCodePoints(0,2));
        return a.toUpperCase(Locale.ROOT);
    }
}
