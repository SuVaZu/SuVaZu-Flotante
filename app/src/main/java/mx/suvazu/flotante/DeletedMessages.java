package mx.suvazu.flotante;
import android.content.SharedPreferences;
import java.util.*;
import org.json.*;
/** Bounded, local tombstones for notification messages, no plaintext previews stored here. */
final class DeletedMessages {
    private static final int MAX=12000;
    private final SharedPreferences prefs;
    private final LinkedHashMap<String,Long> keys=new LinkedHashMap<>();
    DeletedMessages(SharedPreferences p){prefs=p;
        try{JSONArray a=new JSONArray(p.getString("deletedNoticeMessages","[]"));for(int i=0;i<a.length();i++){
            JSONArray row=a.getJSONArray(i);keys.put(row.getString(0),row.getLong(1));
        }}catch(JSONException ignored){}
    }
    private String id(String scope,ChatMessage m){return ChatMessage.digest(scope+"|id|"+m.id);}
    private String stable(String scope,ChatMessage m){return ChatMessage.deletionFingerprint(scope,m);}
    private String echo(String scope,String text){return ChatMessage.digest(scope+"|outgoing|"+text);}
    boolean hidden(String scope,ChatMessage m){
        if(scope==null||scope.isEmpty())return false;
        if(keys.containsKey(id(scope,m))||keys.containsKey(stable(scope,m)))return true;
        Long sent=keys.get(echo(scope,m.text));return sent!=null&&m.direction==ChatMessage.OUT&&!m.handedOff&&Math.abs(m.time-sent)<=120000;
    }
    void hide(String scope,Collection<ChatMessage> messages){
        if(scope==null||scope.isEmpty())return;
        for(ChatMessage m:messages){keys.put(id(scope,m),m.time);keys.put(stable(scope,m),m.time);if(m.handedOff)keys.put(echo(scope,m.text),m.time);}
        while(keys.size()>MAX)keys.remove(keys.keySet().iterator().next());
        JSONArray a=new JSONArray();for(Map.Entry<String,Long> e:keys.entrySet())a.put(new JSONArray().put(e.getKey()).put(e.getValue()));
        prefs.edit().putString("deletedNoticeMessages",a.toString()).apply();
    }
}
