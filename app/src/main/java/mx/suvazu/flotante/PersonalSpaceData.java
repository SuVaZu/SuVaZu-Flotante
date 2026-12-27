package mx.suvazu.flotante;

import android.content.Context;
import android.content.SharedPreferences;

/** Shared in the application's main process; all mutations run on the main thread. */
final class PersonalSpaceData {
    private static PersonalSpaceData instance;
    final NotesStore notes;
    final PinStore pins;
    final ChatArchive archive;
    final DeletedMessages deletedMessages;
    final CalculationHistory history;
    private PersonalSpaceData(Context context){
        SharedPreferences prefs=context.getApplicationContext().getSharedPreferences("flotante",Context.MODE_PRIVATE);
        notes=new NotesStore(prefs);
        pins=new PinStore(prefs);
        deletedMessages=new DeletedMessages(prefs);
        archive=new ChatArchive(prefs);
        history=new CalculationHistory(prefs);
    }
    java.util.List<ChatMessage> savedMessages(PinStore.Pin pin){
        java.util.ArrayList<ChatMessage> result=new java.util.ArrayList<>();
        for(MessageMerge.Group g:MessageMerge.groups(archive.visible(pin.id,java.util.Collections.emptyList()))){
            boolean hidden=false;
            for(ChatMessage m:g.members.values())if(deletedMessages.hidden("favorite:"+pin.id,m)){hidden=true;break;}
            if(!hidden)result.add(g.display);
        }
        return result;
    }
    java.util.List<PinStore.Pin> historyEntries(int filter){
        java.util.ArrayList<PinStore.Pin> result=new java.util.ArrayList<>();
        java.util.Map<String,Long> times=new java.util.HashMap<>();
        for(PinStore.Pin p:pins.all){
            java.util.List<ChatMessage> messages=savedMessages(p);
            if(messages.isEmpty()||!MessageLogic.historyFilter(messages,filter))continue;
            result.add(p);times.put(p.id,messages.get(messages.size()-1).time);
        }
        result.sort((a,b)->Long.compare(times.get(b.id),times.get(a.id)));
        return result;
    }
    boolean matchesHistory(PinStore.Pin p,String query){
        java.util.List<String> texts=new java.util.ArrayList<>();
        for(ChatMessage m:savedMessages(p))texts.add(archive.displayText(p.id,m));
        return MessageLogic.matchesHistory(query,p.label(),texts);
    }
    void hideHistory(Context context,PinStore.Pin p,java.util.Collection<ChatMessage> raw){
        deletedMessages.hide("favorite:"+p.id,raw);
        // Keep deleted messages hidden if Android republishes the same active notification.
        WhatsAppNotifications.Conversation live=pins.live(context,p);
        if(live!=null)deletedMessages.hide(ChatMessage.digest(live.id.contains("|shortcut:")?live.id:live.id+"|"+live.key+"|"+live.title),raw);
    }
    void clearHistory(Context context){
        for(PinStore.Pin p:new java.util.ArrayList<>(pins.all)){
            WhatsAppNotifications.Conversation live=pins.live(context,p);
            java.util.List<ChatMessage> raw=archive.visible(p.id,live==null?java.util.Collections.emptyList():live.messages);
            hideHistory(context,p,raw);archive.clear(p.id,raw);
        }
    }
    static PersonalSpaceData get(Context context){
        if(instance==null)instance=new PersonalSpaceData(context);
        return instance;
    }
}
