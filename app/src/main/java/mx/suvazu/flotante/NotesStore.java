package mx.suvazu.flotante;

import android.content.SharedPreferences;
import org.json.*;
import java.util.ArrayList;

final class NotesStore {
    static final class Item {
        String text; boolean done;
        Item(String text,boolean done){this.text=text;this.done=done;}
    }
    static final class Note {
        String amount="", title="", draft="";
        ArrayList<Item> items=new ArrayList<>();
    }
    final ArrayList<Note> notes=new ArrayList<>();
    int index;
    private final SharedPreferences prefs;
    NotesStore(SharedPreferences p) {
        prefs=p;
        try {
            JSONArray all=new JSONArray(p.getString("quickNotes","[]"));
            for(int i=0;i<all.length();i++) {
                JSONObject j=all.getJSONObject(i); Note n=new Note();
                n.amount=j.optString("amount"); n.title=j.optString("title"); n.draft=j.optString("draft");
                JSONArray items=j.optJSONArray("items");
                if(items!=null) for(int k=0;k<items.length();k++) {
                    JSONObject item=items.getJSONObject(k);
                    n.items.add(new Item(item.optString("text"),item.optBoolean("done")));
                }
                notes.add(n);
            }
        } catch(JSONException ignored) {}
        if(notes.isEmpty()) notes.add(new Note());
        index=Math.max(0,Math.min(notes.size()-1,p.getInt("quickNoteIndex",0)));
    }
    Note get(){return notes.get(index);}
    void next(int step){index=Math.max(0,Math.min(notes.size()-1,index+step));save();}
    void add(){notes.add(new Note());index=notes.size()-1;save();}
    void delete(){notes.remove(index);if(notes.isEmpty())notes.add(new Note());index=Math.min(index,notes.size()-1);save();}
    void save(){
        try {
            JSONArray all=new JSONArray();
            for(Note n:notes) {
                JSONObject j=new JSONObject().put("amount",n.amount).put("title",n.title).put("draft",n.draft);
                JSONArray items=new JSONArray();
                for(Item item:n.items) items.put(new JSONObject().put("text",item.text).put("done",item.done));
                j.put("items",items); all.put(j);
            }
            prefs.edit().putString("quickNotes",all.toString()).putInt("quickNoteIndex",index).apply();
        }catch(JSONException ignored){}
    }
}
