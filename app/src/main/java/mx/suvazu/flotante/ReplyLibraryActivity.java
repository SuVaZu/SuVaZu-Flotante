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
        if(draft!=null)editor();else if(categoryPage)manageCategories();else home();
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
        if(!filter.isEmpty()&&!filter.equals("*")){
            String canonical=CategoryLogic.find(library.categories(),filter);filter=canonical==null?"":canonical;
        }
        screen("Respuestas rápidas","Biblioteca SuVaZu",this::finish);
        wide(root,"＋  Nueva respuesta",GOLD,0xFF17232C,()->{draft=new ReplyLibrary.Entry();if(!filter.isEmpty()&&!filter.equals("*"))draft.category=filter;editor();});
        wide(root,"⚙  Administrar categorías",CARD,GOLD,this::manageCategories);
        space(root,13);
        EditText search=field(query,"Buscar respuesta, menú o categoría",false);search.setTextSize(15);root.addView(search,new LinearLayout.LayoutParams(-1,dp(48)));
        space(root,12);HorizontalScrollView filters=new HorizontalScrollView(this);filters.setHorizontalScrollBarEnabled(false);filterRow=row();filters.addView(filterRow,new HorizontalScrollView.LayoutParams(-2,-2));root.addView(filters);
        list=column();space(root,12);root.addView(list);
        populateFilters();populateList();
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){query=s.toString();visibleLimit=20;populateList();}public void afterTextChanged(Editable e){}});
    }
    private void populateFilters(){
        filterRow.removeAllViews();chip("Todas","");chip("★ Favoritas","*");
        for(String cat:library.displayCategories())chip(cat,cat);
    }
    private void chip(String label,String key){
        boolean selected=filter.equals(key);Button b=button(label,selected?0xFF665431:CARD,selected?GOLD:MUTED,()->{filter=key;visibleLimit=20;populateFilters();populateList();});
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,dp(41));p.rightMargin=dp(7);filterRow.addView(b,p);
    }
    private void populateList(){
        list.removeAllViews();ArrayList<ReplyLibrary.Entry> entries=library.query(filter,query);
        if(entries.isEmpty()){TextView empty=text("No hay respuestas. Crea una con texto, fotos o PDF.",15,MUTED,false);empty.setPadding(dp(10),dp(30),dp(10),0);list.addView(empty);return;}
        for(ReplyLibrary.Entry e:entries.subList(0,Math.min(entries.size(),visibleLimit))){
            LinearLayout card=column();card.setBackground(bg(CARD,15));card.setPadding(dp(14),dp(13),dp(14),dp(13));LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);cp.bottomMargin=dp(11);list.addView(card,cp);
            LinearLayout top=row();LinearLayout names=column();names.addView(text(e.category.toUpperCase(Locale.ROOT),11,GOLD,true));names.addView(text(e.label(),18,WHITE,true));top.addView(names,new LinearLayout.LayoutParams(0,-2,1));
            top.addView(button(e.favorite?"★":"☆",e.favorite?0xFF665431:FIELD,GOLD,()->{e.favorite=!e.favorite;library.put(e);populateList();}),new LinearLayout.LayoutParams(dp(43),dp(43)));card.addView(top);
            if(!e.body.isEmpty()){TextView preview=text(e.body,15,MUTED,false);preview.setMaxLines(3);preview.setEllipsize(android.text.TextUtils.TruncateAt.END);preview.setPadding(0,dp(7),0,dp(6));card.addView(preview);}
            if(!e.files.isEmpty()){addThumbnails(card,e.files,3);TextView label=text("▧  "+e.files.size()+" archivo"+(e.files.size()==1?"":"s")+"  ·  "+e.files.get(0).name,12,GREEN,true);label.setMaxLines(2);card.addView(label);}
            space(card,9);LinearLayout controls=row();card.addView(controls);
            action(controls,"Usar",TEAL,GREEN,()->prepare(e));action(controls,"Editar",FIELD,WHITE,()->edit(e));action(controls,"⋯",FIELD,MUTED,()->more(e));
        }
        if(entries.size()>visibleLimit)wide(list,"Mostrar más respuestas",CARD,GOLD,()->{visibleLimit+=20;populateList();});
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
    private AlertDialog.Builder categoryDialog(){return new AlertDialog.Builder(this,android.R.style.Theme_Material_Dialog_Alert);}
    private void manageCategories(){
        detail=false;categoryPage=true;screen("Categorías","Administrar respuestas rápidas",this::home);
        wide(root,"＋  Nueva categoría",GOLD,BG,()->editCategory(null));space(root,15);
        if(library.displayCategories().isEmpty())root.addView(text("Aún no tienes categorías.",14,MUTED,false));
        for(String name:library.displayCategories()){
            int count=library.categoryCount(name);
            LinearLayout card=column();card.setPadding(dp(14),dp(12),dp(14),dp(12));card.setBackground(bg(CARD,15));
            LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);cp.bottomMargin=dp(11);root.addView(card,cp);
            LinearLayout top=row();TextView glyph=text("▤",23,GOLD,true);glyph.setGravity(Gravity.CENTER);top.addView(glyph,new LinearLayout.LayoutParams(dp(46),dp(48)));
            LinearLayout words=column();words.setPadding(dp(6),0,0,0);words.addView(text(name,18,WHITE,true));
            words.addView(text(count+" "+(count==1?"respuesta":"respuestas")+(CategoryLogic.same(name,CategoryLogic.GENERAL)?" · Predeterminada":""),13,MUTED,false));
            top.addView(words,new LinearLayout.LayoutParams(0,-2,1));TextView arrow=text("›",27,MUTED,true);top.addView(arrow,new LinearLayout.LayoutParams(dp(23),-2));card.addView(top);
            top.setContentDescription("Ver respuestas de "+name);
            top.setOnClickListener(v->{filter=name;query="";visibleLimit=20;home();});
            if(!CategoryLogic.same(name,CategoryLogic.GENERAL)){
                space(card,7);LinearLayout controls=row();card.addView(controls);
                action(controls,"Renombrar",FIELD,GOLD,()->editCategory(name));action(controls,"Eliminar",0xFF583942,0xFFFFC1C1,()->confirmCategoryRemoval(name));
            }
        }
    }
    private void editCategory(String source){
        boolean create=source==null;LinearLayout content=column();content.setPadding(dp(20),dp(9),dp(20),dp(6));
        EditText name=field(create?"":source,"Nombre de la categoría",false);content.addView(name);
        name.setSelection(name.length());
        AlertDialog dialog=categoryDialog().setTitle(create?"Nueva categoría":"Renombrar categoría").setView(content)
            .setNegativeButton("Cancelar",null).setPositiveButton("Guardar",null).create();
        dialog.setOnShowListener(d->{
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
                try{
                    String changed=create?library.createCategory(name.getText().toString()):library.renameCategory(source,name.getText().toString());
                    if(!create&&CategoryLogic.same(filter,source))filter=changed;
                    dialog.dismiss();manageCategories();toast(create?"Categoría creada":"Categoría actualizada");
                }catch(IllegalArgumentException ex){name.setError(ex.getMessage());}
            });
            name.requestFocus();if(dialog.getWindow()!=null)dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        });dialog.show();
    }
    private void confirmCategoryRemoval(String name){
        int count=library.categoryCount(name);
        if(count==0){
            categoryDialog().setTitle("¿Eliminar «"+name+"»?").setMessage("Esta categoría está vacía.")
                .setNegativeButton("Cancelar",null).setPositiveButton("Eliminar",(d,i)->removeCategory(name,false)).show();return;
        }
        String quantity=count+(count==1?" respuesta":" respuestas");
        categoryDialog().setTitle("Eliminar «"+name+"»")
            .setMessage("Contiene "+quantity+". ¿Qué quieres hacer con su contenido?")
            .setPositiveButton("Mover a General",(d,i)->removeCategory(name,false))
            .setNeutralButton("Eliminar todo",(d,i)->categoryDialog().setTitle("¿Borrar definitivamente?")
                .setMessage("Se eliminará «"+name+"» y "+quantity+", incluidas sus imágenes y PDF que no estén usados por otras respuestas.")
                .setNegativeButton("Cancelar",null).setPositiveButton("Borrar definitivamente",(dd,j)->removeCategory(name,true)).show())
            .setNegativeButton("Cancelar",null).show();
    }
    private void removeCategory(String name,boolean erase){
        try{
            int count=library.deleteCategory(name,erase);
            if(CategoryLogic.same(filter,name))filter=erase?"":CategoryLogic.GENERAL;
            manageCategories();toast(count==0?"Categoría eliminada":erase?"Categoría y respuestas eliminadas":"Categoría eliminada · respuestas en General");
        }catch(IllegalArgumentException ex){toast(ex.getMessage());manageCategories();}
    }
    private void moveResponse(ReplyLibrary.Entry e){
        ArrayList<String> targets=library.categories();targets.removeIf(c->CategoryLogic.same(c,e.category));
        if(targets.isEmpty()){toast("Crea otra categoría primero");return;}
        categoryDialog().setTitle("Mover «"+e.label()+"»").setItems(targets.toArray(new String[0]),(d,i)->{
            try{library.moveResponse(e.id,targets.get(i));populateFilters();populateList();toast("Respuesta movida a "+targets.get(i));}
            catch(IllegalArgumentException ex){toast(ex.getMessage());}
        }).setNegativeButton("Cancelar",null).show();
    }
    private void more(ReplyLibrary.Entry e){
        categoryDialog().setTitle(e.label()).setItems(new String[]{"Mover a categoría","Duplicar respuesta","Eliminar respuesta"},(d,which)->{
            if(which==0){moveResponse(e);}
            else if(which==1){draft=e.duplicate();draft.variant=(draft.variant.isEmpty()?"Copia":draft.variant+" · Copia");editor();}
            else categoryDialog().setTitle("¿Eliminar respuesta?").setMessage(e.label()).setNegativeButton("Cancelar",null).setPositiveButton("Eliminar",(x,y)->{library.delete(e);populateFilters();populateList();}).show();
        }).show();
    }
    private void edit(ReplyLibrary.Entry e){try{draft=ReplyLibrary.Entry.parse(e.json());editor();}catch(org.json.JSONException ignored){toast("No se pudo editar");}}
    private void label(String label){TextView t=text(label,13,GOLD,true);t.setPadding(0,dp(13),0,dp(6));root.addView(t);}
    private void editor(){
        detail=false;categoryPage=false;screen("Editar respuesta","Texto, variantes y archivos",this::discard);
        label("NOMBRE");titleField=field(draft.name,"Ej. Menú del día",false);root.addView(titleField);
        label("CATEGORÍA");categoryField=field(draft.category,"Ej. El Parrillón",false);root.addView(categoryField);
        ArrayList<String> cats=library.displayCategories();if(!cats.isEmpty()){
            wide(root,"Elegir categoría existente",CARD,WHITE,()->new AlertDialog.Builder(this).setTitle("Categorías").setItems(cats.toArray(new String[0]),(d,i)->categoryField.setText(cats.get(i))).show());
        }
        label("VARIANTE · opcional");variantField=field(draft.variant,"Ej. Sucursal, horario, versión",false);root.addView(variantField);
        label("MENSAJE");bodyField=field(draft.body,"Texto de la respuesta (opcional si adjuntas archivos)",true);root.addView(bodyField);
        TextView hint=text("Insertar un campo que completarás al usar la respuesta",12,MUTED,false);hint.setPadding(0,dp(9),0,dp(5));root.addView(hint);
        LinearLayout v1=row(),v2=row();root.addView(v1);root.addView(v2);action(v1,"{tiempo}",CARD,GOLD,()->insertVariable("tiempo"));action(v1,"{importe}",CARD,GOLD,()->insertVariable("importe"));space(root,5);action(v2,"{nombre}",CARD,GOLD,()->insertVariable("nombre"));action(v2,"{dirección}",CARD,GOLD,()->insertVariable("dirección"));
        favoriteField=new CheckBox(this);favoriteField.setText("Añadir a favoritas");favoriteField.setTextColor(GOLD);favoriteField.setButtonTintList(ColorStateList.valueOf(GOLD));favoriteField.setChecked(draft.favorite);root.addView(favoriteField);
        label("IMÁGENES Y PDF");attachmentList=column();root.addView(attachmentList);renderFiles();
        wide(root,"＋  Adjuntar desde el dispositivo",CARD,GREEN,this::pickFiles);importStatus=text("",13,MUTED,false);root.addView(importStatus);
        wide(root,"Guardar respuesta",GOLD,BG,this::saveDraft);wide(root,"Cancelar",CARD,MUTED,this::discard);
    }
    private void insertVariable(String s){int at=Math.max(0,bodyField.getSelectionStart());int end=Math.max(at,bodyField.getSelectionEnd());bodyField.getText().replace(at,end,"{"+s+"}");}
    private void captureDraft(){
        if(draft==null||titleField==null)return;draft.name=titleField.getText().toString();draft.category=categoryField.getText().toString();draft.variant=variantField.getText().toString();draft.body=bodyField.getText().toString();draft.favorite=favoriteField.isChecked();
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
        if(busy){toast("Espera a que termine la importación");return;}captureDraft();draft.name=draft.name.trim();draft.category=draft.category.trim();draft.variant=draft.variant.trim();
        if(draft.name.isEmpty()){titleField.setError("Escribe un nombre");return;}
        if(draft.category.isEmpty())draft.category=CategoryLogic.GENERAL;
        try{draft.category=CategoryLogic.requireName(draft.category);}catch(IllegalArgumentException ex){categoryField.setError(ex.getMessage());return;}
        if(draft.body.trim().isEmpty()&&draft.files.isEmpty()){toast("Agrega texto o un archivo");return;}
        library.put(draft);library.cleanup(imported);filter=draft.category;query="";home();toast("Respuesta guardada");
    }
    private void discard(){
        if(busy){toast("Espera a que termine la importación");return;}
        new AlertDialog.Builder(this).setTitle("¿Salir sin guardar?").setNegativeButton("Seguir editando",null).setPositiveButton("Salir",(d,i)->{library.cleanup(imported);home();}).show();
    }
    private void prepare(ReplyLibrary.Entry e){
        detail=true;categoryPage=false;screen(e.label(),e.category,this::home);
        ArrayList<String> fields=ReplyLogic.fields(e.body);LinkedHashMap<String,EditText> inputs=new LinkedHashMap<>();
        for(String variable:fields){label(variable.toUpperCase(Locale.ROOT));EditText f=field("","Completar "+variable,false);inputs.put(variable,f);root.addView(f);}
        label("VISTA PREVIA");EditText preview=field(e.body,"Sin texto",true);root.addView(preview);
        if(!inputs.isEmpty())wide(root,"Completar mensaje",CARD,GOLD,()->{try{Map<String,String> vals=new HashMap<>();for(Map.Entry<String,EditText> item:inputs.entrySet())vals.put(item.getKey(),item.getValue().getText().toString());preview.setText(ReplyLogic.render(e.body,vals));}catch(IllegalArgumentException ex){toast(ex.getMessage());}});
        if(!e.files.isEmpty()){label("ARCHIVOS");addThumbnails(root,e.files,3);for(ReplyLibrary.Attachment f:e.files){TextView t=text("▧  "+f.name,14,GREEN,false);t.setPadding(0,dp(5),0,dp(5));root.addView(t);}}
        wide(root,"Copiar texto",CARD,WHITE,()->{String s=preview.getText().toString();if(valid(s,false)){((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("SuVaZu",s));toast("Texto copiado");}});
        wide(root,e.files.isEmpty()?"Compartir mensaje":"Compartir archivos y texto",TEAL,GREEN,()->{String s=preview.getText().toString();if(valid(s,!e.files.isEmpty())&&!ReplyLibrary.share(this,s,e.files))toast("No se pudo compartir");});
    }
    private boolean valid(String s,boolean attachment){if(!ReplyLogic.fields(s).isEmpty()){toast("Completa los campos antes de usar la respuesta");return false;}if(!attachment&&s.trim().isEmpty()){toast("No hay texto");return false;}return true;}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    @Override protected void onResume(){super.onResume();OverlayService.beginManagement(this);}
    @Override protected void onPause(){OverlayService.endManagement(this);super.onPause();}
    @Override public void onBackPressed(){if(draft!=null)discard();else if(detail||categoryPage)home();else super.onBackPressed();}
}
