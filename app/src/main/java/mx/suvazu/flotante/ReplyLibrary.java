package mx.suvazu.flotante;

import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import java.io.*;
import java.util.*;
import org.json.*;

final class ReplyLibrary {
    static final long MAX_FILE=25L*1024*1024;
    static final int MAX_ATTACHMENTS=12;
    static final String AUTHORITY="mx.suvazu.flotante.library";
    static final class Attachment {
        final String id,name,mime;final long size;
        Attachment(String i,String n,String m,long s){id=i;name=n;mime=m;size=s;}
        Uri uri(){return new Uri.Builder().scheme("content").authority(AUTHORITY).appendPath(id).appendPath(name).appendPath(mime).build();}
        JSONObject json() throws JSONException{return new JSONObject().put("id",id).put("name",name).put("mime",mime).put("size",size);}
        static Attachment parse(JSONObject j)throws JSONException{return new Attachment(j.getString("id"),j.getString("name"),j.getString("mime"),j.optLong("size"));}
    }
    static final class Entry {
        String id=UUID.randomUUID().toString(),name="",category="General",variant="",body="";
        boolean favorite;
        final ArrayList<Attachment> files=new ArrayList<>();
        String label(){return variant.trim().isEmpty()?name:name+" · "+variant;}
        Entry duplicate(){Entry e=new Entry();e.name=name;e.category=category;e.variant=variant;e.body=body;e.favorite=favorite;e.files.addAll(files);return e;}
        JSONObject json()throws JSONException{JSONArray a=new JSONArray();for(Attachment f:files)a.put(f.json());return new JSONObject().put("id",id).put("name",name).put("category",category).put("variant",variant).put("body",body).put("favorite",favorite).put("files",a);}
        static Entry parse(JSONObject j)throws JSONException{
            Entry e=new Entry();e.id=j.getString("id");e.name=j.getString("name");e.category=j.optString("category","General");e.variant=j.optString("variant");e.body=j.optString("body");e.favorite=j.optBoolean("favorite");
            JSONArray files=j.optJSONArray("files");if(files!=null)for(int i=0;i<files.length();i++)e.files.add(Attachment.parse(files.getJSONObject(i)));return e;
        }
    }
    private final Context app;
    private final SharedPreferences prefs;
    ReplyLibrary(Context c){app=c.getApplicationContext();prefs=app.getSharedPreferences("flotante",Context.MODE_PRIVATE);
        if(!prefs.contains("replyLibrary")){
            ArrayList<Entry> a=new ArrayList<>();String[] defaults=MessageLogic.defaults();
            String[] labels={"Confirmación","En camino","Recolección","Llegada"},cats={"Confirmaciones","En camino","Recolección","Entregas"};
            for(int i=0;i<defaults.length;i++){String body=prefs.getString("quickReply"+i,defaults[i]);if(body.trim().isEmpty())continue;Entry e=new Entry();e.name=labels[i];e.category=cats[i];e.body=body;e.favorite=true;a.add(e);}
            saveAll(a);
        }
    }
    ArrayList<Entry> load(){ArrayList<Entry> a=new ArrayList<>();try{JSONArray j=new JSONArray(prefs.getString("replyLibrary","[]"));for(int i=0;i<j.length();i++)a.add(Entry.parse(j.getJSONObject(i)));}catch(JSONException ignored){}return a;}
    void saveAll(List<Entry> a){JSONArray j=new JSONArray();for(Entry e:a)try{j.put(e.json());}catch(JSONException ignored){}prefs.edit().putString("replyLibrary",j.toString()).apply();}
    Entry get(String id){for(Entry e:load())if(e.id.equals(id))return e;return null;}
    void put(Entry e){ArrayList<Entry> a=load();int index=-1;for(int i=0;i<a.size();i++)if(a.get(i).id.equals(e.id)){index=i;break;}
        if(index>=0){Entry old=a.set(index,e);saveAll(a);cleanup(old.files);}else{a.add(e);saveAll(a);}
    }
    void delete(Entry e){ArrayList<Entry> a=load();a.removeIf(x->x.id.equals(e.id));saveAll(a);cleanup(e.files);}
    void cleanup(Collection<Attachment> candidates){HashSet<String> used=new HashSet<>();for(Entry e:load())for(Attachment f:e.files)used.add(f.id);for(Attachment f:candidates)if(!used.contains(f.id))file(app,f.id).delete();}
    ArrayList<String> categories(){TreeSet<String> set=new TreeSet<>(String.CASE_INSENSITIVE_ORDER);for(Entry e:load())set.add(e.category);return new ArrayList<>(set);}
    ArrayList<Entry> query(String filter,String search){
        ArrayList<Entry> out=new ArrayList<>();String q=search.trim().toLowerCase(Locale.ROOT);
        for(Entry e:load())if((filter.isEmpty()||filter.equals("*")&&e.favorite||e.category.equalsIgnoreCase(filter))&&(e.label()+" "+e.category+" "+e.body).toLowerCase(Locale.ROOT).contains(q))out.add(e);
        out.sort((a,b)->{int f=Boolean.compare(b.favorite,a.favorite);return f!=0?f:a.label().compareToIgnoreCase(b.label());});return out;
    }
    static File file(Context c,String id){
        if(id==null||!id.matches("[0-9a-f-]{36}"))throw new IllegalArgumentException("Archivo inválido");
        return new File(new File(c.getFilesDir(),"reply-assets"),id);
    }
    Attachment importFile(Uri uri)throws IOException{
        String mime=app.getContentResolver().getType(uri);
        if(mime==null||!mime.startsWith("image/")&&!mime.equals("application/pdf"))throw new IOException("Solo imágenes o PDF");
        String name="Archivo";long declared=-1;
        try(Cursor cursor=app.getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE},null,null,null)){
            if(cursor!=null&&cursor.moveToFirst()){if(!cursor.isNull(0))name=cursor.getString(0);if(!cursor.isNull(1))declared=cursor.getLong(1);}
        }catch(RuntimeException ignored){}
        if(declared>MAX_FILE)throw new IOException("Máximo 25 MB por archivo");
        name=name.replaceAll("[\\r\\n/\\\\]","_");if(name.length()>150)name=name.substring(0,150);
        String id=UUID.randomUUID().toString();File dst=file(app,id);File dir=dst.getParentFile();if(!dir.exists()&&!dir.mkdirs())throw new IOException("No se pudo guardar");
        long size=0;
        try(InputStream in=app.getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(dst)){
            if(in==null)throw new IOException("Archivo no disponible");byte[] b=new byte[32768];int count;
            while((count=in.read(b))!=-1){size+=count;if(size>MAX_FILE)throw new IOException("Máximo 25 MB por archivo");out.write(b,0,count);}
            if(size==0)throw new IOException("Archivo vacío");
        }catch(Exception e){dst.delete();throw new IOException(e.getMessage()==null?"No se pudo importar":e.getMessage(),e);}
        return new Attachment(id,name,mime,size);
    }
    static android.graphics.Bitmap thumbnail(Context context,Attachment f,int max){
        if(!f.mime.startsWith("image/"))return null;
        try{
            String path=file(context,f.id).getPath();
            android.graphics.BitmapFactory.Options bounds=new android.graphics.BitmapFactory.Options();
            bounds.inJustDecodeBounds=true;android.graphics.BitmapFactory.decodeFile(path,bounds);
            if(bounds.outWidth<=0||bounds.outHeight<=0)return null;
            android.graphics.BitmapFactory.Options opts=new android.graphics.BitmapFactory.Options();
            opts.inSampleSize=1;while(Math.max(bounds.outWidth,bounds.outHeight)/opts.inSampleSize>max*2)opts.inSampleSize*=2;
            return android.graphics.BitmapFactory.decodeFile(path,opts);
        }catch(RuntimeException e){return null;}
    }
    static boolean share(Context context,String text,List<Attachment> files){
        try{
            Intent i=new Intent(files.size()>1?Intent.ACTION_SEND_MULTIPLE:Intent.ACTION_SEND);
            if(files.isEmpty()){i.setType("text/plain");i.putExtra(Intent.EXTRA_TEXT,text);}
            else{
                ArrayList<Uri> uris=new ArrayList<>();String mime=files.get(0).mime;
                for(Attachment f:files){if(!file(context,f.id).isFile())return false;uris.add(f.uri());if(!f.mime.equals(mime))mime= mime.startsWith("image/")&&f.mime.startsWith("image/")?"image/*":"*/*";}
                i.setType(mime);if(!text.trim().isEmpty())i.putExtra(Intent.EXTRA_TEXT,text);
                if(uris.size()==1)i.putExtra(Intent.EXTRA_STREAM,uris.get(0));else i.putParcelableArrayListExtra(Intent.EXTRA_STREAM,uris);
                ClipData clip=ClipData.newUri(context.getContentResolver(),"SuVaZu",uris.get(0));for(int n=1;n<uris.size();n++)clip.addItem(new ClipData.Item(uris.get(n)));
                i.setClipData(clip);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            }
            Intent chooser=Intent.createChooser(i,"Compartir respuesta");chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(chooser);return true;
        }catch(RuntimeException e){return false;}
    }
}
