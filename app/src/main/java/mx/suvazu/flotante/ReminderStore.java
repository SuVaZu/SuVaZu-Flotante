package mx.suvazu.flotante;
import android.app.*;
import android.content.*;
import android.os.Build;
import org.json.*;
import java.util.*;
/** Local reminders. An inexact wakeup works independently of the floating panel. */
final class ReminderStore {
    static final String WAKE="mx.suvazu.flotante.REMINDER_WAKE", DONE="mx.suvazu.flotante.REMINDER_DONE";
    static final String CHANNEL="flay_reminders";
    static class Entry {
        final String id,title;final long time;final boolean due;
        Entry(String i,String t,long a,boolean d){id=i;title=t;time=a;due=d;}
    }
    private static android.content.SharedPreferences prefs(Context c){return c.getSharedPreferences("flay_reminders",0);}
    static synchronized List<Entry> all(Context c){
        ArrayList<Entry> out=new ArrayList<>();
        try{JSONArray a=new JSONArray(prefs(c).getString("entries","[]"));for(int i=0;i<a.length();i++){JSONObject o=a.getJSONObject(i);out.add(new Entry(o.getString("id"),o.getString("title"),o.getLong("time"),o.optBoolean("due")));}}catch(JSONException ignored){}
        out.sort(Comparator.comparingLong(e->e.time));return out;
    }
    private static void save(Context c,List<Entry> entries){
        JSONArray a=new JSONArray();long next=Long.MAX_VALUE;for(Entry e:entries)try{
            a.put(new JSONObject().put("id",e.id).put("title",e.title).put("time",e.time).put("due",e.due));if(!e.due)next=Math.min(next,e.time);
        }catch(JSONException ignored){}
        prefs(c).edit().putString("entries",a.toString()).putLong("next",next).commit();
    }
    static synchronized Entry find(Context c,String id){for(Entry e:all(c))if(e.id.equals(id))return e;return null;}
    static synchronized boolean add(Context c,String title,long time){
        if(title.trim().isEmpty()||time<=System.currentTimeMillis())return false;
        List<Entry> a=all(c);if(a.size()>=100)return false;a.add(new Entry(UUID.randomUUID().toString(),title.trim(),time,false));save(c,a);schedule(c);return true;
    }
    static synchronized void remove(Context c,String id){
        List<Entry> a=all(c);a.removeIf(e->e.id.equals(id));save(c,a);
        NotificationManager nm=c.getSystemService(NotificationManager.class);if(nm!=null)nm.cancel("flay:"+id,1701);schedule(c);
    }
    static void tick(Context c){if(prefs(c).getLong("next",Long.MAX_VALUE)<=System.currentTimeMillis())process(c);}
    static synchronized void process(Context c){
        List<Entry> a=all(c);ArrayList<Entry> fired=new ArrayList<>();long now=System.currentTimeMillis();
        for(int i=0;i<a.size();i++){Entry e=a.get(i);if(!e.due&&e.time<=now){Entry d=new Entry(e.id,e.title,e.time,true);a.set(i,d);fired.add(d);}}
        save(c,a);for(Entry d:fired)notifyDue(c,d);schedule(c);
    }
    private static void notifyDue(Context c,Entry e){
        NotificationManager nm=c.getSystemService(NotificationManager.class);if(nm==null)return;
        NotificationChannel channel=new NotificationChannel(CHANNEL,"Recordatorios de FLAY",NotificationManager.IMPORTANCE_HIGH);channel.enableVibration(true);nm.createNotificationChannel(channel);
        Intent done=new Intent(c,ReminderReceiver.class).setAction(DONE).setData(android.net.Uri.parse("flay-reminder:"+e.id)).putExtra("id",e.id);
        PendingIntent acknowledge=PendingIntent.getBroadcast(c,0,done,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Intent open=new Intent(c,MainActivity.class);
        PendingIntent pi=PendingIntent.getActivity(c,0,open,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n=new Notification.Builder(c,CHANNEL).setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle(e.title).setContentText("Recordatorio de FLAY").setContentIntent(pi).setOngoing(true).setOnlyAlertOnce(true).addAction(new Notification.Action.Builder(null,"Atendido",acknowledge).build()).build();
        try{nm.notify("flay:"+e.id,1701,n);}catch(SecurityException ignored){}
    }
    static synchronized void schedule(Context c){
        AlarmManager am=c.getSystemService(AlarmManager.class);if(am==null)return;
        PendingIntent pi=PendingIntent.getBroadcast(c,1,new Intent(c,ReminderReceiver.class).setAction(WAKE),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        am.cancel(pi);long next=prefs(c).getLong("next",Long.MAX_VALUE);
        if(next!=Long.MAX_VALUE)try{am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,Math.max(next,System.currentTimeMillis()+1000),pi);}catch(RuntimeException ignored){}
    }
}
