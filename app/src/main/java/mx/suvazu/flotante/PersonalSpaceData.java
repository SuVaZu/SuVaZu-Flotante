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
    static PersonalSpaceData get(Context context){
        if(instance==null)instance=new PersonalSpaceData(context);
        return instance;
    }
}
