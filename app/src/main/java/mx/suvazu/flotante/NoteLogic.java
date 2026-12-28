package mx.suvazu.flotante;

/** Note text and active-index helpers independent of Android. */
final class NoteLogic {
    private NoteLogic() {}
    static boolean hasText(String text){return text!=null && !text.trim().isEmpty();}
    static String append(String original,String addition){
        if(original==null || original.isEmpty())return addition;
        if(addition==null || addition.isEmpty())return original;
        return original+(original.endsWith("\n")?"":"\n")+addition;
    }
    static int afterDelete(int active,int removed){
        return active==removed?-1:active>removed?active-1:active;
    }
    // Saving never activates a note. An already active note remains active while nonempty.
    static boolean hasContent(String title,String text){return hasText(title)||hasText(text);}
    static boolean activeAfterEdit(boolean active,String title,String text){return active&&hasContent(title,text);}
    static String displayTitle(String title,String text){
        if(hasText(title))return title.trim();
        if(!hasText(text))return "Sin título";
        String first=text.trim().split("\\R",2)[0].trim();
        return first.isEmpty()?"Sin título":first;
    }
    static boolean matches(String title,String text,String query){
        String q=normalize(query).trim();
        return q.isEmpty()||normalize(title).contains(q)||normalize(text).contains(q);
    }
    private static String normalize(String value){
        return java.text.Normalizer.normalize(value==null?"":value,java.text.Normalizer.Form.NFD)
            .replaceAll("\\p{M}+","").toLowerCase(java.util.Locale.ROOT);
    }
    static int clampFont(int value){return Math.max(14,Math.min(30,value));}
    static String legacy(String title,String amount,String[] items,String draft){
        String out=hasText(title)?title:"";
        for(String item:items)if(hasText(item))out=append(out,item);
        if(hasText(draft))out=append(out,draft);
        if(hasText(amount))out=append(out,"Cobrar: $"+amount);
        return out;
    }
}
