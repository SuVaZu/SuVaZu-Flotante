package mx.suvazu.flotante;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class OverlayService extends Service {
    private static final String CHANNEL = "suvazu_flotante";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private WindowManager wm;
    private WindowManager.LayoutParams lp;
    private LinearLayout panel, toolsMenu;
    private TextView clock, battery;
    private boolean batteryReceiverRegistered;
    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) { updateBattery(intent); }
    };
    private void updateBattery(Intent intent) {
        if (battery == null || intent == null) return;
        int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
        if (level < 0 || scale <= 0) { battery.setText("--%"); return; }
        int percent = Math.max(0, Math.min(100, Math.round(level * 100f / scale)));
        boolean plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
        battery.setText((plugged ? "⚡" : "") + percent + "%");
        battery.setTextColor(percent <= 20 ? 0xFFFF8A80 : percent <= 40 ? 0xFFFFD36B : 0xFF90E0AA);
        battery.setContentDescription("Batería " + percent + " por ciento" + (plugged ? ", conectada a corriente" : ""));
    }
    private void monitorBattery() {
        IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        Intent initial;
        if (Build.VERSION.SDK_INT >= 33) {
            initial = registerReceiver(batteryReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            initial = registerReceiver(batteryReceiver, filter);
        }
        batteryReceiverRegistered = true;
        updateBattery(initial);
    }
    private final LinearLayout[] sections = new LinearLayout[4];
    private final Button[] toggles = new Button[4];
    private final TextView[] chronoText = new TextView[2];
    private final TextView[] countText = new TextView[2];
    private final Button[] playButton = new Button[2];
    private final boolean[] showing = new boolean[4];
    private final boolean[] running = new boolean[2];
    private final long[] startedAt = new long[2], storedMs = new long[2];
    private final int[] count = new int[2];
    private boolean menuOpen = false;
    private android.content.SharedPreferences prefs;
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if(clock != null) clock.setText(new SimpleDateFormat("HH:mm",Locale.getDefault()).format(new Date()));
            for(int i=0;i<2;i++) updateChrono(i);
            handler.postDelayed(this, 250);
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        prefs = getSharedPreferences("flotante",MODE_PRIVATE);
        for(int i=0;i<4;i++) showing[i]=prefs.getBoolean("show"+i,false);
        for(int i=0;i<2;i++) {
            count[i]=prefs.getInt("count"+i,0);
            storedMs[i]=prefs.getLong("elapsed"+i,0);
            // Cronómetros continúan tras recreación del servicio mientras el dispositivo no se haya reiniciado.
            long anchor=prefs.getLong("anchor"+i,0);
            running[i]=prefs.getBoolean("running"+i,false) && anchor>0 && anchor<=SystemClock.elapsedRealtime();
            startedAt[i]=running[i]?anchor:SystemClock.elapsedRealtime();
        }
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Panel SuVaZu",NotificationManager.IMPORTANCE_LOW));
        Intent intent=new Intent(this,MainActivity.class);
        PendingIntent pi=PendingIntent.getActivity(this,0,intent,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n=new Notification.Builder(this,CHANNEL).setContentTitle("SuVaZu Flotante activo")
                .setContentText("Toca para abrir los controles de la app")
                .setSmallIcon(android.R.drawable.ic_menu_recent_history).setOngoing(true).setContentIntent(pi).build();
        if(Build.VERSION.SDK_INT>=34) startForeground(1001,n,android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(1001,n);
        if(!Settings.canDrawOverlays(this)) { stopSelf(); return; }
        wm=(WindowManager)getSystemService(WINDOW_SERVICE);
        buildPanel();
        monitorBattery();
        handler.post(tick);
    }

    private void buildPanel() {
        panel = new LinearLayout(this); panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(9),dp(7),dp(9),dp(9)); panel.setBackground(bg(0xEE202B35,16));
        panel.setElevation(dp(9));
        LinearLayout header=row(); header.setGravity(Gravity.CENTER_VERTICAL);
        TextView drag = txt("⠿",20,0xFFB8C4CC,true);
        drag.setGravity(Gravity.CENTER); header.addView(drag,new LinearLayout.LayoutParams(dp(37),dp(47)));
        clock=txt("00:00",28,Color.WHITE,true); clock.setGravity(Gravity.CENTER);
        header.addView(clock,new LinearLayout.LayoutParams(0,dp(50),1));
        battery=txt("--%",16,0xFF90E0AA,true);
        battery.setGravity(Gravity.CENTER);
        battery.setSingleLine(true);
        header.addView(battery,new LinearLayout.LayoutParams(dp(64),dp(44)));
        Button menu=btn("☷"); header.addView(menu,new LinearLayout.LayoutParams(dp(43),dp(43)));
        panel.addView(header);
        // Solo el asidero mueve el panel; los demás botones siguen siendo pulsables.
        drag.setOnTouchListener(new View.OnTouchListener() {
            float downX,downY; int originX,originY;
            @Override public boolean onTouch(View v, android.view.MotionEvent ev) {
                if(ev.getAction()==MotionEvent.ACTION_DOWN) { downX=ev.getRawX(); downY=ev.getRawY(); originX=lp.x; originY=lp.y; return true; }
                if(ev.getAction()==MotionEvent.ACTION_MOVE) {
                    lp.x=originX+Math.round(ev.getRawX()-downX);
                    lp.y=originY+Math.round(ev.getRawY()-downY);
                    constrainPosition();
                    wm.updateViewLayout(panel,lp); return true;
                }
                if(ev.getAction()==MotionEvent.ACTION_UP) { prefs.edit().putInt("x",lp.x).putInt("y",lp.y).apply(); return true; }
                return true;
            }
        });
        toolsMenu=new LinearLayout(this); toolsMenu.setOrientation(LinearLayout.VERTICAL);
        TextView hint=txt("MOSTRAR / OCULTAR",10,0xFFB8C4CC,true); hint.setPadding(dp(5),dp(7),0,dp(7)); toolsMenu.addView(hint);
        String[] names={"Cronómetro 1","Cronómetro 2","Contador 1","Contador 2"};
        for(int i=0;i<4;i++) {
            final int id=i; toggles[i]=btn(""); toggles[i].setTextSize(13);
            updateToggle(i,names[i]);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(37)); p.bottomMargin=dp(3);
            toolsMenu.addView(toggles[i],p);
            toggles[i].setOnClickListener(v->{ showing[id]=!showing[id]; prefs.edit().putBoolean("show"+id,showing[id]).apply();
                sections[id].setVisibility(showing[id]?View.VISIBLE:View.GONE); updateToggle(id,names[id]); });
        }
        Button close = btn("Cerrar aplicación");
        close.setTextSize(14);
        close.setTextColor(0xFFFFC6C6);
        close.setBackground(bg(0xFF54343B,8));
        LinearLayout.LayoutParams closeParams = new LinearLayout.LayoutParams(-1,dp(42));
        closeParams.topMargin=dp(5);
        toolsMenu.addView(close,closeParams);
        close.setOnClickListener(v -> {
            persist();
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
            ActivityManager manager = getSystemService(ActivityManager.class);
            if (manager != null) {
                for (ActivityManager.AppTask task : manager.getAppTasks()) {
                    task.finishAndRemoveTask();
                }
            }
        });
        toolsMenu.setVisibility(View.GONE); panel.addView(toolsMenu);
        menu.setOnClickListener(v->{menuOpen=!menuOpen;toolsMenu.setVisibility(menuOpen?View.VISIBLE:View.GONE);});
        for(int i=0;i<2;i++) makeChrono(i);
        for(int i=0;i<2;i++) makeCounter(i);
        lp=new WindowManager.LayoutParams(dp(260),WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                android.graphics.PixelFormat.TRANSLUCENT);
        lp.gravity=Gravity.TOP|Gravity.START;
        lp.x=prefs.getInt("x",dp(14)); lp.y=prefs.getInt("y",dp(110));
        wm.addView(panel,lp);
        panel.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)-> {
            if (r-l != or-ol || b-t != ob-ot) {
                int oldX=lp.x, oldY=lp.y;
                constrainPosition();
                if (oldX!=lp.x || oldY!=lp.y) wm.updateViewLayout(panel,lp);
            }
        });
    }
    private void constrainPosition() {
        android.graphics.Rect area = new android.graphics.Rect();
        if (Build.VERSION.SDK_INT >= 30) {
            android.view.WindowMetrics metrics = wm.getCurrentWindowMetrics();
            area.set(metrics.getBounds());
            android.graphics.Insets insets = metrics.getWindowInsets().getInsetsIgnoringVisibility(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            area.inset(insets.left, insets.top, insets.right, insets.bottom);
        } else {
            android.util.DisplayMetrics metrics = new android.util.DisplayMetrics();
            wm.getDefaultDisplay().getMetrics(metrics);
            area.set(0,0,metrics.widthPixels,metrics.heightPixels);
        }
        lp.x=Math.max(0,Math.min(lp.x,area.width()-Math.max(panel.getWidth(),lp.width)));
        lp.y=Math.max(0,Math.min(lp.y,area.height()-Math.max(panel.getHeight(),dp(66))));
    }
    private void updateToggle(int i,String label) { toggles[i].setText((showing[i]?"✓  ":"＋  ")+label); }
    private void makeChrono(int i) {
        final int id=i;
        LinearLayout section=new LinearLayout(this); section.setOrientation(LinearLayout.VERTICAL); section.setPadding(dp(5),dp(9),dp(5),dp(7));
        section.addView(txt("CRONÓMETRO "+(i+1),10,0xFFB9C7D0,true));
        LinearLayout line=row(); line.setGravity(Gravity.CENTER_VERTICAL);
        chronoText[i]=txt("00:00",23,Color.WHITE,true); chronoText[i].setGravity(Gravity.CENTER_VERTICAL); chronoText[i].setSingleLine(true); chronoText[i].setAutoSizeTextTypeUniformWithConfiguration(12,23,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        line.addView(chronoText[i],new LinearLayout.LayoutParams(0,dp(43),1));
        playButton[i]=btn(running[i]?"Ⅱ":"▶");
        line.addView(playButton[i],new LinearLayout.LayoutParams(dp(45),dp(43)));
        Button reset=btn("↺"); line.addView(reset,new LinearLayout.LayoutParams(dp(45),dp(43)));
        playButton[i].setOnClickListener(v->{
            if(running[id]) { storedMs[id]+=SystemClock.elapsedRealtime()-startedAt[id]; running[id]=false; }
            else { startedAt[id]=SystemClock.elapsedRealtime(); running[id]=true; }
            playButton[id].setText(running[id]?"Ⅱ":"▶"); persist(); updateChrono(id);
        });
        reset.setOnClickListener(v->{storedMs[id]=0; startedAt[id]=SystemClock.elapsedRealtime(); updateChrono(id);persist();});
        section.addView(line); sections[i]=section; section.setVisibility(showing[i]?View.VISIBLE:View.GONE);
        panel.addView(section);
    }
    private void makeCounter(int i) {
        final int id=i, idx=i+2;
        LinearLayout section=new LinearLayout(this); section.setOrientation(LinearLayout.VERTICAL); section.setPadding(dp(5),dp(9),dp(5),dp(7));
        section.addView(txt("CONTADOR "+(i+1),10,0xFFB9C7D0,true));
        LinearLayout line=row(); line.setGravity(Gravity.CENTER_VERTICAL);
        Button minus=btn("−"); line.addView(minus,new LinearLayout.LayoutParams(dp(45),dp(43)));
        countText[i]=txt(String.valueOf(count[i]),25,Color.WHITE,true); countText[i].setGravity(Gravity.CENTER); countText[i].setSingleLine(true); countText[i].setAutoSizeTextTypeUniformWithConfiguration(12,25,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        line.addView(countText[i],new LinearLayout.LayoutParams(0,dp(43),1));
        Button plus=btn("+"); line.addView(plus,new LinearLayout.LayoutParams(dp(45),dp(43)));
        Button reset=btn("↺"); line.addView(reset,new LinearLayout.LayoutParams(dp(42),dp(43)));
        minus.setOnClickListener(v->{count[id]=Math.max(0,count[id]-1);updateCount(id);});
        plus.setOnClickListener(v->{if(count[id]<999999)count[id]++;updateCount(id);});
        reset.setOnClickListener(v->{count[id]=0;updateCount(id);});
        section.addView(line); sections[idx]=section; section.setVisibility(showing[idx]?View.VISIBLE:View.GONE);
        panel.addView(section);
    }
    private void updateCount(int i) { countText[i].setText(String.valueOf(count[i]));persist(); }
    private void updateChrono(int i) {
        if(chronoText[i]==null)return;
        long ms=storedMs[i]+(running[i]?Math.max(0,SystemClock.elapsedRealtime()-startedAt[i]):0);
        long seconds=ms/1000;
        chronoText[i].setText(String.format(Locale.US,"%02d:%02d:%02d",seconds/3600,(seconds/60)%60,seconds%60));
    }
    private void persist() {
        android.content.SharedPreferences.Editor e=prefs.edit();
        for(int i=0;i<2;i++) {
            e.putInt("count"+i,count[i]);e.putLong("elapsed"+i,storedMs[i]);
            e.putLong("anchor"+i,startedAt[i]);e.putBoolean("running"+i,running[i]);
        }
        e.apply();
    }
    private LinearLayout row() {LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);return l;}
    private TextView txt(String s,int size,int color,boolean bold) {
        TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);
        if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return v;
    }
    private Button btn(String s) {
        Button b=new Button(this); b.setText(s); b.setAllCaps(false);b.setTextSize(20);
        b.setTextColor(0xFFFFFFFF);b.setPadding(0,0,0,0);b.setMinHeight(0);b.setMinimumHeight(0);
        b.setBackground(bg(0xFF3A4855,8));return b;
    }
    private GradientDrawable bg(int color,int radius) {GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private int dp(float n){return Math.round(getResources().getDisplayMetrics().density*n);}
    @Override public int onStartCommand(Intent intent,int flags,int startId){return START_STICKY;}
    @Override public void onDestroy(){ handler.removeCallbacks(tick); if(batteryReceiverRegistered) unregisterReceiver(batteryReceiver); persist(); if(wm!=null && panel!=null){try{wm.removeView(panel);}catch(Exception ignored){}} super.onDestroy(); }
    @Override public IBinder onBind(Intent intent){return null;}
}
