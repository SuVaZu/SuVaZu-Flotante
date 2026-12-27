package mx.suvazu.flotante;
import android.content.SharedPreferences;
import java.util.*;
import org.json.*;
/** Bounded, local tombstones; no plaintext previews stored here. */
final class DeletedMessages {
    private static final int MAX=12000,MAX_PENDING=500;
    private final SharedPreferences prefs;
    private final LinkedHashMap<String,Long> keys=new LinkedHashMap<>();
    private final ArrayList<Pending> pending=new ArrayList<>();
    private static final class Pending{
        final String hash;final long time;final Set<String> before;
        Pending(String h,long t,Set<String> b){hash=h;time=t;before=b;}
    }
    DeletedMessages(SharedPreferences p){prefs=p;
        try{JSONArray a=new JSONArray(p.getString("deletedNoticeMessages","[]"));for(int i=0;i<a.length();i++){
            JSONArray row=a.getJSONArray(i);keys.put(row.getString(0),row.getLong(1));
        }}catch(JSONException ignored){}
        try{JSONArray a=new JSONArray(p.getString("deletedPendingEchoes","[]"));for(int i=0;i<a.length();i++){
            JSONArray row=a.getJSONArray(i);JSONArray b=row.optJSONArray(2);Set<String> before=null;
            if(b!=null){before=new HashSet<>();for(int j=0;j<b.length();j++)before.add(b.getString(j));}
            pending.add(new Pending(row.getString(0),row.getLong(1),before));
        }}catch(JSONException ignored){}
    }
    private String id(String scope,ChatMessage m){return ChatMessage.digest(scope+"|id|"+m.id);}
    private String stable(String scope,ChatMessage m){return ChatMessage.deletionFingerprint(scope,m);}
    private String event(String scope,ChatMessage m){return ChatMessage.digest(scope+"|event|"+m.eventKey);}
    private String legacyEcho(String scope,String text){return ChatMessage.digest(scope+"|outgoing|"+text);}
    private String echo(String scope,String text){return legacyEcho(scope,ChatMessage.comparableText(text));}
    boolean hidden(String scope,ChatMessage m){
        return scope!=null&&!scope.isEmpty()&&(keys.containsKey(id(scope,m))||keys.containsKey(stable(scope,m))||!m.eventKey.isEmpty()&&keys.containsKey(event(scope,m)));
    }
    private void mark(String scope,ChatMessage m){
        keys.put(id(scope,m),m.time);
        if(m.eventKey.isEmpty())keys.put(stable(scope,m),m.time);else keys.put(event(scope,m),m.time);
    }
    void learnEchoes(String scope,Collection<ChatMessage> messages){
        if(scope==null||scope.isEmpty())return;boolean changed=false;
        ArrayList<ChatMessage> candidates=new ArrayList<>(messages);
        candidates.sort(Comparator.comparingInt(ChatMessage::echoPriority));
        for(ChatMessage m:candidates){
            if(m.handedOff||hidden(scope,m))continue;
            String h=echo(scope,m.text),oldHash=legacyEcho(scope,m.text);Pending best=null;
            for(Pending p:pending)if((p.hash.equals(h)||p.hash.equals(oldHash))&&ChatMessage.echoCandidate(p.time,p.before,m)&&(best==null||Math.abs(p.time-m.time)<Math.abs(best.time-m.time)))best=p;
            if(best!=null){mark(scope,m);pending.remove(best);changed=true;continue;}
            Long legacy=keys.get(oldHash);if(legacy!=null&&ChatMessage.echoTime(legacy,m)){mark(scope,m);keys.remove(oldHash);changed=true;}
        }
        if(changed)save();
    }
    void hide(String scope,Collection<ChatMessage> messages){
        if(scope==null||scope.isEmpty()||messages.isEmpty())return;
        for(MessageMerge.Group g:MessageMerge.groups(messages)){
            for(ChatMessage m:g.members.values())mark(scope,m);
            if(g.display.handedOff&&g.members.size()==1){
                String h=echo(scope,g.display.text);long time=g.display.time;
                boolean exists=false;for(Pending p:pending)if(p.hash.equals(h)&&p.time==time){exists=true;break;}
                if(!exists)pending.add(new Pending(h,time,g.display.seenBefore));
            }
        }
        save();
    }
    private void save(){
        while(keys.size()>MAX)keys.remove(keys.keySet().iterator().next());
        while(pending.size()>MAX_PENDING)pending.remove(0);
        JSONArray a=new JSONArray(),b=new JSONArray();
        for(Map.Entry<String,Long> e:keys.entrySet())a.put(new JSONArray().put(e.getKey()).put(e.getValue()));
        for(Pending p:pending){JSONArray row=new JSONArray().put(p.hash).put(p.time);if(p.before!=null)row.put(new JSONArray(p.before));b.put(row);}
        prefs.edit().putString("deletedNoticeMessages",a.toString()).putString("deletedPendingEchoes",b.toString()).apply();
    }
}
