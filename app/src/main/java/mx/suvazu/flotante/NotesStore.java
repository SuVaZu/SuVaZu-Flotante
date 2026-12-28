package mx.suvazu.flotante;

import android.content.SharedPreferences;
import org.json.*;
import java.util.ArrayList;

final class NotesStore {
    static final class Note {
        String title="",text=""; boolean active; long modified;
        String label(){return NoteLogic.displayTitle(title,text);}
        boolean hasContent(){return NoteLogic.hasContent(title,text);}
        String date(){return modified<=0?"":new java.text.SimpleDateFormat("dd/MM/yyyy · HH:mm",java.util.Locale.getDefault()).format(new java.util.Date(modified));}
        String copyText(){return NoteLogic.hasText(title)?NoteLogic.append(title,text):text;}
    }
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
                n.title=j.optString("noteTitle","");
                n.modified=j.optLong("modified",0);
                if(!j.has("active")||!j.has("noteTitle")||!j.has("modified"))migrated=true;
                n.active=n.hasContent() && j.optBoolean("active",i==previousActive);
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
        return n.active&&n.hasContent()?n:null;
    }
    ArrayList<Integer> activeIndices(){
        ArrayList<Integer> indices=new ArrayList<>();
        for(int i=0;i<notes.size();i++)if(activeAt(i)!=null)indices.add(i);
        return indices;
    }
    void next(int step){index=Math.max(0,Math.min(notes.size()-1,index+step));save();}
    void add(){
        // Reuse an abandoned empty draft instead of accumulating blank notes.
        for(int i=0;i<notes.size();i++)if(!notes.get(i).hasContent()){index=i;save();return;}
        notes.add(new Note());index=notes.size()-1;save();
    }
    Note addSaved(String text){add();Note note=get();update(note,text);return note;}
    java.util.List<Note> search(String query){
        java.util.ArrayList<Note> matches=new java.util.ArrayList<>();
        for(int i=notes.size()-1;i>=0;i--){
            Note n=notes.get(i);if(n.hasContent()&&NoteLogic.matches(n.title,n.text,query))matches.add(n);
        }
        matches.sort((a,b)->Long.compare(b.modified,a.modified));return matches;
    }
    void delete(){
        notes.remove(index);
        if(notes.isEmpty())notes.add(new Note());index=Math.min(index,notes.size()-1);save();
    }
    void update(Note note,String text){
        if(!notes.contains(note)||note.text.equals(text))return;
        note.text=text;note.active=NoteLogic.activeAfterEdit(note.active,note.title,note.text);
        note.modified=System.currentTimeMillis();save();
    }
    void rename(Note note,String title){
        if(!notes.contains(note)||note.title.equals(title))return;
        note.title=title;note.active=NoteLogic.activeAfterEdit(note.active,note.title,note.text);
        note.modified=System.currentTimeMillis();save();
    }
    void toggleActive(Note note){
        if(!notes.contains(note)||!note.hasContent())return;
        note.active=!note.active;save();
    }
    void finalizeNote(int position){if(position>=0&&position<notes.size()){notes.get(position).active=false;save();}}
    void font(int delta){fontSize=NoteLogic.clampFont(fontSize+delta);save();}
    void save(){
        try {
            JSONArray all=new JSONArray();
            for(Note n:notes)all.put(new JSONObject().put("text",n.text).put("active",n.active).put("noteTitle",n.title).put("modified",n.modified));
            prefs.edit().putString("quickNotes",all.toString()).putInt("quickNoteIndex",index)
                .remove("activeNoteIndex").putInt("noteFontSize",fontSize).apply();
        }catch(JSONException ignored){}
    }
}
