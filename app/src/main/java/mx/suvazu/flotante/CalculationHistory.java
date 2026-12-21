package mx.suvazu.flotante;
import android.content.SharedPreferences;
import org.json.*;
import java.util.*;

final class CalculationHistory {
    static final class Entry {
        final String id,expression,result;final long time;
        Entry(String i,String e,String r,long t){id=i;expression=e;result=r;time=t;}
    }
    private final SharedPreferences prefs;
    final ArrayList<Entry> entries=new ArrayList<>();
    CalculationHistory(SharedPreferences p){prefs=p;
        try{JSONArray a=new JSONArray(p.getString("calculatorHistory","[]"));for(int i=0;i<a.length();i++){
            JSONObject j=a.getJSONObject(i);entries.add(new Entry(j.getString("id"),j.getString("expression"),j.getString("result"),j.getLong("time")));
        }}catch(JSONException ignored){}
    }
    void record(String expression,String result){entries.add(0,new Entry(UUID.randomUUID().toString(),expression,result,System.currentTimeMillis()));save();}
    void remove(Entry e){entries.remove(e);save();}
    void clear(){entries.clear();save();}
    private void save(){JSONArray a=new JSONArray();for(Entry e:entries)try{a.put(new JSONObject().put("id",e.id).put("expression",e.expression).put("result",e.result).put("time",e.time));}catch(JSONException ignored){}prefs.edit().putString("calculatorHistory",a.toString()).apply();}
}
