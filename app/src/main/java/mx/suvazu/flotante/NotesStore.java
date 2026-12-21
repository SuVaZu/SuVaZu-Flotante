package mx.suvazu.flotante;

import android.content.SharedPreferences;
import org.json.*;
import java.util.ArrayList;

final class NotesStore {
    static final class Note { String text=""; }
    final ArrayList<Note> notes=new ArrayList<>();
    int index,activeIndex=-1,fontSize;
    private final SharedPreferences prefs;

    NotesStore(SharedPreferences p) {
        prefs=p;
        boolean legacy=false;
        try {
            JSONArray all=new JSONArray(p.getString("quickNotes","[]"));
            for(int i=0;i<all.length();i++) {
                JSONObject j=all.getJSONObject(i); Note n=new Note();
                if(j.has("text")) n.text=j.optString("text","");
                else {
                    legacy=true;
                    JSONArray items=j.optJSONArray("items");
                    String[] lines=new String[items==null?0:items.length()];
                    for(int k=0;k<lines.length;k++){
                        JSONObject item=items.getJSONObject(k);
                        lines[k]=(item.optBoolean("done")?"✓ ":"")+item.optString("text","");
                    }
                    n.text=NoteLogic.legacy(j.optString("title"),j.optString("amount"),lines,j.optString("draft"));
                }
                notes.add(n);
            }
        } catch(JSONException ignored){}
        if(notes.isEmpty())notes.add(new Note());
        index=Math.max(0,Math.min(notes.size()-1,p.getInt("quickNoteIndex",0)));
        activeIndex=p.getInt("activeNoteIndex",legacy?index:-1);
        if(activeIndex<0 || activeIndex>=notes.size() || !NoteLogic.hasText(notes.get(activeIndex).text))activeIndex=-1;
        fontSize=NoteLogic.clampFont(p.getInt("noteFontSize",18));
        if(legacy) save();
    }
    Note get(){return notes.get(index);}
    Note active(){return activeIndex>=0 && activeIndex<notes.size() && NoteLogic.hasText(notes.get(activeIndex).text)?notes.get(activeIndex):null;}
    void next(int step){index=Math.max(0,Math.min(notes.size()-1,index+step));save();}
    void add(){notes.add(new Note());index=notes.size()-1;save();}
    void delete(){
        activeIndex=NoteLogic.afterDelete(activeIndex,index);notes.remove(index);
        if(notes.isEmpty())notes.add(new Note());index=Math.min(index,notes.size()-1);save();
    }
    void update(Note note,String text,boolean activate){
        boolean wasBlank=!NoteLogic.hasText(note.text);
        note.text=text;
        int i=notes.indexOf(note);
        if(!NoteLogic.hasText(text) && i==activeIndex)activeIndex=-1;
        else if(NoteLogic.hasText(text) && i>=0 && (activate || (wasBlank && activeIndex<0)))activeIndex=i;
        save();
    }
    void toggleActive(){
        if(!NoteLogic.hasText(get().text))return;
        activeIndex=activeIndex==index?-1:index;save();
    }
    void font(int delta){fontSize=NoteLogic.clampFont(fontSize+delta);save();}
    void save(){
        try {
            JSONArray all=new JSONArray();
            for(Note n:notes)all.put(new JSONObject().put("text",n.text));
            prefs.edit().putString("quickNotes",all.toString()).putInt("quickNoteIndex",index)
                .putInt("activeNoteIndex",activeIndex).putInt("noteFontSize",fontSize).apply();
        }catch(JSONException ignored){}
    }
}
