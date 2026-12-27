package mx.suvazu.flotante;

import android.content.Context;
import android.content.SharedPreferences;

/** Shared in the application's main process; all mutations run on the main thread. */
final class PersonalSpaceData {
    private static PersonalSpaceData instance;
    final NotesStore notes;
    final CalculationHistory history;
    private PersonalSpaceData(Context context){
        SharedPreferences prefs=context.getApplicationContext().getSharedPreferences("flotante",Context.MODE_PRIVATE);
        notes=new NotesStore(prefs);
        removeLegacyChatStorage(context);
        history=new CalculationHistory(prefs);
    }
    /** Remove only retired WA/WB storage. Keep notes, replies, app shortcuts and calculator history. */
    static void removeLegacyChatStorage(Context context){
        SharedPreferences prefs=context.getApplicationContext().getSharedPreferences("flotante",Context.MODE_PRIVATE);
        SharedPreferences.Editor editor=prefs.edit();boolean changed=false;
        for(String key:prefs.getAll().keySet())if(MessageLogic.legacyChatPreference(key)){editor.remove(key);changed=true;}
        if(changed)editor.apply();
    }
    static PersonalSpaceData get(Context context){
        if(instance==null)instance=new PersonalSpaceData(context);
        return instance;
    }
}
