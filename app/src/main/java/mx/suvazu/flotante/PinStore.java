package mx.suvazu.flotante;

import android.content.*;
import android.net.Uri;
import org.json.*;
import java.util.*;

final class PinStore {
    static final class Pin {
        final String id,pkg,conversation,title,alias,phone;
        boolean pinned;
        Pin(String id,String pkg,String conversation,String title,String alias,String phone,boolean pinned){
            this.id=id;this.pkg=pkg;this.conversation=conversation;this.title=title;this.alias=alias;this.phone=phone;this.pinned=pinned;
        }
        String app(){return WhatsAppNotifications.WA.equals(pkg)?"WA":"WB";}
        String label(){return app()+" · "+alias;}
    }
    private final SharedPreferences prefs;
    final ArrayList<Pin> all=new ArrayList<>();
    private final Map<String,String[]> session=new HashMap<>();
    PinStore(SharedPreferences prefs){this.prefs=prefs;
        try{JSONArray a=new JSONArray(prefs.getString("pinnedChats","[]"));
            for(int i=0;i<a.length();i++){
                JSONObject j=a.getJSONObject(i);String pkg=j.getString("pkg");
                if(!WhatsAppNotifications.WA.equals(pkg)&&!WhatsAppNotifications.WB.equals(pkg))continue;
                all.add(new Pin(j.getString("id"),pkg,j.optString("conversation"),j.optString("title"),j.getString("alias"),ReplyLogic.phone(j.optString("phone")),false));
            }
        }catch(JSONException ignored){}
    }
    Pin get(String id){for(Pin p:all)if(p.id.equals(id))return p;return null;}
    boolean matches(Pin p,WhatsAppNotifications.Conversation c){
        if(c==null||c.summary||!p.pkg.equals(c.pkg))return false;
        // Never correlate a saved contact by display name alone. Only a stable shortcut or
        // an explicitly entered international phone number visible in the notice is eligible.
        if(!p.conversation.isEmpty()&&p.conversation.contains("|shortcut:"))return p.conversation.equals(c.id);
        if(!p.phone.isEmpty()&&(p.phone.equals(ReplyLogic.phone(c.title))||p.phone.equals(c.peerPhone)))return true;
        String[] known=session.get(p.id);
        if(known!=null&&MessageLogic.sameRecipient(known[0],known[1],known[2],c.id,c.key,c.title))return true;
        return false;
    }
    Pin forConversation(WhatsAppNotifications.Conversation c){for(Pin p:all)if(matches(p,c))return p;return null;}
    Pin record(WhatsAppNotifications.Conversation c){
        if(c==null||c.summary||c.messages.isEmpty())return null;
        Pin existing=forConversation(c);if(existing!=null)return existing;
        // Unstable notification identities are only linked during their live session.
        Pin p=new Pin(UUID.randomUUID().toString(),c.pkg,c.id,c.title,c.title,c.peerPhone,false);
        all.add(p);session.put(p.id,new String[]{c.id,c.key,c.title});save();return p;
    }
    Pin put(Pin existing,WhatsAppNotifications.Conversation c,String pkg,String alias,String phone){
        String safePhone=ReplyLogic.phone(phone);
        // A pinned shortcut without a known phone can still show new notifications when available.
        String id=existing==null?UUID.randomUUID().toString():existing.id;
        String conversation=c!=null?c.id:existing!=null?existing.conversation:"";
        String title=c!=null?c.title:existing!=null?existing.title:alias;
        for(Pin p:all)if(!p.id.equals(id)&&p.pkg.equals(pkg)&&(!safePhone.isEmpty()&&p.phone.equals(safePhone)||!conversation.isEmpty()&&conversation.contains("|shortcut:")&&p.conversation.equals(conversation))){
            if(existing!=null)throw new IllegalArgumentException("Ya existe otro favorito con ese contacto");
            if(c!=null&&!canLink(p,c))throw new IllegalArgumentException("El número ya está vinculado a otro favorito");
            if(c==null)return p;
            // Enrich an existing manually saved favorite with its user-selected notification identity.
            existing=p;id=p.id;break;
        }
        Pin out=new Pin(id,pkg,conversation,title,alias,safePhone,existing!=null&&existing.pinned);
        if(existing!=null)all.remove(existing);all.add(out);if(c!=null)session.put(out.id,new String[]{c.id,c.key,c.title});save();return out;
    }
    boolean canLink(Pin p,WhatsAppNotifications.Conversation c){
        return c!=null&&!c.summary&&p.pkg.equals(c.pkg)&&(!p.conversation.contains("|shortcut:")||p.conversation.equals(c.id));
    }
    Pin link(Pin p,WhatsAppNotifications.Conversation c){
        if(!canLink(p,c))throw new IllegalArgumentException("Este favorito ya está vinculado a otra conversación");
        return put(p,c,p.pkg,p.alias,p.phone);
    }
    void setPinned(Pin p,boolean value){p.pinned=value;save();}
    void remove(Pin p){all.remove(p);session.remove(p.id);save();}
    void prune(Context context){
        List<WhatsAppNotifications.Conversation> active=WhatsAppNotifications.snapshot(context);
        session.entrySet().removeIf(entry->{String[] k=entry.getValue();for(WhatsAppNotifications.Conversation c:active)if(MessageLogic.sameRecipient(k[0],k[1],k[2],c.id,c.key,c.title))return false;return true;});
    }
    void save(){
        JSONArray a=new JSONArray();
        for(Pin p:all)try{a.put(new JSONObject().put("id",p.id).put("pkg",p.pkg).put("conversation",p.conversation).put("title",p.title).put("alias",p.alias).put("phone",p.phone).put("pinned",p.pinned));}catch(JSONException ignored){}
        prefs.edit().putString("pinnedChats",a.toString()).apply();
    }
    WhatsAppNotifications.Conversation live(Context c,Pin p){
        for(WhatsAppNotifications.Conversation n:WhatsAppNotifications.snapshot(c))if(matches(p,n))return n;return null;
    }
    static boolean open(Context c,Pin p){
        if(p==null||p.phone.isEmpty()||!WhatsAppNotifications.unlocked(c))return false;
        try{
            Intent i=new Intent(Intent.ACTION_VIEW,Uri.parse("https://wa.me/"+p.phone)).setPackage(p.pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);return true;
        }catch(RuntimeException e){return false;}
    }
}
