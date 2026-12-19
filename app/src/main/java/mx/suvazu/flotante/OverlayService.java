package mx.suvazu.flotante;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.media.AudioAttributes;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.graphics.Rect;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class OverlayService extends Service {
    public static final String ACTION_CLOSE="mx.suvazu.flotante.CLOSE_PANEL";
    public static final String ACTION_STOP_ALARM="mx.suvazu.flotante.STOP_ALARM";
    public static volatile boolean active;
    private static final String CHANNEL = "suvazu_flotante";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private WindowManager wm;
    private WindowManager.LayoutParams lp;
    private LinearLayout panel, toolsMenu, body, alertPanel, noticeRow;
    private ScrollView bodyScroll;
    private TextView alertText;
    private final TextView[] noticeCounts=new TextView[2];
    private final LinearLayout[] noticeCells=new LinearLayout[2];
    private final String[] noticePackages={WhatsAppNotifications.WA,WhatsAppNotifications.WB};
    private int batteryTriggeredMask, batteryAlert, lastBattery=-1;
    private final boolean[] timerAlert=new boolean[2];
    private boolean alarming=false;
    private Ringtone ringtone;
    private Vibrator vibrator;
    private PowerManager.WakeLock wakeLock;
    private final AudioAttributes alarmAudio=new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
    private TextView clock, battery;
    private boolean batteryReceiverRegistered;
    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if(Intent.ACTION_BATTERY_CHANGED.equals(intent.getAction())) updateBattery(intent);
            else if(Intent.ACTION_SCREEN_ON.equals(intent.getAction()) || Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) {
                handler.removeCallbacks(tick); handler.post(tick);
            }
        }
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
        // Rearm only after a recharge (or a new session already above the threshold).
        if(lastBattery<0 || plugged) batteryTriggeredMask=PanelLogic.rearmBattery(batteryTriggeredMask,percent);
        int threshold=PanelLogic.crossedBattery(batteryTriggeredMask,percent);
        if(threshold>0 && (lastBattery<0 || percent<lastBattery || !plugged && percent==lastBattery)) {
            batteryTriggeredMask=PanelLogic.markBattery(batteryTriggeredMask,percent);
            if(batteryAlert==0 || threshold<batteryAlert) batteryAlert=threshold;
        }
        lastBattery=percent;
        persist();
        syncAlarms();
    }
    private void monitorBattery() {
        IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        filter.addAction(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_SCREEN_OFF);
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
    private final TextView[] timerText = new TextView[2];
    private final Button[] timerPlay = new Button[2];
    private final long[] presets=new long[2], remaining=new long[2], deadline=new long[2];
    private final boolean[] timerRunning=new boolean[2];
    private final LinearLayout[] editors=new LinearLayout[2];
    private final TextView[] editorValues=new TextView[2], editorErrors=new TextView[2];
    private String editorDigits="";
    private boolean replaceDigits;
    private int editing=-1;
    private int bootCount=-1;
    private final Button[] playButton = new Button[2];
    private final boolean[] showing = new boolean[4];
    private final boolean[] running = new boolean[2];
    private final long[] startedAt = new long[2], storedMs = new long[2];

    private boolean menuOpen = false;
    private android.content.SharedPreferences prefs;
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if(clock != null) setTextIfChanged(clock,new SimpleDateFormat("HH:mm",Locale.getDefault()).format(new Date()));
            for(int i=0;i<2;i++) updateChrono(i);
            refreshTimers();
            refreshNotices();
            if(alarming && ringtone!=null && !ringtone.isPlaying()) {
                try { ringtone.play(); } catch(RuntimeException ignored) {}
            }
            PowerManager pm=getSystemService(PowerManager.class);
            long delay=500;
            if(pm!=null && !pm.isInteractive()) {
                delay=alarming?1000:30000;
                for(int i=0;i<2;i++) if(timerRunning[i])
                    delay=Math.min(delay,Math.max(50,deadline[i]-SystemClock.elapsedRealtime()));
            }
            handler.postDelayed(this,delay);
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        prefs = getSharedPreferences("flotante",MODE_PRIVATE);
        bootCount=Settings.Global.getInt(getContentResolver(),"boot_count",-1);
        boolean sameBoot=bootCount>=0 && prefs.getInt("bootCount",-2)==bootCount;
        batteryTriggeredMask=prefs.getInt("batteryMask",0);
        batteryAlert=prefs.getInt("batteryAlert",0);
        for(int i=0;i<4;i++) showing[i]=prefs.getBoolean("show"+i,false);
        for(int i=0;i<2;i++) {
            presets[i]=prefs.getLong("timerPreset"+i,0);
            remaining[i]=prefs.getLong("timerRemaining"+i,presets[i]);
            deadline[i]=prefs.getLong("timerDeadline"+i,0);
            timerRunning[i]=sameBoot && prefs.getBoolean("timerRunning"+i,false) && deadline[i]>0;
            timerAlert[i]=prefs.getBoolean("timerAlert"+i,false);
            storedMs[i]=prefs.getLong("elapsed"+i,0);
            // Cronómetros continúan tras recreación del servicio mientras el dispositivo no se haya reiniciado.
            long anchor=prefs.getLong("anchor"+i,0);
            running[i]=prefs.getBoolean("running"+i,false) && anchor>0 && anchor<=SystemClock.elapsedRealtime();
            startedAt[i]=running[i]?anchor:SystemClock.elapsedRealtime();
        }
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Panel SuVaZu",NotificationManager.IMPORTANCE_LOW));
        Notification n=buildNotification();
        if(Build.VERSION.SDK_INT>=34) startForeground(1001,n,android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(1001,n);
        if(!Settings.canDrawOverlays(this)) { stopSelf(); return; }
        wm=(WindowManager)getSystemService(WINDOW_SERVICE);
        buildPanel();
        active=true;
        monitorBattery();
        refreshTimers();
        refreshNotices();
        syncAlarms();
        handler.post(tick);
    }

    private Notification buildNotification() {
        Intent intent=new Intent(this,MainActivity.class);
        PendingIntent pi=PendingIntent.getActivity(this,0,intent,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder builder=new Notification.Builder(this,CHANNEL)
                .setContentTitle(hasAlarm()?"SuVaZu Flotante — alarma":"SuVaZu Flotante activo")
                .setContentText(hasAlarm()?alarmLabel():"Toca para abrir los controles de la app")
                .setSmallIcon(android.R.drawable.ic_menu_recent_history).setOngoing(true).setContentIntent(pi)
                .setOnlyAlertOnce(true);
        if(hasAlarm()) {
            PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,OverlayService.class).setAction(ACTION_STOP_ALARM),
                    PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
            builder.addAction(new Notification.Action.Builder(null,"Detener alarma",stop).build());
        }
        return builder.build();
    }

    private boolean hasAlarm() { return batteryAlert>0 || timerAlert[0] || timerAlert[1]; }
    private String alarmLabel() {
        StringBuilder msg=new StringBuilder();
        if(batteryAlert>0) msg.append("Batería al ").append(batteryAlert).append("%");
        for(int i=0;i<2;i++) if(timerAlert[i]) {
            if(msg.length()>0) msg.append(" · ");
            msg.append("Temporizador ").append(i+1).append(" terminado");
        }
        return msg.toString();
    }
    private void syncAlarms() {
        if(alertPanel==null) return;
        boolean on=hasAlarm();
        alertText.setText(alarmLabel());
        alertPanel.setVisibility(on?View.VISIBLE:View.GONE);
        if(on && !alarming) {
            alarming=true;
            try {
                android.net.Uri uri=RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
                if(uri==null) uri=RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
                ringtone=RingtoneManager.getRingtone(this,uri);
                if(ringtone!=null) {
                    ringtone.setAudioAttributes(alarmAudio);
                    if(Build.VERSION.SDK_INT>=28) ringtone.setLooping(true);
                    ringtone.play();
                }
            } catch(RuntimeException ignored) {}
            try {
                vibrator=(Vibrator)getSystemService(VIBRATOR_SERVICE);
                if(vibrator!=null && vibrator.hasVibrator())
                    vibrator.vibrate(VibrationEffect.createWaveform(new long[]{0,450,450,450,900},0),alarmAudio);
            } catch(RuntimeException ignored) {}
        } else if(!on && alarming) silenceAlarm();
        NotificationManager nm=getSystemService(NotificationManager.class);
        if(nm!=null) nm.notify(1001,buildNotification());
        updateWakeLock();
    }
    private void silenceAlarm() {
        if(ringtone!=null) { try { ringtone.stop(); } catch(RuntimeException ignored) {} ringtone=null; }
        if(vibrator!=null) { try { vibrator.cancel(); } catch(RuntimeException ignored) {} vibrator=null; }
        alarming=false;
    }
    private void stopAlarms() {
        batteryAlert=0;
        timerAlert[0]=timerAlert[1]=false;
        persist();
        syncAlarms();
    }
    private void updateWakeLock() {
        // No lock while idle: only active countdowns / alarms need to run with screen off.
        boolean needed=active && (timerRunning[0] || timerRunning[1] || hasAlarm());
        if(needed) {
            if(wakeLock==null) {
                PowerManager pm=getSystemService(PowerManager.class);
                if(pm!=null) { wakeLock=pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"SuVaZu:activeTimer"); wakeLock.setReferenceCounted(false); }
            }
            if(wakeLock!=null && !wakeLock.isHeld()) wakeLock.acquire();
        } else releaseWakeLock();
    }
    private void releaseWakeLock() { if(wakeLock!=null && wakeLock.isHeld()) wakeLock.release(); }
    private void closePanel(boolean closeTask) {
        for(int i=0;i<2;i++) if(timerRunning[i]) {
            remaining[i]=Math.max(0,deadline[i]-SystemClock.elapsedRealtime()); timerRunning[i]=false;
        }
        batteryAlert=0; timerAlert[0]=timerAlert[1]=false;
        active=false; persist(); silenceAlarm(); releaseWakeLock();
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
        if(closeTask) {
            ActivityManager manager=getSystemService(ActivityManager.class);
            if(manager!=null) for(ActivityManager.AppTask task:manager.getAppTasks()) task.finishAndRemoveTask();
        }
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
        makeNoticeRow();
        makeAlarmPanel();
        bodyScroll=new ScrollView(this) {
            @Override protected void onMeasure(int widthSpec,int heightSpec) {
                int max=Math.max(dp(80),screenHeight()-dp(84)-visibleHeight(noticeRow)-visibleHeight(alertPanel));
                int mode=View.MeasureSpec.getMode(heightSpec);
                int limit=mode==View.MeasureSpec.UNSPECIFIED?max:Math.min(max,View.MeasureSpec.getSize(heightSpec));
                super.onMeasure(widthSpec,View.MeasureSpec.makeMeasureSpec(limit,View.MeasureSpec.AT_MOST));
            }
        };
        bodyScroll.setVerticalScrollBarEnabled(false);
        body=new LinearLayout(this); body.setOrientation(LinearLayout.VERTICAL);
        bodyScroll.addView(body,new ScrollView.LayoutParams(-1,-2));
        panel.addView(bodyScroll,new LinearLayout.LayoutParams(-1,-2));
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
        String[] names={"Cronómetro 1","Cronómetro 2","Temporizador 1","Temporizador 2"};
        for(int i=0;i<4;i++) {
            final int id=i; toggles[i]=btn(""); toggles[i].setTextSize(13);
            updateToggle(i,names[i]);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(37)); p.bottomMargin=dp(3);
            toolsMenu.addView(toggles[i],p);
            toggles[i].setOnClickListener(v->{ showing[id]=!showing[id]; prefs.edit().putBoolean("show"+id,showing[id]).apply();
                if(id>=2 && editing==id-2 && !showing[id]) closeEditor(); sections[id].setVisibility(showing[id]?View.VISIBLE:View.GONE); updateToggle(id,names[id]); });
        }
        Button close = btn("Cerrar aplicación");
        close.setTextSize(14);
        close.setTextColor(0xFFFFC6C6);
        close.setBackground(bg(0xFF54343B,8));
        LinearLayout.LayoutParams closeParams = new LinearLayout.LayoutParams(-1,dp(42));
        closeParams.topMargin=dp(5);
        toolsMenu.addView(close,closeParams);
        close.setOnClickListener(v -> closePanel(true));
        toolsMenu.setVisibility(View.GONE); body.addView(toolsMenu);
        menu.setOnClickListener(v->{ if(editing>=0) closeEditor(); menuOpen=!menuOpen;toolsMenu.setVisibility(menuOpen?View.VISIBLE:View.GONE); if(menuOpen) bodyScroll.smoothScrollTo(0,0); });
        for(int i=0;i<2;i++) makeChrono(i);
        for(int i=0;i<2;i++) makeTimer(i);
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
        body.addView(section);
    }
    private int screenHeight() {
        if(Build.VERSION.SDK_INT>=30) {
            WindowMetrics m=wm.getCurrentWindowMetrics();
            android.graphics.Insets insets=m.getWindowInsets().getInsetsIgnoringVisibility(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            return m.getBounds().height()-insets.top-insets.bottom;
        }
        android.util.DisplayMetrics dm=new android.util.DisplayMetrics();
        wm.getDefaultDisplay().getMetrics(dm); return dm.heightPixels;
    }
    private int visibleHeight(View v) {
        return v==null || v.getVisibility()!=View.VISIBLE?0:Math.max(v.getMeasuredHeight(),dp(40));
    }
    private void makeNoticeRow() {
        noticeRow=row(); noticeRow.setGravity(Gravity.CENTER);
        for(int i=0;i<2;i++) {
            final String pkg=noticePackages[i];
            LinearLayout cell=row(); cell.setGravity(Gravity.CENTER);
            cell.setPadding(dp(4),dp(2),dp(4),dp(2));
            try {
                ImageView icon=new ImageView(this);
                icon.setImageDrawable(getPackageManager().getApplicationIcon(pkg));
                cell.addView(icon,new LinearLayout.LayoutParams(dp(23),dp(23)));
            } catch(Exception ignored) {}
            TextView count=txt(i==0?"WA":"WB",14,0xFF90E0AA,true);
            count.setPadding(dp(4),0,dp(4),0);
            cell.addView(count);
            cell.setOnClickListener(v->{
                try {
                    Intent launch=getPackageManager().getLaunchIntentForPackage(pkg);
                    if(launch!=null) { launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(launch); }
                } catch(RuntimeException ignored) {}
            });
            noticeCells[i]=cell; noticeCounts[i]=count;
            noticeRow.addView(cell,new LinearLayout.LayoutParams(0,dp(32),1));
        }
        noticeRow.setVisibility(View.GONE); panel.addView(noticeRow);
    }
    private void refreshNotices() {
        if(noticeRow==null) return;
        int[] counts={WhatsAppNotifications.waCount,WhatsAppNotifications.wbCount};
        noticeRow.setVisibility(counts[0]+counts[1]>0?View.VISIBLE:View.GONE);
        float alpha=(SystemClock.elapsedRealtime()/900)%2==0?1f:0.48f;
        for(int i=0;i<2;i++) {
            noticeCells[i].setVisibility(counts[i]>0?View.VISIBLE:View.GONE);
            if(counts[i]>0) {
                setTextIfChanged(noticeCounts[i],(i==0?"WA ":"WB ")+counts[i]);
                noticeCells[i].setAlpha(alpha);
                noticeCells[i].setContentDescription((i==0?"WhatsApp ":"WhatsApp Business ")+counts[i]+" notificaciones pendientes");
            }
        }
    }
    private void makeAlarmPanel() {
        alertPanel=new LinearLayout(this); alertPanel.setOrientation(LinearLayout.VERTICAL);
        alertPanel.setPadding(dp(4),dp(4),dp(4),dp(4));
        alertPanel.setBackground(bg(0xFF54343B,10));
        alertText=txt("",13,0xFFFFC6C6,true); alertText.setGravity(Gravity.CENTER);
        alertPanel.addView(alertText,new LinearLayout.LayoutParams(-1,-2));
        Button stop=btn("Detener alarma"); stop.setTextSize(15); stop.setBackground(bg(0xFFB72B35,8));
        alertPanel.addView(stop,new LinearLayout.LayoutParams(-1,dp(46)));
        stop.setOnClickListener(v->stopAlarms());
        alertPanel.setVisibility(View.GONE); panel.addView(alertPanel);
    }
    private void makeTimer(int i) {
        final int id=i;
        LinearLayout section=new LinearLayout(this); section.setOrientation(LinearLayout.VERTICAL);
        section.setPadding(dp(5),dp(9),dp(5),dp(7));
        LinearLayout titleRow=row(); titleRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView label=txt("TEMPORIZADOR "+(i+1),10,0xFFB9C7D0,true); label.setGravity(Gravity.CENTER_VERTICAL);
        titleRow.addView(label,new LinearLayout.LayoutParams(0,dp(34),1));
        Button configure=btn("⚙"); configure.setTextSize(17);
        configure.setContentDescription("Configurar temporizador "+(i+1));
        titleRow.addView(configure,new LinearLayout.LayoutParams(dp(39),dp(30)));
        section.addView(titleRow);
        LinearLayout line=row(); line.setGravity(Gravity.CENTER_VERTICAL);
        timerText[i]=txt("00:00:00",23,Color.WHITE,true); timerText[i].setGravity(Gravity.CENTER_VERTICAL);
        timerText[i].setSingleLine(true); timerText[i].setAutoSizeTextTypeUniformWithConfiguration(12,23,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        line.addView(timerText[i],new LinearLayout.LayoutParams(0,dp(43),1));
        timerText[i].setOnClickListener(v->openEditor(id));
        configure.setOnClickListener(v->openEditor(id));
        timerPlay[i]=btn(timerRunning[i]?"Ⅱ":"▶");
        line.addView(timerPlay[i],new LinearLayout.LayoutParams(dp(45),dp(43)));
        Button reset=btn("↺"); line.addView(reset,new LinearLayout.LayoutParams(dp(45),dp(43)));
        timerPlay[i].setOnClickListener(v->{
            if(timerRunning[id]) {
                remaining[id]=Math.max(0,deadline[id]-SystemClock.elapsedRealtime());
                timerRunning[id]=false;
            } else {
                if(remaining[id]<=0) remaining[id]=presets[id];
                if(remaining[id]<=0) {openEditor(id);return;}
                timerAlert[id]=false; deadline[id]=SystemClock.elapsedRealtime()+remaining[id]; timerRunning[id]=true;
            }
            persist(); refreshTimers(); syncAlarms(); handler.removeCallbacks(tick); handler.post(tick);
        });
        reset.setOnClickListener(v->{
            timerRunning[id]=false; remaining[id]=presets[id]; timerAlert[id]=false; persist(); refreshTimers(); syncAlarms(); handler.removeCallbacks(tick); handler.post(tick);
        });
        section.addView(line);
        makeEditor(i,section);
        sections[i+2]=section; section.setVisibility(showing[i+2]?View.VISIBLE:View.GONE);
        body.addView(section);
    }
    private void makeEditor(int i,LinearLayout section) {
        LinearLayout editor=new LinearLayout(this); editor.setOrientation(LinearLayout.VERTICAL);
        editor.setPadding(dp(3),dp(5),dp(3),dp(5));
        editor.setBackground(bg(0xFF293946,10));
        TextView hint=txt("HORAS : MINUTOS : SEGUNDOS",10,0xFFC5D1D8,true); hint.setGravity(Gravity.CENTER);
        editor.addView(hint);
        TextView value=txt("00:00:00",24,Color.WHITE,true); value.setGravity(Gravity.CENTER);
        editor.addView(value,new LinearLayout.LayoutParams(-1,dp(38))); editorValues[i]=value;
        TextView error=txt("",10,0xFFFF8A80,false); error.setGravity(Gravity.CENTER); editor.addView(error); editorErrors[i]=error;
        String[] keys={"1","2","3","4","5","6","7","8","9","C","0","⌫"};
        for(int r=0;r<4;r++) {
            LinearLayout row=row();
            for(int c=0;c<3;c++) {
                final String key=keys[r*3+c]; Button b=btn(key); b.setTextSize(18);
                LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(36),1);
                p.setMargins(dp(2),dp(2),dp(2),dp(2)); row.addView(b,p);
                b.setOnClickListener(v->editKey(i,key));
            }
            editor.addView(row);
        }
        LinearLayout actions=row();
        Button cancel=btn("Cancelar"); cancel.setTextSize(12);
        Button save=btn("Aceptar"); save.setTextSize(12); save.setBackground(bg(0xFF2F614F,8));
        actions.addView(cancel,new LinearLayout.LayoutParams(0,dp(40),1));
        actions.addView(save,new LinearLayout.LayoutParams(0,dp(40),1));
        cancel.setOnClickListener(v->closeEditor());
        save.setOnClickListener(v->{
            if(editing!=i) return;
            long ms=PanelLogic.parseDigits(editorDigits);
            if(ms<=0) {editorErrors[i].setText(ms<0?"Minutos y segundos: 0–59":"Introduce un tiempo mayor a cero");return;}
            presets[i]=remaining[i]=ms; timerRunning[i]=false; timerAlert[i]=false;
            closeEditor(); persist(); refreshTimers(); syncAlarms(); handler.removeCallbacks(tick); handler.post(tick);
        });
        editor.addView(actions);
        editor.setVisibility(View.GONE); editors[i]=editor; section.addView(editor);
    }
    private void openEditor(int i) {
        if(editing>=0) closeEditor();
        menuOpen=false; toolsMenu.setVisibility(View.GONE);
        editing=i; long seconds=presets[i]/1000;
        editorDigits=String.format(Locale.US,"%02d%02d%02d",seconds/3600,seconds/60%60,seconds%60);
        replaceDigits=true; editorErrors[i].setText("");
        editorValues[i].setText(PanelLogic.formatDigits(editorDigits));
        editors[i].setVisibility(View.VISIBLE);
        editors[i].post(()->editors[i].requestRectangleOnScreen(new Rect(0,0,editors[i].getWidth(),editors[i].getHeight()),false));
    }
    private void editKey(int i,String key) {
        if(editing!=i) return;
        if("C".equals(key)) {editorDigits="";replaceDigits=false;}
        else if("⌫".equals(key)) {replaceDigits=false;if(!editorDigits.isEmpty())editorDigits=editorDigits.substring(0,editorDigits.length()-1);}
        else {if(replaceDigits){editorDigits="";replaceDigits=false;}if(editorDigits.length()<6)editorDigits+=key;}
        editorErrors[i].setText(""); editorValues[i].setText(PanelLogic.formatDigits(editorDigits));
    }
    private void closeEditor() {
        if(editing>=0) editors[editing].setVisibility(View.GONE);
        editing=-1;
    }
    private void refreshTimers() {
        boolean changed=false; long now=SystemClock.elapsedRealtime();
        for(int i=0;i<2;i++) {
            if(timerRunning[i]) {
                remaining[i]=Math.max(0,deadline[i]-now);
                if(remaining[i]==0) {timerRunning[i]=false;timerAlert[i]=true;changed=true;}
            }
            if(timerText[i]!=null) {
                setTextIfChanged(timerText[i],PanelLogic.formatDuration((remaining[i]+999)/1000));
                setTextIfChanged(timerPlay[i],timerRunning[i]?"Ⅱ":"▶");
                timerText[i].setTextColor(timerAlert[i]?0xFFFF8A80:Color.WHITE);
            }
        }
        if(changed) {persist();syncAlarms();}
    }
    private void setTextIfChanged(TextView view,String text) {
        if(view!=null && !text.contentEquals(view.getText())) view.setText(text);
    }
    private void updateChrono(int i) {
        if(chronoText[i]==null)return;
        long ms=storedMs[i]+(running[i]?Math.max(0,SystemClock.elapsedRealtime()-startedAt[i]):0);
        long seconds=ms/1000;
        setTextIfChanged(chronoText[i],PanelLogic.formatDuration(seconds));
    }
    private void persist() {
        android.content.SharedPreferences.Editor e=prefs.edit();
        for(int i=0;i<2;i++) {
            e.putLong("elapsed"+i,storedMs[i]);
            e.putLong("anchor"+i,startedAt[i]);e.putBoolean("running"+i,running[i]);
            e.putLong("timerPreset"+i,presets[i]);
            e.putLong("timerRemaining"+i,timerRunning[i]?Math.max(0,deadline[i]-SystemClock.elapsedRealtime()):remaining[i]);
            e.putLong("timerDeadline"+i,deadline[i]); e.putBoolean("timerRunning"+i,timerRunning[i]);
            e.putBoolean("timerAlert"+i,timerAlert[i]);
        }
        e.putInt("bootCount",bootCount).putInt("batteryMask",batteryTriggeredMask).putInt("batteryAlert",batteryAlert);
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
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        String action=intent==null?null:intent.getAction();
        if(ACTION_CLOSE.equals(action)) {closePanel(false);return START_NOT_STICKY;}
        if(ACTION_STOP_ALARM.equals(action)) stopAlarms();
        return START_STICKY;
    }
    @Override public void onDestroy(){
        active=false; handler.removeCallbacks(tick); silenceAlarm(); releaseWakeLock();
        if(batteryReceiverRegistered) unregisterReceiver(batteryReceiver);
        if(prefs!=null) persist();
        if(wm!=null && panel!=null){try{wm.removeView(panel);}catch(Exception ignored){}}
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent){return null;}
}
