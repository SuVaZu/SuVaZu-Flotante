package mx.suvazu.flotante;

import android.app.Notification;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

/** Only package identity and active-notification counts. Never reads message text. */
public class WhatsAppNotifications extends NotificationListenerService {
    public static final String WA="com.whatsapp";
    public static final String WB="com.whatsapp.w4b";
    public static volatile int waCount=0, wbCount=0;
    private boolean connected;
    private static boolean supported(StatusBarNotification n) {
        return n!=null && (WA.equals(n.getPackageName()) || WB.equals(n.getPackageName()));
    }
    @Override public void onListenerConnected() {
        super.onListenerConnected();
        connected=true;
        refresh();
    }
    @Override public void onListenerDisconnected() {
        connected=false;
        waCount=wbCount=0;
        super.onListenerDisconnected();
    }
    @Override public void onNotificationPosted(StatusBarNotification n) { if(supported(n)) refresh(); }
    @Override public void onNotificationRemoved(StatusBarNotification n) { if(supported(n)) refresh(); }
    private void refresh() {
        if(!connected) return;
        int wa=0,wb=0,waSummary=0,wbSummary=0;
        try {
            StatusBarNotification[] active=getActiveNotifications();
            if(active!=null) for(StatusBarNotification n:active) {
                if(!supported(n) || n.isOngoing()) continue;
                boolean summary=(n.getNotification().flags & Notification.FLAG_GROUP_SUMMARY)!=0;
                if(WA.equals(n.getPackageName())) { if(summary) waSummary++; else wa++; }
                else { if(summary) wbSummary++; else wb++; }
            }
            waCount=wa>0?wa:waSummary;
            wbCount=wb>0?wb:wbSummary;
        } catch (RuntimeException e) { waCount=wbCount=0; }
    }
}
