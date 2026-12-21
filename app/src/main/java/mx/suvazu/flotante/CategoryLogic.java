package mx.suvazu.flotante;

import java.util.*;

/** Category rules shared by storage and UI; no Android dependencies. */
final class CategoryLogic {
    static final String GENERAL="General";
    private CategoryLogic(){}
    static boolean same(String a,String b){return a!=null&&b!=null&&a.trim().equalsIgnoreCase(b.trim());}
    static String normalize(String raw){
        String name=raw==null?"":raw.trim();
        return name.isEmpty()||name.equals("*")||same(name,GENERAL)?GENERAL:name;
    }
    static String requireName(String raw){
        String name=raw==null?"":raw.trim();
        if(name.isEmpty())throw new IllegalArgumentException("Escribe un nombre");
        if(name.equals("*"))throw new IllegalArgumentException("Elige otro nombre");
        return normalize(name);
    }
    static ArrayList<String> known(Collection<String> stored,Collection<String> entries){
        TreeSet<String> set=new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        set.add(GENERAL);
        for(String n:stored)set.add(normalize(n));
        for(String n:entries)set.add(normalize(n));
        set.remove(GENERAL);
        ArrayList<String> out=new ArrayList<>();out.add(GENERAL);out.addAll(set);return out;
    }
    static String find(Collection<String> categories,String name){
        for(String c:categories)if(same(c,name))return c;
        return null;
    }
    static String createName(Collection<String> categories,String input){
        String name=requireName(input);
        if(find(categories,name)!=null)throw new IllegalArgumentException("La categoría ya existe");
        return name;
    }
    static String renameName(Collection<String> categories,String source,String input){
        if(same(source,GENERAL))throw new IllegalArgumentException("General es la categoría predeterminada");
        String current=find(categories,source);
        if(current==null)throw new IllegalArgumentException("La categoría ya no existe");
        String name=requireName(input);
        if(!same(current,name)&&find(categories,name)!=null)throw new IllegalArgumentException("La categoría ya existe");
        return name;
    }
    static String afterRename(String category,String oldName,String newName){return same(category,oldName)?newName:category;}
    // null marks an entry selected for permanent deletion, not an unrelated response.
    static String afterDelete(String category,String removed,boolean deleteResponses){
        if(same(removed,GENERAL))throw new IllegalArgumentException("General no se puede eliminar");
        return same(category,removed)?(deleteResponses?null:GENERAL):category;
    }
}
