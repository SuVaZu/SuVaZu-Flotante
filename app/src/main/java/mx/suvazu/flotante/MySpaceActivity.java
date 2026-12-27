package mx.suvazu.flotante;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;

/** Manage the same local data as the floating panel, without starting its service. */
public final class MySpaceActivity extends Activity {
    private static final int BG=0xFF18232D,CARD=0xFF293946,FIELD=0xFF101C25,WHITE=0xFFF5F7F9,MUTED=0xFFB4C3CE,GOLD=0xFFFFD36B,GREEN=0xFF90E0AA,TEAL=0xFF285747,RED=0xFF583942;
    private static final int HOME=0,NOTES=1,NOTE=2,FAVORITES=3,CALCULATIONS=4,CHAT=5;
    private PersonalSpaceData data;
    private ReplyLibrary library;
    private LinearLayout root;
    private int page=HOME,noteIndex=0,visibleLimit=40;
    private String selectedPin="";
    private int messageHistoryFilter;
    private String historySearch="";
    private boolean noteEditing;
    private final Set<String> selectedHistory=new LinkedHashSet<>();
    private final SimpleDateFormat date=new SimpleDateFormat("dd/MM · HH:mm",Locale.getDefault());

    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        data=PersonalSpaceData.get(this);library=new ReplyLibrary(this);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(0);
        if(Build.VERSION.SDK_INT>=29)getWindow().setNavigationBarContrastEnforced(false);
        if(state!=null){page=state.getInt("page",HOME);noteIndex=state.getInt("note",0);selectedPin=state.getString("pin","");visibleLimit=state.getInt("limit",40);}
    }
    @Override protected void onResume(){super.onResume();OverlayService.beginManagement(this);render();}
    @Override protected void onPause(){OverlayService.endManagement(this);super.onPause();}
    @Override protected void onSaveInstanceState(Bundle out){
        super.onSaveInstanceState(out);out.putInt("page",page);out.putInt("note",noteIndex);out.putString("pin",selectedPin);out.putInt("limit",visibleLimit);
    }
    @Override public void onBackPressed(){back();}
    private void back(){
        if(page==HOME){finish();return;}
        hideKeyboard();
        go(page==NOTE?NOTES:page==CHAT?FAVORITES:HOME);
    }
    private void go(int destination){page=destination;visibleLimit=40;noteEditing=false;selectedHistory.clear();render();}
    private void render(){
        switch(page){
            case NOTES:showNotes();break;
            case NOTE:showNote();break;
            case FAVORITES:showFavorites();break;
            case CALCULATIONS:showCalculations();break;
            case CHAT:showChat();break;
            default:showHome();break;
        }
    }
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable bg(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private TextView text(String label,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(label);t.setTextSize(size);t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;
    }
    private LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private void space(LinearLayout parent,int px){parent.addView(new View(this),new LinearLayout.LayoutParams(1,dp(px)));}
    private Button button(String label,int fill,int color,Runnable action){
        Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setTextSize(15);b.setTextColor(color);
        b.setTypeface(Typeface.DEFAULT,Typeface.BOLD);b.setMinimumHeight(0);b.setMinHeight(0);b.setMinWidth(0);b.setMinimumWidth(0);
        b.setPadding(dp(8),dp(5),dp(8),dp(5));b.setBackgroundTintList(null);b.setBackground(bg(fill,12));b.setOnClickListener(v->action.run());return b;
    }
    private Button wide(LinearLayout parent,String label,int fill,int color,Runnable action){
        Button b=button(label,fill,color,action);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(52));p.topMargin=dp(8);parent.addView(b,p);return b;
    }
    private Button action(LinearLayout parent,String label,int fill,int color,Runnable action){
        Button b=button(label,fill,color,action);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(48),1);p.setMargins(dp(3),dp(4),dp(3),dp(4));parent.addView(b,p);return b;
    }
    private LinearLayout card(){
        LinearLayout c=col();c.setBackground(bg(CARD,15));c.setPadding(dp(14),dp(13),dp(14),dp(13));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(10);root.addView(c,p);return c;
    }
    private void screen(String heading,String subtitle){
        root=col();root.setPadding(dp(20),dp(20),dp(20),dp(28));root.setBackgroundColor(BG);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(BG);scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(root,new ScrollView.LayoutParams(-1,-2));setContentView(scroll);
        root.setFocusableInTouchMode(true);root.requestFocus();
        if(Build.VERSION.SDK_INT>=35){
            root.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets bars=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());root.setPadding(dp(20)+bars.left,dp(20)+bars.top,dp(20)+bars.right,dp(28)+bars.bottom);return i;});root.requestApplyInsets();
        }
        LinearLayout head=row();Button back=button("‹",CARD,GOLD,this::back);back.setTextSize(29);back.setContentDescription("Volver");
        head.addView(back,new LinearLayout.LayoutParams(dp(46),dp(46)));
        LinearLayout names=col();names.setPadding(dp(14),0,0,0);names.addView(text(heading,25,WHITE,true));
        if(!subtitle.isEmpty())names.addView(text(subtitle,13,MUTED,false));head.addView(names,new LinearLayout.LayoutParams(0,-2,1));root.addView(head);space(root,12);
    }
    private void link(String icon,String label,String detail,Runnable action){
        LinearLayout c=card(),r=row();TextView glyph=text(icon,27,GOLD,true);glyph.setGravity(Gravity.CENTER);r.addView(glyph,new LinearLayout.LayoutParams(dp(44),dp(55)));
        LinearLayout words=col();words.setPadding(dp(5),0,dp(8),0);words.addView(text(label,18,WHITE,true));words.addView(text(detail,13,MUTED,false));r.addView(words,new LinearLayout.LayoutParams(0,-2,1));
        TextView chevron=text("›",28,MUTED,true);chevron.setGravity(Gravity.CENTER);r.addView(chevron,new LinearLayout.LayoutParams(dp(20),-2));c.addView(r);c.setOnClickListener(v->action.run());c.setContentDescription(label+", "+detail);
    }
    private void empty(String label){TextView t=text(label,15,MUTED,false);t.setGravity(Gravity.CENTER);t.setPadding(dp(10),dp(28),dp(10),dp(12));root.addView(t);}
    private void confirm(String title,String message,Runnable yes){
        new AlertDialog.Builder(this,AlertDialog.THEME_DEVICE_DEFAULT_DARK).setTitle(title).setMessage(message).setNegativeButton("Cancelar",null).setPositiveButton("Confirmar",(d,w)->yes.run()).show();
    }
    private void hideKeyboard(){
        View focus=getCurrentFocus();if(focus!=null){((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(focus.getWindowToken(),0);focus.clearFocus();}
    }
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    private void copy(String value){
        if(value.isEmpty())return;
        ((ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("FLAY",value));toast("Copiado");
    }
    private void showHome(){
        screen("Mi espacio","");
        link("▤","Respuestas rápidas",library.load().size()+" guardadas · texto y archivos",()->startActivity(new Intent(this,ReplyLibraryActivity.class)));
        link("≡","Historial de mensajes",data.historyEntries(0).size()+" conversaciones",()->go(FAVORITES));
        int total=0;for(NotesStore.Note n:data.notes.notes)if(NoteLogic.hasText(n.text))total++;
        link("✎","Notas",total+" guardadas · "+data.notes.activeIndices().size()+" activas",()->go(NOTES));
        link("≡","Historial de calculadora",data.history.entries.size()+" operaciones",()->go(CALCULATIONS));
    }
    private void showNotes(){
        screen("Notas","Edita, consulta y activa tus notas");
        wide(root,"＋  Nueva nota",GOLD,BG,()->{
            if(data.notes.notes.size()==1&&!NoteLogic.hasText(data.notes.notes.get(0).text))noteIndex=0;
            else{data.notes.add();noteIndex=data.notes.index;}
            go(NOTE);noteEditing=true;render();
        });
        boolean blank=data.notes.notes.size()==1&&!NoteLogic.hasText(data.notes.notes.get(0).text);
        if(blank){empty("Todavía no hay notas.");return;}
        for(int i=0;i<data.notes.notes.size();i++){
            final int id=i;NotesStore.Note n=data.notes.notes.get(i);LinearLayout c=card();
            LinearLayout top=row();top.addView(text("Nota "+(i+1),17,WHITE,true),new LinearLayout.LayoutParams(0,-2,1));
            top.addView(text(n.active?"● Activa":"Guardada",13,n.active?GREEN:MUTED,true));c.addView(top);
            TextView preview=text(NoteLogic.hasText(n.text)?n.text:"Nota vacía",16,MUTED,false);preview.setMaxLines(3);preview.setEllipsize(TextUtils.TruncateAt.END);preview.setPadding(0,dp(8),0,dp(7));c.addView(preview);
            c.setOnClickListener(v->{noteIndex=id;go(NOTE);});
            LinearLayout controls=row();c.addView(controls);
            Button toggle=action(controls,n.active?"Desactivar":"Activar",n.active?TEAL:FIELD,n.active?GREEN:GOLD,()->{n.active=!n.active;data.notes.save();render();});toggle.setEnabled(NoteLogic.hasText(n.text));
            action(controls,"Abrir",FIELD,WHITE,()->{noteIndex=id;go(NOTE);});
        }
    }
    private void showNote(){
        if(noteIndex<0||noteIndex>=data.notes.notes.size()){go(NOTES);return;}
        NotesStore.Note n=data.notes.notes.get(noteIndex);
        data.notes.index=noteIndex;data.notes.save();
        screen("Nota "+(noteIndex+1),"");
        EditText field=new EditText(this);field.setTextColor(WHITE);field.setHintTextColor(MUTED);field.setTextSize(data.notes.fontSize);
        field.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE|android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        field.setGravity(Gravity.TOP|Gravity.START);field.setPadding(dp(15),dp(14),dp(15),dp(14));field.setBackground(bg(FIELD,15));field.setMinLines(7);field.setMaxLines(14);
        field.setHint("Escribe o pega aquí");field.setText(n.text);
        wide(root,noteEditing?"✓ Guardar":"✎ Editar",CARD,noteEditing?GREEN:GOLD,()->{hideKeyboard();noteEditing=!noteEditing;render();});
        if(noteEditing){root.addView(field,new LinearLayout.LayoutParams(-1,-2));field.requestFocus();field.setSelection(field.length());field.postDelayed(()->{if(noteEditing&&field.isAttachedToWindow())((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(field,InputMethodManager.SHOW_IMPLICIT);},120);}
        else{TextView reading=text(n.text.isEmpty()?"Nota vacía":n.text,data.notes.fontSize,WHITE,false);reading.setPadding(dp(15),dp(14),dp(15),dp(14));reading.setBackground(bg(FIELD,15));reading.setMinHeight(dp(140));root.addView(reading);}
        LinearLayout controls=row();space(root,7);root.addView(controls);
        Button toggle=action(controls,n.active?"● Activa":"Activar",TEAL,GREEN,()->{if(NoteLogic.hasText(n.text)){n.active=!n.active;data.notes.save();Button b=(Button)controls.getChildAt(0);b.setText(n.active?"● Activa":"Activar");}});
        toggle.setEnabled(NoteLogic.hasText(n.text));action(controls,"Copiar",CARD,WHITE,()->copy(n.text));
        field.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int c,int f){}
            public void onTextChanged(CharSequence s,int a,int b,int c){data.notes.update(n,s.toString(),false);toggle.setText(n.active?"● Activa":"Activar");toggle.setEnabled(NoteLogic.hasText(n.text));}
            public void afterTextChanged(Editable e){}
        });
        LinearLayout fonts=row();root.addView(fonts);
        action(fonts,"A−",CARD,WHITE,()->{data.notes.font(-2);field.setTextSize(data.notes.fontSize);if(!noteEditing)render();});
        action(fonts,"A+",CARD,WHITE,()->{data.notes.font(2);field.setTextSize(data.notes.fontSize);if(!noteEditing)render();});
        wide(root,"Borrar nota",RED,0xFFFFC6C6,()->confirm("Borrar nota","El texto y su acceso flotante se eliminarán.",()->{
            hideKeyboard();int position=data.notes.notes.indexOf(n);if(position>=0){data.notes.index=position;data.notes.delete();}go(NOTES);
        }));
    }
    private void showFavorites(){
        screen("Historial de mensajes","");
        if(!WhatsAppNotifications.unlocked(this)){empty("Desbloquea el dispositivo para consultar el historial.");return;}
        CheckBox keep=new CheckBox(this);keep.setText("Guardar historial local");keep.setTextColor(WHITE);keep.setButtonTintList(ColorStateList.valueOf(GREEN));
        keep.setChecked(data.archive.enabled());root.addView(keep);root.addView(text("Registra avisos de WA/WB y respuestas de FLAY mientras el flotante esté activo y desbloqueado.",13,MUTED,false));
        keep.setOnCheckedChangeListener((v,on)->{
            getSharedPreferences("flotante",MODE_PRIVATE).edit().putBoolean(ChatArchive.ENABLED,on).apply();
            if(on)OverlayService.captureAvailable(WhatsAppNotifications.snapshot(this));render();
        });
        EditText search=new EditText(this);search.setSingleLine(true);search.setTextColor(WHITE);search.setHintTextColor(MUTED);search.setHint("Buscar contacto o mensaje");search.setText(historySearch);root.addView(search);
        LinearLayout searchActions=row();root.addView(searchActions);action(searchActions,"Buscar",FIELD,WHITE,()->{historySearch=search.getText().toString();hideKeyboard();render();});action(searchActions,"Limpiar",FIELD,WHITE,()->{historySearch="";hideKeyboard();render();});
        LinearLayout filters=row();root.addView(filters);String[] labels={"Todos","Sin respuesta","Respondidos"};
        for(int i=0;i<labels.length;i++){final int f=i;action(filters,labels[i],messageHistoryFilter==i?TEAL:FIELD,WHITE,()->{messageHistoryFilter=f;render();});}
        wide(root,"Borrar todo el historial",RED,0xFFFFC6C6,()->confirm("Borrar historial local","Solo se borrarán los mensajes de FLAY.",()->{data.clearHistory(this);render();}));
        List<PinStore.Pin> entries=data.historyEntries(messageHistoryFilter);
        entries.removeIf(p->!data.matchesHistory(p,historySearch));
        if(entries.isEmpty()){empty("Todavía no hay mensajes registrados.");return;}
        for(PinStore.Pin pin:entries){
            LinearLayout c=card();List<ChatMessage> messages=data.savedMessages(pin);ChatMessage last=messages.get(messages.size()-1);
            c.addView(text(pin.label(),18,WhatsAppNotifications.WA.equals(pin.pkg)?GREEN:0xFF79C8FF,true));
            TextView preview=text(data.archive.displayText(pin.id,last),15,WHITE,false);preview.setMaxLines(2);c.addView(preview);
            boolean replied=MessageLogic.historyResponded(messages);
            c.addView(text(date.format(new Date(last.time))+" · "+(replied?"Respuesta registrada":"Sin respuesta registrada"),12,replied?GREEN:MUTED,false));
            LinearLayout r=row();c.addView(r);
            action(r,"Historial",FIELD,WHITE,()->{selectedPin=pin.id;go(CHAT);});
            action(r,"Abrir chat",FIELD,WHITE,()->{
                WhatsAppNotifications.Conversation live=data.pins.live(this,pin);
                if(live!=null&&WhatsAppNotifications.open(this,live))return;
                if(!PinStore.open(this,pin))toast("No hay aviso ni número disponible para abrir esta conversación.");
            });
        }
    }
    private void showCalculations(){
        screen("Historial de calculadora",data.history.entries.size()+" operaciones guardadas");
        if(data.history.entries.isEmpty()){empty("Aún no hay operaciones.");return;}
        wide(root,"Borrar todo",RED,0xFFFFC6C6,()->confirm("Borrar historial","Se eliminarán todas las operaciones guardadas.",()->{data.history.clear();render();}));
        for(CalculationHistory.Entry e:new ArrayList<>(data.history.entries.subList(0,Math.min(data.history.entries.size(),visibleLimit)))){
            LinearLayout c=card();c.addView(text(date.format(new Date(e.time)),12,MUTED,false));c.addView(text(e.expression,18,WHITE,false));c.addView(text("= "+e.result,27,GREEN,true));
            LinearLayout r=row();c.addView(r);action(r,"Copiar resultado",FIELD,WHITE,()->copy(e.result));
            action(r,"Eliminar",FIELD,0xFFFFC6C6,()->{data.history.remove(e);render();});
        }
        if(visibleLimit<data.history.entries.size())wide(root,"Ver más operaciones",CARD,WHITE,()->{visibleLimit+=40;render();});
    }
    private void showChat(){
        PinStore.Pin pin=data.pins.get(selectedPin);if(pin==null){go(FAVORITES);return;}
        screen(pin.alias,"Historial local · "+pin.app());
        if(!WhatsAppNotifications.unlocked(this)){empty("Desbloquea el dispositivo para consultar el historial.");return;}
        wide(root,"Borrar historial",RED,0xFFFFC6C6,()->confirm("Borrar historial local","Solo se borrarán los mensajes de FLAY, no los de WhatsApp.",()->{
            WhatsAppNotifications.Conversation live=data.pins.live(this,pin);
            List<ChatMessage> raw=data.archive.visible(pin.id,live==null?Collections.emptyList():live.messages);
            data.hideHistory(this,pin,raw);data.archive.clear(pin.id,raw);render();
        }));
        List<MessageMerge.Group> groups=MessageMerge.groups(data.archive.visible(pin.id,Collections.emptyList()));
        List<ChatMessage> messages=new ArrayList<>();
        Map<String,List<ChatMessage>> aliases=new HashMap<>();
        for(MessageMerge.Group g:groups){
            boolean hidden=false;for(ChatMessage m:g.members.values())if(data.deletedMessages.hidden("favorite:"+pin.id,m)){hidden=true;break;}
            if(!hidden){messages.add(g.display);aliases.put(g.display.id,new ArrayList<>(g.members.values()));}
        }
        if(messages.isEmpty()){empty("No hay mensajes guardados. El historial no incluye conversaciones antiguas de WhatsApp.");return;}
        Set<String> valid=new HashSet<>();for(ChatMessage m:messages)valid.add(m.id);selectedHistory.retainAll(valid);
        LinearLayout select=row();root.addView(select);
        action(select,"Seleccionar todo",FIELD,GOLD,()->{selectedHistory.clear();for(ChatMessage m:messages)selectedHistory.add(m.id);render();});
        if(!selectedHistory.isEmpty()){
            action(select,"Cancelar ("+selectedHistory.size()+")",FIELD,WHITE,()->{selectedHistory.clear();render();});
            List<ChatMessage> chosen=new ArrayList<>();for(ChatMessage m:messages)if(selectedHistory.contains(m.id))chosen.add(m);
            LinearLayout actions=row();root.addView(actions);
            if(chosen.size()==1)action(actions,"Editar",FIELD,GOLD,()->editHistoryMessage(pin,chosen.get(0),aliases.get(chosen.get(0).id)));
            action(actions,"Copiar",FIELD,WHITE,()->{copy(historyText(pin,chosen));selectedHistory.clear();render();});
            action(actions,"A nota",FIELD,GOLD,()->{data.notes.add();data.notes.update(data.notes.get(),historyText(pin,chosen),true);selectedHistory.clear();toast("Guardado como nota");render();});
            action(actions,"Eliminar",FIELD,0xFFFFC6C6,()->confirm("Eliminar selección","Solo se eliminará de FLAY.",()->{
                List<ChatMessage> all=new ArrayList<>();for(ChatMessage m:chosen)all.addAll(aliases.get(m.id));data.hideHistory(this,pin,all);data.archive.hideAll(pin.id,all);selectedHistory.clear();render();
            }));
        }
        int start=Math.max(0,messages.size()-visibleLimit);
        if(start>0)wide(root,"Ver mensajes anteriores",CARD,WHITE,()->{visibleLimit+=40;render();});
        for(ChatMessage m:messages.subList(start,messages.size())){
            LinearLayout c=card();boolean outgoing=m.direction==ChatMessage.OUT;boolean selected=selectedHistory.contains(m.id);
            c.setBackground(bg(selected?0xFF36594E:outgoing?TEAL:CARD,15));c.addView(text((selected?"✓ ":"")+m.label(),14,outgoing?GREEN:GOLD,true));c.addView(text(data.archive.displayText(pin.id,m),17,WHITE,false));c.addView(text(date.format(new Date(m.time))+(m.handedOff?" · Solicitud de envío":"")+(data.archive.edited(pin.id,m)?" · Edición local":""),12,MUTED,false));
            c.setOnClickListener(v->{if(!selectedHistory.add(m.id))selectedHistory.remove(m.id);render();});
            LinearLayout r=row();c.addView(r);
            action(r,"Editar",FIELD,GOLD,()->editHistoryMessage(pin,m,aliases.get(m.id)));
            action(r,"Copiar",FIELD,WHITE,()->copy(data.archive.displayText(pin.id,m)));
            action(r,"A nota",FIELD,GOLD,()->{data.notes.add();data.notes.update(data.notes.get(),data.archive.displayText(pin.id,m),true);toast("Guardado como nota");});
            action(r,"Eliminar",FIELD,0xFFFFC6C6,()->{List<ChatMessage> all=aliases.get(m.id);data.hideHistory(this,pin,all);data.archive.hideAll(pin.id,all);render();});
        }
    }
    private String historyText(PinStore.Pin pin,List<ChatMessage> messages){
        StringBuilder out=new StringBuilder();for(ChatMessage m:messages){if(out.length()>0)out.append("\n\n");if(messages.size()>1)out.append(m.label()).append(": ");out.append(data.archive.displayText(pin.id,m));}return out.toString();
    }
    private void editHistoryMessage(PinStore.Pin pin,ChatMessage m,List<ChatMessage> aliases){
        if(!WhatsAppNotifications.unlocked(this))return;
        EditText field=new EditText(this);field.setTextColor(WHITE);field.setText(data.archive.displayText(pin.id,m));field.setMinLines(3);field.setGravity(Gravity.TOP);field.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        AlertDialog dialog=new AlertDialog.Builder(this,AlertDialog.THEME_DEVICE_DEFAULT_DARK).setTitle("Editar registro local").setMessage("No cambia el mensaje de WhatsApp.").setView(field).setNegativeButton("Cancelar",null).setPositiveButton("Guardar",null).create();
        dialog.show();dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{if(!WhatsAppNotifications.unlocked(this)){dialog.dismiss();return;}if(data.archive.editText(pin.id,aliases,field.getText().toString())){dialog.dismiss();selectedHistory.clear();render();}else field.setError("Escribe un texto no vacío");});
    }
}
