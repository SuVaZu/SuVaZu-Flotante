package mx.suvazu.flotante;

import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Context;
import android.os.Build;
import android.os.SystemClock;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Package, notification key only; no message content or external transmission. */
public class WhatsAppNotifications extends NotificationListenerService {
    public static final String WA="com.whatsapp", WB="com.whatsapp.w4b";
    public static volatile int waCount, wbCount;
    public static volatile boolean connected, readError;
    public static volatile long lastEvent;
    private static WhatsAppNotifications instance;
    private static long lastRetry=-60000, lastPoll=-60000;
    private final Map<String,String> pending=new HashMap<>();
    private final Set<String> summaries=new HashSet<>();

    private static ComponentName component(Context c) { return new ComponentName(c,WhatsAppNotifications.class); }
    public static boolean permitted(Context c) {
        if(Build.VERSION.SDK_INT>=27) return c.getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(component(c));
        String grants=Settings.Secure.getString(c.getContentResolver(),"enabled_notification_listeners");
        if(grants!=null) for(String s:grants.split(":")) if(component(c).equals(ComponentName.unflattenFromString(s))) return true;
        return false;
    }
    public static void maintain(Context c, boolean force) {
        long now=SystemClock.elapsedRealtime();
        if(!permitted(c)) { waCount=wbCount=0; return; }
        if(connected && instance!=null) {
            if(force || now-lastPoll>=5000) { lastPoll=now; instance.refresh(); }
            if(!readError) return;
        }
        if(force || now-lastRetry>=15000) {
            lastRetry=now;
            try { requestRebind(component(c)); } catch(RuntimeException ignored) {}
        }
    }
    public static String status(Context c) {
        if(!permitted(c)) return "Sin permiso";
        if(!connected) return "Permiso activo · sin conexión";
        if(readError) return "Conectado · lectura limitada";
        return "Conectado";
    }
    private boolean supported(StatusBarNotification n) {
        return n!=null && (WA.equals(n.getPackageName()) || WB.equals(n.getPackageName()));
    }
    private void add(StatusBarNotification n) {
        if(!supported(n)) return;
        pending.put(n.getKey(),n.getPackageName());
        if((n.getNotification().flags & android.app.Notification.FLAG_GROUP_SUMMARY)!=0) summaries.add(n.getKey());
        else summaries.remove(n.getKey());
    }
    private void publish() {
        int wa=0,wb=0,ws=0,bs=0;
        for(Map.Entry<String,String> e:pending.entrySet()) {
            if(WA.equals(e.getValue())) { if(summaries.contains(e.getKey())) ws++; else wa++; }
            else { if(summaries.contains(e.getKey())) bs++; else wb++; }
        }
        waCount=wa>0?wa:ws; wbCount=wb>0?wb:bs;
    }
    @Override public void onListenerConnected() {
        super.onListenerConnected(); instance=this; connected=true; readError=false; refresh();
    }
    @Override public void onListenerDisconnected() {
        connected=false; instance=null; pending.clear(); summaries.clear(); waCount=wbCount=0;
        super.onListenerDisconnected(); maintain(this,false);
    }
    @Override public void onNotificationPosted(StatusBarNotification n) {
        if(supported(n)) { lastEvent=SystemClock.elapsedRealtime(); add(n); publish(); }
    }
    @Override public void onNotificationRemoved(StatusBarNotification n) {
        if(supported(n)) { lastEvent=SystemClock.elapsedRealtime(); pending.remove(n.getKey()); summaries.remove(n.getKey()); publish(); }
    }
    private void refresh() {
        if(!connected) return;
        try {
            StatusBarNotification[] active=getActiveNotifications();
            if(active==null) { readError=true; return; }
            pending.clear(); summaries.clear();
            for(StatusBarNotification n:active) add(n);
            readError=false; publish();
        } catch(RuntimeException e) { readError=true; }
    }
    @Override public void onDestroy() {
        if(instance==this) { instance=null; connected=false; waCount=wbCount=0; }
        super.onDestroy();
    }
}
