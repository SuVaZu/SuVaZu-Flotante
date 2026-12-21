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
    // New notes activate as soon as text is entered; existing notes can be toggled independently.
    static boolean activeAfterEdit(boolean active,String before,String after,boolean explicitActivate){
        return hasText(after) && (active || explicitActivate || !hasText(before));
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
