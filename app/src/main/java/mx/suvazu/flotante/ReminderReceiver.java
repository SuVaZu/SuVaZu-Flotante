package mx.suvazu.flotante;
import android.content.*;
public final class ReminderReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent intent){
        if(ReminderStore.DONE.equals(intent.getAction())){String id=intent.getStringExtra("id");if(id!=null)ReminderStore.remove(c,id);}
        else ReminderStore.process(c);
    }
}
