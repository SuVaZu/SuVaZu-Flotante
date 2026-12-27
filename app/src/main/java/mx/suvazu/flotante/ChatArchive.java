package mx.suvazu.flotante;

import android.content.SharedPreferences;
import org.json.*;
import java.util.*;

/** Local, opt-in notification history. Never accesses WhatsApp's database. */
final class ChatArchive {
    static final String ENABLED="notificationHistoryEnabled";
    private static final String PREFIX="chatArchive.";
    private final SharedPreferences prefs;
    private final Map<String,Log> logs=new HashMap<>();
    private static final class Log {
        final LinkedHashMap<String,ChatMessage> records=new LinkedHashMap<>();
        final LinkedHashSet<String> hidden=new LinkedHashSet<>();
        final Map<String,String> edits=new LinkedHashMap<>();
        // A removed optimistic outgoing reply may reappear in a notification with a different ID.
        final ArrayList<RemovedReply> removedReplies=new ArrayList<>();
        long clearedAt;
    }
    private static final class RemovedReply {
        final String hash;final long time;
        RemovedReply(String h,long t){hash=h;time=t;}
    }
    ChatArchive(SharedPreferences p){prefs=p;}
    boolean enabled(){return prefs.getBoolean(ENABLED,false);}
    private Log log(String favorite){
        Log l=logs.get(favorite);if(l!=null)return l;
        l=new Log();
        try{
            JSONObject j=new JSONObject(prefs.getString(PREFIX+favorite,"{}"));l.clearedAt=j.optLong("clearedAt");
            JSONArray entries=j.optJSONArray("messages");if(entries!=null)for(int i=0;i<entries.length();i++){
                JSONObject m=entries.getJSONObject(i);JSONArray a=m.optJSONArray("seenBefore");Set<String> before=null;
                if(a!=null){before=new HashSet<>();for(int jdx=0;jdx<a.length();jdx++)before.add(a.getString(jdx));}
                ChatMessage c=new ChatMessage(m.getString("id"),m.optString("sender"),m.getString("text"),m.getLong("time"),m.getInt("direction"),m.optBoolean("handedOff"),m.optString("eventKey"),m.optLong("postedAt"),m.optBoolean("replyHint"),before);l.records.put(c.id,c);
            }
            JSONObject edits=j.optJSONObject("edits");if(edits!=null){Iterator<String> it=edits.keys();while(it.hasNext()){String id=it.next();l.edits.put(id,edits.getString(id));}}
            JSONArray hidden=j.optJSONArray("hidden");if(hidden!=null)for(int i=0;i<hidden.length();i++)l.hidden.add(hidden.getString(i));
            JSONArray removed=j.optJSONArray("removedReplies");if(removed!=null)for(int i=0;i<removed.length();i++){JSONObject m=removed.getJSONObject(i);l.removedReplies.add(new RemovedReply(m.getString("hash"),m.getLong("time")));}
        }catch(JSONException ignored){}
        logs.put(favorite,l);return l;
    }
    private void save(String favorite,Log l){
        try{
            JSONArray entries=new JSONArray(),hidden=new JSONArray(),removed=new JSONArray();
            for(ChatMessage c:l.records.values()){
                JSONObject m=new JSONObject().put("id",c.id).put("sender",c.sender).put("text",c.text).put("time",c.time).put("direction",c.direction).put("handedOff",c.handedOff).put("eventKey",c.eventKey).put("postedAt",c.postedAt).put("replyHint",c.replyHint);
                if(c.seenBefore!=null)m.put("seenBefore",new JSONArray(c.seenBefore));entries.put(m);
            }
            for(String id:l.hidden)hidden.put(id);
            for(RemovedReply r:l.removedReplies)removed.put(new JSONObject().put("hash",r.hash).put("time",r.time));
            prefs.edit().putString(PREFIX+favorite,new JSONObject().put("clearedAt",l.clearedAt).put("messages",entries).put("hidden",hidden).put("removedReplies",removed).put("edits",new JSONObject(l.edits)).toString()).apply();
        }catch(JSONException ignored){}
    }
    private boolean rejected(Log l,ChatMessage m){
        if(l.hidden.contains(m.id)||m.time<=l.clearedAt)return true;
        if(!m.handedOff){
            String hash=ChatMessage.digest(m.text);
            for(RemovedReply r:l.removedReplies)if(r.hash.equals(hash)&&ChatMessage.echoTime(r.time,m))return true;
        }
        return false;
    }
    void ingest(String favorite,Collection<ChatMessage> messages){
        if(!enabled()||messages.isEmpty())return;
        Log l=log(favorite);boolean changed=false;
        for(ChatMessage m:messages){
            if(rejected(l,m)||l.records.containsKey(m.id))continue;
            l.records.put(m.id,m);changed=true;
        }
        if(changed)save(favorite,l);
    }
    void outgoing(String favorite,String text){
        if(!enabled())return;
        long now=System.currentTimeMillis();ChatMessage c=new ChatMessage(UUID.randomUUID().toString(),"Tú",text,now,ChatMessage.OUT,true);
        ingest(favorite,Collections.singletonList(c));
    }
    List<ChatMessage> visible(String favorite,Collection<ChatMessage> current){
        Log l=log(favorite);LinkedHashMap<String,ChatMessage> copy=new LinkedHashMap<>(l.records);
        for(ChatMessage m:current)if(!rejected(l,m)){
            copy.put(m.id,m);
        }
        ArrayList<ChatMessage> out=new ArrayList<>(copy.values());out.sort(Comparator.comparingLong(m->m.time));return out;
    }
    String displayText(String favorite,ChatMessage m){return favorite==null?m.text:log(favorite).edits.getOrDefault(m.id,m.text);}
    boolean edited(String favorite,ChatMessage m){return favorite!=null&&log(favorite).edits.containsKey(m.id);}
    boolean editText(String favorite,Collection<ChatMessage> aliases,String text){
        if(favorite==null||text.trim().isEmpty())return false;
        Log l=log(favorite);boolean saved=false;
        for(ChatMessage m:aliases)if(l.records.containsKey(m.id)&&!rejected(l,m)){saved=true;break;}
        if(!saved)return false;
        for(ChatMessage m:aliases)l.edits.put(m.id,text);
        save(favorite,l);return true;
    }
    void hideAll(String favorite,Collection<ChatMessage> messages){
        Log l=log(favorite);for(ChatMessage m:messages){l.records.remove(m.id);l.edits.remove(m.id);l.hidden.add(m.id);}save(favorite,l);
    }
    void clear(String favorite,Collection<ChatMessage> current){
        Log l=log(favorite);
        for(ChatMessage m:l.records.values())l.hidden.add(m.id);
        for(ChatMessage m:current)l.hidden.add(m.id);
        l.records.clear();l.edits.clear();l.removedReplies.clear();l.clearedAt=System.currentTimeMillis();save(favorite,l);
    }
    void removeFavorite(String favorite){logs.remove(favorite);prefs.edit().remove(PREFIX+favorite).apply();}
}
