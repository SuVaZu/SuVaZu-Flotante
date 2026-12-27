package mx.suvazu.flotante;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private static final int BACKGROUND=0xFF18232D, CARD=0xFF293946, GREEN=0xFF90E0AA, GOLD=0xFFE4B86A, MUTED=0xFFAABAC5, WHITE=0xFFF5F7F9;
    public static final String EXTRA_PERMISSIONS="showPermissions";
    private final Handler handler=new Handler(Looper.getMainLooper());
    private LinearLayout root;
    private boolean permissionPage;
    private Button activate;
    private TextView status, summary;
    private final TextView[] permissionStatus=new TextView[5];
    private long pendingUntil;
    private boolean targetActive;
    private final Runnable update=new Runnable(){
        @Override public void run(){refresh();handler.postDelayed(this,700);}
    };

    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().setStatusBarColor(BACKGROUND);getWindow().setNavigationBarColor(BACKGROUND);
        getWindow().getDecorView().setSystemUiVisibility(0);
        if(Build.VERSION.SDK_INT>=29)getWindow().setNavigationBarContrastEnforced(false);
        permissionPage=b!=null&&b.getBoolean("permissionPage",false);
        handleIntent(getIntent());
    }
    @Override protected void onNewIntent(Intent intent){
        super.onNewIntent(intent);setIntent(intent);handleIntent(intent);
    }
    private void handleIntent(Intent intent){
        if(intent!=null&&(intent.getBooleanExtra(EXTRA_PERMISSIONS,false)||intent.getBooleanExtra("torchPermission",false)))permissionPage=true;
        render();
        if(intent!=null&&intent.getBooleanExtra("torchPermission",false)){
            intent.removeExtra("torchPermission");root.post(()->requestPermission(3));
        }
        if(intent!=null)intent.removeExtra(EXTRA_PERMISSIONS);
    }
    @Override protected void onSaveInstanceState(Bundle out){out.putBoolean("permissionPage",permissionPage);super.onSaveInstanceState(out);}
    @Override protected void onResume(){
        super.onResume();WhatsAppNotifications.maintain(this,true);
        handler.removeCallbacks(update);handler.post(update);
    }
    @Override protected void onPause(){handler.removeCallbacks(update);super.onPause();}
    @Override public void onBackPressed(){
        if(permissionPage){permissionPage=false;render();}
        else super.onBackPressed();
    }

    private void render(){
        root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(24),dp(24),dp(24),dp(24));root.setBackgroundColor(BACKGROUND);
        ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(BACKGROUND);
        scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(root,new ScrollView.LayoutParams(-1,-2));
        setContentView(scroll);
        if(Build.VERSION.SDK_INT>=35){
            root.setOnApplyWindowInsetsListener((v,insets)->{
                android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                root.setPadding(dp(24)+bars.left,dp(24)+bars.top,dp(24)+bars.right,dp(24)+bars.bottom);
                return insets;
            });root.requestApplyInsets();
        }
        activate=null;status=null;summary=null;
        for(int i=0;i<permissionStatus.length;i++)permissionStatus[i]=null;
        if(permissionPage)renderPermissions();else renderHome();
        refresh();
    }
    private void renderHome(){
        LinearLayout hero=new LinearLayout(this);hero.setOrientation(LinearLayout.VERTICAL);
        hero.setGravity(Gravity.CENTER);
        hero.setPadding(0,dp(24),0,dp(30));
        ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.logo);logo.setContentDescription("FLAY");
        hero.addView(logo,new LinearLayout.LayoutParams(dp(84),dp(84)));
        TextView name=text("FLAY",27,WHITE,true);name.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams titleP=new LinearLayout.LayoutParams(-1,-2);titleP.topMargin=dp(18);
        hero.addView(name,titleP);
        TextView slogan=text("Tu plataforma de trabajo",14,MUTED,false);slogan.setGravity(Gravity.CENTER);
        hero.addView(slogan,new LinearLayout.LayoutParams(-1,-2));
        status=text("",14,MUTED,true);status.setGravity(Gravity.CENTER);status.setPadding(dp(14),dp(7),dp(14),dp(7));
        LinearLayout.LayoutParams statusP=new LinearLayout.LayoutParams(-2,-2);statusP.topMargin=dp(14);
        hero.addView(status,statusP);root.addView(hero,new LinearLayout.LayoutParams(-1,-2));
        activate=button("Activar aplicación",0xFF2F614F,WHITE);
        activate.setTextSize(19);activate.setOnClickListener(v->toggleApp());
        root.addView(activate,new LinearLayout.LayoutParams(-1,dp(64)));
        LinearLayout permissions=cardRow();
        TextView symbol=text("⚙",24,GOLD,true);symbol.setGravity(Gravity.CENTER);
        permissions.addView(symbol,new LinearLayout.LayoutParams(dp(47),dp(54)));
        LinearLayout words=new LinearLayout(this);words.setOrientation(LinearLayout.VERTICAL);words.setGravity(Gravity.CENTER_VERTICAL);
        words.addView(text("Permisos",18,WHITE,true));
        summary=text("",13,MUTED,false);words.addView(summary);
        permissions.addView(words,new LinearLayout.LayoutParams(0,-2,1));
        TextView arrow=text("›",29,MUTED,true);arrow.setGravity(Gravity.CENTER);
        permissions.addView(arrow,new LinearLayout.LayoutParams(dp(24),dp(48)));
        permissions.setContentDescription("Consultar y administrar permisos");
        permissions.setOnClickListener(v->{permissionPage=true;render();});
        LinearLayout.LayoutParams permP=new LinearLayout.LayoutParams(-1,-2);permP.topMargin=dp(16);
        root.addView(permissions,permP);
        LinearLayout replies=cardRow();
        TextView replyGlyph=text("▤",25,GOLD,true);replyGlyph.setGravity(Gravity.CENTER);replies.addView(replyGlyph,new LinearLayout.LayoutParams(dp(47),dp(54)));
        LinearLayout replyWords=new LinearLayout(this);replyWords.setOrientation(LinearLayout.VERTICAL);replyWords.addView(text("Mi espacio",18,WHITE,true));replyWords.addView(text("Respuestas, favoritos, notas e historial",13,MUTED,false));
        replies.addView(replyWords,new LinearLayout.LayoutParams(0,-2,1));replies.addView(text("›",27,MUTED,true),new LinearLayout.LayoutParams(dp(24),-2));
        replies.setOnClickListener(v->startActivity(new Intent(this,MySpaceActivity.class)));
        LinearLayout.LayoutParams replyP=new LinearLayout.LayoutParams(-1,-2);replyP.topMargin=dp(12);root.addView(replies,replyP);
        View spacer=new View(this);root.addView(spacer,new LinearLayout.LayoutParams(1,0,1));
        TextView version=text("Versión 1.9",12,MUTED,false);version.setGravity(Gravity.CENTER);version.setPadding(0,dp(22),0,0);
        root.addView(version,new LinearLayout.LayoutParams(-1,-2));
    }
    private void renderPermissions(){
        LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);
        Button back=button("‹",CARD,WHITE);back.setTextSize(29);back.setContentDescription("Volver");
        back.setOnClickListener(v->{permissionPage=false;render();});
        top.addView(back,new LinearLayout.LayoutParams(dp(48),dp(48)));
        TextView title=text("Permisos",26,WHITE,true);title.setPadding(dp(14),0,0,0);
        top.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        root.addView(top,new LinearLayout.LayoutParams(-1,-2));
        addPermission(0,"▣","Mostrar sobre otras aplicaciones","Necesario para el flotante");
        addPermission(1,"🔔","Notificaciones de la aplicación","Recomendado para avisos y controles");
        addPermission(2,"◉","Avisos de WhatsApp y WB","Opcional · acceso a avisos y vistas previas si las activas");
        addPermission(3,"☀","Lámpara","Opcional · permiso de cámara para el flash");
        addPermission(4,"◉","Micrófono","Opcional · audio al grabar pantalla");
        android.widget.CheckBox preview=new android.widget.CheckBox(this);preview.setText("Ver mensajes y responder");preview.setTextColor(WHITE);
        preview.setButtonTintList(ColorStateList.valueOf(GREEN));preview.setChecked(WhatsAppNotifications.previewEnabled(this));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(16);root.addView(preview,p);
        TextView info=text("Lee las vistas previas disponibles de WA/WB solo mientras el flotante esté activo y desbloqueado. El historial local de favoritos se activa por separado en Ajustes.",13,MUTED,false);root.addView(info);
        preview.setOnCheckedChangeListener((v,on)->{
            getSharedPreferences("flotante",MODE_PRIVATE).edit().putBoolean(WhatsAppNotifications.PREVIEW,on).apply();
            WhatsAppNotifications.maintain(this,true);
        });
    }
    private void addPermission(int id,String icon,String label,String detail){
        LinearLayout card=cardRow();
        TextView symbol=text(icon,23,GOLD,true);symbol.setGravity(Gravity.CENTER);
        card.addView(symbol,new LinearLayout.LayoutParams(dp(38),dp(48)));
        LinearLayout words=new LinearLayout(this);words.setOrientation(LinearLayout.VERTICAL);
        words.addView(text(label,16,WHITE,true));
        TextView description=text(detail,12,MUTED,false);description.setPadding(0,dp(4),0,0);words.addView(description);
        permissionStatus[id]=text("",13,GREEN,true);permissionStatus[id].setPadding(0,dp(6),0,0);
        words.addView(permissionStatus[id]);
        card.addView(words,new LinearLayout.LayoutParams(0,-2,1));
        TextView arrow=text("›",25,MUTED,true);arrow.setGravity(Gravity.CENTER);
        card.addView(arrow,new LinearLayout.LayoutParams(dp(22),dp(48)));
        card.setOnClickListener(v->requestPermission(id));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(12);root.addView(card,p);
    }
    private boolean appNotifications(){
        NotificationManager n=getSystemService(NotificationManager.class);
        return n!=null&&n.areNotificationsEnabled()&&(Build.VERSION.SDK_INT<33||checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED);
    }
    private boolean flashAvailable(){return getPackageManager().hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH);}
    private boolean cameraPermission(){return checkSelfPermission(Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED;}
    private void refresh(){
        boolean overlay=Settings.canDrawOverlays(this),notifications=appNotifications(),
                notices=WhatsAppNotifications.permitted(this),flash=flashAvailable(),camera=cameraPermission(),mic=checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED;
        if(summary!=null)summary.setText((overlay?"Superposición autorizada":"Superposición pendiente")+" · "+((overlay?1:0)+(notifications?1:0)+(notices?1:0)+(flash&&camera?1:0)+(mic?1:0))+"/"+(flash?5:4)+" permisos");
        if(status!=null){
            boolean running=OverlayService.active;
            if(pendingUntil>0&&(running==targetActive||SystemClock.elapsedRealtime()>pendingUntil))pendingUntil=0;
            status.setText(running?"●  Aplicación activa":"○  Aplicación inactiva");
            status.setTextColor(running?GREEN:MUTED);
            status.setBackground(bg(running?0xFF24483D:CARD,18));
            activate.setText(pendingUntil>0?(targetActive?"Activando…":"Desactivando…"):(running?"⏻  Desactivar aplicación":"⏻  Activar aplicación"));
            activate.setEnabled(pendingUntil==0);
            activate.setBackground(bg(running?0xFF583942:0xFF2F614F,14));
        }
        setPermission(0,overlay,overlay?"Autorizado":"Pendiente · toca para autorizar");
        setPermission(1,notifications,notifications?"Autorizado":"Pendiente · toca para autorizar");
        setPermission(2,notices,notices?"Autorizado · "+WhatsAppNotifications.status(this):"Pendiente · toca para autorizar");
        setPermission(3,flash&&camera,!flash?"Este dispositivo no tiene flash":camera?"Autorizado":"Pendiente · toca para autorizar");
        setPermission(4,mic,mic?"Autorizado":"Opcional · toca para autorizar");
    }
    private void setPermission(int i,boolean ok,String value){
        TextView s=permissionStatus[i];if(s!=null){s.setText((ok?"✓  ":"")+value);s.setTextColor(ok?GREEN:GOLD);}
    }
    private void toggleApp(){
        if(pendingUntil>0)return;
        if(OverlayService.active){
            try{targetActive=false;pendingUntil=SystemClock.elapsedRealtime()+4000;
                startService(new Intent(this,OverlayService.class).setAction(OverlayService.ACTION_CLOSE));}
            catch(RuntimeException e){pendingUntil=0;toast("No se pudo desactivar");}
        }else{
            if(!Settings.canDrawOverlays(this)){
                permissionPage=true;render();toast("Autoriza mostrar sobre otras aplicaciones");return;
            }
            try{targetActive=true;pendingUntil=SystemClock.elapsedRealtime()+5000;startForegroundService(new Intent(this,OverlayService.class));}
            catch(RuntimeException e){pendingUntil=0;toast("No se pudo activar: "+e.getMessage());}
        }
        refresh();
    }
    private void requestPermission(int id){
        try{
            switch(id){
                case 0:startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())));break;
                case 1:
                    if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
                        runtimePermission(Manifest.permission.POST_NOTIFICATIONS,10);
                    else startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName()));
                    break;
                case 2:startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));break;
                case 3:
                    if(!flashAvailable()){toast("Este dispositivo no tiene flash");break;}
                    if(!cameraPermission())runtimePermission(Manifest.permission.CAMERA,20);
                    else appInfo();
                    break;
                case 4:if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)runtimePermission(Manifest.permission.RECORD_AUDIO,30);else appInfo();break;
            }
        }catch(RuntimeException e){toast("Abre los permisos desde Configuración");}
    }
    private void runtimePermission(String permission,int request){
        android.content.SharedPreferences asked=getSharedPreferences("permissionRequests",MODE_PRIVATE);
        if(asked.getBoolean(permission,false)&&!shouldShowRequestPermissionRationale(permission)){appInfo();return;}
        asked.edit().putBoolean(permission,true).apply();
        requestPermissions(new String[]{permission},request);
    }
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results){
        super.onRequestPermissionsResult(code,permissions,results);refresh();
    }
    private void appInfo(){startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    private LinearLayout cardRow(){
        LinearLayout l=new LinearLayout(this);l.setGravity(Gravity.CENTER_VERTICAL);
        l.setPadding(dp(8),dp(14),dp(10),dp(14));l.setBackground(bg(CARD,14));return l;
    }
    private TextView text(String value,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;
    }
    private Button button(String name,int color,int textColor){
        Button b=new Button(this);b.setText(name);b.setAllCaps(false);b.setTextColor(textColor);
        b.setTextSize(15);b.setTypeface(Typeface.DEFAULT,Typeface.BOLD);b.setPadding(0,0,0,0);
        b.setMinHeight(0);b.setMinimumHeight(0);b.setBackgroundTintList(null);b.setBackground(bg(color,14));return b;
    }
    private GradientDrawable bg(int color,int corner){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(corner));return d;}
    private int dp(float n){return Math.round(getResources().getDisplayMetrics().density*n);}
}
