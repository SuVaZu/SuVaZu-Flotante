package mx.suvazu.flotante;

import android.app.*;
import android.content.*;
import android.os.*;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import java.util.*;

/** Counts are available with notification permission; message previews are explicitly opt-in.
 * Only currently available notification previews are held in memory; this listener does not write messages to disk. */
public class WhatsAppNotifications extends NotificationListenerService {
    public static final String WA="com.whatsapp",WB="com.whatsapp.w4b";
    public static final String PREVIEW="messagePreview";
    public static volatile int waCount,wbCount;
    public static volatile boolean connected,readError;
    private static WhatsAppNotifications instance;
    private static long lastRetry=-60000,lastPoll=-60000;
    private static boolean wasAllowed;
    private final Map<String,String> pending=new LinkedHashMap<>();
    private final Set<String> summaries=new HashSet<>();
    private final Map<String,Conversation> details=new LinkedHashMap<>();
    private static volatile List<Conversation> conversations=Collections.emptyList();

    static final class Conversation {
        final String id,key,pkg,title,body,revision,messageRevision,peerPhone;
        final List<ChatMessage> messages;
        final boolean summary;
        final long posted;
        private final PendingIntent open,reply;
        private final RemoteInput input;
        Conversation(String id,String key,String pkg,String title,String body,boolean summary,long posted,PendingIntent open,PendingIntent reply,RemoteInput input,List<ChatMessage> messages,String peerPhone) {
            this.id=id;this.key=key;this.pkg=pkg;this.title=title;this.body=body;
            this.summary=summary;this.posted=posted;this.open=open;this.reply=reply;this.input=input;
            this.messages=Collections.unmodifiableList(new ArrayList<>(messages));this.peerPhone=peerPhone;
            revision=posted+":"+title.hashCode()+":"+body.hashCode();
            messageRevision=ChatMessage.signature(messages,body+":"+posted);
        }
        // After the notice ends only the temporarily displayed recipient is needed to hand off a draft.
        Conversation withoutPreview(){
            return new Conversation(id,key,pkg,title,"",summary,posted,null,null,null,Collections.emptyList(),peerPhone);
        }
        boolean canReply(){return !summary&&reply!=null&&input!=null;}
        String app(){return WA.equals(pkg)?"WA":"WB";}
    }
    private static ComponentName component(Context c){return new ComponentName(c,WhatsAppNotifications.class);}
    public static boolean permitted(Context c){
        if(Build.VERSION.SDK_INT>=27)return c.getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(component(c));
        String grants=Settings.Secure.getString(c.getContentResolver(),"enabled_notification_listeners");
        if(grants!=null)for(String s:grants.split(":"))if(component(c).equals(ComponentName.unflattenFromString(s)))return true;
        return false;
    }
    public static boolean previewEnabled(Context c){return c.getSharedPreferences("flotante",Context.MODE_PRIVATE).getBoolean(PREVIEW,false);}
    static boolean unlocked(Context c){
        KeyguardManager k=c.getSystemService(KeyguardManager.class);
        PowerManager p=c.getSystemService(PowerManager.class);
        return (k==null||!k.isDeviceLocked()&&!k.isKeyguardLocked())&&(p==null||p.isInteractive());
    }
    private static boolean allowPreview(Context c){return OverlayService.active&&previewEnabled(c)&&permitted(c)&&unlocked(c);}
    public static List<Conversation> snapshot(Context c){return allowPreview(c)?conversations:Collections.emptyList();}
    public static Conversation find(Context c,String id){
        if(id!=null)for(Conversation n:snapshot(c))if(id.equals(n.id))return n;
        return null;
    }
    private static void clearPreview(){conversations=Collections.emptyList();if(instance!=null)instance.details.clear();OverlayService.onNoticeSnapshot(conversations);}
    public static void maintain(Context c,boolean force){
        long now=SystemClock.elapsedRealtime();
        if(!permitted(c)){waCount=wbCount=0;clearPreview();wasAllowed=false;return;}
        boolean allowed=allowPreview(c),changed=allowed!=wasAllowed;wasAllowed=allowed;
        if(!allowed)clearPreview();
        if(connected&&instance!=null){
            if(force||changed||now-lastPoll>=5000){lastPoll=now;instance.refresh();}
            if(!readError)return;
        }
        if(force||now-lastRetry>=15000){
            lastRetry=now;try{requestRebind(component(c));}catch(RuntimeException ignored){}
        }
    }
    public static String status(Context c){
        if(!permitted(c))return "Sin permiso";
        if(!connected)return "Permiso activo · sin conexión";
        if(readError)return "Conectado · lectura limitada";
        return "Conectado";
    }
    private boolean supported(StatusBarNotification n){return n!=null&&(WA.equals(n.getPackageName())||WB.equals(n.getPackageName()));}
    private void add(StatusBarNotification n){
        if(!supported(n))return;
        String key=n.getKey();pending.put(key,n.getPackageName());
        boolean summary=(n.getNotification().flags&Notification.FLAG_GROUP_SUMMARY)!=0;
        if(summary)summaries.add(key);else summaries.remove(key);
        if(allowPreview(this)){
            try{Conversation c=parse(n,summary);if(c!=null)details.put(key,c);else details.remove(key);}catch(RuntimeException malformed){details.remove(key);}
        }else details.remove(key);
    }
    private static String string(Object o){return o instanceof CharSequence?o.toString():"";}
    private static String bounded(String s,int max){return s.length()<=max?s:s.substring(0,max)+"…";}
    private static String personIdentity(Person p){
        if(Build.VERSION.SDK_INT<28||p==null)return "";
        String key=p.getKey();if(key!=null&&!key.isEmpty())return "key:"+key;
        String uri=p.getUri();return uri==null||uri.isEmpty()?"":"uri:"+uri;
    }
    private static String bundlePersonIdentity(Bundle person){
        String key=string(person.get("key")),uri=string(person.get("uri"));
        return !key.isEmpty()?"key:"+key:uri.isEmpty()?"":"uri:"+uri;
    }
    private Conversation parse(StatusBarNotification s,boolean summary){
        Notification n=s.getNotification();Bundle b=n.extras;
        if(b==null)return null;
        String pkg=s.getPackageName();
        String title=string(b.get(Notification.EXTRA_CONVERSATION_TITLE));
        if(title.isEmpty())title=string(b.get(Notification.EXTRA_TITLE));
        if(title.isEmpty())title=WA.equals(pkg)?"WhatsApp":"WhatsApp Business";
        title=bounded(title,180);
        PendingIntent reply=null;RemoteInput input=null;
        if(!summary&&n.actions!=null){
            // Only an input designated for reply, not arbitrary notification actions.
            for(Notification.Action a:n.actions){
                if(a==null||a.actionIntent==null||!pkg.equals(a.actionIntent.getCreatorPackage()))continue;
                boolean semantic=Build.VERSION.SDK_INT>=28&&a.getSemanticAction()==Notification.Action.SEMANTIC_ACTION_REPLY;
                String actionTitle=string(a.title).toLowerCase(Locale.ROOT);
                if(!semantic&&!(actionTitle.equals("reply")||actionTitle.equals("responder")||actionTitle.equals("respond")))continue;
                RemoteInput[] inputs=a.getRemoteInputs();
                if(inputs!=null&&inputs.length==1&&inputs[0].getAllowFreeFormInput()){reply=a.actionIntent;input=inputs[0];break;}
            }
        }
        Parcelable[] raw=b.getParcelableArray(Notification.EXTRA_MESSAGES);
        boolean message=Notification.CATEGORY_MESSAGE.equals(n.category)||raw!=null||reply!=null||b.containsKey(Notification.EXTRA_CONVERSATION_TITLE);
        if(!summary&&!message)return null;
        ArrayList<ChatMessage> messages=new ArrayList<>();StringBuilder body=new StringBuilder();
        String selfName=string(b.get(Notification.EXTRA_SELF_DISPLAY_NAME)),selfIdentity="";
        if(Build.VERSION.SDK_INT>=28){Object o=b.get(Notification.EXTRA_MESSAGING_PERSON);if(o instanceof Person){Person self=(Person)o;selfName=string(self.getName());selfIdentity=personIdentity(self);}}
        Object compatUser=b.get("android.messagingStyleUser");
        if(compatUser instanceof Bundle && selfName.isEmpty()&&selfIdentity.isEmpty()){
            Bundle user=(Bundle)compatUser;selfName=string(user.get("name"));selfIdentity=bundlePersonIdentity(user);
        }
        HashSet<String> remoteHistory=new HashSet<>();
        CharSequence[] history=b.getCharSequenceArray(Notification.EXTRA_REMOTE_INPUT_HISTORY);
        if(history!=null)for(CharSequence value:history)if(value!=null)remoteHistory.add(ChatMessage.comparableText(value.toString()));
        boolean selfKnown=!selfName.isEmpty()||!selfIdentity.isEmpty();
        boolean messagingStyle=raw!=null||string(b.get("android.template")).contains("MessagingStyle")||selfKnown;
        String incomingName="",peerPhone="";HashSet<String> phones=new HashSet<>();
        HashMap<String,Integer> occurrences=new HashMap<>();
        if(raw!=null&&!summary){
            for(int i=Math.max(0,raw.length-40);i<raw.length;i++){
                if(!(raw[i] instanceof Bundle))continue;
                Bundle m=(Bundle)raw[i];String text=string(m.get("text"));
                if(text.isEmpty()){String mime=string(m.get("type"));if(mime.startsWith("image/"))text="Imagen recibida (sin vista previa)";else if(!mime.isEmpty())text="Archivo adjunto (sin vista previa)";}
                if(text.isEmpty())continue;
                String sender=string(m.get("sender")),identity="",phone="";
                boolean hasSender=!sender.isEmpty();
                if(Build.VERSION.SDK_INT>=28){Object person=m.get("sender_person");if(person instanceof Person){
                    Person who=(Person)person;hasSender=true;String name=string(who.getName());if(!name.isEmpty())sender=name;identity=personIdentity(who);
                    String uri=who.getUri();if(uri!=null&&uri.startsWith("tel:"))phone=ReplyLogic.explicitInternationalPhone(uri.substring(4));
                }}
                if(m.get("person") instanceof Bundle && identity.isEmpty()){
                    Bundle compat=(Bundle)m.get("person");hasSender=true;
                    String name=string(compat.get("name"));if(!name.isEmpty())sender=name;identity=bundlePersonIdentity(compat);
                    String uri=string(compat.get("uri"));if(uri.startsWith("tel:"))phone=ReplyLogic.explicitInternationalPhone(uri.substring(4));
                }
                boolean sameSelf=!identity.isEmpty()&&identity.equals(selfIdentity);
                // If both persons provide different keys/URIs, equal display names do not imply self.
                boolean comparableIdentity=!identity.isEmpty()&&!selfIdentity.isEmpty()&&identity.substring(0,4).equals(selfIdentity.substring(0,4));
                boolean ambiguousSelf=!selfName.isEmpty()&&selfName.equalsIgnoreCase(sender)&&!sameSelf&&!comparableIdentity;
                int direction=ChatMessage.structuredDirection(messagingStyle,hasSender,selfKnown,sameSelf,ambiguousSelf,!sender.isEmpty());
                if(direction==ChatMessage.IN){incomingName=bounded(sender,120);if(!phone.isEmpty())phones.add(phone);}
                long time=m.getLong("time",s.getPostTime());if(time<=0)time=s.getPostTime();
                text=bounded(text,4000);
                String identityForId=!identity.isEmpty()?identity:sender;
                String eventSender=!hasSender?"self":identityForId;
                String base=ChatMessage.eventId(time,eventSender,text,0);
                int occurrence=occurrences.getOrDefault(base,0);occurrences.put(base,occurrence+1);
                String id=ChatMessage.messageId(time,identityForId,text,direction,occurrence);
                messages.add(new ChatMessage(id,bounded(sender,120),text,time,direction,false,ChatMessage.eventId(time,eventSender,text,occurrence),s.getPostTime(),remoteHistory.contains(ChatMessage.comparableText(text)),null));
            }
        }
        if(!summary&&messages.isEmpty()){
            String text=string(b.get(Notification.EXTRA_BIG_TEXT));if(text.isEmpty())text=string(b.get(Notification.EXTRA_TEXT));
            if(text.isEmpty()){CharSequence[] lines=b.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);if(lines!=null){StringBuilder all=new StringBuilder();for(CharSequence line:lines){if(all.length()>0)all.append("\n");all.append(line);}text=all.toString();}}
            if(!text.isEmpty()){text=bounded(text,10000);long time=s.getPostTime();messages.add(new ChatMessage(ChatMessage.messageId(time,"",text,ChatMessage.UNKNOWN,0),"",text,time,ChatMessage.UNKNOWN,false,"",s.getPostTime(),remoteHistory.contains(ChatMessage.comparableText(text)),null));}
        }
        if(!summary){
            String conversationTitle=string(b.get(Notification.EXTRA_CONVERSATION_TITLE));
            boolean ownLabel=title.equalsIgnoreCase("Tú")||title.equalsIgnoreCase("You")||!selfName.isEmpty()&&title.equalsIgnoreCase(selfName);
            boolean generic=title.equals("WhatsApp")||title.equals("WhatsApp Business");
            if(!b.getBoolean("android.isGroupConversation",false)&&(ownLabel||generic)&&!incomingName.isEmpty())title=incomingName;
            else if(ownLabel&&!b.getBoolean("android.isGroupConversation",false))title="Conversación";
            peerPhone=b.getBoolean("android.isGroupConversation",false)?"":ReplyLogic.explicitInternationalPhone(title);
            if(peerPhone.isEmpty()&&b.containsKey("android.isGroupConversation")&&!b.getBoolean("android.isGroupConversation")&&phones.size()==1)peerPhone=phones.iterator().next();
            for(ChatMessage m:messages){if(body.length()>0)body.append("\n\n");body.append(m.label()).append(": ").append(m.text);}
        }
        if(summary){title=WA.equals(pkg)?"WhatsApp · avisos agrupados":"WB · avisos agrupados";body.setLength(0);body.append("Android no separó estas conversaciones. Abre la aplicación.");}
        else if(body.length()==0)body.append("Vista previa no disponible. Abre la conversación.");
        String shortcut=summary?null:n.getShortcutId();
        String id=MessageLogic.identity(pkg,shortcut,s.getKey());
        PendingIntent open=n.contentIntent;
        if(open!=null&&!pkg.equals(open.getCreatorPackage()))open=null;
        return new Conversation(id,s.getKey(),pkg,title,bounded(body.toString(),10000),summary,s.getPostTime(),open,reply,input,messages,peerPhone);
    }
    private void publish(){
        int wa=0,wb=0,ws=0,bs=0;
        for(Map.Entry<String,String> e:pending.entrySet()){
            if(WA.equals(e.getValue())){if(summaries.contains(e.getKey()))ws++;else wa++;}
            else{if(summaries.contains(e.getKey()))bs++;else wb++;}
        }
        waCount=wa>0?wa:ws;wbCount=wb>0?wb:bs;
        if(!allowPreview(this)){clearPreview();return;}
        LinkedHashMap<String,Conversation> next=new LinkedHashMap<>();
        for(Conversation c:details.values()){
            if(c.summary&&(WA.equals(c.pkg)?wa>0:wb>0))continue;
            Conversation prev=next.get(c.id);
            if(prev==null||prev.posted<=c.posted)next.put(c.id,c);
        }
        ArrayList<Conversation> ordered=new ArrayList<>();
        for(Conversation previous:conversations){Conversation c=next.remove(previous.id);if(c!=null)ordered.add(c);}
        ordered.addAll(next.values());conversations=Collections.unmodifiableList(ordered);
        OverlayService.onNoticeSnapshot(conversations);
    }
    @Override public void onListenerConnected(){super.onListenerConnected();instance=this;connected=true;readError=false;refresh();}
    @Override public void onListenerDisconnected(){
        connected=false;pending.clear();summaries.clear();clearPreview();instance=null;waCount=wbCount=0;
        super.onListenerDisconnected();maintain(this,false);
    }
    @Override public void onNotificationPosted(StatusBarNotification n){if(supported(n)){add(n);publish();}}
    @Override public void onNotificationRemoved(StatusBarNotification n){if(supported(n)){pending.remove(n.getKey());summaries.remove(n.getKey());details.remove(n.getKey());publish();}}
    private void refresh(){
        if(!connected)return;
        try{
            StatusBarNotification[] active=getActiveNotifications();
            if(active==null){readError=true;clearPreview();return;}
            pending.clear();summaries.clear();details.clear();
            for(StatusBarNotification n:active) add(n);
            readError=false;publish();
        }catch(RuntimeException e){readError=true;clearPreview();}
    }
    static boolean reply(Context context,Conversation displayed,String text){
        if(displayed==null||text==null||text.trim().isEmpty()||!allowPreview(context))return false;
        if(instance==null||!connected)return false;
        instance.refresh();
        if(readError)return false;
        Conversation current=find(context,displayed.id);
        if(current==null||!current.canReply()||!MessageLogic.sameRecipient(displayed.id,displayed.key,displayed.title,current.id,current.key,current.title)
                ||!displayed.revision.equals(current.revision)||!displayed.body.equals(current.body))return false;
        try{
            Intent intent=new Intent();Bundle results=new Bundle();results.putCharSequence(current.input.getResultKey(),text);
            RemoteInput.addResultsToIntent(new RemoteInput[]{current.input},intent,results);
            if(Build.VERSION.SDK_INT>=28)RemoteInput.setResultsSource(intent,RemoteInput.SOURCE_FREE_FORM_INPUT);
            current.reply.send(context,0,intent);
            return true;
        }catch(PendingIntent.CanceledException|RuntimeException e){return false;}
    }
    static boolean open(Context context,Conversation displayed){
        if(displayed==null||!unlocked(context))return false;
        if(instance==null||!connected)return false;
        instance.refresh();
        if(readError)return false;
        Conversation c=find(context,displayed.id);
        if(c==null||!MessageLogic.sameRecipient(displayed.id,displayed.key,displayed.title,c.id,c.key,c.title))return false;
        if(c.open!=null)try{c.open.send();return true;}catch(PendingIntent.CanceledException|RuntimeException ignored){}
        return false;
    }
    @Override public void onDestroy(){if(instance==this){clearPreview();instance=null;connected=false;waCount=wbCount=0;}super.onDestroy();}
}
