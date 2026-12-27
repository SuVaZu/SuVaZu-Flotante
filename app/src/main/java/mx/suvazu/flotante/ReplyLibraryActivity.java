package mx.suvazu.flotante;

import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;

public final class ReplyLibraryActivity extends Activity {
    private static final int BG=0xFF18232D,CARD=0xFF293946,FIELD=0xFF101C25,WHITE=0xFFF5F7F9,MUTED=0xFFB4C3CE,GOLD=0xFFFFD36B,GREEN=0xFF90E0AA,TEAL=0xFF285747;
    private static final int PICK=310;
    private LinearLayout root,list,attachmentList,filterRow;
    private ReplyLibrary library;
    private String filter="",query="";
    private ReplyLibrary.Entry draft;
    private final ArrayList<ReplyLibrary.Attachment> imported=new ArrayList<>();
    private EditText titleField,categoryField,variantField,bodyField;
    private CheckBox favoriteField;
    private boolean busy,detail,categoryPage;
    private int visibleLimit=20;
    private TextView importStatus;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);library=new ReplyLibrary(this);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);getWindow().getDecorView().setSystemUiVisibility(0);
        if(Build.VERSION.SDK_INT>=29)getWindow().setNavigationBarContrastEnforced(false);
        if(state!=null){
            filter=state.getString("filter","");query=state.getString("query","");visibleLimit=state.getInt("visibleLimit",20);categoryPage=state.getBoolean("categoryPage",false);
            try{String json=state.getString("draft");if(json!=null)draft=ReplyLibrary.Entry.parse(new org.json.JSONObject(json));
                String raw=state.getString("imported");if(raw!=null){org.json.JSONArray arr=new org.json.JSONArray(raw);for(int i=0;i<arr.length();i++)imported.add(ReplyLibrary.Attachment.parse(arr.getJSONObject(i)));}
            }catch(org.json.JSONException ignored){}
        }
        if(draft!=null)editor();else home();
    }
    @Override protected void onSaveInstanceState(Bundle out){
        super.onSaveInstanceState(out);out.putString("filter",filter);out.putString("query",query);out.putInt("visibleLimit",visibleLimit);out.putBoolean("categoryPage",categoryPage);
        if(draft!=null)try{captureDraft();out.putString("draft",draft.json().toString());org.json.JSONArray a=new org.json.JSONArray();for(ReplyLibrary.Attachment f:imported)a.put(f.json());out.putString("imported",a.toString());}catch(org.json.JSONException ignored){}
    }
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable bg(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private TextView text(String s,int size,int color,boolean bold){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);if(bold)v.setTypeface(android.graphics.Typeface.DEFAULT,android.graphics.Typeface.BOLD);return v;}
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private void space(LinearLayout parent,int h){View v=new View(this);parent.addView(v,new LinearLayout.LayoutParams(1,dp(h)));}
    private Button button(String label,int fill,int color,Runnable action){
        Button b=new Button(this);b.setAllCaps(false);b.setText(label);b.setTextSize(14);b.setTextColor(color);b.setTypeface(android.graphics.Typeface.DEFAULT,android.graphics.Typeface.BOLD);b.setMinWidth(0);b.setMinimumWidth(0);b.setMinHeight(0);b.setMinimumHeight(0);b.setPadding(dp(10),0,dp(10),0);b.setBackground(bg(fill,12));b.setOnClickListener(v->action.run());return b;
    }
    private void wide(LinearLayout parent,String label,int fill,int color,Runnable action){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(49));p.topMargin=dp(9);parent.addView(button(label,fill,color,action),p);
    }
    private void action(LinearLayout parent,String label,int fill,int color,Runnable action){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(43),1);p.setMargins(dp(3),0,dp(3),0);parent.addView(button(label,fill,color,action),p);
    }
    private EditText field(String value,String hint,boolean multi){
        EditText e=new EditText(this);e.setTextColor(WHITE);e.setHintTextColor(MUTED);e.setTextSize(16);e.setPadding(dp(14),dp(12),dp(14),dp(12));e.setBackground(bg(FIELD,12));e.setInputType(android.text.InputType.TYPE_CLASS_TEXT|(multi?android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE|android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES:0));e.setSingleLine(!multi);if(multi){e.setMinLines(4);e.setGravity(Gravity.TOP|Gravity.START);}
        e.setText(value);e.setHint(hint);return e;
    }
    private void screen(String heading,String subtitle,Runnable back){
        root=column();root.setPadding(dp(20),dp(18),dp(20),dp(24));root.setBackgroundColor(BG);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(BG);scroll.addView(root,new ScrollView.LayoutParams(-1,-2));setContentView(scroll);
        root.setFocusableInTouchMode(true);root.requestFocus();
        if(Build.VERSION.SDK_INT>=35){root.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets b=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());root.setPadding(dp(20)+b.left,dp(18)+b.top,dp(20)+b.right,dp(24)+b.bottom);return i;});root.requestApplyInsets();}
        LinearLayout head=row();head.addView(button("‹",CARD,GOLD,back),new LinearLayout.LayoutParams(dp(44),dp(44)));
        LinearLayout names=column();names.setPadding(dp(14),0,0,0);names.addView(text(heading,25,WHITE,true));if(!subtitle.isEmpty())names.addView(text(subtitle,13,MUTED,false));head.addView(names,new LinearLayout.LayoutParams(0,-2,1));root.addView(head);space(root,16);
    }
    private void home(){
        detail=false;categoryPage=false;draft=null;imported.clear();
        ArrayList<ReplyLibrary.Entry> entries=library.load();
        screen("Respuestas rápidas",Math.min(entries.size(),ReplyLibrary.MAX_NORMAL)+"/10 disponibles",this::finish);
        if(entries.size()<ReplyLibrary.MAX_NORMAL)wide(root,"＋  Nueva respuesta",GOLD,BG,()->{draft=new ReplyLibrary.Entry();editor();});
        if(entries.size()>ReplyLibrary.MAX_NORMAL){TextView legacy=text("Se conservan tus respuestas anteriores. Las primeras 10 aparecen en el chat; organiza o elimina las demás.",13,MUTED,false);root.addView(legacy);}
        if(entries.isEmpty()){TextView empty=text("Agrega las respuestas que más utilizas.",15,MUTED,false);empty.setPadding(0,dp(22),0,0);root.addView(empty);return;}
        space(root,13);
        for(int i=0;i<entries.size();i++){
            ReplyLibrary.Entry e=entries.get(i);int position=i;
            LinearLayout card=column();card.setBackground(bg(CARD,14));card.setPadding(dp(12),dp(10),dp(12),dp(10));
            LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);cp.bottomMargin=dp(9);root.addView(card,cp);
            LinearLayout top=row();TextView number=text(String.valueOf(i+1),13,GOLD,true);number.setGravity(Gravity.CENTER);top.addView(number,new LinearLayout.LayoutParams(dp(32),dp(40)));
            LinearLayout words=column();words.addView(text(e.label(),17,WHITE,true));if(!e.body.isEmpty()){TextView preview=text(e.body,14,MUTED,false);preview.setMaxLines(2);preview.setEllipsize(TextUtils.TruncateAt.END);words.addView(preview);}
            if(!e.files.isEmpty())words.addView(text("▧ "+e.files.size()+" archivo(s)",12,GREEN,true));
            top.addView(words,new LinearLayout.LayoutParams(0,-2,1));
            Button edit=button("✎",FIELD,GOLD,()->edit(e));edit.setContentDescription("Editar "+e.label());top.addView(edit,new LinearLayout.LayoutParams(dp(42),dp(40)));card.addView(top);
            LinearLayout controls=row();card.addView(controls);
            Button up=button("↑",FIELD,GOLD,()->{library.moveNormal(e.id,-1);home();});up.setContentDescription("Subir respuesta");up.setEnabled(position>0);
            Button down=button("↓",FIELD,GOLD,()->{library.moveNormal(e.id,1);home();});down.setContentDescription("Bajar respuesta");down.setEnabled(position<entries.size()-1);
            controls.addView(up,new LinearLayout.LayoutParams(dp(42),dp(38)));LinearLayout.LayoutParams downp=new LinearLayout.LayoutParams(dp(42),dp(38));downp.leftMargin=dp(4);controls.addView(down,downp);
            action(controls,"Usar",TEAL,GREEN,()->prepare(e));action(controls,"Eliminar",0xFF583942,0xFFFFC1C1,()->new AlertDialog.Builder(this).setTitle("¿Eliminar respuesta?").setMessage(e.label()).setNegativeButton("Cancelar",null).setPositiveButton("Eliminar",(d,j)->{library.delete(e);home();}).show());
        }
    }
    private void addThumbnails(LinearLayout parent,List<ReplyLibrary.Attachment> files,int limit){
        LinearLayout tiles=row();LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(-1,dp(80));tp.topMargin=dp(5);tp.bottomMargin=dp(7);parent.addView(tiles,tp);
        for(int i=0;i<Math.min(limit,files.size());i++){
            ReplyLibrary.Attachment f=files.get(i);
            FrameLayout tile=new FrameLayout(this);tile.setBackground(bg(FIELD,10));tile.setClipToOutline(true);
            Bitmap image=ReplyLibrary.thumbnail(this,f,160);
            if(image!=null){ImageView preview=new ImageView(this);preview.setImageBitmap(image);preview.setScaleType(ImageView.ScaleType.CENTER_CROP);tile.addView(preview,new FrameLayout.LayoutParams(-1,-1));}
            else{TextView badge=text(f.mime.equals("application/pdf")?"PDF":"▧",18,GREEN,true);badge.setGravity(Gravity.CENTER);tile.addView(badge,new FrameLayout.LayoutParams(-1,-1));}
            tile.setContentDescription(f.name);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-1,1);p.rightMargin=dp(6);tiles.addView(tile,p);
        }
        if(files.size()>limit){TextView extra=text("+"+(files.size()-limit),20,GOLD,true);extra.setGravity(Gravity.CENTER);extra.setBackground(bg(FIELD,10));tiles.addView(extra,new LinearLayout.LayoutParams(dp(45),-1));}
        if(files.size()<limit){View spacer=new View(this);tiles.addView(spacer,new LinearLayout.LayoutParams(0,-1,limit-files.size()));}
    }
    private void edit(ReplyLibrary.Entry e){try{draft=ReplyLibrary.Entry.parse(e.json());editor();}catch(org.json.JSONException ignored){toast("No se pudo editar");}}
    private void label(String label){TextView t=text(label,13,GOLD,true);t.setPadding(0,dp(13),0,dp(6));root.addView(t);}
    private void editor(){
        detail=false;categoryPage=false;screen("Editar respuesta","",this::discard);
        label("NOMBRE");titleField=field(draft.label(),"Ej. Saludo",false);root.addView(titleField);
        label("MENSAJE");bodyField=field(draft.body,"Escribe tu respuesta",true);root.addView(bodyField);
        label("ARCHIVOS · opcional");attachmentList=column();root.addView(attachmentList);renderFiles();
        wide(root,"＋  Adjuntar imagen o PDF",CARD,GREEN,this::pickFiles);importStatus=text("",13,MUTED,false);root.addView(importStatus);
        wide(root,"Guardar respuesta",GOLD,BG,this::saveDraft);wide(root,"Cancelar",CARD,MUTED,this::discard);
    }
    private void captureDraft(){
        if(draft==null||titleField==null)return;draft.name=titleField.getText().toString();draft.variant="";draft.body=bodyField.getText().toString();
    }
    private void renderFiles(){
        attachmentList.removeAllViews();
        for(ReplyLibrary.Attachment f:draft.files){
            LinearLayout line=row();line.setPadding(dp(9),dp(6),dp(9),dp(6));line.setBackground(bg(CARD,10));
            if(f.mime.startsWith("image/")){
                ImageView photo=new ImageView(this);photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
                photo.setImageBitmap(ReplyLibrary.thumbnail(this,f,120));
                line.addView(photo,new LinearLayout.LayoutParams(dp(48),dp(48)));
            }else line.addView(text("PDF",12,GREEN,true),new LinearLayout.LayoutParams(dp(42),-2));
            TextView filename=text(f.name,13,WHITE,false);filename.setPadding(dp(8),0,dp(6),0);filename.setMaxLines(2);line.addView(filename,new LinearLayout.LayoutParams(0,-2,1));
            Button remove=button("×",FIELD,0xFFFFB5B5,()->{if(busy)return;draft.files.remove(f);renderFiles();});remove.setContentDescription("Quitar "+f.name);line.addView(remove,new LinearLayout.LayoutParams(dp(41),dp(41)));
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(5);attachmentList.addView(line,p);
        }
    }
    private void pickFiles(){
        if(busy)return;if(draft.files.size()>=ReplyLibrary.MAX_ATTACHMENTS){toast("Máximo 12 archivos por respuesta");return;}
        Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"image/*","application/pdf"}).putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);
        try{startActivityForResult(pick,PICK);}catch(RuntimeException e){toast("No se pudo abrir el selector de archivos");}
    }
    @Override protected void onActivityResult(int req,int result,Intent data){
        super.onActivityResult(req,result,data);if(req!=PICK||result!=RESULT_OK||data==null||draft==null||busy)return;
        ArrayList<Uri> uris=new ArrayList<>();if(data.getClipData()!=null){for(int i=0;i<data.getClipData().getItemCount();i++){Uri u=data.getClipData().getItemAt(i).getUri();if(u!=null&&!uris.contains(u))uris.add(u);}}else if(data.getData()!=null)uris.add(data.getData());
        int allowed=Math.min(ReplyLibrary.MAX_ATTACHMENTS-draft.files.size(),uris.size());if(allowed<=0)return;
        busy=true;importStatus.setText("Guardando archivos…");
        new Thread(()->{
            ArrayList<ReplyLibrary.Attachment> files=new ArrayList<>();String problem="";
            for(int i=0;i<allowed;i++)try{files.add(library.importFile(uris.get(i)));}catch(Exception e){problem=e.getMessage();}
            if(allowed<uris.size())problem="Máximo 12 archivos por respuesta";
            final String message=problem;
            runOnUiThread(()->{busy=false;if(isDestroyed()||draft==null){library.cleanup(files);return;}draft.files.addAll(files);imported.addAll(files);renderFiles();importStatus.setText(message.isEmpty()?files.size()+" archivo(s) incorporado(s)":message);});
        },"SuVaZu-import").start();
    }
    private void saveDraft(){
        if(busy){toast("Espera a que termine la importación");return;}captureDraft();draft.name=draft.name.trim();
        if(draft.name.isEmpty()){titleField.setError("Escribe un nombre");return;}
        if(draft.body.trim().isEmpty()&&draft.files.isEmpty()){toast("Agrega texto o un archivo");return;}
        try{library.put(draft);}catch(IllegalArgumentException ex){toast(ex.getMessage());return;}
        library.cleanup(imported);home();toast("Respuesta guardada");
    }
    private void discard(){
        if(busy){toast("Espera a que termine la importación");return;}
        new AlertDialog.Builder(this).setTitle("¿Salir sin guardar?").setNegativeButton("Seguir editando",null).setPositiveButton("Salir",(d,i)->{library.cleanup(imported);home();}).show();
    }
    private void prepare(ReplyLibrary.Entry e){
        detail=true;categoryPage=false;screen(e.label(),"",this::home);
        ArrayList<String> fields=ReplyLogic.fields(e.body);LinkedHashMap<String,EditText> inputs=new LinkedHashMap<>();
        for(String variable:fields){label(variable.toUpperCase(Locale.ROOT));EditText f=field("","Completar "+variable,false);inputs.put(variable,f);root.addView(f);}
        label("VISTA PREVIA");EditText preview=field(e.body,"Sin texto",true);root.addView(preview);
        if(!inputs.isEmpty())wide(root,"Completar mensaje",CARD,GOLD,()->{try{Map<String,String> vals=new HashMap<>();for(Map.Entry<String,EditText> item:inputs.entrySet())vals.put(item.getKey(),item.getValue().getText().toString());preview.setText(ReplyLogic.render(e.body,vals));}catch(IllegalArgumentException ex){toast(ex.getMessage());}});
        if(!e.files.isEmpty()){label("ARCHIVOS");addThumbnails(root,e.files,3);for(ReplyLibrary.Attachment f:e.files){TextView t=text("▧  "+f.name,14,GREEN,false);t.setPadding(0,dp(5),0,dp(5));root.addView(t);}}
        wide(root,"Copiar texto",CARD,WHITE,()->{String s=preview.getText().toString();if(valid(s,false)){((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("FLAY",s));toast("Texto copiado");}});
        wide(root,e.files.isEmpty()?"Compartir mensaje":"Compartir archivos y texto",TEAL,GREEN,()->{String s=preview.getText().toString();if(valid(s,!e.files.isEmpty())&&!ReplyLibrary.share(this,s,e.files))toast("No se pudo compartir");});
    }
    private boolean valid(String s,boolean attachment){if(!ReplyLogic.fields(s).isEmpty()){toast("Completa los campos antes de usar la respuesta");return false;}if(!attachment&&s.trim().isEmpty()){toast("No hay texto");return false;}return true;}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    @Override protected void onResume(){super.onResume();OverlayService.beginManagement(this);}
    @Override protected void onPause(){OverlayService.endManagement(this);super.onPause();}
    @Override public void onBackPressed(){if(draft!=null)discard();else if(detail||categoryPage)home();else super.onBackPressed();}
}
