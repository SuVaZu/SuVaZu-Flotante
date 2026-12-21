package mx.suvazu.flotante;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private TextView status;

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(Color.rgb(27,37,48));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(24), dp(36), dp(24), dp(24));
        root.setBackgroundColor(Color.rgb(245,247,249));
        TextView title = new TextView(this);
        title.setText("SuVaZu Flotante"); title.setTextSize(28); title.setTextColor(Color.rgb(28,39,51)); title.setTypeface(null, Typeface.BOLD);
        root.addView(title);
        TextView desc = new TextView(this);
        desc.setText("Hora y batería arriba. Doble toque en los seis puntos para ocultar o restaurar. Calculadora, lámpara, notas y hasta dos cronómetros y temporizadores.");
        desc.setTextColor(Color.DKGRAY); desc.setTextSize(16); desc.setPadding(0,dp(16),0,dp(22));
        root.addView(desc);
        Button start = button("Mostrar panel flotante");
        start.setOnClickListener(v -> startOverlay()); root.addView(start);
        Button stop = button("Cerrar panel flotante");
        stop.setOnClickListener(v -> { if(OverlayService.active) startService(new Intent(this,OverlayService.class).setAction(OverlayService.ACTION_CLOSE)); else stopService(new Intent(this,OverlayService.class)); Toast.makeText(this,"Panel cerrado",Toast.LENGTH_SHORT).show(); });
        root.addView(stop);
        Button notices = button("Activar avisos WA / WB");
        notices.setOnClickListener(v -> {
            try { startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)); }
            catch(Exception e) { Toast.makeText(this,"Busca Acceso a notificaciones en Configuración",Toast.LENGTH_LONG).show(); }
        });
        root.addView(notices);
        TextView noticeInfo = new TextView(this);
        noticeInfo.setText("Opcional: permite detectar avisos pendientes de WhatsApp y WhatsApp Business. No se leen los mensajes.");
        noticeInfo.setTextSize(14); noticeInfo.setTextColor(Color.DKGRAY); root.addView(noticeInfo);
        status = new TextView(this);
        status.setTextColor(Color.DKGRAY); status.setPadding(0,dp(20),0,0); status.setTextSize(14); root.addView(status);
        Button flash=button("Autorizar lámpara");
        flash.setOnClickListener(v->requestTorch());
        root.addView(flash);
        android.widget.ScrollView scroll=new android.widget.ScrollView(this);scroll.addView(root);
        setContentView(scroll);
        if(getIntent().getBooleanExtra("torchPermission",false)) requestTorch();
        if (Build.VERSION.SDK_INT >= 35) {
            root.setOnApplyWindowInsetsListener((v, insets) -> {
                android.graphics.Insets bars = insets.getInsets(android.view.WindowInsets.Type.systemBars());
                root.setPadding(dp(24)+bars.left, dp(24)+bars.top, dp(24)+bars.right, dp(24)+bars.bottom);
                return insets;
            });
            root.requestApplyInsets();
        }
    }
    @Override protected void onResume() { super.onResume(); WhatsAppNotifications.maintain(this,true); if(status != null) status.setText((Settings.canDrawOverlays(this) ? "Permiso de superposición concedido" : "Primero debes autorizar: Mostrar sobre otras aplicaciones")+"\nWA/WB: "+WhatsAppNotifications.status(this)); }
    private void requestTorch() {
        if(checkSelfPermission(Manifest.permission.CAMERA)!=android.content.pm.PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.CAMERA},20);
        else Toast.makeText(this,"Lámpara autorizada. Usa el menú flotante.",Toast.LENGTH_SHORT).show();
    }
    private void startOverlay() {
        if(!Settings.canDrawOverlays(this)) {
            Intent in = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()));
            startActivity(in); Toast.makeText(this,"Autoriza mostrar sobre otras apps y vuelve aquí",Toast.LENGTH_LONG).show(); return;
        }
        if(Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 10);
        }
        try { startForegroundService(new Intent(this,OverlayService.class)); Toast.makeText(this,"Panel activado",Toast.LENGTH_SHORT).show(); }
        catch(Exception e) { Toast.makeText(this,"No se pudo iniciar: " + e.getMessage(),Toast.LENGTH_LONG).show(); }
    }
    private Button button(String s) {
        Button b = new Button(this); b.setText(s); b.setAllCaps(false); b.setTextSize(16);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1,dp(58)); p.bottomMargin=dp(12); b.setLayoutParams(p); return b;
    }
    private int dp(float n) { return Math.round(getResources().getDisplayMetrics().density*n); }
}
