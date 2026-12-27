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
    static final int MAX_NORMAL=10;
    static final String AUTHORITY="mx.suvazu.flotante.library";
    static final class Attachment {
        final String id,name,mime;final long size;
        Attachment(String i,String n,String m,long s){id=i;name=n;mime=m;size=s;}
        Uri uri(){return new Uri.Builder().scheme("content").authority(AUTHORITY).appendPath(id).appendPath(name).appendPath(mime).build();}
        JSONObject json() throws JSONException{return new JSONObject().put("id",id).put("name",name).put("mime",mime).put("size",size);}
        static Attachment parse(JSONObject j)throws JSONException{return new Attachment(j.getString("id"),j.getString("name"),j.getString("mime"),j.optLong("size"));}
    }
    static final class Entry {
        String id=UUID.randomUUID().toString(),name="",category="",variant="",body="";
        boolean favorite;
        final ArrayList<Attachment> files=new ArrayList<>();
        String label(){return variant.trim().isEmpty()?name:name+" · "+variant;}
        Entry duplicate(){Entry e=new Entry();e.name=name;e.category=category;e.variant=variant;e.body=body;e.favorite=favorite;e.files.addAll(files);return e;}
        JSONObject json()throws JSONException{JSONArray a=new JSONArray();for(Attachment f:files)a.put(f.json());return new JSONObject().put("id",id).put("name",name).put("category",category).put("variant",variant).put("body",body).put("favorite",favorite).put("files",a);}
        static Entry parse(JSONObject j)throws JSONException{
            Entry e=new Entry();e.id=j.getString("id");e.name=j.getString("name");e.category=CategoryLogic.normalize(j.optString("category","General"));e.variant=j.optString("variant");e.body=j.optString("body");e.favorite=j.optBoolean("favorite");
            JSONArray files=j.optJSONArray("files");if(files!=null)for(int i=0;i<files.length();i++)e.files.add(Attachment.parse(files.getJSONObject(i)));return e;
        }
    }
    private final Context app;
    private final SharedPreferences prefs;
    ReplyLibrary(Context c){app=c.getApplicationContext();prefs=app.getSharedPreferences("flotante",Context.MODE_PRIVATE);
        if(!prefs.contains("replyLibrary")){
            ArrayList<Entry> a=new ArrayList<>();
            // Fresh installs have no suggested responses. Only migrate explicitly saved legacy drafts.
            for(int i=0;i<4;i++)if(prefs.contains("quickReply"+i)){
                String body=prefs.getString("quickReply"+i,"");if(body.trim().isEmpty())continue;
                Entry e=new Entry();e.name="Respuesta "+(i+1);e.category=CategoryLogic.GENERAL;e.body=body;a.add(e);
            }
            saveState(a,categoryNames(a));
        }
    }
    ArrayList<Entry> load(){ArrayList<Entry> a=new ArrayList<>();try{JSONArray j=new JSONArray(prefs.getString("replyLibrary","[]"));for(int i=0;i<j.length();i++)a.add(Entry.parse(j.getJSONObject(i)));}catch(JSONException ignored){}return a;}
    private ArrayList<String> storedCategories(){
        ArrayList<String> out=new ArrayList<>();
        try{JSONArray j=new JSONArray(prefs.getString("replyCategories","[]"));for(int i=0;i<j.length();i++)out.add(j.getString(i));}catch(JSONException ignored){}
        return out;
    }
    private ArrayList<String> categoryNames(List<Entry> entries){
        ArrayList<String> names=new ArrayList<>();for(Entry e:entries)names.add(e.category);
        return CategoryLogic.known(storedCategories(),names);
    }
    private void saveState(List<Entry> a,Collection<String> categories){
        JSONArray j=new JSONArray(),cats=new JSONArray();
        ArrayList<String> entryNames=new ArrayList<>();for(Entry e:a)entryNames.add(e.category);
        ArrayList<String> names=CategoryLogic.known(categories,entryNames);
        for(String name:names)cats.put(name);
        for(Entry e:a)try{
            String canonical=CategoryLogic.find(names,e.category);
            e.category=canonical==null?CategoryLogic.GENERAL:canonical;
            j.put(e.json());
        }catch(JSONException ex){throw new IllegalStateException("No se pudo guardar la respuesta",ex);}
        prefs.edit().putString("replyCategories",cats.toString()).putString("replyLibrary",j.toString()).apply();
    }
    Entry get(String id){for(Entry e:load())if(e.id.equals(id))return e;return null;}
    void put(Entry e){
        ArrayList<Entry> a=load();ArrayList<String> cats=categoryNames(a);
        e.category=CategoryLogic.normalize(e.category);
        String canonical=CategoryLogic.find(cats,e.category);
        if(canonical!=null)e.category=canonical;else cats.add(e.category);
        int index=-1;for(int i=0;i<a.size();i++)if(a.get(i).id.equals(e.id)){index=i;break;}
        if(index<0&&a.size()>=MAX_NORMAL)throw new IllegalArgumentException("Máximo 10 respuestas rápidas");
        if(index>=0){Entry old=a.set(index,e);saveState(a,cats);cleanup(old.files);}else{a.add(e);saveState(a,cats);}
    }
    /** Existing entries above the new limit remain available for management, never deleted automatically. */
    ArrayList<Entry> normalEntries(){ArrayList<Entry> a=load();return new ArrayList<>(a.subList(0,Math.min(a.size(),MAX_NORMAL)));}
    void moveNormal(String id,int direction){
        ArrayList<Entry> a=load();for(int i=0;i<a.size();i++)if(a.get(i).id.equals(id)){
            int target=i+direction;if(target>=0&&target<a.size()){Collections.swap(a,i,target);saveState(a,categoryNames(a));}return;
        }
    }
    void delete(Entry e){
        ArrayList<Entry> a=load();ArrayList<String> cats=categoryNames(a);
        a.removeIf(x->x.id.equals(e.id));saveState(a,cats);cleanup(e.files);
    }
    void cleanup(Collection<Attachment> candidates){HashSet<String> used=new HashSet<>();for(Entry e:load())for(Attachment f:e.files)used.add(f.id);for(Attachment f:candidates)if(!used.contains(f.id))file(app,f.id).delete();}
    ArrayList<String> categories(){return categoryNames(load());}
    // General is an internal fallback, not a suggested category shown in an empty library.
    ArrayList<String> displayCategories(){ArrayList<String> names=categories();if(categoryCount(CategoryLogic.GENERAL)==0)names.removeIf(c->CategoryLogic.same(c,CategoryLogic.GENERAL));return names;}
    int categoryCount(String name){int count=0;for(Entry e:load())if(CategoryLogic.same(e.category,name))count++;return count;}
    String createCategory(String input){
        ArrayList<Entry> a=load();ArrayList<String> cats=categoryNames(a);
        String name=CategoryLogic.createName(cats,input);
        cats.add(name);saveState(a,cats);return name;
    }
    String renameCategory(String source,String input){
        ArrayList<Entry> a=load();ArrayList<String> cats=categoryNames(a);
        String name=CategoryLogic.renameName(cats,source,input);
        cats.removeIf(c->CategoryLogic.same(c,source));cats.add(name);
        for(Entry e:a)e.category=CategoryLogic.afterRename(e.category,source,name);
        saveState(a,cats);return name;
    }
    int deleteCategory(String name,boolean deleteResponses){
        ArrayList<Entry> a=load();ArrayList<String> cats=categoryNames(a);
        if(CategoryLogic.same(name,CategoryLogic.GENERAL))throw new IllegalArgumentException("General no se puede eliminar");
        if(CategoryLogic.find(cats,name)==null)throw new IllegalArgumentException("La categoría ya no existe");
        cats.removeIf(c->CategoryLogic.same(c,name));
        int count=0;ArrayList<Attachment> candidates=new ArrayList<>();
        Iterator<Entry> it=a.iterator();
        while(it.hasNext()){
            Entry e=it.next();if(!CategoryLogic.same(e.category,name))continue;
            count++;String replacement=CategoryLogic.afterDelete(e.category,name,deleteResponses);
            if(replacement==null){candidates.addAll(e.files);it.remove();}
            else e.category=replacement;
        }
        saveState(a,cats);if(deleteResponses)cleanup(candidates);return count;
    }
    void moveResponse(String id,String target){
        ArrayList<Entry> a=load();ArrayList<String> cats=categoryNames(a);String name=CategoryLogic.find(cats,target);
        if(name==null)throw new IllegalArgumentException("La categoría ya no existe");
        for(Entry e:a)if(e.id.equals(id)){e.category=name;saveState(a,cats);return;}
        throw new IllegalArgumentException("La respuesta ya no existe");
    }
    ArrayList<Entry> query(String filter,String search){
        ArrayList<Entry> out=new ArrayList<>();String q=search.trim().toLowerCase(Locale.ROOT);
        for(Entry e:load())if((filter.isEmpty()||filter.equals("*")&&e.favorite||!filter.equals("*")&&CategoryLogic.same(e.category,filter))&&(e.label()+" "+e.category+" "+e.body).toLowerCase(Locale.ROOT).contains(q))out.add(e);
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
                ClipData clip=ClipData.newUri(context.getContentResolver(),"FLAY",uris.get(0));for(int n=1;n<uris.size();n++)clip.addItem(new ClipData.Item(uris.get(n)));
                i.setClipData(clip);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            }
            Intent chooser=Intent.createChooser(i,"Compartir respuesta");chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(chooser);return true;
        }catch(RuntimeException e){return false;}
    }
}
