package mx.suvazu.flotante;

import android.content.SharedPreferences;
import org.json.*;
import java.util.ArrayList;

final class NotesStore {
    static final class Note { String text=""; boolean active; }
    final ArrayList<Note> notes=new ArrayList<>();
    int index,fontSize;
    private final SharedPreferences prefs;

    NotesStore(SharedPreferences p) {
        prefs=p;
        boolean legacy=false,migrated=false;
        int previousActive=p.getInt("activeNoteIndex",-1);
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
                if(!j.has("active"))migrated=true;
                n.active=NoteLogic.hasText(n.text) && j.optBoolean("active",i==previousActive);
                notes.add(n);
            }
        } catch(JSONException ignored){}
        if(notes.isEmpty())notes.add(new Note());
        index=Math.max(0,Math.min(notes.size()-1,p.getInt("quickNoteIndex",0)));
        if(legacy && !p.contains("activeNoteIndex") && NoteLogic.hasText(get().text))get().active=true;
        fontSize=NoteLogic.clampFont(p.getInt("noteFontSize",18));
        if(migrated||legacy)save();
    }
    Note get(){return notes.get(index);}
    Note activeAt(int position){
        if(position<0||position>=notes.size())return null;
        Note n=notes.get(position);
        return n.active&&NoteLogic.hasText(n.text)?n:null;
    }
    ArrayList<Integer> activeIndices(){
        ArrayList<Integer> indices=new ArrayList<>();
        for(int i=0;i<notes.size();i++)if(activeAt(i)!=null)indices.add(i);
        return indices;
    }
    void next(int step){index=Math.max(0,Math.min(notes.size()-1,index+step));save();}
    void add(){notes.add(new Note());index=notes.size()-1;save();}
    void delete(){
        notes.remove(index);
        if(notes.isEmpty())notes.add(new Note());index=Math.min(index,notes.size()-1);save();
    }
    void update(Note note,String text,boolean activate){
        if(!notes.contains(note))return;
        note.active=NoteLogic.activeAfterEdit(note.active,note.text,text,activate);
        note.text=text;save();
    }
    void toggleActive(){
        if(!NoteLogic.hasText(get().text))return;
        get().active=!get().active;save();
    }
    void finalizeNote(int position){if(position>=0&&position<notes.size()){notes.get(position).active=false;save();}}
    void font(int delta){fontSize=NoteLogic.clampFont(fontSize+delta);save();}
    void save(){
        try {
            JSONArray all=new JSONArray();
            for(Note n:notes)all.put(new JSONObject().put("text",n.text).put("active",n.active));
            prefs.edit().putString("quickNotes",all.toString()).putInt("quickNoteIndex",index)
                .remove("activeNoteIndex").putInt("noteFontSize",fontSize).apply();
        }catch(JSONException ignored){}
    }
}
