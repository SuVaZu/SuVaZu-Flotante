package mx.suvazu.flotante;

import android.app.*;
import android.text.*;
import android.text.method.DigitsKeyListener;
import android.content.pm.PackageManager;
import android.view.inputmethod.InputMethodManager;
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
    private LinearLayout panel, toolsMenu, body, alertPanel, noticeRow, header, utilityPanel, activeRow;
    private ImageButton drag;
    private TextView noticeStatus;
    private Button lampButton, pinButton, alarmSilence, reconnectButton;
    private ImageButton lampMini;
    private PanelGestures gestures;
    private int displaySize=1;
    private boolean fullWindow,restorePositionOnLayout;
    private int beforeChatX,beforeChatY;
    private String quickReminderId;
    private android.net.Uri latestCapture;
    private boolean latestVideo;
    private TextView recordingClock;
    private java.util.List<String> menuOrder;
    private java.util.Set<String> hiddenTools;
    private HorizontalScrollView quickNoteStrip;
    private LinearLayout quickNoteButtons;
    private int quickNoteIndex=-1,quickTimeIndex=-1;
    private String quickChatId,quickPinId,shortcutSignature="";
    private boolean pinEditorOpen,chatPickerOpen;
    private PinStore pins;
    private ChatArchive archive;
    private static OverlayService activeInstance;
    private static Object managementOwner;

    // A full-screen manager must not be obscured by the system overlay. The
    // service and alarms keep running. Only the floating view is hidden.
    static void beginManagement(Object owner){
        managementOwner=owner;
        OverlayService s=activeInstance;
        if(s!=null&&s.panel!=null){
            s.finishTyping();if(s.gestures!=null)s.gestures.cancel();
            if(s.quickNoteIndex>=0||s.quickPinId!=null||s.quickChatId!=null||s.pinEditorOpen||s.chatPickerOpen)s.minimizeQuick();
            s.panel.setVisibility(View.GONE);
        }
    }
    static void endManagement(Object owner){
        if(managementOwner!=owner)return;
        managementOwner=null;
        OverlayService s=activeInstance;
        if(s!=null&&s.panel!=null){
            // Invalidate note fields and list controls after full-screen edits.
            s.openedFavorites.removeIf(id->s.pins.get(id)==null);
            if(s.utility==2||s.utility==3||s.utility==4||s.utility==5||s.utility==6){s.noteDeleteConfirm=false;s.historyClearConfirm=false;s.drawUtility();}
            else s.applyPanelMode();
            s.panel.setVisibility(View.VISIBLE);
        }
    }
    private final java.util.Map<String,String> dismissed=new java.util.HashMap<>();
    private final java.util.Set<String> openedFavorites=new java.util.HashSet<>();
    private DeletedMessages deletedMessages;
    private static final class OpenChat {
        WhatsAppNotifications.Conversation latest;
        final java.util.LinkedHashMap<String,ChatMessage> messages=new java.util.LinkedHashMap<>();
        String draft="";
    }
    private final java.util.LinkedHashMap<String,OpenChat> openChats=new java.util.LinkedHashMap<>();
    private LinearLayout selectionBar,inlineReplies;
    private TextView availability;
    private boolean replyAvailable;
    private final java.util.LinkedHashSet<String> selectedMessageIds=new java.util.LinkedHashSet<>();
    private LinearLayout menuSplit;
    private int menuContentDp;
    private String messageHistorySearch="";
    private final java.util.Map<String,java.util.List<ChatMessage>> sessionReplies=new java.util.HashMap<>();
    private final java.util.Map<String,String> favoriteDrafts=new java.util.HashMap<>();
    private LinearLayout chatMessages;
    private ScrollView chatMessageScroll;
    private int chatLimit=35;
    private boolean confirmClearChat;
    private ReplyLibrary library;
    private CalculationHistory history;
    private int historyLimit=40;
    private boolean historyClearConfirm;
    
    private boolean messageHistoryClear;
    private final java.util.LinkedHashMap<String,Button> shortcutButtons=new java.util.LinkedHashMap<>();
    private final java.util.Map<String,String> reviewed=new java.util.HashMap<>();
    private WhatsAppNotifications.Conversation chatDisplayed;
    private EditText quickNoteField,replyField,focusedEditor;
    private TextView chatText;
    private Button sendReplyButton;
    private ScrollView quickNoteScroll;
    private LinearLayout quickNoteContent;
    private EditText noteField,noteTitleField;
    private boolean noteDetail;
    private String noteSearch="";
    private TextView noteView;
    private boolean compact, miniUtilityOpen, quickNoteOpen, notesTyping, noteEditing, noteDeleteConfirm, quickNoteEditing;
    private int utility=0; // 1 calculator, 2 notes, 3 settings, 7 chronometers, 8 timers, 9 quick timer selector
    private int launchTimerSlot=-1;
    
    private int batteryEnabled=15;
    private NotesStore notes;
    private TorchController torch;
    private String calc="";
    private boolean calcEvaluated,calcActive;
    private TextView calcDisplay;
    private boolean closeRequested;
    private ScrollView bodyScroll;
    private TextView alertText;
    private final TextView[] noticeCounts=new TextView[2];
    private final LinearLayout[] noticeCells=new LinearLayout[2];
    private final String[] noticePackages={WhatsAppNotifications.WA,WhatsAppNotifications.WB};
    private int batteryTriggeredMask, batteryAlert, lastBattery=-1;
    private final boolean[] timerAlert=new boolean[2];
    private final long[] timerSoundUntil=new long[2];
    private final Runnable alarmAudioStop=()->syncAlarms();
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
            else if(Intent.ACTION_SCREEN_ON.equals(intent.getAction()) || Intent.ACTION_SCREEN_OFF.equals(intent.getAction()) || Intent.ACTION_USER_PRESENT.equals(intent.getAction())) {
                WhatsAppNotifications.maintain(OverlayService.this,true);
                if(!WhatsAppNotifications.unlocked(OverlayService.this)){clearPrivateChatSession();if(utility==6){utility=0;drawUtility();}}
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
        int threshold=PanelLogic.crossedBattery(batteryTriggeredMask | (~batteryEnabled & 15),percent);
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
        filter.addAction(Intent.ACTION_USER_PRESENT);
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
    private final TextView[] chronoText = new TextView[2];
    private final TextView[] timerText = new TextView[2];
    private final Button[] timerPlay = new Button[2], timerReset=new Button[2];
    private final String[] timeTitles={"","","",""};
    private final long[] presets=new long[2], remaining=new long[2], deadline=new long[2];
    private final boolean[] timerRunning=new boolean[2];
    private final LinearLayout[] editors=new LinearLayout[2];
    private int editing=-1;
    private int bootCount=-1;
    private final Button[] playButton = new Button[2], chronoReset=new Button[2];
    private final boolean[] showing = new boolean[4];
    private final boolean[] running = new boolean[2];
    private final long[] startedAt = new long[2], storedMs = new long[2];

    private boolean menuOpen = false;
    private android.content.SharedPreferences prefs;
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if(clock != null) setTextIfChanged(clock,new SimpleDateFormat("HH:mm",Locale.getDefault()).format(new Date()));
            for(int i=0;i<2;i++) updateChrono(i);
            refreshTimers();ReminderStore.tick(OverlayService.this);
            WhatsAppNotifications.maintain(OverlayService.this,false);
            refreshNotices();refreshCompact();
            if(alarming && !hasSound(SystemClock.elapsedRealtime()))syncAlarms();
            if(alarming && ringtone!=null && !ringtone.isPlaying()) {
                try { ringtone.play(); } catch(RuntimeException ignored) {}
            }
            PowerManager pm=getSystemService(PowerManager.class);
            long delay=alarming||batteryAlert>0||timerAlert[0]||timerAlert[1]||running[0]||running[1]||timerRunning[0]||timerRunning[1]||WhatsAppNotifications.waCount>0||WhatsAppNotifications.wbCount>0||RecordingService.busy()||chatMessages!=null?500:1000;
            if(pm!=null && !pm.isInteractive()) {
                delay=alarming?1000:30000;
                for(int i=0;i<2;i++) if(timerRunning[i]&&!timerAlert[i])
                    delay=Math.min(delay,Math.max(50,deadline[i]-SystemClock.elapsedRealtime()));
            }
            handler.postDelayed(this,delay);
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        prefs = getSharedPreferences("flotante",MODE_PRIVATE);deletedMessages=PersonalSpaceData.get(this).deletedMessages;
        displaySize=PanelLogic.clampDisplaySize(prefs.getInt("displaySize",1));
        menuOrder=MenuLogic.order(prefs.getString("toolOrder",""));hiddenTools=MenuLogic.hidden(prefs.getString("hiddenTools",""));
        ReminderStore.process(this);
        bootCount=Settings.Global.getInt(getContentResolver(),"boot_count",-1);
        boolean sameBoot=bootCount>=0 && prefs.getInt("bootCount",-2)==bootCount;
        batteryTriggeredMask=prefs.getInt("batteryMask",0);
        batteryEnabled=prefs.getInt("batteryEnabled",15);
        PersonalSpaceData data=PersonalSpaceData.get(this);
        notes=data.notes;pins=data.pins;archive=data.archive;history=data.history;library=new ReplyLibrary(this);
        try{org.json.JSONObject j=new org.json.JSONObject(prefs.getString("closedNotices","{}"));java.util.Iterator<String> keys=j.keys();while(keys.hasNext()){String key=keys.next();dismissed.put(key,j.getString(key));}}catch(org.json.JSONException ignored){}
        batteryAlert=prefs.getInt("batteryAlert",0);
        for(int i=0;i<4;i++){showing[i]=prefs.getBoolean("show"+i,false);timeTitles[i]=prefs.getString("timeTitle"+i,"");}
        for(int i=0;i<2;i++) {
            presets[i]=prefs.getLong("timerPreset"+i,0);
            remaining[i]=prefs.getLong("timerRemaining"+i,presets[i]);
            deadline[i]=prefs.getLong("timerDeadline"+i,0);
            timerRunning[i]=sameBoot && prefs.getBoolean("timerRunning"+i,false) && deadline[i]>0;
            timerAlert[i]=prefs.getBoolean("timerAlert"+i,false);
            if(timerAlert[i])remaining[i]=Math.min(0,remaining[i]);
            timerSoundUntil[i]=sameBoot&&timerAlert[i]?prefs.getLong("timerSoundUntil"+i,0):0;
            storedMs[i]=prefs.getLong("elapsed"+i,0);
            // Cronómetros continúan tras recreación del servicio mientras el dispositivo no se haya reiniciado.
            long anchor=prefs.getLong("anchor"+i,0);
            running[i]=prefs.getBoolean("running"+i,false) && anchor>0 && anchor<=SystemClock.elapsedRealtime();
            startedAt[i]=running[i]?anchor:SystemClock.elapsedRealtime();
        }
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Panel FLAY",NotificationManager.IMPORTANCE_LOW));
        Notification n=buildNotification();
        if(Build.VERSION.SDK_INT>=34) startForeground(1001,n,android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(1001,n);
        if(!Settings.canDrawOverlays(this)) { stopSelf(); return; }
        wm=(WindowManager)getSystemService(WINDOW_SERVICE);
        buildPanel();
        torch=new TorchController(this,handler,this::updateLamp); updateLamp();
        active=true;activeInstance=this;
        if(managementOwner!=null)panel.setVisibility(View.GONE);
        WhatsAppNotifications.maintain(this,true);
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
                .setContentTitle(hasAlarm()?"FLAY — alarma":"FLAY activo")
                .setContentText(hasAlarm()?alarmLabel():"Toca para abrir los controles de la app")
                .setSmallIcon(android.R.drawable.ic_menu_recent_history).setOngoing(true).setContentIntent(pi)
                .setOnlyAlertOnce(true);
        if(hasSound(SystemClock.elapsedRealtime())) {
            PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,OverlayService.class).setAction(ACTION_STOP_ALARM),
                    PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
            builder.addAction(new Notification.Action.Builder(null,"Silenciar sonido",stop).build());
        }
        return builder.build();
    }

    private boolean hasAlarm() { return batteryAlert>0 || timerAlert[0] || timerAlert[1]; }
    private boolean hasSound(long now){return batteryAlert>0||PanelLogic.soundActive(timerSoundUntil[0],now)||PanelLogic.soundActive(timerSoundUntil[1],now);}
    private String alarmLabel() {
        StringBuilder msg=new StringBuilder();
        if(batteryAlert>0) msg.append("Batería al ").append(batteryAlert).append("%");
        for(int i=0;i<2;i++) if(timerAlert[i]) {
            if(msg.length()>0) msg.append(" · ");
            msg.append(toolTitle(i+2)).append(" · En retraso");
        }
        return msg.toString();
    }
    private void syncAlarms() {
        if(alertPanel==null) return;
        long now=SystemClock.elapsedRealtime();
        alertText.setText(alarmLabel());
        alertPanel.setVisibility(hasAlarm() && !compact&&!fullWindow?View.VISIBLE:View.GONE);
        boolean sound=hasSound(now);
        if(alarmSilence!=null)alarmSilence.setVisibility(sound?View.VISIBLE:View.GONE);
        if(sound && !alarming) {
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
        } else if(!sound && alarming) silenceAlarm();
        // Sound windows are separate from the latched visual alert. A second
        // expiration may overlap the first, but each timer requests just 5 s.
        handler.removeCallbacks(alarmAudioStop);
        long next=Long.MAX_VALUE;
        for(long until:timerSoundUntil)if(PanelLogic.soundActive(until,now))next=Math.min(next,until);
        if(next!=Long.MAX_VALUE)handler.postDelayed(alarmAudioStop,Math.max(1,next-now));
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
        // Manual silence stops audio, never acknowledges/finalizes an overdue timer.
        batteryAlert=0;
        timerSoundUntil[0]=timerSoundUntil[1]=0;
        persist();
        syncAlarms();
    }
    private void updateWakeLock() {
        // A monotonic clock keeps counting overdue time without a CPU lock.
        boolean needed=active && ((timerRunning[0]&&!timerAlert[0])||(timerRunning[1]&&!timerAlert[1])||hasSound(SystemClock.elapsedRealtime()));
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
        if(closeRequested)return; closeRequested=true;
        RecordingService.finishRecording();
        finishTyping();
        for(int i=0;i<2;i++) if(timerRunning[i]) {
            remaining[i]=PanelLogic.signedRemaining(deadline[i],SystemClock.elapsedRealtime());
            if(remaining[i]<=0)timerAlert[i]=true;
            timerRunning[i]=false;
        }
        batteryAlert=0; timerSoundUntil[0]=timerSoundUntil[1]=0;handler.removeCallbacks(alarmAudioStop);
        active=false;if(activeInstance==this)activeInstance=null;WhatsAppNotifications.maintain(this,false); persist(); silenceAlarm(); releaseWakeLock();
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
        header=row(); header.setGravity(Gravity.CENTER_VERTICAL|Gravity.CENTER_HORIZONTAL);
        clock=txt("00:00",26,Color.WHITE,true);clock.setGravity(Gravity.CENTER);clock.setSingleLine(true);
        clock.setAutoSizeTextTypeUniformWithConfiguration(18,26,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        header.addView(clock,new LinearLayout.LayoutParams(dp(86),dp(43)));
        GestureDetector sizeGestures=new GestureDetector(this,new GestureDetector.SimpleOnGestureListener(){
            @Override public boolean onDown(MotionEvent e){return true;}
            @Override public boolean onDoubleTap(MotionEvent e){setDisplaySize(PanelLogic.nextDisplaySize(displaySize));return true;}
        });
        clock.setContentDescription("Hora. Doble toque cambia el tamaño del reloj y accesos activos");
        clock.setOnTouchListener((v,event)->sizeGestures.onTouchEvent(event));
        battery=txt("--%",15,0xFF90E0AA,true);
        battery.setGravity(Gravity.CENTER);
        battery.setSingleLine(true);
        battery.setAutoSizeTextTypeUniformWithConfiguration(12,15,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        header.addView(battery,new LinearLayout.LayoutParams(dp(54),dp(43)));
        drag=iconButton(R.drawable.ic_flay_menu,"Menú",0xFFE8BE73,0xFF344450,this::toggleToolsMenu);
        drag.setImageTintList(null);
        drag.setContentDescription("Menú. Un toque abre o cierra; mantén pulsado y arrastra para mover; doble toque cambia entre vista normal y Accesos activos");
        drag.setPadding(dp(5),dp(5),dp(5),dp(5));header.addView(drag,new LinearLayout.LayoutParams(dp(42),dp(41)));
        activeRow=row();activeRow.setGravity(Gravity.CENTER_VERTICAL);
        lampMini=iconButton(R.drawable.ic_flashlight,"Apagar lámpara",0xFFFFD36B,0xFF665431,this::turnLampOff);
        LinearLayout.LayoutParams lampP=new LinearLayout.LayoutParams(dp(40),dp(38));lampP.leftMargin=dp(3);activeRow.addView(lampMini,lampP);lampMini.setVisibility(View.GONE);
        quickNoteStrip=new HorizontalScrollView(this);
        quickNoteStrip.setHorizontalScrollBarEnabled(true);
        quickNoteStrip.setScrollbarFadingEnabled(true);
        quickNoteStrip.setOverScrollMode(View.OVER_SCROLL_NEVER);quickNoteStrip.setContentDescription("Accesos activos");
        quickNoteButtons=row();
        quickNoteButtons.setGravity(Gravity.CENTER_VERTICAL);
        quickNoteStrip.addView(quickNoteButtons,new HorizontalScrollView.LayoutParams(-2,-2));
        activeRow.addView(quickNoteStrip,new LinearLayout.LayoutParams(0,dp(50),1));
        quickNoteStrip.setVisibility(View.GONE);
        panel.addView(header);
        panel.addView(activeRow,new LinearLayout.LayoutParams(-1,-2));activeRow.setVisibility(View.GONE);
        makeNoticeRow();
        makeAlarmPanel();
        quickNoteScroll=new ScrollView(this) {
            @Override protected void onMeasure(int w,int h) {
                int max=fullWindow?Math.max(dp(80),screenHeight()-dp(16)):availableBodyHeight();
                int limit=View.MeasureSpec.getMode(h)==View.MeasureSpec.UNSPECIFIED?max:Math.min(max,View.MeasureSpec.getSize(h));
                super.onMeasure(w,View.MeasureSpec.makeMeasureSpec(limit,fullWindow?View.MeasureSpec.EXACTLY:View.MeasureSpec.AT_MOST));
            }
        };
        quickNoteContent=new LinearLayout(this){
            @Override protected void onMeasure(int w,int h){
                // ScrollView measures its direct child with UNSPECIFIED height.
                // Respect the fixed note body so weighted text retains its viewport.
                int fixed=getLayoutParams()==null?-2:getLayoutParams().height;
                if(fixed>=0)h=View.MeasureSpec.makeMeasureSpec(fixed,View.MeasureSpec.EXACTLY);
                super.onMeasure(w,h);
            }
        };quickNoteContent.setOrientation(LinearLayout.VERTICAL);
        quickNoteScroll.addView(quickNoteContent,new ScrollView.LayoutParams(-1,-2));
        quickNoteScroll.setVisibility(View.GONE);
        panel.addView(quickNoteScroll,new LinearLayout.LayoutParams(-1,-2));
        bodyScroll=new ScrollView(this) {
            @Override protected void onMeasure(int widthSpec,int heightSpec) {
                int max=availableBodyHeight();
                int mode=View.MeasureSpec.getMode(heightSpec);
                int limit=mode==View.MeasureSpec.UNSPECIFIED?max:Math.min(max,View.MeasureSpec.getSize(heightSpec));
                super.onMeasure(widthSpec,View.MeasureSpec.makeMeasureSpec(limit,View.MeasureSpec.AT_MOST));
            }
        };
        bodyScroll.setVerticalScrollBarEnabled(false);
        body=new LinearLayout(this); body.setOrientation(LinearLayout.VERTICAL);
        bodyScroll.addView(body,new ScrollView.LayoutParams(-1,-2));
        panel.addView(bodyScroll,new LinearLayout.LayoutParams(-1,-2));
        gestures=new PanelGestures();
        drag.setOnClickListener(v->toggleToolsMenu());
        drag.setOnTouchListener(gestures);
        toolsMenu=new LinearLayout(this); toolsMenu.setOrientation(LinearLayout.VERTICAL);
        rebuildTools();
        toolsMenu.setVisibility(View.GONE); body.addView(toolsMenu);
        utilityPanel=new LinearLayout(this); utilityPanel.setOrientation(LinearLayout.VERTICAL); utilityPanel.setVisibility(View.GONE);
        body.addView(utilityPanel);
        for(int i=0;i<2;i++) makeChrono(i);
        for(int i=0;i<2;i++) makeTimer(i);
        lp=new WindowManager.LayoutParams(dp(290),WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                android.graphics.PixelFormat.TRANSLUCENT);
        lp.gravity=Gravity.TOP|Gravity.START;
        lp.x=prefs.getInt("x",dp(14)); lp.y=prefs.getInt("y",dp(110));
        wm.addView(panel,lp);
        panel.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)-> {
            if (r-l != or-ol || b-t != ob-ot) {
                restorePositionOnLayout=false;
                int oldX=lp.x, oldY=lp.y;
                constrainPosition();
                if (oldX!=lp.x || oldY!=lp.y) wm.updateViewLayout(panel,lp);
            }
        });
        setCompact(prefs.getBoolean("compact",false));
    }
    private String toolTitle(int id){
        String title=timeTitles[id].trim();
        return title.isEmpty()?(id<2?"Cronómetro "+(id+1):"Temporizador "+(id-1)):title;
    }
    private String miniTitle(int id){
        return PanelLogic.shortTitle(timeTitles[id],id<2?"C"+(id+1):"T"+(id-1));
    }
    private long chronoElapsed(int id){
        return storedMs[id]+(running[id]?Math.max(0,SystemClock.elapsedRealtime()-startedAt[id]):0);
    }
    private String miniTime(int id){
        if(id<2)return PanelLogic.formatMiniDuration(chronoElapsed(id)/1000);
        int i=id-2;
        return PanelLogic.timerDisplay(remaining[i],timerAlert[i],true);
    }
    private boolean timePaused(int id){return id<2?!running[id]:!timerRunning[id-2]&&!timerAlert[id-2];}
    private void updateTimeChip(Button b,int id){
        String name=(timePaused(id)?"Ⅱ ":"")+miniTitle(id),value=name+"\n"+miniTime(id);
        if(value.contentEquals(b.getText()))return;
        SpannableString styled=new SpannableString(value);
        styled.setSpan(new android.text.style.RelativeSizeSpan(.72f),0,name.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        styled.setSpan(new android.text.style.TypefaceSpan("monospace"),name.length()+1,value.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        b.setText(styled);
    }
    private EditText timeTitleField(int id){
        String fallback=id<2?"Cronómetro "+(id+1):"Temporizador "+(id-1);
        EditText field=editText(timeTitles[id],fallback+" · ✎",14,1,1);
        field.setSingleLine(true);field.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(40)});
        field.setPadding(dp(8),dp(3),dp(8),dp(3));field.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
        field.setContentDescription("Título editable de "+fallback);
        field.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){
                timeTitles[id]=s.toString();prefs.edit().putString("timeTitle"+id,timeTitles[id]).apply();
                
                if(id>=2&&timerAlert[id-2])alertText.setText(alarmLabel());
            }
            public void afterTextChanged(Editable e){}
        });
        return field;
    }
    private void toggleToolsMenu(){
        finishTyping();if(editing>=0)closeEditor();
        boolean open=!menuOpen;
        closeQuickContent();if(compact)miniUtilityOpen=false;
        if(utility==9){utility=0;launchTimerSlot=-1;}
        menuOpen=open;if(open)rebuildTools();applyPanelMode();
        if(open)bodyScroll.smoothScrollTo(0,0);
    }
    // Wait for the second tap before opening the menu. A hold arms dragging;
    // movement before the hold is ignored rather than treated as a click.
    private final class PanelGestures implements View.OnTouchListener{
        final int slop=ViewConfiguration.get(OverlayService.this).getScaledTouchSlop();
        final int doubleSlop=ViewConfiguration.get(OverlayService.this).getScaledDoubleTapSlop();
        final long doubleWait=ViewConfiguration.getDoubleTapTimeout();
        final long holdWait=ViewConfiguration.getLongPressTimeout();
        float x,y,lastX,lastY;int originX,originY;
        long downAt,lastUp=-1;boolean pressed,held,moved,invalid,second;
        final Runnable single=()->{lastUp=-1;if(!closeRequested&&drag!=null)drag.performClick();};
        final Runnable hold=()->{
            if(pressed&&!invalid){held=true;second=false;lastUp=-1;handler.removeCallbacks(single);drag.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);}
        };
        void cancel(){handler.removeCallbacks(hold);handler.removeCallbacks(single);pressed=false;lastUp=-1;}
        @Override public boolean onTouch(View v,MotionEvent event){
            long now=SystemClock.uptimeMillis();
            switch(event.getActionMasked()){
                case MotionEvent.ACTION_DOWN:
                    x=event.getRawX();y=event.getRawY();originX=lp.x;originY=lp.y;downAt=now;
                    second=PanelLogic.isDoubleTap(lastUp,now,doubleWait,Math.hypot(x-lastX,y-lastY),doubleSlop);
                    if(lastUp>=0){handler.removeCallbacks(single);lastUp=-1;}
                    pressed=true;held=false;moved=false;invalid=false;handler.postDelayed(hold,holdWait);return true;
                case MotionEvent.ACTION_MOVE:
                    if(!pressed)return true;
                    float dx=event.getRawX()-x,dy=event.getRawY()-y;
                    if(!held&&Math.hypot(dx,dy)>slop){invalid=true;handler.removeCallbacks(hold);}
                    if(held&&!invalid&&Math.hypot(dx,dy)>slop)moved=true;
                    if(held&&moved&&!invalid){
                        lp.x=originX+Math.round(dx);lp.y=originY+Math.round(dy);constrainPosition();wm.updateViewLayout(panel,lp);
                    }
                    return true;
                case MotionEvent.ACTION_POINTER_DOWN:
                    invalid=true;handler.removeCallbacks(hold);return true;
                case MotionEvent.ACTION_UP:
                    handler.removeCallbacks(hold);pressed=false;
                    if(moved)prefs.edit().putInt("x",lp.x).putInt("y",lp.y).apply();
                    if(held||invalid||now-downAt>=holdWait){lastUp=-1;return true;}
                    if(second){lastUp=-1;setCompact(!compact);}
                    else{lastUp=now;lastX=event.getRawX();lastY=event.getRawY();handler.postDelayed(single,doubleWait);}
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    if(moved)prefs.edit().putInt("x",lp.x).putInt("y",lp.y).apply();cancel();return true;
            }
            return true;
        }
    }
    private void setCompact(boolean value) {
        closeQuickContent();finishTyping();if(editing>=0)closeEditor();
        compact=value;miniUtilityOpen=false;
        if(utility==9){utility=0;launchTimerSlot=-1;}
        menuOpen=false;toolsMenu.setVisibility(View.GONE);
        if(!compact&&(utility==2||utility==4||utility==6))drawUtility();else applyPanelMode();
        prefs.edit().putBoolean("compact",value).apply();
    }
    static void captureAvailable(java.util.List<WhatsAppNotifications.Conversation> messages){
        OverlayService service=activeInstance;
        if(service==null||!active||service.archive==null||service.deletedMessages==null||!WhatsAppNotifications.unlocked(service)||!WhatsAppNotifications.previewEnabled(service))return;
        for(WhatsAppNotifications.Conversation c:messages){
            if(c.summary)continue;
            PinStore.Pin p=service.pins.forConversation(c);
            if(p==null&&service.archive.enabled())p=service.pins.record(c);
            if(p!=null&&service.quickPinId==null&&service.sameChat(service.chatDisplayed,c))service.quickPinId=p.id;
            try{
                String scope=service.sessionKey(c);service.deletedMessages.learnEchoes(scope,c.messages);
                if(p!=null){
                    String favorite="favorite:"+p.id;service.deletedMessages.learnEchoes(favorite,c.messages);
                    if(service.archive.enabled()){
                        java.util.ArrayList<ChatMessage> allowed=new java.util.ArrayList<>();
                        for(ChatMessage m:c.messages)if(!service.deletedMessages.hidden(scope,m)&&!service.deletedMessages.hidden(favorite,m))allowed.add(m);
                        service.archive.ingest(p.id,allowed);
                    }
                }
            }catch(RuntimeException ignored){}
        }
    }
    private String noticeKey(WhatsAppNotifications.Conversation c){return ChatMessage.digest(c.id+"|"+c.key);}
    private String sessionKey(WhatsAppNotifications.Conversation c){return c==null?"":ChatMessage.digest(c.id.contains("|shortcut:")?c.id:c.id+"|"+c.key+"|"+c.title);}
    private boolean sameChat(WhatsAppNotifications.Conversation a,WhatsAppNotifications.Conversation b){
        return a!=null&&b!=null&&a.summary==b.summary&&MessageLogic.sameConversation(a.id,a.key,a.title,b.id,b.key,b.title);
    }
    private OpenChat retainChat(WhatsAppNotifications.Conversation c){
        if(c==null)return null;
        String key=sessionKey(c);OpenChat r=openChats.get(key);
        if(r==null){r=new OpenChat();openChats.put(key,r);}
        boolean changed=r.latest==null||!r.latest.revision.equals(c.revision)||!r.latest.messageRevision.equals(c.messageRevision)||!r.latest.key.equals(c.key);
        r.latest=c;
        if(changed){deletedMessages.learnEchoes(key,c.messages);for(ChatMessage m:c.messages)if(!deletedMessages.hidden(key,m))r.messages.put(m.id,m);}
        while(r.messages.size()>200)r.messages.remove(r.messages.keySet().iterator().next());
        while(openChats.size()>12){String oldest=openChats.keySet().iterator().next();if(oldest.equals(key))break;openChats.remove(oldest);sessionReplies.remove(oldest);}
        return r;
    }
    private void rememberDraft(){
        if(replyField!=null&&WhatsAppNotifications.unlocked(this)&&WhatsAppNotifications.previewEnabled(this)&&WhatsAppNotifications.permitted(this)){
            String draft=replyField.getText().toString();
            if(chatDisplayed!=null)retainChat(chatDisplayed).draft=draft;
            if(quickPinId!=null){if(draft.isEmpty())favoriteDrafts.remove(quickPinId);else favoriteDrafts.put(quickPinId,draft);}
        }
    }
    private void clearPrivateChatSession(){
        if(quickChatId!=null||quickPinId!=null||pinEditorOpen){if(replyField!=null)replyField.setText("");minimizeQuick();}
        openChats.clear();sessionReplies.clear();favoriteDrafts.clear();
    }
    private WhatsAppNotifications.Conversation openLive(){
        if(chatDisplayed==null)return null;
        WhatsAppNotifications.Conversation current=WhatsAppNotifications.find(this,chatDisplayed.id);
        return sameChat(chatDisplayed,current)?current:null;
    }
    private String replyPackage(){
        PinStore.Pin p=quickPinId==null?null:pins.get(quickPinId);
        String pkg=p!=null?p.pkg:chatDisplayed!=null?chatDisplayed.pkg:"";
        return WhatsAppNotifications.WA.equals(pkg)||WhatsAppNotifications.WB.equals(pkg)?pkg:"";
    }
    private String fallbackPhone(){
        PinStore.Pin p=quickPinId==null?null:pins.get(quickPinId);
        String saved=p==null?"":ReplyLogic.phone(p.phone);
        String observed=chatDisplayed==null||chatDisplayed.summary?"":chatDisplayed.peerPhone;
        if(!saved.isEmpty()&&!observed.isEmpty()&&!saved.equals(observed))return "";
        return !saved.isEmpty()?saved:observed;
    }
    private void updateReplyAvailability(){
        WhatsAppNotifications.Conversation live=openLive();
        replyAvailable=live!=null&&live.canReply()&&WhatsAppNotifications.connected&&!WhatsAppNotifications.readError;
        boolean allowed=!replyPackage().isEmpty()&&WhatsAppNotifications.unlocked(this)&&WhatsAppNotifications.permitted(this)&&WhatsAppNotifications.previewEnabled(this);
        if(sendReplyButton!=null){
            if(sendReplyButton.isEnabled()!=allowed)sendReplyButton.setEnabled(allowed);
            int state=!allowed?0:replyAvailable?1:2;
            if(!Integer.valueOf(state).equals(sendReplyButton.getTag())){
                sendReplyButton.setTag(state);sendReplyButton.setText(state==2?"↗":"➤");
                sendReplyButton.setAlpha(allowed?1f:.45f);sendReplyButton.setBackground(bg(state==2?0xFF756039:0xFF346A56,25));
                sendReplyButton.setContentDescription(state==2?"Continuar en WhatsApp":"Enviar mensaje");
            }
        }
        if(availability!=null){int visibility=replyAvailable?View.GONE:View.VISIBLE;if(availability.getVisibility()!=visibility)availability.setVisibility(visibility);
            setTextIfChanged(availability,!allowed?"Respuesta no disponible":fallbackPhone().isEmpty()?"Sin aviso · copiar y abrir WhatsApp":"Sin aviso · continuar en WhatsApp");}
    }
    private void continueInWhatsApp(String draft){
        String pkg=replyPackage();if(pkg.isEmpty()||!WhatsAppNotifications.unlocked(this)||!WhatsAppNotifications.permitted(this)||!WhatsAppNotifications.previewEnabled(this))return;
        rememberDraft();String phone=fallbackPhone();
        if(!phone.isEmpty())try{
            android.net.Uri uri=new android.net.Uri.Builder().scheme("https").authority("wa.me").appendPath(phone).appendQueryParameter("text",draft).build();
            startActivity(new Intent(Intent.ACTION_VIEW,uri).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            minimizeQuick();toast("Confirma el envío en WhatsApp");return;
        }catch(RuntimeException ignored){}
        try{android.content.ClipboardManager cb=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);if(cb==null)throw new IllegalStateException();cb.setPrimaryClip(ClipData.newPlainText("FLAY",draft));}
        catch(RuntimeException e){toast("No se pudo copiar el borrador");return;}
        if(chatDisplayed!=null&&pkg.equals(chatDisplayed.pkg)&&WhatsAppNotifications.open(this,chatDisplayed)){minimizeQuick();toast("Texto copiado · pégalo y envía");return;}
        try{
            Intent launch=getPackageManager().getLaunchIntentForPackage(pkg);
            if(launch!=null){startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));minimizeQuick();toast("Texto copiado · selecciona el chat y pega");return;}
        }catch(RuntimeException ignored){}
        toast("Texto copiado · abre WhatsApp manualmente");
    }
    private boolean noticeClosed(WhatsAppNotifications.Conversation c){return c!=null&&c.messageRevision.equals(dismissed.get(noticeKey(c)));}
    private void rememberClosed(WhatsAppNotifications.Conversation c){
        if(c==null)return;dismissed.put(noticeKey(c),c.messageRevision);org.json.JSONObject j=new org.json.JSONObject();
        for(java.util.Map.Entry<String,String> item:dismissed.entrySet())try{j.put(item.getKey(),item.getValue());}catch(org.json.JSONException ignored){}
        prefs.edit().putString("closedNotices",j.toString()).apply();
    }
    private String favoriteLabel(PinStore.Pin p){
        String alias=p.alias.trim();int count=alias.codePointCount(0,alias.length());
        if(count>12)alias=alias.substring(0,alias.offsetByCodePoints(0,12))+"…";
        return p.app()+" · "+alias;
    }
    private java.util.LinkedHashMap<String,String> shortcuts(){
        java.util.LinkedHashMap<String,String> list=new java.util.LinkedHashMap<>();
        if(batteryAlert>0)list.put("b:alarm",batteryAlert+"%");
        if(RecordingService.busy())list.put("v:record","● REC");
        for(ReminderStore.Entry r:ReminderStore.all(this))if(r.due)list.put("r:"+r.id,"♧ "+PanelLogic.shortTitle(r.title,"Aviso"));
        for(int i=0;i<2;i++)if(MessageLogic.timeShortcut(showing[i],running[i],false))list.put("t:"+i,miniTitle(i));
        for(int i=0;i<2;i++)if(MessageLogic.timeShortcut(showing[i+2],timerRunning[i],timerAlert[i]))list.put("t:"+(i+2),miniTitle(i+2));
        for(int id:notes.activeIndices())list.put("n:"+id,"▤ "+(id+1));
        if(calcActive)list.put("c:calc","▦ "+PanelLogic.shortTitle(calc,"0"));
        int wa=0,wb=0;
        if(WhatsAppNotifications.unlocked(this))for(PinStore.Pin p:pins.all){
            WhatsAppNotifications.Conversation live=pins.live(this,p);
            if(openedFavorites.contains(p.id)||live!=null&&!noticeClosed(live))list.put("p:"+p.id,favoriteLabel(p));
        }
        for(WhatsAppNotifications.Conversation c:WhatsAppNotifications.snapshot(this)){
            int number=WhatsAppNotifications.WA.equals(c.pkg)?++wa:++wb;
            if(pins.forConversation(c)==null&&!noticeClosed(c))list.put("m:"+c.id,c.app()+" "+number);
        }
        if(WhatsAppNotifications.unlocked(this)&&WhatsAppNotifications.previewEnabled(this)&&WhatsAppNotifications.permitted(this)){
            for(java.util.Map.Entry<String,OpenChat> entry:openChats.entrySet()){
                WhatsAppNotifications.Conversation c=entry.getValue().latest;
                if(c!=null&&pins.forConversation(c)==null&&!noticeClosed(c)&&!sameChat(c,WhatsAppNotifications.find(this,c.id)))list.put("h:"+entry.getKey(),c.app()+" · "+PanelLogic.shortTitle(c.title,"Chat"));
            }
        }
        if(wa==0&&WhatsAppNotifications.waCount>0)list.put("a:"+WhatsAppNotifications.WA,"WA");
        if(wb==0&&WhatsAppNotifications.wbCount>0)list.put("a:"+WhatsAppNotifications.WB,"WB");
        return list;
    }
    private String shortcutSelected(){
        if(!menuOpen&&!quickNoteOpen&&visibleUtility()==1&&calcActive)return "c:calc";
        if(!quickNoteOpen)return "";
        if(quickReminderId!=null)return "r:"+quickReminderId;
        if(quickNoteIndex>=0)return "n:"+quickNoteIndex;
        if(quickTimeIndex>=0)return "t:"+quickTimeIndex;
        if(quickPinId!=null)return "p:"+quickPinId;
        return quickChatId==null?"":openLive()==null&&chatDisplayed!=null?"h:"+sessionKey(chatDisplayed):"m:"+quickChatId;
    }
    private boolean lampActive(){return torch!=null&&torch.isOn();}
    private int scaled(int value){return PanelLogic.scaled(value,displaySize);}
    private int activeChipWidth(java.util.Map<String,String> list){
        int width=0;
        for(String key:list.keySet())width+=scaled(key.startsWith("t:")?93:(key.startsWith("p:")||key.startsWith("r:")||key.startsWith("v:")||key.startsWith("h:")||key.startsWith("c:"))?106:51)+scaled(3);
        return width;
    }
    private String shortcutState(java.util.Map<String,String> list){return displaySize+":"+list.toString();}
    private void setDisplaySize(int size){
        displaySize=PanelLogic.clampDisplaySize(size);
        prefs.edit().putInt("displaySize",displaySize).apply();
        if(utility==3&&!menuOpen&&visibleUtility()==3)drawUtility();else applyPanelMode();
        toast(PanelLogic.displaySizeLabel(displaySize));
    }
    private void placeActiveRow(){
        android.view.ViewGroup parent=compact?header:panel;
        if(activeRow.getParent()==parent)return;
        if(activeRow.getParent() instanceof android.view.ViewGroup)((android.view.ViewGroup)activeRow.getParent()).removeView(activeRow);
        if(compact)header.addView(activeRow,new LinearLayout.LayoutParams(0,-2,1));
        else panel.addView(activeRow,1,new LinearLayout.LayoutParams(-1,-2));
    }
    private int availableBodyHeight(){
        int head=header==null?0:Math.max(header.getMeasuredHeight(),dp(scaled(43)));
        // Normal's active row is separate; mini's row is already inside the header.
        int actions=compact?0:visibleHeight(activeRow);
        return Math.max(dp(80),screenHeight()-head-actions-visibleHeight(noticeRow)-visibleHeight(alertPanel)-dp(18));
    }
    private int halfBodyHeight(){
        int head=dp(scaled(43));
        if(compact)head=Math.max(head,header==null?0:header.getMeasuredHeight());
        int actions=!compact&&activeRow!=null&&activeRow.getVisibility()==View.VISIBLE?dp(scaled(47)):0;
        int extra=visibleHeight(noticeRow)+visibleHeight(alertPanel)+dp(18);
        return PanelLogic.halfBodyHeight(screenHeight(),head+actions+extra,dp(144),availableBodyHeight());
    }
    private void setPaneHeight(View pane,int height){
        if(pane!=null&&pane.getLayoutParams()!=null&&pane.getLayoutParams().height!=height){
            pane.getLayoutParams().height=height;pane.requestLayout();
        }
    }
    private int visibleUtility(){return compact&&!miniUtilityOpen?0:utility;}
    private boolean chatExpanded(){return quickNoteOpen&&(quickChatId!=null||quickPinId!=null)&&!pinEditorOpen&&!chatPickerOpen;}
    private void syncChatWindow(){
        boolean expanded=chatExpanded();
        if(expanded&&!fullWindow){beforeChatX=lp.x;beforeChatY=lp.y;fullWindow=true;}
        if(!expanded&&fullWindow){fullWindow=false;restorePositionOnLayout=true;lp.x=beforeChatX;lp.y=beforeChatY;}
        lp.height=fullWindow?WindowManager.LayoutParams.MATCH_PARENT:WindowManager.LayoutParams.WRAP_CONTENT;
        if(fullWindow){lp.x=0;lp.y=0;}
        quickNoteScroll.setFillViewport(fullWindow);
        quickNoteScroll.getLayoutParams().height=fullWindow?-1:-2;quickNoteScroll.requestLayout();
    }
    private int desiredWidth(java.util.Map<String,String> list){
        if(fullWindow)return screenWidth();
        if(menuOpen)return Math.min(screenWidth(),Math.max(dp(190),screenWidth()-dp(10)));
        return Math.min(dp(PanelLogic.panelWidth(compact,quickNoteOpen,menuOpen,visibleUtility(),
            hasAlarm()||noticeRow.getVisibility()==View.VISIBLE,lampActive(),activeChipWidth(list),displaySize)),screenWidth());
    }
    private void resizeIfNeeded(){
        if(lp==null)return;
        int width=desiredWidth(shortcuts());
        if(lp.width!=width){lp.width=width;constrainPosition();wm.updateViewLayout(panel,lp);}
    }
    private void applyPanelMode(){
        if(lp==null)return;
        syncChatWindow();
        java.util.LinkedHashMap<String,String> list=shortcuts();
        header.setVisibility(fullWindow?View.GONE:View.VISIBLE);
        clock.setVisibility(compact?View.GONE:View.VISIBLE);
        battery.setVisibility(compact?View.GONE:View.VISIBLE);
        placeActiveRow();
        boolean lamp=lampActive();
        lampMini.setVisibility(lamp?View.VISIBLE:View.GONE);
        quickNoteStrip.setVisibility(!list.isEmpty()?View.VISIBLE:View.GONE);
        activeRow.setVisibility(!fullWindow&&(lamp||!list.isEmpty())?View.VISIBLE:View.GONE);
        renderShortcutButtons(list);
        int shownUtility=visibleUtility();
        toolsMenu.setVisibility(menuOpen?View.VISIBLE:View.GONE);
        if(menuOpen&&menuSplit!=null){
            int height=Math.min(Math.max(dp(80),availableBodyHeight()-dp(38)),dp(menuContentDp));menuSplit.getLayoutParams().height=Math.max(dp(80),height);menuSplit.requestLayout();
        }
        utilityPanel.setVisibility(!menuOpen&&!quickNoteOpen&&shownUtility!=0?View.VISIBLE:View.GONE);
        bodyScroll.setVisibility(!quickNoteOpen&&(menuOpen||shownUtility!=0)?View.VISIBLE:View.GONE);
        quickNoteScroll.setVisibility(quickNoteOpen&&!menuOpen?View.VISIBLE:View.GONE);
        // Fixed half-screen bodies; only internal content scrolls. Reset on all other tools.
        boolean halfUtility=!menuOpen&&!quickNoteOpen&&(shownUtility==2||shownUtility==6);
        setPaneHeight(utilityPanel,halfUtility?halfBodyHeight():-2);
        setPaneHeight(quickNoteContent,quickNoteOpen&&quickNoteIndex>=0?halfBodyHeight():-2);
        boolean tiny=compact&&!quickNoteOpen&&!menuOpen&&shownUtility==0;
        drag.setImageResource(compact?R.drawable.ic_flay_active:R.drawable.ic_flay_menu);
        panel.setPadding(dp(tiny?2:7),dp(tiny?2:5),dp(tiny?2:7),dp(tiny?2:6));
        panel.setBackground(bg(fullWindow?0xFF19232D:0xF5202B35,fullWindow?0:tiny?11:15));
        boolean timeChip=false;for(String key:list.keySet())if(key.startsWith("t:"))timeChip=true;
        int width=desiredWidth(list);
        // Keep the normal header fitting even on a narrow display or split screen.
        int available=Math.max(1,width-dp(14));
        float fit=compact?1f:Math.min(1f,available/(float)dp(scaled(86)+scaled(54)+scaled(42)));
        clock.getLayoutParams().width=Math.max(1,Math.round(dp(scaled(86))*fit));
        clock.getLayoutParams().height=dp(scaled(43));
        clock.setAutoSizeTextTypeUniformWithConfiguration(10,scaled(26),1,android.util.TypedValue.COMPLEX_UNIT_SP);clock.requestLayout();
        battery.getLayoutParams().width=Math.max(1,Math.round(dp(scaled(54))*fit));
        battery.getLayoutParams().height=dp(scaled(43));
        battery.setAutoSizeTextTypeUniformWithConfiguration(9,scaled(15),1,android.util.TypedValue.COMPLEX_UNIT_SP);battery.requestLayout();
        drag.getLayoutParams().height=dp(scaled(compact?(timeChip?44:38):41));
        drag.getLayoutParams().width=Math.max(1,Math.round(dp(scaled(compact?38:42))*fit));drag.requestLayout();
        lampMini.getLayoutParams().height=dp(scaled(timeChip?44:38));lampMini.getLayoutParams().width=dp(scaled(40));
        ((LinearLayout.LayoutParams)lampMini.getLayoutParams()).leftMargin=dp(scaled(3));lampMini.requestLayout();
        quickNoteStrip.getLayoutParams().height=dp(scaled(timeChip?47:40));quickNoteStrip.requestLayout();
        for(int i=0;i<4;i++)if(sections[i]!=null)sections[i].setVisibility(
            PanelLogic.timeSectionVisible(compact,quickNoteOpen,quickTimeIndex,menuOpen,shownUtility,i)?View.VISIBLE:View.GONE);
        for(int i=0;i<2;i++)if(playButton[i]!=null){
            boolean quick=quickNoteOpen&&quickTimeIndex==i;
            playButton[i].setVisibility(View.VISIBLE);
            playButton[i].setText(quick?(running[i]?"Ⅱ Pausar":"▶ Continuar"):(running[i]?"Ⅱ":"▶"));
            LinearLayout.LayoutParams playParams=(LinearLayout.LayoutParams)playButton[i].getLayoutParams();playParams.width=dp(quick?106:40);playButton[i].setTextSize(quick?13:20);playButton[i].requestLayout();
            chronoReset[i].setVisibility(quick?View.GONE:View.VISIBLE);
        }
        alertPanel.setVisibility(hasAlarm()&&!compact&&!fullWindow?View.VISIBLE:View.GONE);
        refreshNotices();
        lp.width=desiredWidth(list);constrainPosition();wm.updateViewLayout(panel,lp);
    }
    private void renderShortcutButtons(java.util.LinkedHashMap<String,String> list){
        String signature=shortcutState(list);
        if(!signature.equals(shortcutSignature)){
            shortcutSignature=signature;int oldScroll=quickNoteStrip.getScrollX();
            quickNoteButtons.removeAllViews();shortcutButtons.clear();
            for(java.util.Map.Entry<String,String> item:list.entrySet()){
                final String key=item.getKey();Button button=btn(item.getValue());
                boolean timer=key.startsWith("t:");
                button.setTextSize(scaled(timer?16:15));button.setSingleLine(!timer);
                if(timer){button.setMaxLines(2);button.setGravity(Gravity.CENTER);button.setIncludeFontPadding(false);}
                button.setAutoSizeTextTypeUniformWithConfiguration(9,scaled(timer?17:15),1,android.util.TypedValue.COMPLEX_UNIT_SP);
                LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(scaled(timer?93:(key.startsWith("p:")||key.startsWith("r:")||key.startsWith("v:")||key.startsWith("h:")||key.startsWith("c:"))?106:51)),dp(scaled(timer?44:38)));p.leftMargin=dp(scaled(3));
                quickNoteButtons.addView(button,p);shortcutButtons.put(key,button);
                button.setOnClickListener(v->openShortcut(key));
                if(key.startsWith("t:"))button.setOnLongClickListener(v->{
                    int id=Integer.parseInt(key.substring(2));openUtility(id<2?7:8);return true;
                });
            }
            quickNoteStrip.post(()->quickNoteStrip.scrollTo(oldScroll,0));
        }
        updateShortcutAppearance();
    }
    private void updateShortcutAppearance(){
        String selected=shortcutSelected();boolean blink=(SystemClock.elapsedRealtime()/900)%2!=0;
        for(java.util.Map.Entry<String,Button> e:shortcutButtons.entrySet()){
            String k=e.getKey();Button b=e.getValue();boolean sel=k.equals(selected),pulse=false;
            int fg=Color.WHITE,base=0xFF3A4855;
            if(k.startsWith("b:")){fg=0xFFFF8A80;base=0xFF593238;pulse=true;}
            else if(k.startsWith("r:")){fg=0xFFFFD36B;base=0xFF665431;pulse=true;}
            else if(k.startsWith("v:")){fg=RecordingService.isPaused()?0xFFFFD36B:0xFFFFA2A2;base=0xFF593238;setTextIfChanged(b,(RecordingService.isPaused()?"Ⅱ ":"● ")+RecordingService.time());if(recordingClock!=null)setTextIfChanged(recordingClock,RecordingService.time());}
            else if(k.startsWith("n:")){fg=0xFFFFD36B;if(sel)base=0xFF68562F;}
            else if(k.startsWith("c:")){fg=0xFF90E0AA;base=sel?0xFF2F614F:0xFF285646;}
            else if(k.startsWith("p:")){
                fg=0xFF90E0AA;base=sel?0xFF2F614F:0xFF314D42;
                PinStore.Pin p=pins.get(k.substring(2));WhatsAppNotifications.Conversation c=p==null?null:pins.live(this,p);
                if(p!=null&&WhatsAppNotifications.WB.equals(p.pkg)){fg=0xFF79C8FF;base=sel?0xFF345D75:0xFF29495D;}
                pulse=c!=null&&!noticeClosed(c)&&!c.messageRevision.equals(reviewed.get(c.id));
            }
            else if(k.startsWith("h:")){fg=0xFF90E0AA;base=0xFF314D42;OpenChat h=openChats.get(k.substring(2));if(h!=null&&h.latest!=null&&WhatsAppNotifications.WB.equals(h.latest.pkg)){fg=0xFF79C8FF;base=0xFF29495D;}}
            else if(k.startsWith("m:")){
                fg=0xFF90E0AA;if(sel)base=0xFF2F614F;
                WhatsAppNotifications.Conversation c=WhatsAppNotifications.find(this,k.substring(2));
                if(c!=null&&WhatsAppNotifications.WB.equals(c.pkg)){fg=0xFF79C8FF;base=sel?0xFF345D75:0xFF29495D;}
                pulse=c!=null&&!noticeClosed(c)&&!c.messageRevision.equals(reviewed.get(c.id));
            }else if(k.startsWith("a:")){fg=k.endsWith(WhatsAppNotifications.WB)?0xFF79C8FF:0xFF90E0AA;pulse=true;}
            else if(k.startsWith("t:")){
                int i=Integer.parseInt(k.substring(2));
                if(i<2){fg=timePaused(i)?0xFFB2C8D8:0xFF8BC5FF;base=sel?0xFF345D75:timePaused(i)?0xFF354451:0xFF29495D;}
                else{boolean overdue=timerAlert[i-2];fg=overdue?0xFFFF8A80:0xFFFFD36B;base=overdue?0xFF593238:sel?0xFF75603A:0xFF594B36;pulse=overdue;}
                updateTimeChip(b,i);
            }
            if(!Integer.valueOf(base).equals(b.getTag())){b.setBackground(bg(base,8));b.setTag(base);}
            b.setTextColor(fg);b.setAlpha(pulse&&blink?0.46f:1f);
            PinStore.Pin labelPin=k.startsWith("p:")?pins.get(k.substring(2)):null;
            b.setContentDescription(k.startsWith("b:")?"Silenciar alerta de batería al "+batteryAlert+" por ciento":
                (sel?"Minimizar ":"Abrir ")+(k.startsWith("t:")?toolTitle(Integer.parseInt(k.substring(2)))+" "+miniTime(Integer.parseInt(k.substring(2)))+(timePaused(Integer.parseInt(k.substring(2)))?" en pausa":""):labelPin==null?b.getText():labelPin.label()));
        }
    }
    private int screenWidth(){
        if(Build.VERSION.SDK_INT>=30){
            WindowMetrics m=wm.getCurrentWindowMetrics();
            android.graphics.Insets i=m.getWindowInsets().getInsetsIgnoringVisibility(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            return Math.max(1,m.getBounds().width()-i.left-i.right);
        }
        android.util.DisplayMetrics dm=new android.util.DisplayMetrics();wm.getDefaultDisplay().getMetrics(dm);return dm.widthPixels;
    }
    private void restoreQuickTime(){
        if(quickTimeIndex<0)return;
        if(editing>=0)closeEditor();
        for(LinearLayout section:sections){
            if(section==null)continue;
            if(section.getParent() instanceof android.view.ViewGroup)((android.view.ViewGroup)section.getParent()).removeView(section);
            addTimeCard(section);
        }
    }
    private void closeQuickContent(){
        rememberDraft();finishTyping();restoreQuickTime();
        quickNoteOpen=false;quickNoteEditing=false;quickReminderId=null;quickNoteIndex=-1;quickTimeIndex=-1;quickChatId=null;quickPinId=null;pinEditorOpen=false;chatPickerOpen=false;pickerDraft="";
        chatDisplayed=null;replyField=null;chatText=null;chatMessages=null;chatMessageScroll=null;selectedMessageIds.clear();confirmClearChat=false;chatLimit=35;sendReplyButton=null;
        quickNoteField=null;selectionBar=null;inlineReplies=null;availability=null;
        if(quickNoteContent!=null)quickNoteContent.removeAllViews();
    }
    private void minimizeQuick(){closeQuickContent();applyPanelMode();}
    private void openShortcut(String key){
        if(key.equals("c:calc")){if(!menuOpen&&!quickNoteOpen&&visibleUtility()==1)minimizeCalculator();else openUtility(1);return;}
        if(key.startsWith("v:")){if(utility==15&&!menuOpen)closeUtility();else openUtility(15);return;}
        if(key.startsWith("b:")){batteryAlert=0;persist();syncAlarms();applyPanelMode();return;}
        if(key.startsWith("a:")){launchPackage(key.substring(2));return;}
        if(key.equals(shortcutSelected())){minimizeQuick();return;}
        if(editing>=0)closeEditor();
        closeQuickContent();menuOpen=false;miniUtilityOpen=false;utility=0;launchTimerSlot=-1;
        if(key.startsWith("r:")){
            ReminderStore.Entry r=ReminderStore.find(this,key.substring(2));if(r==null){applyPanelMode();return;}
            quickNoteOpen=true;quickReminderId=r.id;quickNoteContent.addView(quickTitle("RECORDATORIO",0xFFFFD36B,null));
            quickNoteContent.addView(txt(r.title,20,Color.WHITE,true));
            addWide(quickNoteContent,"Atendido",()->{ReminderStore.remove(this,r.id);minimizeQuick();});
        }else if(key.startsWith("n:")){
            int id=Integer.parseInt(key.substring(2));if(notes.activeAt(id)==null){applyPanelMode();return;}
            quickNoteOpen=true;quickNoteIndex=id;drawQuickNote();
        }else if(key.startsWith("t:")){
            int id=Integer.parseInt(key.substring(2));quickNoteOpen=true;quickTimeIndex=id;drawQuickTime(id);
        }else if(key.startsWith("p:")){
            PinStore.Pin p=pins.get(key.substring(2));
            if(p==null||!WhatsAppNotifications.unlocked(this)){applyPanelMode();return;}
            quickNoteOpen=true;quickPinId=p.id;openedFavorites.add(p.id);showPinned(p);
        }else if(key.startsWith("h:")){
            OpenChat held=openChats.get(key.substring(2));if(held==null||!WhatsAppNotifications.unlocked(this)||!WhatsAppNotifications.previewEnabled(this)||!WhatsAppNotifications.permitted(this)){applyPanelMode();return;}
            quickNoteOpen=true;quickChatId=held.latest.id;drawChat(held.latest);
        }else if(key.startsWith("m:")){
            WhatsAppNotifications.Conversation c=WhatsAppNotifications.find(this,key.substring(2));
            if(c==null){applyPanelMode();return;}
            quickNoteOpen=true;quickChatId=c.id;PinStore.Pin p=pins.forConversation(c);if(p!=null){quickPinId=p.id;openedFavorites.add(p.id);}reviewed.put(c.id,c.messageRevision);drawChat(c);
        }
        applyPanelMode();quickNoteScroll.post(()->quickNoteScroll.scrollTo(0,0));
    }
    private LinearLayout quickTitle(String label,int color,Runnable finish){
        LinearLayout top=row();top.setGravity(Gravity.CENTER_VERTICAL);
        TextView title=txt(label,13,color,true);title.setMaxLines(2);
        top.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        Button hide=smallButton("−",this::minimizeQuick);hide.setContentDescription("Minimizar");
        top.addView(hide,new LinearLayout.LayoutParams(dp(39),dp(38)));
        if(finish!=null){
            Button end=smallButton("✕",finish);end.setContentDescription(quickChatId!=null||quickPinId!=null?"Cerrar chat":"Finalizar nota");end.setTextColor(0xFFFFC6C6);end.setBackground(bg(0xFF54343B,8));
            LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(dp(39),dp(38));pp.leftMargin=dp(3);top.addView(end,pp);
        }
        return top;
    }
    private void drawQuickNote(){
        NotesStore.Note note=notes.notes.get(quickNoteIndex);
        final int id=quickNoteIndex;
        quickNoteContent.removeAllViews();quickNoteField=null;
        LinearLayout top=quickTitle(note.label(),0xFFFFD36B,()->{notes.finalizeNote(id);minimizeQuick();});
        Button edit=smallButton(quickNoteEditing?"✓":"✎",()->{
            finishTyping();quickNoteEditing=!quickNoteEditing;drawQuickNote();applyPanelMode();
            if(quickNoteEditing)focusField(quickNoteField);
        });
        edit.setTextColor(quickNoteEditing?0xFF90E0AA:0xFFFFD36B);edit.setContentDescription(quickNoteEditing?"Guardar nota":"Editar nota");
        LinearLayout.LayoutParams ep=new LinearLayout.LayoutParams(dp(39),dp(38));ep.rightMargin=dp(3);top.addView(edit,1,ep);
        quickNoteContent.addView(top);
        if(quickNoteEditing){
            quickNoteField=createNoteField(note,true);quickNoteField.setMaxLines(Integer.MAX_VALUE);quickNoteField.setVerticalScrollBarEnabled(true);
            quickNoteContent.addView(quickNoteField,new LinearLayout.LayoutParams(-1,0,1));
        }else{
            ScrollView sc=innerScroll(quickNoteContent);sc.addView(makeNoteText(note.text.isEmpty()?note.label():note.text),new ScrollView.LayoutParams(-1,-2));
        }
    }
    private void drawQuickTime(int id){
        if(id>=2)quickNoteContent.addView(quickTitle("TEMPORIZADOR "+(id-1),0xFFFFBE76,null));
        LinearLayout section=sections[id];if(section.getParent() instanceof android.view.ViewGroup)((android.view.ViewGroup)section.getParent()).removeView(section);
        quickNoteContent.addView(section);section.setVisibility(View.VISIBLE);
    }
    private void refreshCompact(){
        if(lp==null)return;
        if(quickReminderId!=null&&ReminderStore.find(this,quickReminderId)==null){minimizeQuick();return;}
        pins.prune(this);
        java.util.List<WhatsAppNotifications.Conversation> snapshot=WhatsAppNotifications.snapshot(this);
        java.util.HashSet<String> liveIds=new java.util.HashSet<>();
        for(WhatsAppNotifications.Conversation c:snapshot)liveIds.add(c.id);
        reviewed.keySet().retainAll(liveIds);
        if(!WhatsAppNotifications.unlocked(this)||!WhatsAppNotifications.previewEnabled(this)||!WhatsAppNotifications.permitted(this)){
            if(!openChats.isEmpty()||!favoriteDrafts.isEmpty()||quickChatId!=null||quickPinId!=null||pinEditorOpen)clearPrivateChatSession();
        }else if(!pinEditorOpen&&chatMessages!=null&&(quickChatId!=null||quickPinId!=null)){
            PinStore.Pin p=quickPinId==null?null:pins.get(quickPinId);
            if(quickPinId!=null&&p==null){minimizeQuick();return;}
            WhatsAppNotifications.Conversation c=p!=null?pins.live(this,p):openLive();
            if(c!=null&&(chatDisplayed==null||sameChat(chatDisplayed,c))){
                boolean changed=chatDisplayed==null||!chatDisplayed.revision.equals(c.revision)||!chatDisplayed.key.equals(c.key)||!chatDisplayed.messageRevision.equals(c.messageRevision);
                chatDisplayed=c;quickChatId=c.id;retainChat(c);reviewed.put(c.id,c.messageRevision);
                if(changed)renderChatMessages(selectedMessageIds.isEmpty());
            }
            // Losing the notification invalidates the remote reply action, not the local view.
            updateReplyAvailability();
        }
        if(lampMini.getVisibility()!=(lampActive()?View.VISIBLE:View.GONE)){applyPanelMode();return;}
        java.util.LinkedHashMap<String,String> list=shortcuts();
        if(!shortcutState(list).equals(shortcutSignature))applyPanelMode();else {updateShortcutAppearance();resizeIfNeeded();}
    }
    private void launchPackage(String pkg){
        try{Intent launch=getPackageManager().getLaunchIntentForPackage(pkg);if(launch!=null)startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));else toast("Aplicación no instalada");}
        catch(RuntimeException e){toast("No se pudo abrir la aplicación");}
    }
    private void clearChatPane(){
        rememberDraft();finishTyping();quickNoteContent.removeAllViews();replyField=null;chatText=null;chatMessages=null;chatMessageScroll=null;sendReplyButton=null;chatDisplayed=null;quickChatId=null;chatPickerOpen=false;pinEditorOpen=false;pickerDraft="";selectedMessageIds.clear();confirmClearChat=false;chatLimit=35;selectionBar=null;inlineReplies=null;availability=null;
    }
    private void closeConversation(){
        PinStore.Pin p=quickPinId==null?null:pins.get(quickPinId);
        WhatsAppNotifications.Conversation live=chatDisplayed;
        if(p!=null){if(live==null)live=pins.live(this,p);pins.setPinned(p,false);openedFavorites.remove(p.id);}
        rememberClosed(live);
        String key=sessionKey(live);if(replyField!=null)replyField.setText("");minimizeQuick();openChats.remove(key);sessionReplies.remove(key);if(p!=null)favoriteDrafts.remove(p.id);applyPanelMode();
    }
    private void showPinned(PinStore.Pin p){
        quickPinId=p.id;quickNoteOpen=true;openedFavorites.add(p.id);
        WhatsAppNotifications.Conversation c=pins.live(this,p);
        if(c!=null){quickChatId=c.id;reviewed.put(c.id,c.messageRevision);captureAvailable(java.util.Collections.singletonList(c));drawChat(c);}
        else{for(OpenChat r:openChats.values())if(pins.matches(p,r.latest)){c=r.latest;break;}drawConversation(c,p);}
    }
    private ScrollView innerScroll(LinearLayout parent){
        ScrollView sc=new ScrollView(this);sc.setFillViewport(false);sc.setVerticalScrollBarEnabled(true);
        sc.setOnTouchListener((v,event)->{v.getParent().requestDisallowInterceptTouchEvent(event.getActionMasked()==MotionEvent.ACTION_DOWN||event.getActionMasked()==MotionEvent.ACTION_MOVE);return false;});
        parent.addView(sc,new LinearLayout.LayoutParams(-1,0,1));return sc;
    }
    private void historyOptions(View anchor){
        if(!WhatsAppNotifications.unlocked(this))return;
        PopupMenu menu=new PopupMenu(this,anchor);
        menu.getMenu().add("Herramientas").setOnMenuItemClickListener(item->{messageHistoryClear=false;closeUtility();toggleToolsMenu();return true;});
        menu.getMenu().add(archive.enabled()?"Desactivar historial local":"Activar historial local").setOnMenuItemClickListener(item->{
            boolean on=!archive.enabled();prefs.edit().putBoolean(ChatArchive.ENABLED,on).apply();
            if(on)captureAvailable(WhatsAppNotifications.snapshot(this));finishTyping();drawUtility();return true;
        });
        menu.getMenu().add("Borrar todo el historial").setOnMenuItemClickListener(item->{messageHistoryClear=true;finishTyping();drawUtility();return true;});
        menu.show();
    }
    private void managePins(){
        if(!WhatsAppNotifications.unlocked(this)){utilityPanel.addView(txt("Desbloquea el dispositivo para consultar el historial.",14,0xFFB9C7D0,false));return;}
        PersonalSpaceData data=PersonalSpaceData.get(this);
        LinearLayout searchRow=row();searchRow.setGravity(Gravity.CENTER_VERTICAL);utilityPanel.addView(searchRow);
        EditText search=editText(messageHistorySearch,"Buscar contacto o mensaje",13,1,1);search.setSingleLine(true);
        search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        searchRow.addView(search,new LinearLayout.LayoutParams(0,dp(42),1));
        Runnable find=()->{messageHistorySearch=search.getText().toString();finishTyping();drawUtility();};
        search.setOnEditorActionListener((v,id,event)->{if(id==android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH){find.run();return true;}return false;});
        compactAction(searchRow,iconButton(android.R.drawable.ic_menu_search,"Buscar",0xFF90E0AA,0xFF354653,find),38,38);
        if(!messageHistorySearch.isEmpty())compactAction(searchRow,smallButton("×",()->{messageHistorySearch="";finishTyping();drawUtility();}),34,38);
        ScrollView sc=innerScroll(utilityPanel);LinearLayout list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);sc.addView(list,new ScrollView.LayoutParams(-1,-2));
        if(messageHistoryClear){
            list.addView(txt("¿Borrar todo el historial local?",14,0xFFFFC6C6,true));
            LinearLayout confirm=row();list.addView(confirm);
            addAction(confirm,"Cancelar",()->{messageHistoryClear=false;drawUtility();});
            addAction(confirm,"Borrar",()->{if(WhatsAppNotifications.unlocked(this))data.clearHistory(this);messageHistoryClear=false;drawUtility();});
        }
        java.util.List<PinStore.Pin> entries=data.historyEntries();
        entries.removeIf(p->!data.matchesHistory(p,messageHistorySearch));
        if(entries.isEmpty()){
            String empty=messageHistorySearch.isEmpty()?(archive.enabled()?"Sin mensajes registrados.":"Historial local desactivado."):"Sin coincidencias.";
            TextView status=txt(empty,14,0xFFB9C7D0,false);status.setPadding(dp(9),dp(18),dp(9),dp(9));list.addView(status);
            if(!archive.enabled()&&messageHistorySearch.isEmpty())addWide(list,"Activar historial local",()->{prefs.edit().putBoolean(ChatArchive.ENABLED,true).apply();captureAvailable(WhatsAppNotifications.snapshot(this));drawUtility();});
        }
        String previousDay="";SimpleDateFormat day=new SimpleDateFormat("dd/MM/yyyy",Locale.getDefault());String today=day.format(new Date());
        for(PinStore.Pin p:entries){
            java.util.List<ChatMessage> messages=data.savedMessages(p);if(messages.isEmpty())continue;
            ChatMessage last=messages.get(messages.size()-1);String date=day.format(new Date(last.time));
            if(!date.equals(previousDay)){TextView group=txt(date.equals(today)?"Hoy":date,12,0xFFB9C7D0,true);group.setPadding(dp(7),dp(8),0,dp(4));list.addView(group);previousDay=date;}
            boolean wa=WhatsAppNotifications.WA.equals(p.pkg);int accent=wa?0xFF90E0AA:0xFF79C8FF;
            LinearLayout card=row();card.setGravity(Gravity.CENTER_VERTICAL);card.setPadding(dp(7),dp(8),dp(7),dp(8));card.setBackground(bg(0xFF293946,11));
            TextView app=txt(p.app(),14,accent,true);app.setGravity(Gravity.CENTER);app.setBackground(bg(wa?0xFF285646:0xFF29495D,10));card.addView(app,new LinearLayout.LayoutParams(dp(42),dp(42)));
            LinearLayout details=new LinearLayout(this);details.setOrientation(LinearLayout.VERTICAL);details.setPadding(dp(8),0,dp(4),0);card.addView(details,new LinearLayout.LayoutParams(0,-2,1));
            LinearLayout line=row();details.addView(line);
            TextView name=txt(p.alias,14,Color.WHITE,true);name.setSingleLine(true);name.setEllipsize(android.text.TextUtils.TruncateAt.END);line.addView(name,new LinearLayout.LayoutParams(0,-2,1));
            TextView time=txt(new SimpleDateFormat("HH:mm",Locale.getDefault()).format(new Date(last.time)),11,0xFFB9C7D0,false);line.addView(time);
            TextView preview=txt(archive.displayText(p.id,last),13,0xFFC5D1D8,false);preview.setSingleLine(true);preview.setEllipsize(android.text.TextUtils.TruncateAt.END);details.addView(preview);
            TextView arrow=txt("›",24,0xFFB9C7D0,false);card.addView(arrow,new LinearLayout.LayoutParams(dp(16),-2));
            card.setContentDescription(p.label()+". "+archive.displayText(p.id,last));card.setOnClickListener(v->{finishTyping();setCompact(true);openShortcut("p:"+p.id);});
            LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);params.setMargins(0,dp(2),0,dp(3));list.addView(card,params);
        }
    }
    private void openLibraryManager(){
        finishTyping();setCompact(true);
        try{startActivity(new Intent(this,ReplyLibraryActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));}catch(RuntimeException e){toast("Abre la biblioteca desde FLAY");}
    }
    private void drawReplySelection(LinearLayout parent,boolean chat){
        if(chat)addWide(parent,"‹ Volver al mensaje",this::returnFromPicker);
        addWide(parent,"Administrar respuestas",this::openLibraryManager);
        java.util.ArrayList<ReplyLibrary.Entry> entries=library.normalEntries();
        if(entries.isEmpty())parent.addView(txt("Aún no tienes respuestas guardadas.",13,0xFFB9C7D0,false));
        for(ReplyLibrary.Entry e:entries){
            LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);card.setBackground(bg(0xFF303F4C,12));card.setPadding(dp(12),dp(9),dp(12),dp(9));
            card.addView(txt(e.label(),16,0xFFFFD36B,true));
            if(!e.body.isEmpty()){TextView preview=txt(e.body,13,0xFFC5D1D8,false);preview.setMaxLines(2);preview.setEllipsize(android.text.TextUtils.TruncateAt.END);card.addView(preview);}
            if(!e.files.isEmpty())card.addView(txt("▧ "+e.files.size()+" archivo(s)",12,0xFF90E0AA,true));
            LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);params.setMargins(0,dp(4),0,dp(3));parent.addView(card,params);
            card.setOnClickListener(v->{finishTyping();
                if(chat&&chatDisplayed!=null&&chatDisplayed.canReply()&&e.files.isEmpty()&&ReplyLogic.fields(e.body).isEmpty()&&!e.body.trim().isEmpty()){
                    pickerDraft=e.body;returnFromPicker();
                }else prepareReply(parent,e,chat);
            });
        }
    }
    private String pickerDraft="";
    private void openChatPicker(){
        if(inlineReplies==null||replyField==null)return;
        if(inlineReplies.getVisibility()==View.VISIBLE){inlineReplies.setVisibility(View.GONE);return;}
        java.util.ArrayList<ReplyLibrary.Entry> entries=library.normalEntries();
        if(entries.isEmpty()){toast("Sin respuestas guardadas");return;}
        finishTyping();inlineReplies.removeAllViews();
        LinearLayout title=row();title.setGravity(Gravity.CENTER_VERTICAL);
        title.addView(txt("Respuestas rápidas",14,0xFFFFD36B,true),new LinearLayout.LayoutParams(0,dp(34),1));
        Button close=smallButton("×",()->inlineReplies.setVisibility(View.GONE));title.addView(close,new LinearLayout.LayoutParams(dp(40),dp(34)));inlineReplies.addView(title);
        ScrollView scroll=new ScrollView(this);LinearLayout list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);scroll.addView(list);
        scroll.setOnTouchListener((v,event)->{v.getParent().requestDisallowInterceptTouchEvent(event.getActionMasked()==MotionEvent.ACTION_DOWN||event.getActionMasked()==MotionEvent.ACTION_MOVE);return false;});
        LinearLayout line=null;int count=0;
        for(ReplyLibrary.Entry e:entries){
            if(count++%2==0){line=row();list.addView(line);}
            Button b=smallButton(e.label()+(e.files.isEmpty()?"":"  ▧"),()->{
                if(!e.body.trim().isEmpty()){replyField.setText(e.body);replyField.setSelection(replyField.length());}
                if(e.files.isEmpty()){inlineReplies.setVisibility(View.GONE);return;}
                inlineReplies.removeAllViews();inlineReplies.addView(txt(e.label()+" · "+e.files.size()+" archivo(s)",14,0xFFFFD36B,true));
                addWide(inlineReplies,"Compartir archivos…",()->{String body=replyField.getText().toString();if(ReplyLibrary.share(this,body,e.files))minimizeQuick();else toast("No se pudo compartir");});
                addWide(inlineReplies,"Volver a la conversación",()->inlineReplies.setVisibility(View.GONE));
            });
            b.setTextSize(13);b.setTextColor(0xFFFFD36B);b.setMaxLines(2);LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(0,dp(44),1);params.setMargins(dp(3),dp(2),dp(3),dp(2));line.addView(b,params);
        }
        if(count%2==1)line.addView(new View(this),new LinearLayout.LayoutParams(0,dp(44),1));
        inlineReplies.addView(scroll,new LinearLayout.LayoutParams(-1,dp(Math.min(150,48*((count+1)/2)))));inlineReplies.setVisibility(View.VISIBLE);
    }
    private void returnFromPicker(){
        WhatsAppNotifications.Conversation c=chatDisplayed;
        if(c==null){PinStore.Pin p=quickPinId==null?null:pins.get(quickPinId);if(p==null){minimizeQuick();return;}clearChatPane();showPinned(p);applyPanelMode();return;}
        String draft=pickerDraft;clearChatPane();quickChatId=c.id;drawChat(c);
        if(replyField!=null){replyField.setText(draft);replyField.setSelection(replyField.length());}
        pickerDraft="";applyPanelMode();
    }
    private void prepareReply(LinearLayout parent,ReplyLibrary.Entry e,boolean chat){
        parent.removeAllViews();
        if(chat)parent.addView(quickTitle(e.label(),0xFFFFD36B,this::closeConversation));
        else{LinearLayout r=row();r.addView(txt(e.label(),14,0xFFFFD36B,true),new LinearLayout.LayoutParams(0,dp(38),1));r.addView(smallButton("✕",()->{finishTyping();utility=0;drawUtility();}),new LinearLayout.LayoutParams(dp(40),dp(38)));parent.addView(r);}
        addWide(parent,"‹ Respuestas",()->{finishTyping();if(chat){parent.removeAllViews();parent.addView(quickTitle("RESPUESTAS RÁPIDAS",0xFFFFD36B,this::closeConversation));drawReplySelection(parent,true);}else drawUtility();});
        java.util.LinkedHashMap<String,EditText> fields=new java.util.LinkedHashMap<>();
        for(String key:ReplyLogic.fields(e.body)){parent.addView(txt(key,12,0xFFC5D1D8,true));EditText f=editText("","Completar "+key,14,1,2);fields.put(key,f);parent.addView(f);}
        EditText preview=editText(e.body,"Mensaje",15,2,7);parent.addView(preview);
        if(!fields.isEmpty())addWide(parent,"Completar mensaje",()->{
            java.util.LinkedHashMap<String,String> values=new java.util.LinkedHashMap<>();for(java.util.Map.Entry<String,EditText> item:fields.entrySet())values.put(item.getKey(),item.getValue().getText().toString());
            try{preview.setText(ReplyLogic.render(e.body,values));finishTyping();}catch(IllegalArgumentException ex){toast(ex.getMessage());}
        });
        for(ReplyLibrary.Attachment f:e.files)parent.addView(txt("▧ "+f.name,12,0xFF90E0AA,false));
        if(chat&&chatDisplayed!=null&&chatDisplayed.canReply())addWide(parent,"Usar texto en el chat",()->{
            String text=preview.getText().toString();if(!readyReply(text,false))return;
            if(chatDisplayed==null||!WhatsAppNotifications.unlocked(this))return;
            pickerDraft=text;returnFromPicker();
        });
        addWide(parent,"Copiar texto",()->{String text=preview.getText().toString();if(readyReply(text,false))copy(text);});
        addWide(parent,e.files.isEmpty()?"Compartir mensaje":"Compartir archivos y texto",()->{
            String text=preview.getText().toString();if(!readyReply(text,!e.files.isEmpty()))return;
            finishTyping();if(!ReplyLibrary.share(this,text,e.files))toast("No se pudo compartir");else if(chat)minimizeQuick();else setCompact(true);
        });
    }
    private boolean readyReply(String value,boolean files){
        if(!ReplyLogic.fields(value).isEmpty()){toast("Completa los campos del mensaje");return false;}
        if(!files&&value.trim().isEmpty()){toast("No hay texto");return false;}return true;
    }
    private java.util.List<MessageMerge.Group> messageGroups(){
        WhatsAppNotifications.Conversation c=chatDisplayed;PinStore.Pin p=quickPinId==null?null:pins.get(quickPinId);
        String scope=sessionKey(c);java.util.ArrayList<ChatMessage> raw=new java.util.ArrayList<>();
        if(c!=null&&!c.summary){
            OpenChat record=openChats.get(scope);
            raw.addAll(record==null?c.messages:record.messages.values());
            raw.addAll(sessionReplies.getOrDefault(scope,java.util.Collections.emptyList()));
        }
        java.util.List<MessageMerge.Group> groups=MessageMerge.groups(p==null?raw:archive.visible(p.id,raw));
        groups.removeIf(g->{for(ChatMessage m:g.members.values())if(deletedMessages.hidden(scope,m)||p!=null&&deletedMessages.hidden("favorite:"+p.id,m))return true;return false;});
        return groups;
    }
    private java.util.List<ChatMessage> visibleMessages(){
        java.util.ArrayList<ChatMessage> out=new java.util.ArrayList<>();
        for(MessageMerge.Group g:messageGroups())out.add(g.display);return out;
    }
    private void saveNoteText(String text){if(text.trim().isEmpty())return;notes.addSaved(text);toast("Guardado como nota "+(notes.index+1));applyPanelMode();}
    private java.util.List<ChatMessage> selectedMessages(){
        java.util.ArrayList<ChatMessage> selected=new java.util.ArrayList<>();for(ChatMessage m:visibleMessages())if(selectedMessageIds.contains(m.id))selected.add(m);return selected;
    }
    private String historyText(ChatMessage m){return archive.displayText(quickPinId,m);}
    private void selectAllMessages(){
        selectedMessageIds.clear();for(ChatMessage m:visibleMessages())selectedMessageIds.add(m.id);
        renderChatMessages(false);
    }
    private void editSelectedMessage(){
        java.util.List<ChatMessage> selected=selectedMessages();if(selected.size()!=1||quickPinId==null)return;
        ChatMessage message=selected.get(0);String pin=quickPinId;
        java.util.ArrayList<ChatMessage> aliases=new java.util.ArrayList<>();
        for(MessageMerge.Group g:messageGroups())if(g.display.id.equals(message.id))aliases.addAll(g.members.values());
        EditText field=new EditText(this);field.setText(historyText(message));field.setTextColor(Color.WHITE);field.setMinLines(3);field.setGravity(Gravity.TOP);field.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);field.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        finishTyping();
        try{
            AlertDialog dialog=new AlertDialog.Builder(new ContextThemeWrapper(this,android.R.style.Theme_Material_Dialog_Alert)).setTitle("Editar registro local").setMessage("No cambia el mensaje de WhatsApp.").setView(field).setNegativeButton("Cancelar",null).setPositiveButton("Guardar",null).create();
            dialog.getWindow().setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY);dialog.show();
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
                if(!WhatsAppNotifications.unlocked(this)||!pin.equals(quickPinId)){dialog.dismiss();return;}
                if(!archive.editText(pin,aliases,field.getText().toString())){toast("Solo se pueden editar mensajes guardados y no vacíos");return;}
                dialog.dismiss();selectedMessageIds.clear();renderChatMessages(false);
            });
        }catch(RuntimeException e){toast("No se pudo abrir el editor");}
    }
    private String selectedText(java.util.List<ChatMessage> selected){
        StringBuilder result=new StringBuilder();for(ChatMessage m:selected){if(result.length()>0)result.append("\n\n");if(selected.size()>1)result.append(m.label()).append(": ");result.append(historyText(m));}return result.toString();
    }
    private void hideMessages(java.util.List<ChatMessage> messages){
        PinStore.Pin p=quickPinId==null?null:pins.get(quickPinId);String scope=sessionKey(chatDisplayed);
        java.util.HashSet<String> ids=new java.util.HashSet<>();for(ChatMessage m:messages)ids.add(m.id);
        java.util.ArrayList<ChatMessage> aliases=new java.util.ArrayList<>();
        for(MessageMerge.Group g:messageGroups())if(ids.contains(g.display.id))aliases.addAll(g.members.values());
        if(p!=null){deletedMessages.hide("favorite:"+p.id,aliases);archive.hideAll(p.id,aliases);}
        if(chatDisplayed!=null){deletedMessages.hide(scope,aliases);OpenChat record=openChats.get(scope);java.util.List<ChatMessage> sent=sessionReplies.get(scope);
            for(ChatMessage m:aliases){if(record!=null)record.messages.remove(m.id);if(sent!=null)sent.removeIf(x->x.id.equals(m.id));}
        }
        selectedMessageIds.clear();renderChatMessages(false);toast(messages.size()+" mensaje(s) eliminados de FLAY");
    }
    private void clearConversationHistory(){
        java.util.List<ChatMessage> current=visibleMessages();
        PinStore.Pin p=quickPinId==null?null:pins.get(quickPinId);
        hideMessages(current);if(p!=null){archive.clear(p.id,current);renderChatMessages(false);}confirmClearChat=false;
    }
    private void toggleMessage(ChatMessage message){
        if(!selectedMessageIds.add(message.id))selectedMessageIds.remove(message.id);
        renderChatMessages(false);
    }
    private void updateSelectionBar(java.util.List<ChatMessage> messages){
        if(selectionBar==null)return;
        java.util.HashSet<String> valid=new java.util.HashSet<>();for(ChatMessage m:messages)valid.add(m.id);
        selectedMessageIds.retainAll(valid);selectionBar.removeAllViews();
        selectionBar.setVisibility(selectedMessageIds.isEmpty()?View.GONE:View.VISIBLE);if(selectedMessageIds.isEmpty())return;
        LinearLayout head=row();head.setGravity(Gravity.CENTER_VERTICAL);
        Button cancel=smallButton("×",()->{selectedMessageIds.clear();renderChatMessages(false);});head.addView(cancel,new LinearLayout.LayoutParams(dp(38),dp(34)));
        TextView count=txt(selectedMessageIds.size()+" seleccionados",14,0xFFFFD36B,true);count.setPadding(dp(6),0,0,0);head.addView(count,new LinearLayout.LayoutParams(0,-2,1));selectionBar.addView(head);
        addAction(head,"Todo",this::selectAllMessages);
        LinearLayout actions=row();selectionBar.addView(actions);
        if(selectedMessageIds.size()==1&&quickPinId!=null)addAction(actions,"Editar",this::editSelectedMessage);
        addAction(actions,"Copiar",()->{copy(selectedText(selectedMessages()));selectedMessageIds.clear();renderChatMessages(false);});
        addAction(actions,"A nota",()->{saveNoteText(selectedText(selectedMessages()));selectedMessageIds.clear();renderChatMessages(false);});
        addAction(actions,"Eliminar",()->hideMessages(selectedMessages()));
    }
    private void renderChatMessages(boolean bottom){
        if(chatMessages==null||!WhatsAppNotifications.unlocked(this))return;
        int previousScroll=chatMessageScroll==null?0:chatMessageScroll.getScrollY();chatMessages.removeAllViews();java.util.List<ChatMessage> messages=visibleMessages();updateSelectionBar(messages);
        if(messages.size()>chatLimit)addWide(chatMessages,"Ver mensajes anteriores",()->{chatLimit+=35;renderChatMessages(false);});
        if(messages.isEmpty()){
            String status=chatDisplayed!=null&&chatDisplayed.summary?chatDisplayed.body:chatDisplayed==null?(archive.enabled()?"Sin avisos nuevos ni historial visible":"Sin avisos nuevos. Activa el historial en Ajustes si quieres guardarlo."):chatDisplayed.messages.isEmpty()?"Vista previa no disponible":"Sin mensajes visibles";
            TextView empty=txt(status,13,0xFFB9C7D0,false);empty.setPadding(dp(8),dp(12),dp(8),dp(12));chatMessages.addView(empty);
        }
        String lastDay="";
        for(int i=Math.max(0,messages.size()-chatLimit);i<messages.size();i++){
            ChatMessage m=messages.get(i);
            String day=new SimpleDateFormat("dd/MM/yyyy",Locale.getDefault()).format(new Date(m.time));
            if(!day.equals(lastDay)){TextView date=txt(day.equals(new SimpleDateFormat("dd/MM/yyyy",Locale.getDefault()).format(new Date()))?"Hoy":day,12,0xFFB9C7D0,false);date.setGravity(Gravity.CENTER);date.setPadding(0,dp(8),0,dp(8));chatMessages.addView(date);lastDay=day;}
            LinearLayout line=row();line.setGravity(m.direction==ChatMessage.OUT?Gravity.END:Gravity.START);
            LinearLayout bubble=new LinearLayout(this);bubble.setOrientation(LinearLayout.VERTICAL);bubble.setPadding(dp(10),dp(8),dp(10),dp(8));
            boolean selected=selectedMessageIds.contains(m.id);
            GradientDrawable bubbleBg=bg(selected?0xFF35594E:m.direction==ChatMessage.OUT?0xFF285747:m.direction==ChatMessage.IN?0xFF354854:0xFF303740,15);if(selected)bubbleBg.setStroke(dp(2),0xFF90E0AA);bubble.setBackground(bubbleBg);
            int maximum=Math.max(dp(90),Math.min(dp(560),(int)(screenWidth()*.78))-dp(20));
            TextView who=txt((selected?"✓ ":"")+m.label(),11,m.direction==ChatMessage.OUT?0xFF90E0AA:0xFFFFD36B,true);who.setMaxWidth(maximum);who.setMaxLines(2);bubble.addView(who);
            TextView body=txt(historyText(m),16,Color.WHITE,false);body.setMaxWidth(maximum);body.setLineSpacing(dp(3),1f);bubble.addView(body);
            String time=new SimpleDateFormat("HH:mm",Locale.getDefault()).format(new Date(m.time));
            TextView stamp=txt(time+(m.handedOff?" · Solicitud de envío":"")+(archive.edited(quickPinId,m)?" · Edición local":""),10,0xFFB9C7D0,false);stamp.setGravity(Gravity.END);stamp.setMaxWidth(maximum);bubble.addView(stamp);
            LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-2,-2);bp.setMargins(dp(3),dp(3),dp(3),dp(4));line.addView(bubble,bp);chatMessages.addView(line,new LinearLayout.LayoutParams(-1,-2));
            View.OnLongClickListener longPress=v->{toggleMessage(m);return true;};bubble.setOnLongClickListener(longPress);body.setOnLongClickListener(longPress);
            View.OnClickListener tap=v->{if(!selectedMessageIds.isEmpty())toggleMessage(m);};bubble.setOnClickListener(tap);body.setOnClickListener(tap);
        }
        if(chatMessageScroll!=null){ScrollView scroller=chatMessageScroll;scroller.post(()->{if(chatMessageScroll==scroller&&scroller.getChildCount()>0)scroller.scrollTo(0,bottom?scroller.getChildAt(0).getHeight():previousScroll);});}
    }
    private void drawChat(WhatsAppNotifications.Conversation c){
        PinStore.Pin p=quickPinId==null?null:pins.get(quickPinId);
        if(p==null&&c!=null){WhatsAppNotifications.Conversation live=WhatsAppNotifications.find(this,c.id);if(sameChat(c,live))captureAvailable(java.util.Collections.singletonList(live));p=pins.forConversation(c);}
        if(p!=null)quickPinId=p.id;
        drawConversation(c,p);
    }
    private void drawConversation(WhatsAppNotifications.Conversation c,PinStore.Pin p){
        chatDisplayed=c;quickChatId=c==null?null:c.id;quickNoteOpen=true;OpenChat retained=retainChat(c);
        String title=p!=null?p.alias:c.title;
        String pkg=p!=null?p.pkg:c.pkg;
        if(p==null&&c!=null&&!c.summary&&(title.toLowerCase(Locale.ROOT).startsWith("activo")||title.equalsIgnoreCase("Conversación"))){
            java.util.LinkedHashSet<String> names=new java.util.LinkedHashSet<>();for(ChatMessage m:c.messages)if(m.direction==ChatMessage.IN&&!m.sender.trim().isEmpty())names.add(m.sender);
            if(names.size()==1)title=names.iterator().next();
        }
        LinearLayout top=row();top.setGravity(Gravity.CENTER_VERTICAL);top.setPadding(dp(9),dp(8),dp(7),dp(8));top.setBackground(bg(0xFF29404B,12));
        String letter=title.trim().isEmpty()?"?":new String(Character.toChars(title.trim().codePointAt(0))).toUpperCase(Locale.ROOT);
        TextView avatar=txt(letter,20,0xFFA0E7B9,true);avatar.setGravity(Gravity.CENTER);avatar.setBackground(bg(0xFF346A56,25));top.addView(avatar,new LinearLayout.LayoutParams(dp(44),dp(44)));
        LinearLayout identity=new LinearLayout(this);identity.setOrientation(LinearLayout.VERTICAL);identity.setPadding(dp(9),0,dp(4),0);
        TextView name=txt(title,18,0xFFFFD36B,true);name.setMaxLines(2);name.setEllipsize(android.text.TextUtils.TruncateAt.END);identity.addView(name);
        identity.addView(txt(WhatsAppNotifications.WA.equals(pkg)?"WhatsApp":"WhatsApp Business",12,WhatsAppNotifications.WA.equals(pkg)?0xFF90E0AA:0xFF79C8FF,false));top.addView(identity,new LinearLayout.LayoutParams(0,-2,1));
        Button more=smallButton("⋯",()->{});more.setContentDescription("Opciones de conversación");more.setTextSize(23);compactAction(top,more,37,40);
        Button hide=smallButton("−",this::minimizeQuick);hide.setContentDescription("Minimizar conversación");compactAction(top,hide,37,40);
        Button close=smallButton("×",this::closeConversation);close.setContentDescription("Cerrar conversación");close.setTextColor(0xFFFFC6C6);close.setBackground(bg(0xFF54343B,10));compactAction(top,close,37,40);
        quickNoteContent.addView(top);
        selectionBar=new LinearLayout(this);selectionBar.setOrientation(LinearLayout.VERTICAL);selectionBar.setBackground(bg(0xFF29404B,10));selectionBar.setVisibility(View.GONE);quickNoteContent.addView(selectionBar);
        LinearLayout options=new LinearLayout(this);options.setOrientation(LinearLayout.VERTICAL);options.setVisibility(View.GONE);quickNoteContent.addView(options);
        more.setOnClickListener(v->{boolean show=options.getVisibility()!=View.VISIBLE;options.setVisibility(show?View.VISIBLE:View.GONE);if(!show)confirmClearChat=false;});
        addWide(options,"Seleccionar todo",()->{options.setVisibility(View.GONE);selectAllMessages();});
        addWide(options,"A nota",()->{StringBuilder all=new StringBuilder();for(ChatMessage m:visibleMessages()){if(all.length()>0)all.append("\n\n");all.append(m.label()).append(": ").append(historyText(m));}if(all.length()==0)toast("No hay mensajes visibles");else saveNoteText(all.toString());options.setVisibility(View.GONE);});
        addWide(options,"Abrir conversación en WhatsApp",()->{
            WhatsAppNotifications.Conversation current=chatDisplayed;if(current!=null&&WhatsAppNotifications.open(this,current)){minimizeQuick();return;}
            if(p!=null&&PinStore.open(this,p)){minimizeQuick();return;}
            launchPackage(p!=null?p.pkg:current!=null?current.pkg:WhatsAppNotifications.WA);minimizeQuick();
        });
        Button clear=smallButton("Borrar historial local",()->{});clear.setTextColor(0xFFFFC6C6);
        options.addView(clear,new LinearLayout.LayoutParams(-1,dp(42)));
        clear.setOnClickListener(v->{if(!confirmClearChat){confirmClearChat=true;clear.setText("Confirmar borrado local");return;}clearConversationHistory();clear.setText("Borrar historial local");options.setVisibility(View.GONE);});
        chatMessageScroll=new ScrollView(this);
        chatMessageScroll.setFillViewport(false);chatMessageScroll.setBackground(bg(0xFF151E28,10));
        chatMessageScroll.setOnTouchListener((v,event)->{if(event.getActionMasked()==MotionEvent.ACTION_DOWN||event.getActionMasked()==MotionEvent.ACTION_MOVE)v.getParent().requestDisallowInterceptTouchEvent(true);else v.getParent().requestDisallowInterceptTouchEvent(false);return false;});
        chatMessages=new LinearLayout(this);chatMessages.setOrientation(LinearLayout.VERTICAL);chatMessages.setPadding(dp(6),dp(6),dp(6),dp(6));chatMessageScroll.addView(chatMessages,new ScrollView.LayoutParams(-1,-2));
        quickNoteContent.addView(chatMessageScroll,new LinearLayout.LayoutParams(-1,0,1));renderChatMessages(true);
        availability=txt("",12,0xFFFFD36B,false);availability.setPadding(dp(7),dp(3),dp(7),dp(3));quickNoteContent.addView(availability);
        inlineReplies=new LinearLayout(this);inlineReplies.setOrientation(LinearLayout.VERTICAL);inlineReplies.setPadding(dp(5),dp(4),dp(5),dp(4));inlineReplies.setBackground(bg(0xFF263640,10));inlineReplies.setVisibility(View.GONE);quickNoteContent.addView(inlineReplies);
        LinearLayout composeActions=row();composeActions.setGravity(Gravity.CENTER_VERTICAL);composeActions.setPadding(dp(7),dp(9),dp(7),dp(9));composeActions.setBackground(bg(0xFF2D3D49,12));quickNoteContent.addView(composeActions);
        ImageButton bolt=iconButton(R.drawable.ic_bolt,"Respuestas rápidas",0xFFFFD36B,0xFF45535A,this::openChatPicker);composeActions.addView(bolt,new LinearLayout.LayoutParams(dp(44),dp(46)));
        replyField=editText(p!=null&&favoriteDrafts.containsKey(p.id)?favoriteDrafts.get(p.id):retained==null?"":retained.draft,"Escribe un mensaje",16,1,4);replyField.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        replyField.setTextColor(0xFF17232D);replyField.setHintTextColor(0xFF475569);replyField.setBackground(bg(0xFFE3EBEF,20));replyField.setPadding(dp(13),dp(12),dp(13),dp(12));
        LinearLayout.LayoutParams input=new LinearLayout.LayoutParams(0,-2,1);input.setMargins(dp(7),0,dp(7),0);composeActions.addView(replyField,input);
        sendReplyButton=smallButton("➤",()->{
            if(replyField==null)return;
            String draft=replyField.getText().toString();if(draft.trim().isEmpty()){toast("Escribe una respuesta");return;}
            WhatsAppNotifications.Conversation displayed=openLive();
            ChatMessage own=null;
            if(displayed!=null&&displayed.canReply()){
                java.util.ArrayList<ChatMessage> previous=new java.util.ArrayList<>(displayed.messages);
                for(MessageMerge.Group group:messageGroups())previous.addAll(group.members.values());
                OpenChat observed=openChats.get(sessionKey(displayed));if(observed!=null)previous.addAll(observed.messages.values());
                own=ChatMessage.outgoing(draft,System.currentTimeMillis(),previous);
            }
            if(own!=null&&WhatsAppNotifications.reply(this,displayed,draft)){
                PinStore.Pin target=quickPinId==null?pins.forConversation(displayed):pins.get(quickPinId);
                if(target==null&&archive.enabled())target=pins.record(displayed);
                sessionReplies.computeIfAbsent(sessionKey(displayed),k->new java.util.ArrayList<>()).add(own);
                if(target!=null&&archive.enabled())archive.ingest(target.id,java.util.Collections.singletonList(own));
                replyField.setText("");rememberDraft();finishTyping();renderChatMessages(true);toast("Respuesta entregada a "+displayed.app()+" para enviar");
            }else continueInWhatsApp(draft);
        });
        sendReplyButton.setContentDescription("Enviar mensaje");sendReplyButton.setTextSize(22);sendReplyButton.setBackground(bg(0xFF346A56,25));composeActions.addView(sendReplyButton,new LinearLayout.LayoutParams(dp(46),dp(46)));updateReplyAvailability();
    }

    private void rebuildTools(){
        toolsMenu.removeAllViews();lampButton=null;
        java.util.List<android.content.pm.ResolveInfo> shortcuts=orderedFavoriteApps();
        menuSplit=row();menuSplit.setGravity(Gravity.TOP);toolsMenu.addView(menuSplit,new LinearLayout.LayoutParams(-1,dp(230)));
        LinearLayout toolSide=new LinearLayout(this);toolSide.setOrientation(LinearLayout.VERTICAL);menuSplit.addView(toolSide,new LinearLayout.LayoutParams(0,-1,shortcuts.isEmpty()?1:7));
        TextView toolTitle=txt("Herramientas",13,0xFFFFD36B,true);toolTitle.setGravity(Gravity.CENTER);toolSide.addView(toolTitle,new LinearLayout.LayoutParams(-1,dp(25)));
        ScrollView toolScroll=new ScrollView(this);toolScroll.setFillViewport(false);toolSide.addView(toolScroll,new LinearLayout.LayoutParams(-1,0,1));
        toolScroll.setOnTouchListener((v,event)->{v.getParent().requestDisallowInterceptTouchEvent(event.getActionMasked()==MotionEvent.ACTION_DOWN||event.getActionMasked()==MotionEvent.ACTION_MOVE);return false;});
        LinearLayout toolGrid=new LinearLayout(this);toolGrid.setOrientation(LinearLayout.VERTICAL);toolScroll.addView(toolGrid,new ScrollView.LayoutParams(-1,-2));
        LinearLayout line=null;int count=0;int columns=2;
        for(String id:menuOrder){
            if(hiddenTools.contains(id)||"apps".equals(id))continue;
            if(count%columns==0){line=row();toolGrid.addView(line);}count++;
            int i=MenuLogic.index(id);Runnable action;
            switch(id){
                case "chrono":action=this::startNewChrono;break;
                case "timer":action=this::selectNewTimer;break;
                case "calc":action=()->openUtility(1);break;
                case "notes":action=()->openUtility(2);break;
                case "lamp":action=()->{closeUtility();toggleLamp();};break;
                case "reminders":action=()->openUtility(10);break;
                case "capture":action=()->openUtility(15);break;
                case "history":action=()->{messageHistoryClear=false;messageHistorySearch="";openUtility(6);};break;
                default:action=()->openUtility(3);
            }
            Button b=toolTile(line,id,MenuLogic.LABELS[i],action);
            if("lamp".equals(id)){lampButton=b;if(lampActive()){b.setText("Lámpara ✓");b.setTextColor(0xFFFFD36B);}}
        }
        menuContentDp=25+Math.max(((count+columns-1)/columns)*70,shortcuts.size()*67);
        if(!shortcuts.isEmpty()){
            View divider=new View(this);divider.setBackgroundColor(0xFF53616B);LinearLayout.LayoutParams dpv=new LinearLayout.LayoutParams(dp(1),-1);dpv.setMargins(dp(5),dp(6),dp(5),dp(3));menuSplit.addView(divider,dpv);
            LinearLayout appSide=new LinearLayout(this);appSide.setOrientation(LinearLayout.VERTICAL);menuSplit.addView(appSide,new LinearLayout.LayoutParams(0,-1,3));
            TextView appsTitle=txt("Mis apps",13,0xFFFFD36B,true);appsTitle.setGravity(Gravity.CENTER);appSide.addView(appsTitle,new LinearLayout.LayoutParams(-1,dp(25)));appsTitle.setOnClickListener(v->openUtility(12));appsTitle.setContentDescription("Mis apps · configurar accesos directos");
            ScrollView appScroll=new ScrollView(this);appSide.addView(appScroll,new LinearLayout.LayoutParams(-1,0,1));appScroll.setOnTouchListener((v,event)->{v.getParent().requestDisallowInterceptTouchEvent(event.getActionMasked()==MotionEvent.ACTION_DOWN||event.getActionMasked()==MotionEvent.ACTION_MOVE);return false;});
            LinearLayout appList=new LinearLayout(this);appList.setOrientation(LinearLayout.VERTICAL);appScroll.addView(appList,new ScrollView.LayoutParams(-1,-2));
            for(android.content.pm.ResolveInfo app:shortcuts){
                LinearLayout tile=new LinearLayout(this);tile.setGravity(Gravity.CENTER);tile.setOrientation(LinearLayout.VERTICAL);tile.setPadding(dp(3),dp(4),dp(3),dp(4));tile.setBackground(bg(0xFF2C3F4B,10));
                ImageView icon=new ImageView(this);icon.setImageDrawable(app.loadIcon(getPackageManager()));icon.setScaleType(ImageView.ScaleType.FIT_CENTER);tile.addView(icon,new LinearLayout.LayoutParams(dp(37),dp(37)));
                String label=app.loadLabel(getPackageManager()).toString();TextView text=txt(label,11,Color.WHITE,true);text.setGravity(Gravity.CENTER);text.setMaxLines(2);text.setEllipsize(android.text.TextUtils.TruncateAt.END);tile.addView(text,new LinearLayout.LayoutParams(-1,-2));
                LinearLayout.LayoutParams cell=new LinearLayout.LayoutParams(-1,-2);cell.setMargins(dp(1),dp(2),dp(1),dp(4));appList.addView(tile,cell);tile.setContentDescription("Abrir "+label);tile.setOnClickListener(v->openFavoriteApp(appKey(app)));
            }
        }
        Button close=btn("Cerrar aplicación");close.setTextSize(12);close.setTextColor(0xFFFFC6C6);close.setBackground(bg(0xFF54343B,8));
        LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,dp(34));cp.topMargin=dp(5);toolsMenu.addView(close,cp);close.setOnClickListener(v->closePanel(true));
    }
    private void saveToolLayout(){
        prefs.edit().putString("toolOrder",android.text.TextUtils.join(",",menuOrder)).putString("hiddenTools",android.text.TextUtils.join(",",hiddenTools)).apply();
        rebuildTools();
    }
    private void drawOrganizeTools(){
        addWide(utilityPanel,"‹ Ajustes",()->{utility=3;drawUtility();});
        utilityPanel.addView(txt("Mantén pulsado y arrastra para ordenar. Desmarca para ocultar.",12,0xFFB9C7D0,false));
        LinearLayout line=null;int n=0;
        for(String id:menuOrder){
            if(n++%3==0){line=row();utilityPanel.addView(line);}
            final int i=MenuLogic.index(id);
            LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);card.setGravity(Gravity.CENTER);card.setBackground(bg(0xFF344450,8));card.setPadding(dp(2),dp(5),dp(2),dp(5));
            TextView label=txt(MenuLogic.SYMBOLS[i]+"\n"+MenuLogic.LABELS[i],12,Color.WHITE,true);label.setGravity(Gravity.CENTER);card.addView(label,new LinearLayout.LayoutParams(-1,dp(48)));
            CheckBox show=new CheckBox(this);show.setChecked(!hiddenTools.contains(id));show.setEnabled(!"settings".equals(id));show.setContentDescription("Mostrar "+MenuLogic.LABELS[i]);show.setButtonTintList(android.content.res.ColorStateList.valueOf(0xFFE8BE73));card.addView(show);
            show.setOnCheckedChangeListener((v,on)->{if(on)hiddenTools.remove(id);else hiddenTools.add(id);saveToolLayout();});
            LinearLayout.LayoutParams cell=new LinearLayout.LayoutParams(0,-2,1);cell.setMargins(dp(2),dp(3),dp(2),dp(3));line.addView(card,cell);
            View.OnLongClickListener dragStart=v->v.startDragAndDrop(ClipData.newPlainText("tool",id),new View.DragShadowBuilder(card),id,0);
            card.setOnLongClickListener(dragStart);label.setOnLongClickListener(dragStart);
            card.setOnDragListener((v,event)->{
                switch(event.getAction()){
                    case DragEvent.ACTION_DRAG_STARTED:return event.getLocalState() instanceof String;
                    case DragEvent.ACTION_DRAG_ENTERED:card.setAlpha(.55f);return true;
                    case DragEvent.ACTION_DRAG_EXITED:case DragEvent.ACTION_DRAG_ENDED:card.setAlpha(1f);return true;
                    case DragEvent.ACTION_DROP:
                        card.setAlpha(1f);menuOrder=MenuLogic.move(menuOrder,(String)event.getLocalState(),id);saveToolLayout();handler.post(this::drawUtility);return true;
                    default:return true;
                }
            });
        }
        addWide(utilityPanel,"Restablecer distribución",()->{menuOrder=MenuLogic.order("");hiddenTools.clear();saveToolLayout();drawUtility();});
    }
    private java.util.List<android.content.pm.ResolveInfo> launchers(){
        Intent query=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        java.util.List<android.content.pm.ResolveInfo> all=getPackageManager().queryIntentActivities(query,0);
        java.util.ArrayList<android.content.pm.ResolveInfo> out=new java.util.ArrayList<>();java.util.HashSet<String> found=new java.util.HashSet<>();
        for(android.content.pm.ResolveInfo r:all)if(!getPackageName().equals(r.activityInfo.packageName)&&found.add(appKey(r)))out.add(r);
        out.sort((a,b)->a.loadLabel(getPackageManager()).toString().compareToIgnoreCase(b.loadLabel(getPackageManager()).toString()));return out;
    }
    private String appKey(android.content.pm.ResolveInfo r){return new ComponentName(r.activityInfo.packageName,r.activityInfo.name).flattenToString();}
    private java.util.Set<String> favoriteApps(){return new java.util.HashSet<>(prefs.getStringSet("favoriteApps",java.util.Collections.emptySet()));}
    private java.util.List<android.content.pm.ResolveInfo> orderedFavoriteApps(){
        java.util.Set<String> selected=favoriteApps();java.util.LinkedHashMap<String,android.content.pm.ResolveInfo> available=new java.util.LinkedHashMap<>();
        for(android.content.pm.ResolveInfo app:launchers())if(selected.contains(appKey(app)))available.put(appKey(app),app);
        java.util.ArrayList<android.content.pm.ResolveInfo> ordered=new java.util.ArrayList<>();
        for(String key:prefs.getString("favoriteAppOrder","").split("\n")){android.content.pm.ResolveInfo app=available.remove(key);if(app!=null)ordered.add(app);}
        ordered.addAll(available.values());return ordered;
    }
    private void saveFavoriteApps(java.util.Set<String> selected,java.util.List<String> ordered){
        prefs.edit().putStringSet("favoriteApps",new java.util.HashSet<>(selected)).putString("favoriteAppOrder",android.text.TextUtils.join("\n",ordered)).apply();rebuildTools();
    }
    private void openFavoriteApp(String key){
        try{ComponentName component=ComponentName.unflattenFromString(key);if(component==null)throw new IllegalArgumentException();Intent launch=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);closeUtility();startActivity(launch);}catch(RuntimeException e){toast("Aplicación no disponible");}
    }
    private void drawFavoriteApps(boolean manage){
        if(!manage){addWide(utilityPanel,"Administrar accesos directos",()->{utility=12;drawUtility();});for(android.content.pm.ResolveInfo app:orderedFavoriteApps())addWide(utilityPanel,app.loadLabel(getPackageManager()).toString(),()->openFavoriteApp(appKey(app)));return;}
        addWide(utilityPanel,"‹ Ajustes",()->{utility=3;drawUtility();});
        java.util.Set<String> selected=favoriteApps();java.util.List<android.content.pm.ResolveInfo> ordered=orderedFavoriteApps();
        java.util.ArrayList<String> keys=new java.util.ArrayList<>();for(android.content.pm.ResolveInfo app:ordered)keys.add(appKey(app));
        if(!ordered.isEmpty())utilityPanel.addView(txt("Mis aplicaciones · orden",13,0xFFFFD36B,true));
        java.util.ArrayList<android.content.pm.ResolveInfo> all=new java.util.ArrayList<>(ordered);
        for(android.content.pm.ResolveInfo app:launchers())if(!selected.contains(appKey(app)))all.add(app);
        for(android.content.pm.ResolveInfo app:all){
            String key=appKey(app),label=app.loadLabel(getPackageManager()).toString();boolean chosen=selected.contains(key);
            LinearLayout line=row();line.setGravity(Gravity.CENTER_VERTICAL);ImageView icon=new ImageView(this);icon.setImageDrawable(app.loadIcon(getPackageManager()));line.addView(icon,new LinearLayout.LayoutParams(dp(31),dp(31)));
            CheckBox check=new CheckBox(this);check.setText(label);check.setTextColor(Color.WHITE);check.setMaxLines(2);check.setChecked(chosen);check.setTextSize(13);line.addView(check,new LinearLayout.LayoutParams(0,dp(45),1));
            check.setOnCheckedChangeListener((v,on)->{if(on){selected.add(key);if(!keys.contains(key))keys.add(key);}else{selected.remove(key);keys.remove(key);}saveFavoriteApps(selected,keys);handler.post(this::drawUtility);});
            if(chosen){int index=keys.indexOf(key);
                Button up=smallButton("↑",()->{int at=keys.indexOf(key);if(at>0){java.util.Collections.swap(keys,at,at-1);saveFavoriteApps(selected,keys);drawUtility();}});up.setEnabled(index>0);up.setContentDescription("Subir "+label);compactAction(line,up,34,36);
                Button down=smallButton("↓",()->{int at=keys.indexOf(key);if(at>=0&&at<keys.size()-1){java.util.Collections.swap(keys,at,at+1);saveFavoriteApps(selected,keys);drawUtility();}});down.setEnabled(index<keys.size()-1);down.setContentDescription("Bajar "+label);compactAction(line,down,34,36);
            }
            utilityPanel.addView(line);
        }
    }
    private String reminderTime(long time){return new SimpleDateFormat("dd/MM/yyyy · HH:mm",Locale.getDefault()).format(new Date(time));}
    private void drawReminders(){
        addWide(utilityPanel,"＋ Nuevo recordatorio",this::drawReminderForm);
        for(ReminderStore.Entry e:ReminderStore.all(this)){
            LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);card.setPadding(dp(7),dp(5),dp(7),dp(5));card.addView(txt(e.title,17,e.due?0xFFFFD36B:Color.WHITE,true));
            card.addView(txt(reminderTime(e.time),12,0xFFB9C7D0,false));addWide(card,e.due?"Atendido":"Cancelar recordatorio",()->{ReminderStore.remove(this,e.id);drawUtility();});
            utilityPanel.addView(card);
        }
    }
    private void drawReminderForm(){
        finishTyping();utilityPanel.removeAllViews();addWide(utilityPanel,"‹ Recordatorios",()->{finishTyping();drawUtility();});
        EditText title=editText("","Título",16,1,2);title.setFilters(new InputFilter[]{new InputFilter.LengthFilter(100)});utilityPanel.addView(title);
        java.util.Calendar when=java.util.Calendar.getInstance();when.add(java.util.Calendar.MINUTE,15);when.set(java.util.Calendar.SECOND,0);when.set(java.util.Calendar.MILLISECOND,0);
        LinearLayout line=row();utilityPanel.addView(line);
        Button date=smallButton("",()->{}),time=smallButton("",()->{});line.addView(date,new LinearLayout.LayoutParams(0,dp(45),1));line.addView(time,new LinearLayout.LayoutParams(0,dp(45),1));
        Runnable update=()->{date.setText(new SimpleDateFormat("dd/MM/yyyy",Locale.getDefault()).format(when.getTime()));time.setText(new SimpleDateFormat("HH:mm",Locale.getDefault()).format(when.getTime()));};update.run();
        date.setOnClickListener(v->{finishTyping();try{DatePickerDialog dialog=new DatePickerDialog(new ContextThemeWrapper(this,android.R.style.Theme_Material_Light_Dialog_Alert),(picker,y,m,d)->{when.set(y,m,d);update.run();},when.get(java.util.Calendar.YEAR),when.get(java.util.Calendar.MONTH),when.get(java.util.Calendar.DAY_OF_MONTH));dialog.getDatePicker().setMinDate(System.currentTimeMillis()-86400000);dialog.getWindow().setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY);dialog.show();}catch(RuntimeException ex){toast("No se pudo abrir la fecha");}});
        time.setOnClickListener(v->{finishTyping();try{TimePickerDialog dialog=new TimePickerDialog(new ContextThemeWrapper(this,android.R.style.Theme_Material_Light_Dialog_Alert),(picker,h,m)->{when.set(java.util.Calendar.HOUR_OF_DAY,h);when.set(java.util.Calendar.MINUTE,m);update.run();},when.get(java.util.Calendar.HOUR_OF_DAY),when.get(java.util.Calendar.MINUTE),true);dialog.getWindow().setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY);dialog.show();}catch(RuntimeException ex){toast("No se pudo abrir la hora");}});
        addWide(utilityPanel,"Guardar",()->{String name=title.getText().toString().trim();if(!ReminderStore.add(this,name,when.getTimeInMillis())){toast("Escribe un título y selecciona una fecha futura (máximo 100 recordatorios)");return;}finishTyping();toast("Recordatorio guardado");closeUtility();});
        utilityPanel.addView(txt("Permite notificaciones para oír los avisos. Android puede retrasarlos si el dispositivo está en reposo.",12,0xFFB9C7D0,false));
    }
    private void startCapture(boolean video,boolean mic){
        if(RecordingService.busy()){toast("Finaliza la grabación primero");return;}
        closeUtility();try{startActivity(new Intent(this,CaptureActivity.class).putExtra("video",video).putExtra("mic",mic).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));}catch(RuntimeException e){toast("No se pudo abrir la captura");}
    }
    static void recordingChanged(){
        OverlayService s=activeInstance;if(s==null||!active||s.closeRequested)return;
        if(s.utility==15&&!s.menuOpen)s.drawUtility();else s.applyPanelMode();
    }
    static void captureCompleted(android.net.Uri uri){OverlayService s=activeInstance;if(s==null||!active||s.closeRequested)return;s.latestCapture=uri;s.latestVideo=false;s.openUtility(14);}
    static void videoCompleted(android.net.Uri uri){OverlayService s=activeInstance;if(s==null||!active||s.closeRequested)return;s.latestCapture=uri;s.latestVideo=true;s.openUtility(14);}
    private void drawCaptureMenu(){
        if(RecordingService.busy()){
            recordingClock=txt(RecordingService.time(),30,RecordingService.isPaused()?0xFFFFD36B:0xFFFFA2A2,true);recordingClock.setGravity(Gravity.CENTER);utilityPanel.addView(recordingClock,new LinearLayout.LayoutParams(-1,dp(57)));
            utilityPanel.addView(txt(RecordingService.isPaused()?"En pausa":"Grabación en curso",13,0xFFB9C7D0,false));
            addWide(utilityPanel,RecordingService.isPaused()?"▶ Continuar":"Ⅱ Pausar",RecordingService::toggle);
            addWide(utilityPanel,"■ Finalizar grabación",RecordingService::finishRecording);
            addWide(utilityPanel,"Minimizar",this::closeUtility);return;
        }
        addWide(utilityPanel,"▧ Captura de pantalla",()->startCapture(false,false));
        CheckBox audio=new CheckBox(this);audio.setText("Micrófono");audio.setTextColor(Color.WHITE);audio.setButtonTintList(android.content.res.ColorStateList.valueOf(0xFFE8BE73));audio.setChecked(prefs.getBoolean("recordMic",false));utilityPanel.addView(audio);
        audio.setOnCheckedChangeListener((v,on)->prefs.edit().putBoolean("recordMic",on).apply());
        addWide(utilityPanel,"● Grabar pantalla",()->startCapture(true,audio.isChecked()));
    }
    private void drawCaptureResult(){
        if(latestCapture==null){utilityPanel.addView(txt("Sin archivo",13,Color.WHITE,false));return;}
        final android.net.Uri uri=latestCapture;final String mime=latestVideo?"video/mp4":"image/png";
        utilityPanel.addView(txt(latestVideo?"Video guardado":"Captura guardada",17,0xFF90E0AA,true));
        addWide(utilityPanel,latestVideo?"Ver video":"Ver captura",()->{try{closeUtility();startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(uri,mime).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_GRANT_READ_URI_PERMISSION));}catch(RuntimeException e){toast("Abre la galería para verlo");}});
        addWide(utilityPanel,"Compartir",()->{Intent send=new Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);send.setClipData(ClipData.newUri(getContentResolver(),"FLAY",uri));try{closeUtility();startActivity(Intent.createChooser(send,"Compartir").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));}catch(RuntimeException e){toast("No se pudo compartir");}});
    }
    private int toolIcon(String id){
        switch(id){case "chrono":return R.drawable.tool_chrono;case "timer":return R.drawable.tool_timer;case "calc":return R.drawable.tool_calc;case "notes":return R.drawable.tool_notes;case "lamp":return R.drawable.tool_lamp;case "reminders":return R.drawable.tool_reminders;case "capture":return R.drawable.tool_capture;case "history":return R.drawable.tool_history;default:return R.drawable.tool_settings;}
    }
    private Button toolTile(LinearLayout parent,String id,String name,Runnable action) {
        Button b=btn(name);b.setTextSize(12);b.setGravity(Gravity.CENTER);b.setPadding(dp(2),dp(3),dp(2),dp(3));
        b.setCompoundDrawablesWithIntrinsicBounds(0,toolIcon(id),0,0);b.setCompoundDrawablePadding(dp(2));b.setMaxLines(2);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(66),1);
        p.setMargins(dp(2),dp(2),dp(2),dp(2));parent.addView(b,p);
        b.setContentDescription(name);b.setOnClickListener(v->action.run());return b;
    }
    private void updateLamp() {
        boolean on=torch!=null && torch.isOn();
        if(lampButton!=null){lampButton.setText("Lámpara"+(on?" ✓":""));lampButton.setTextColor(on?0xFFFFD36B:Color.WHITE);}
        if(active&&lp!=null&&!closeRequested)applyPanelMode();
    }
    private void turnLampOff(){
        if(torch==null||!torch.isOn())return;
        try{torch.turnOff();}catch(Exception e){toast("No se pudo apagar la lámpara");}
    }
    private void toggleLamp() {
        finishTyping();
        if(checkSelfPermission(android.Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED) {
            Intent i=new Intent(this,MainActivity.class).putExtra("torchPermission",true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
            try { startActivity(i); }catch(RuntimeException e){toast("Concede permiso de cámara desde la app");}
            return;
        }
        if(torch==null || !torch.hasFlash()) { if(torch!=null)torch.close();torch=new TorchController(this,handler,this::updateLamp); }
        if(!torch.hasFlash()){toast("No hay flash disponible");return;}
        try {torch.toggle();}catch(Exception e){toast("Lámpara no disponible: posiblemente está en uso");}
    }
    private void toast(String value){Toast.makeText(this,value,Toast.LENGTH_SHORT).show();}
    private ImageButton iconButton(int icon,String description,int tint,int fill,Runnable action){
        ImageButton b=new ImageButton(this);b.setImageResource(icon);b.setImageTintList(android.content.res.ColorStateList.valueOf(tint));
        b.setScaleType(ImageView.ScaleType.FIT_CENTER);b.setPadding(dp(9),dp(9),dp(9),dp(9));b.setBackground(bg(fill,9));
        b.setContentDescription(description);b.setOnClickListener(v->action.run());return b;
    }
    private void compactAction(LinearLayout parent,View b,int width,int height){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(width),dp(height));p.setMargins(dp(2),dp(2),dp(2),dp(2));parent.addView(b,p);
    }
    private Button smallButton(String label,Runnable action) {
        Button b=btn(label);b.setTextSize(13);b.setOnClickListener(v->action.run());return b;
    }
    private void addAction(LinearLayout row,String name,Runnable action) {
        Button b=smallButton(name,action);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(41),1);
        p.setMargins(dp(2),dp(2),dp(2),dp(2));row.addView(b,p);
    }
    private void addWide(LinearLayout parent,String name,Runnable action) {
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(42));p.setMargins(0,dp(3),0,dp(3));
        parent.addView(smallButton(name,action),p);
    }
    private void openUtility(int n) {
        finishTyping(); if(editing>=0)closeEditor();
        closeQuickContent();miniUtilityOpen=compact;
        menuOpen=false; toolsMenu.setVisibility(View.GONE);
        utility=n;noteDeleteConfirm=false;noteEditing=false;if(n==2)noteDetail=false;drawUtility();
        bodyScroll.smoothScrollTo(0,0);
    }
    private void drawUtility() {
        utilityPanel.removeAllViews(); recordingClock=null; noticeStatus=null;reconnectButton=null; calcDisplay=null; noteField=null;noteTitleField=null;noteView=null;pinButton=null;
        utilityPanel.setVisibility(utility==0?View.GONE:View.VISIBLE);
        if(utility==0){applyPanelMode();return;}
        utilityPanel.setPadding(dp(3),dp(2),dp(3),dp(3));
        LinearLayout title=row();title.setGravity(Gravity.CENTER_VERTICAL);
        TextView sectionTitle=txt(utility==1?"Calculadora":utility==2?"Bloc de notas":utility==4?"Respuestas rápidas":utility==5?"Historial":utility==6?"Historial WA/WB":utility==7?"Cronómetros":utility==8?"Temporizadores":utility==9?"Temporizador":utility==10?"Recordatorios":utility==11?"Accesos directos":utility==12?"Elegir aplicaciones":utility==13?"Organizar herramientas":utility==14?"Archivo guardado":utility==15?"Captura y grabación":"Ajustes",15,0xFFFFD36B,true);
        sectionTitle.setGravity(Gravity.CENTER_VERTICAL);title.addView(sectionTitle,new LinearLayout.LayoutParams(0,dp(34),1));
        if(utility==2){
            if(noteDetail){
                Button back=smallButton("‹",()->{finishTyping();noteDetail=false;noteEditing=false;drawUtility();});back.setContentDescription("Volver al bloc");back.setTextSize(22);compactAction(title,back,36,34);
            }else{
                Button plus=smallButton("＋",()->{finishTyping();notes.add();noteDetail=true;noteEditing=true;drawUtility();focusField(noteTitleField);});plus.setTextSize(20);plus.setContentDescription("Nueva nota");compactAction(title,plus,36,34);
            }
        }
        if(utility==1){Button minimize=smallButton("−",this::minimizeCalculator);minimize.setContentDescription("Minimizar calculadora");compactAction(title,minimize,36,34);}
        if(utility==6){Button more=smallButton("⋯",()->{});more.setContentDescription("Opciones del historial");more.setOnClickListener(v->historyOptions(more));compactAction(title,more,36,34);}
        if(utility==2){sectionTitle.setCompoundDrawablesWithIntrinsicBounds(R.drawable.tool_notes,0,0,0);sectionTitle.setCompoundDrawablePadding(dp(6));}
        Button hide=smallButton("✕",()->{if(utility==1||utility==5)calcActive=false;closeUtility();});
        hide.setTextSize(17);hide.setContentDescription("Cerrar apartado");compactAction(title,hide,36,34);utilityPanel.addView(title);
        if(utility==1)drawCalculator();else if(utility==2)drawNotes();else if(utility==4)drawReplySelection(utilityPanel,false);else if(utility==5)drawHistory();else if(utility==6)managePins();else if(utility==3)drawSettings();else if(utility==9)drawLaunchTimer();else if(utility==10)drawReminders();else if(utility==11||utility==12)drawFavoriteApps(utility==12);else if(utility==13)drawOrganizeTools();else if(utility==14)drawCaptureResult();else if(utility==15)drawCaptureMenu();
        applyPanelMode();
    }
    private void minimizeCalculator(){calcActive=true;closeUtility();}
    private void closeUtility(){
        finishTyping();if(editing>=0)closeEditor();closeQuickContent();menuOpen=false;launchTimerSlot=-1;utility=0;miniUtilityOpen=false;noteEditing=false;drawUtility();
    }
    private int freeChrono(){return PanelLogic.firstFree(showing[0],running[0],false,showing[1],running[1],false);}
    private int freeTimer(){return PanelLogic.firstFree(showing[2],timerRunning[0],timerAlert[0],showing[3],timerRunning[1],timerAlert[1]);}
    private void startNewChrono(){
        int id=freeChrono();
        if(id<0){toast("Los dos cronómetros están ocupados");openUtility(7);return;}
        storedMs[id]=0;startedAt[id]=SystemClock.elapsedRealtime();running[id]=true;
        setTimeActive(id,true);playButton[id].setText("Ⅱ");persist();updateChrono(id);
        afterQuickStart(7);
    }
    private void selectNewTimer(){
        refreshTimers();launchTimerSlot=freeTimer();
        if(launchTimerSlot<0){toast("Los dos temporizadores están ocupados");openUtility(8);return;}
        openUtility(9);
    }
    private void drawLaunchTimer(){
        final int id=launchTimerSlot;
        if(id<0)return;
        utilityPanel.addView(timerSelector(15,minutes->{
            if(freeTimer()!=id){toast("El espacio cambió. Selecciona de nuevo.");selectNewTimer();return;}
            launchTimerSlot=-1;startTimer(id,minutes);afterQuickStart(8);
        },this::closeUtility));
    }
    private void afterQuickStart(int detail){
        closeUtility(); // return to the mode already in use, with the new time visible
        handler.removeCallbacks(tick);handler.post(tick);
    }
    private void startTimer(int id,int minutes){
        long ms=PanelLogic.minutesToMillis(minutes);
        presets[id]=remaining[id]=ms;deadline[id]=SystemClock.elapsedRealtime()+ms;
        timerAlert[id]=false;timerSoundUntil[id]=0;timerRunning[id]=true;setTimeActive(id+2,true);
        persist();refreshTimers();syncAlarms();
    }
    private void drawCalculator() {
        calcDisplay=txt(calc.isEmpty()?"0":calc,36,0xFF90E0AA,true);
        calcDisplay.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);calcDisplay.setPadding(dp(8),dp(8),dp(8),dp(8));
        calcDisplay.setBackground(bg(0xFF152028,10));calcDisplay.setSingleLine(true);
        calcDisplay.setAutoSizeTextTypeUniformWithConfiguration(14,36,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        utilityPanel.addView(calcDisplay,new LinearLayout.LayoutParams(-1,dp(78)));
        String[] keys={"C","⌫","%","÷","7","8","9","×","4","5","6","−","1","2","3","+","±","0",".","="};
        for(int r=0;r<5;r++){
            LinearLayout line=row();utilityPanel.addView(line);
            for(int c=0;c<4;c++){
                String key=keys[r*4+c];
                Button b=btn(key);b.setTextSize(25);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(56),1);p.setMargins(dp(3),dp(3),dp(3),dp(3));line.addView(b,p);
                if("=".equals(key))b.setBackground(bg(0xFF2F614F,8));else if("÷×−+".contains(key))b.setBackground(bg(0xFF475A6B,8));
                b.setOnClickListener(v->calcKey(key));
            }
        }
        LinearLayout actions=row();utilityPanel.addView(actions);
        addAction(actions,"Historial",()->{historyLimit=40;historyClearConfirm=false;utility=5;drawUtility();});
        addAction(actions,"Copiar",()->{String result=calcResult();if(result!=null)copy(result);});
        addAction(actions,"A nota",()->{
            String result=calcResult();if(result==null)return;
            notes.addSaved(result);
            calcActive=true;utility=2;noteDetail=true;noteEditing=false;drawUtility();
        });
    }
    private String calcResult(){
        try {String expression=calc.isEmpty()?"0":calc;String result=CalculatorLogic.evaluate(expression);
            if(!calcEvaluated&&!calc.isEmpty())history.record(expression,result);
            calc=result;calcEvaluated=true;if(calcDisplay!=null)calcDisplay.setText(calc);if(calcActive)applyPanelMode();return calc;}
        catch(RuntimeException e){toast("Operación no válida");return null;}
    }
    private void drawHistory(){
        LinearLayout controls=row();utilityPanel.addView(controls);addAction(controls,"‹ Calculadora",()->{utility=1;drawUtility();});
        addAction(controls,historyClearConfirm?"Confirmar":"Borrar todo",()->{
            if(!historyClearConfirm){historyClearConfirm=true;drawUtility();return;}
            history.clear();historyClearConfirm=false;drawUtility();
        });
        if(historyClearConfirm)addWide(utilityPanel,"Cancelar borrado",()->{historyClearConfirm=false;drawUtility();});
        if(history.entries.isEmpty())utilityPanel.addView(txt("Aún no hay operaciones guardadas.",14,0xFFB9C7D0,false));
        int count=Math.min(historyLimit,history.entries.size());
        for(int i=0;i<count;i++){
            CalculationHistory.Entry e=history.entries.get(i);
            LinearLayout record=row();record.setGravity(Gravity.CENTER_VERTICAL);record.setBackground(bg(0xFF152028,10));record.setPadding(dp(10),dp(7),dp(6),dp(7));
            LinearLayout details=new LinearLayout(this);details.setOrientation(LinearLayout.VERTICAL);
            details.addView(txt(e.expression,14,0xFFB9C7D0,false));details.addView(txt("= "+e.result,24,0xFF90E0AA,true));
            details.addView(txt(new SimpleDateFormat("dd/MM · HH:mm",Locale.getDefault()).format(new Date(e.time)),11,0xFFB9C7D0,false));record.addView(details,new LinearLayout.LayoutParams(0,-2,1));
            details.setOnClickListener(v->{calc=e.result;calcEvaluated=true;utility=1;drawUtility();});
            Button remove=smallButton("×",()->{history.remove(e);drawUtility();});remove.setContentDescription("Borrar "+e.expression);record.addView(remove,new LinearLayout.LayoutParams(dp(42),dp(42)));
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,dp(4),0,dp(4));utilityPanel.addView(record,p);
        }
        if(count<history.entries.size())addWide(utilityPanel,"Ver más operaciones",()->{historyLimit+=40;drawUtility();});
    }
    private void calcKey(String key){
        if("=".equals(key)){calcResult();return;}
        if("C".equals(key)){calc="";calcEvaluated=false;}
        else if("⌫".equals(key)){if(!calc.isEmpty())calc=calc.substring(0,calc.length()-1);calcEvaluated=false;}
        else if("±".equals(key)){
            if(calc.isEmpty())calc="−";
            else {String result=calcResult();if(result==null)return;calc=result.startsWith("-")?result.substring(1):"−"+result;calcEvaluated=false;}
        }else{
            if(calcEvaluated && (Character.isDigit(key.charAt(0))||".".equals(key)))calc="";
            calcEvaluated=false;
            if(calc.length()<80)calc+=key;
        }
        calcDisplay.setText(calc.isEmpty()?"0":calc);if(calcActive)applyPanelMode();
    }
    private void copy(String text){
        ((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("FLAY",text));toast("Copiado");
    }
    private TextView makeNoteText(String text){
        TextView t=txt(text,notes.fontSize,Color.WHITE,false);
        t.setGravity(Gravity.TOP|Gravity.START);t.setPadding(dp(11),dp(12),dp(11),dp(12));
        t.setBackground(bg(0xFF152028,10));t.setLineSpacing(dp(4),1f);
        return t;
    }
    private void focusField(EditText field){
        if(field==null||lp==null)return;
        if(notesTyping&&focusedEditor==field)return;
        notesTyping=true;focusedEditor=field;
        lp.flags&=~WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
        lp.softInputMode=WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN;
        wm.updateViewLayout(panel,lp);field.requestFocus();
        awaitFocus(field,0);
    }
    private void awaitFocus(EditText field,int attempt){
        field.postDelayed(()->{
            if(!notesTyping||focusedEditor!=field||!field.isAttachedToWindow())return;
            field.requestFocus();
            if(field.hasWindowFocus())((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(field,InputMethodManager.SHOW_IMPLICIT);
            else if(attempt<8)awaitFocus(field,attempt+1);
        },attempt==0?70:100);
    }
    private void finishTyping(){
        if(!notesTyping||lp==null)return;
        notesTyping=false;focusedEditor=null;
        ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(panel.getWindowToken(),0);
        View focus=panel.findFocus();if(focus!=null)focus.clearFocus();
        lp.flags|=WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;wm.updateViewLayout(panel,lp);
    }
    private EditText editText(String value,String hint,int size,int minLines,int maxLines){
        EditText field=new EditText(this){
            @Override public boolean onKeyPreIme(int keyCode,KeyEvent event){
                if(keyCode==KeyEvent.KEYCODE_BACK&&event.getAction()==KeyEvent.ACTION_UP&&notesTyping&&focusedEditor==this){finishTyping();return true;}
                return super.onKeyPreIme(keyCode,event);
            }
        };
        field.setTextColor(Color.WHITE);field.setHintTextColor(0xFFB9C7D0);field.setTextSize(size);
        field.setGravity(Gravity.TOP|Gravity.START);field.setPadding(dp(11),dp(10),dp(11),dp(10));field.setBackground(bg(0xFF152028,10));
        field.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE|android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        field.setSingleLine(false);field.setHorizontallyScrolling(false);field.setMinLines(minLines);field.setMaxLines(maxLines);
        field.setLineSpacing(dp(4),1f);field.setText(value);field.setHint(hint);field.setSelection(field.length());
        // Native EditText receives the original touch/long-press, including Android's Paste menu.
        field.setOnTouchListener((v,event)->{
            if(event.getActionMasked()==MotionEvent.ACTION_DOWN)focusField(field);
            return false;
        });
        return field;
    }
    private EditText createNoteField(NotesStore.Note note,boolean quick){
        EditText field=editText(note.text,"Editar o pegar",notes.fontSize,quick?1:5,12);
        field.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){notes.update(note,s.toString());updatePinButton();}
            public void afterTextChanged(Editable e){}
        });
        return field;
    }
    private void updatePinButton(){
        if(pinButton==null)return;
        NotesStore.Note note=notes.get();
        pinButton.setText(note.active?"✓ Flotante":"Activar");
        pinButton.setTextColor(note.active?0xFFFFD36B:Color.WHITE);
        pinButton.setBackground(bg(note.active?0xFF68562F:0xFF3A4855,8));
        pinButton.setEnabled(note.hasContent());
    }
    private void drawNotes(){
        if(!noteDetail){drawNoteList();return;}
        NotesStore.Note note=notes.get();
        LinearLayout paper=new LinearLayout(this);paper.setOrientation(LinearLayout.VERTICAL);paper.setBackground(bg(0xFF152028,14));paper.setPadding(dp(8),dp(5),dp(8),dp(5));
        LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(-1,0,1);np.topMargin=dp(5);np.bottomMargin=dp(5);utilityPanel.addView(paper,np);
        LinearLayout controls=row();controls.setGravity(Gravity.CENTER_VERTICAL);paper.addView(controls);
        if(noteEditing){
            noteTitleField=editText(note.title,"Título (opcional)",17,1,1);noteTitleField.setSingleLine(true);
            noteTitleField.setTypeface(Typeface.DEFAULT,Typeface.BOLD);noteTitleField.setTextColor(0xFFFFD36B);
            controls.addView(noteTitleField,new LinearLayout.LayoutParams(0,dp(39),1));
            noteTitleField.addTextChangedListener(new TextWatcher(){
                public void beforeTextChanged(CharSequence s,int a,int b,int c){}
                public void onTextChanged(CharSequence s,int a,int b,int c){notes.rename(note,s.toString());updatePinButton();}
                public void afterTextChanged(Editable e){}
            });
        }else{
            TextView heading=txt(note.label(),18,0xFFFFD36B,true);heading.setMaxLines(2);heading.setEllipsize(android.text.TextUtils.TruncateAt.END);heading.setPadding(dp(3),0,dp(4),0);
            controls.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
        }
        Button edit=smallButton(noteEditing?"✓":"✎",()->{finishTyping();noteEditing=!noteEditing;drawUtility();if(noteEditing)focusField(noteField);});
        edit.setContentDescription(noteEditing?"Guardar nota":"Editar nota");edit.setTextColor(noteEditing?0xFF90E0AA:0xFFFFD36B);compactAction(controls,edit,38,36);
        TextView stamp=txt(noteEditing?"Guardado automático":note.date().isEmpty()?"":note.date(),11,0xFFB9C7D0,false);stamp.setPadding(dp(4),0,0,dp(3));paper.addView(stamp);
        if(noteEditing){
            noteField=createNoteField(note,false);noteField.setMinLines(1);noteField.setMaxLines(Integer.MAX_VALUE);noteField.setVerticalScrollBarEnabled(true);paper.addView(noteField,new LinearLayout.LayoutParams(-1,0,1));
        }else{
            ScrollView sc=innerScroll(paper);noteView=makeNoteText(note.text.isEmpty()?"Nota vacía":note.text);sc.addView(noteView,new ScrollView.LayoutParams(-1,-2));
        }
        LinearLayout font=row();font.setGravity(Gravity.CENTER_VERTICAL);utilityPanel.addView(font);
        pinButton=smallButton("",()->{finishTyping();notes.toggleActive(note);updatePinButton();applyPanelMode();});
        LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(0,dp(37),1);pp.setMargins(dp(2),dp(2),dp(3),dp(2));font.addView(pinButton,pp);updatePinButton();
        Button smaller=smallButton("A−",()->changeNoteFont(-2));smaller.setContentDescription("Reducir letra");compactAction(font,smaller,36,37);
        Button larger=smallButton("A+",()->changeNoteFont(2));larger.setContentDescription("Aumentar letra");compactAction(font,larger,36,37);
        compactAction(font,iconButton(R.drawable.ic_copy,"Copiar nota",0xFF79C8FF,0xFF3A4855,()->{if(note.hasContent())copy(note.copyText());else toast("Nota vacía");}),36,37);
        compactAction(font,iconButton(R.drawable.ic_trash,"Borrar nota",0xFFFF8A80,0xFF54343B,()->{finishTyping();confirmDeleteNote(note);}),36,37);
    }
    private void drawNoteList(){
        LinearLayout searchRow=row();searchRow.setGravity(Gravity.CENTER_VERTICAL);utilityPanel.addView(searchRow);
        EditText search=editText(noteSearch,"Buscar notas…",14,1,1);search.setSingleLine(true);
        search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        searchRow.addView(search,new LinearLayout.LayoutParams(0,dp(40),1));
        compactAction(searchRow,iconButton(android.R.drawable.ic_menu_search,"Buscar",0xFF90E0AA,0xFF354653,this::finishTyping),36,36);
        ScrollView sc=innerScroll(utilityPanel);LinearLayout list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);sc.addView(list,new ScrollView.LayoutParams(-1,-2));
        renderNoteList(list);
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){noteSearch=s.toString();renderNoteList(list);sc.scrollTo(0,0);}
            public void afterTextChanged(Editable e){}
        });
        search.setOnEditorActionListener((v,id,event)->{if(id==android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH){finishTyping();return true;}return false;});
    }
    private void renderNoteList(LinearLayout list){
        list.removeAllViews();java.util.List<NotesStore.Note> saved=notes.search(noteSearch);
        if(saved.isEmpty()){
            TextView empty=txt(noteSearch.trim().isEmpty()?"No hay notas guardadas. Pulsa + para crear una.":"Sin coincidencias.",13,0xFFB9C7D0,false);empty.setPadding(dp(8),dp(15),dp(8),dp(10));list.addView(empty);
        }
        for(NotesStore.Note note:saved){
            LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);card.setBackground(bg(0xFF303F4C,11));card.setPadding(dp(10),dp(7),dp(10),dp(7));
            LinearLayout top=row();top.setGravity(Gravity.CENTER_VERTICAL);card.addView(top);
            TextView title=txt(note.label(),15,0xFFFFD36B,true);title.setSingleLine(true);title.setEllipsize(android.text.TextUtils.TruncateAt.END);top.addView(title,new LinearLayout.LayoutParams(0,-2,1));
            if(note.active)top.addView(txt("● Flotante",11,0xFF90E0AA,true));else top.addView(txt("›",19,0xFFB9C7D0,false));
            if(NoteLogic.hasText(note.text)){TextView preview=txt(note.text,13,Color.WHITE,false);preview.setMaxLines(2);preview.setEllipsize(android.text.TextUtils.TruncateAt.END);card.addView(preview);}
            if(!note.date().isEmpty())card.addView(txt(note.date(),11,0xFFB9C7D0,false));
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,dp(3),0,dp(3));list.addView(card,p);
            card.setOnClickListener(v->{int i=notes.notes.indexOf(note);if(i<0)return;finishTyping();notes.index=i;notes.save();noteDetail=true;noteEditing=false;drawUtility();});
        }
    }
    private void confirmDeleteNote(NotesStore.Note note){
        try{
            AlertDialog dialog=new AlertDialog.Builder(new ContextThemeWrapper(this,android.R.style.Theme_Material_Dialog_Alert)).setTitle("Borrar nota").setMessage("¿Eliminar esta nota de FLAY?").setNegativeButton("Cancelar",null).setPositiveButton("Borrar",(a,b)->{
                int index=notes.notes.indexOf(note);if(index>=0){notes.index=index;notes.delete();noteEditing=false;noteDetail=false;drawUtility();}
            }).create();dialog.getWindow().setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY);dialog.show();
        }catch(RuntimeException e){toast("No se pudo abrir la confirmación");}
    }
    private void changeNoteFont(int delta){
        notes.font(delta);
        if(noteField!=null)noteField.setTextSize(notes.fontSize);
        if(noteView!=null)noteView.setTextSize(notes.fontSize);
    }
    private void drawSettings(){
        addWide(utilityPanel,"Organizar herramientas",()->{utility=13;drawUtility();});
        addWide(utilityPanel,"Configurar accesos directos",()->{utility=12;drawUtility();});
        TextView sizeLabel=txt("Tamaño del panel",14,0xFFFFD36B,true);utilityPanel.addView(sizeLabel);
        LinearLayout sizes=row();utilityPanel.addView(sizes);
        for(int i=0;i<3;i++){
            final int choice=i;Button b=smallButton(PanelLogic.displaySizeLabel(i),()->setDisplaySize(choice));
            b.setTextSize(12);b.setSelected(displaySize==i);b.setBackground(bg(displaySize==i?0xFF786336:0xFF344450,8));
            b.setTextColor(displaySize==i?0xFFF3D28D:Color.WHITE);
            LinearLayout.LayoutParams q=new LinearLayout.LayoutParams(0,dp(43),1);q.setMargins(dp(2),dp(3),dp(2),dp(5));sizes.addView(b,q);
        }
        noticeStatus=txt(WhatsAppNotifications.status(this),14,0xFF90E0AA,true);utilityPanel.addView(noticeStatus);
        addWide(utilityPanel,"Permisos",()->{
            try{startActivity(new Intent(this,MainActivity.class).putExtra(MainActivity.EXTRA_PERMISSIONS,true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP));}
            catch(Exception e){toast("Abre FLAY para revisar permisos");}
        });
        CheckBox preview=new CheckBox(this);preview.setText("Ver mensajes y responder");preview.setTextColor(Color.WHITE);
        preview.setButtonTintList(android.content.res.ColorStateList.valueOf(0xFF90E0AA));
        preview.setChecked(WhatsAppNotifications.previewEnabled(this));
        utilityPanel.addView(preview);
        utilityPanel.addView(txt("Muestra y responde avisos de WA/WB.",12,0xFFB9C7D0,false));
        preview.setOnCheckedChangeListener((v,on)->{
            prefs.edit().putBoolean(WhatsAppNotifications.PREVIEW,on).apply();reviewed.clear();
            WhatsAppNotifications.maintain(this,true);refreshNotices();refreshCompact();
        });
        addWide(utilityPanel,"Historial",()->{finishTyping();messageHistoryClear=false;utility=6;drawUtility();});
        addWide(utilityPanel,"Respuestas rápidas",()->{finishTyping();utility=4;drawUtility();});
        CheckBox keep=new CheckBox(this);keep.setText("Guardar historial local");keep.setTextColor(Color.WHITE);keep.setButtonTintList(android.content.res.ColorStateList.valueOf(0xFF90E0AA));keep.setChecked(archive.enabled());utilityPanel.addView(keep);
        utilityPanel.addView(txt("Guarda avisos y respuestas con FLAY activo y desbloqueado.",12,0xFFB9C7D0,false));
        keep.setOnCheckedChangeListener((v,on)->{prefs.edit().putBoolean(ChatArchive.ENABLED,on).apply();if(on)captureAvailable(WhatsAppNotifications.snapshot(this));});
        reconnectButton=smallButton("Reconectar",()->{WhatsAppNotifications.maintain(this,true);refreshNotices();});
        utilityPanel.addView(reconnectButton,new LinearLayout.LayoutParams(-1,dp(42)));
        reconnectButton.setVisibility(WhatsAppNotifications.permitted(this)&&(!WhatsAppNotifications.connected||WhatsAppNotifications.readError)?View.VISIBLE:View.GONE);
        TextView lbl=txt("ALARMAS DE BATERÍA",12,0xFFC5D1D8,true);lbl.setPadding(0,dp(10),0,0);utilityPanel.addView(lbl);
        LinearLayout line=row();utilityPanel.addView(line);
        for(int i=0;i<4;i++){
            final int id=i;CheckBox cb=new CheckBox(this);cb.setText(PanelLogic.THRESHOLDS[i]+"%");cb.setTextColor(Color.WHITE);cb.setTextSize(11);
            cb.setButtonTintList(android.content.res.ColorStateList.valueOf(0xFF90E0AA));cb.setChecked((batteryEnabled&(1<<i))!=0);
            cb.setOnCheckedChangeListener((v,on)->{
                if(on)batteryEnabled|=1<<id;else batteryEnabled&=~(1<<id);
                prefs.edit().putInt("batteryEnabled",batteryEnabled).apply();
                if(!on&&batteryAlert==PanelLogic.THRESHOLDS[id]){batteryAlert=0;persist();syncAlarms();}
            });
            line.addView(cb,new LinearLayout.LayoutParams(0,dp(43),1));
        }
    }

    private void constrainPosition() {
        if(fullWindow){lp.x=0;lp.y=0;return;}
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
        lp.x=Math.max(0,Math.min(lp.x,area.width()-lp.width));
        lp.y=Math.max(0,Math.min(lp.y,area.height()-Math.max(restorePositionOnLayout?0:panel.getHeight(),dp(compact?42:66))));
    }
    private LinearLayout timeCard(){
        LinearLayout section=new LinearLayout(this);section.setOrientation(LinearLayout.VERTICAL);
        section.setPadding(dp(8),dp(7),dp(8),dp(7));section.setBackground(bg(0xFF293946,12));return section;
    }
    private void addTimeCard(LinearLayout section){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(dp(3),dp(4),dp(3),dp(3));body.addView(section,p);
    }
    private void setTimeActive(int id,boolean value){
        showing[id]=value;prefs.edit().putBoolean("show"+id,value).apply();
    }
    private void makeChrono(int i) {
        final int id=i;
        LinearLayout section=timeCard();
        section.addView(timeTitleField(i),new LinearLayout.LayoutParams(-1,dp(36)));
        LinearLayout line=row();line.setGravity(Gravity.CENTER_VERTICAL);line.setPadding(0,dp(4),0,0);
        chronoText[i]=txt("00:00:00",27,0xFF8BC5FF,true);chronoText[i].setTypeface(Typeface.MONOSPACE,Typeface.BOLD);chronoText[i].setGravity(Gravity.CENTER_VERTICAL);
        chronoText[i].setSingleLine(true);chronoText[i].setAutoSizeTextTypeUniformWithConfiguration(13,27,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        line.addView(chronoText[i],new LinearLayout.LayoutParams(0,dp(43),1));
        playButton[i]=btn(running[i]?"Ⅱ":"▶");playButton[i].setContentDescription("Iniciar o pausar cronómetro");
        compactAction(line,playButton[i],40,40);
        Button reset=btn("↺");chronoReset[i]=reset;reset.setContentDescription("Reiniciar cronómetro");compactAction(line,reset,40,40);
        playButton[i].setOnClickListener(v->{
            if(running[id]){storedMs[id]+=SystemClock.elapsedRealtime()-startedAt[id];running[id]=false;setTimeActive(id,true);}
            else{startedAt[id]=SystemClock.elapsedRealtime();running[id]=true;setTimeActive(id,true);}
            playButton[id].setText(running[id]?"Ⅱ":"▶");persist();updateChrono(id);applyPanelMode();
        });
        reset.setOnClickListener(v->{storedMs[id]=0;startedAt[id]=SystemClock.elapsedRealtime();updateChrono(id);persist();});
        section.addView(line);
        Button finish=smallButton("Finalizar",()->finishChrono(id));finish.setTextColor(0xFFFFC6C6);finish.setBackground(bg(0xFF54343B,8));
        section.addView(finish,new LinearLayout.LayoutParams(-1,dp(33)));
        sections[i]=section;section.setVisibility(View.GONE);addTimeCard(section);
    }
    private void finishChrono(int id){
        finishTyping();running[id]=false;storedMs[id]=0;startedAt[id]=SystemClock.elapsedRealtime();setTimeActive(id,false);persist();updateChrono(id);playButton[id].setText("▶");
        if(quickTimeIndex==id)minimizeQuick();else applyPanelMode();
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
            TextView count=txt(i==0?"WA":"WB",14,i==0?0xFF90E0AA:0xFF79C8FF,true);
            count.setPadding(dp(4),0,dp(4),0);
            cell.addView(count);
            cell.setOnClickListener(v->{
                for(WhatsAppNotifications.Conversation c:WhatsAppNotifications.snapshot(this)){
                    if(pkg.equals(c.pkg)&&!noticeClosed(c)){openShortcut("m:"+c.id);return;}
                }
                launchPackage(pkg);
            });
            noticeCells[i]=cell; noticeCounts[i]=count;
            noticeRow.addView(cell,new LinearLayout.LayoutParams(0,dp(32),1));
        }
        noticeRow.setVisibility(View.GONE); panel.addView(noticeRow);
    }
    private void refreshNotices() {
        if(noticeRow==null) return;
        boolean test=false;
        int[] counts={test?Math.max(1,WhatsAppNotifications.waCount):WhatsAppNotifications.waCount,test?Math.max(1,WhatsAppNotifications.wbCount):WhatsAppNotifications.wbCount};
        java.util.List<WhatsAppNotifications.Conversation> activeNotices=WhatsAppNotifications.snapshot(this);
        for(int i=0;i<2;i++){int known=0,visible=0;for(WhatsAppNotifications.Conversation c:activeNotices)if(noticePackages[i].equals(c.pkg)){known++;if(!noticeClosed(c))visible++;}
            if(known>0&&!test)counts[i]=visible;
        }
        boolean pending=counts[0]+counts[1]>0;
        noticeRow.setVisibility(test && pending && !compact&&!fullWindow?View.VISIBLE:View.GONE);
        if(noticeStatus!=null) setTextIfChanged(noticeStatus,WhatsAppNotifications.status(this)+"\nWA: "+WhatsAppNotifications.waCount+" · WB: "+WhatsAppNotifications.wbCount);
        if(reconnectButton!=null){int visibility=WhatsAppNotifications.permitted(this)&&(!WhatsAppNotifications.connected||WhatsAppNotifications.readError)?View.VISIBLE:View.GONE;if(reconnectButton.getVisibility()!=visibility)reconnectButton.setVisibility(visibility);}
        if(drag!=null) {
            boolean pulse=test;
            if(pulse)drag.setColorFilter(0xFF90E0AA);else drag.clearColorFilter();
            drag.setAlpha(pulse && (SystemClock.elapsedRealtime()/900)%2!=0?0.42f:1f);
        }
        float alpha=(SystemClock.elapsedRealtime()/900)%2==0?1f:0.48f;
        for(int i=0;i<2;i++) {
            noticeCells[i].setVisibility(counts[i]>0?View.VISIBLE:View.GONE);
            if(counts[i]>0) {
                String label=(i==0?"WA ":"WB ")+counts[i];
                if(counts[i]==1&&!test)for(WhatsAppNotifications.Conversation c:activeNotices)if(noticePackages[i].equals(c.pkg)&&!noticeClosed(c)){PinStore.Pin p=pins.forConversation(c);if(p!=null)label=favoriteLabel(p);break;}
                setTextIfChanged(noticeCounts[i],label);
                boolean unreviewed=false,known=false;
                for(WhatsAppNotifications.Conversation c:WhatsAppNotifications.snapshot(this))if(noticePackages[i].equals(c.pkg)){
                    known=true;if(!noticeClosed(c)&&!c.messageRevision.equals(reviewed.get(c.id)))unreviewed=true;
                }
                noticeCells[i].setAlpha(!known||unreviewed||test?alpha:1f);
                noticeCells[i].setContentDescription((i==0?"WhatsApp ":"WhatsApp Business ")+counts[i]+" notificaciones pendientes");
            }
        }
    }
    private void makeAlarmPanel() {
        alertPanel=new LinearLayout(this); alertPanel.setOrientation(LinearLayout.VERTICAL);
        alertPanel.setPadding(dp(4),dp(4),dp(4),dp(4));
        alertPanel.setBackground(bg(0xFF54343B,10));
        alertText=txt("",13,0xFFFFC6C6,true);alertText.setGravity(Gravity.CENTER);alertText.setOnClickListener(v->{if(timerAlert[0]||timerAlert[1])openUtility(8);});
        alertPanel.addView(alertText,new LinearLayout.LayoutParams(-1,-2));
        alarmSilence=btn("Silenciar sonido"); alarmSilence.setTextSize(15); alarmSilence.setBackground(bg(0xFFB72B35,8));
        alertPanel.addView(alarmSilence,new LinearLayout.LayoutParams(-1,dp(42)));
        alarmSilence.setOnClickListener(v->stopAlarms());
        alertPanel.setVisibility(View.GONE); panel.addView(alertPanel);
    }
    private void makeTimer(int i) {
        final int id=i;
        LinearLayout section=timeCard();
        LinearLayout titleRow=row(); titleRow.setGravity(Gravity.CENTER_VERTICAL);
        titleRow.addView(timeTitleField(i+2),new LinearLayout.LayoutParams(0,dp(36),1));
        Button configure=btn("⚙"); configure.setTextSize(17);
        configure.setContentDescription("Configurar temporizador "+(i+1));
        compactAction(titleRow,configure,38,34);
        section.addView(titleRow);
        LinearLayout line=row(); line.setGravity(Gravity.CENTER_VERTICAL);
        timerText[i]=txt("00:00:00",27,0xFFFFD36B,true);timerText[i].setTypeface(Typeface.MONOSPACE,Typeface.BOLD);timerText[i].setGravity(Gravity.CENTER_VERTICAL);
        timerText[i].setSingleLine(true); timerText[i].setAutoSizeTextTypeUniformWithConfiguration(13,27,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        line.addView(timerText[i],new LinearLayout.LayoutParams(0,dp(43),1));
        timerText[i].setOnClickListener(v->openEditor(id));
        configure.setOnClickListener(v->openEditor(id));
        timerPlay[i]=btn(timerRunning[i]?"Ⅱ":"▶");
        timerPlay[i].setContentDescription("Iniciar o pausar temporizador");compactAction(line,timerPlay[i],40,40);
        Button reset=btn("↺");timerReset[i]=reset;reset.setContentDescription("Reiniciar temporizador");compactAction(line,reset,40,40);
        timerPlay[i].setOnClickListener(v->{
            refreshTimers();
            if(timerAlert[id])return;
            if(timerRunning[id]) {
                remaining[id]=PanelLogic.signedRemaining(deadline[id],SystemClock.elapsedRealtime());
                if(remaining[id]<=0){refreshTimers();return;}
                timerRunning[id]=false;setTimeActive(id+2,true);
            } else {
                if(remaining[id]<=0) remaining[id]=presets[id];
                if(remaining[id]<=0) {openEditor(id);return;}
                timerAlert[id]=false;timerSoundUntil[id]=0;deadline[id]=SystemClock.elapsedRealtime()+remaining[id];timerRunning[id]=true;setTimeActive(id+2,true);
            }
            persist(); refreshTimers(); syncAlarms(); handler.removeCallbacks(tick); handler.post(tick);
        });
        reset.setOnClickListener(v->{
            timerRunning[id]=false;remaining[id]=presets[id];timerAlert[id]=false;timerSoundUntil[id]=0;persist();refreshTimers();syncAlarms();handler.removeCallbacks(tick);handler.post(tick);
        });
        section.addView(line);
        Button finish=smallButton("Finalizar",()->finishTimer(id));finish.setTextColor(0xFFFFC6C6);finish.setBackground(bg(0xFF54343B,8));
        section.addView(finish,new LinearLayout.LayoutParams(-1,dp(35)));
        makeEditor(i,section);
        sections[i+2]=section;section.setVisibility(View.GONE);addTimeCard(section);
    }
    private void makeEditor(int i,LinearLayout section) {
        LinearLayout editor=new LinearLayout(this);editor.setOrientation(LinearLayout.VERTICAL);
        editor.setVisibility(View.GONE);editors[i]=editor;section.addView(editor);
    }
    private LinearLayout timerSelector(int initial,java.util.function.IntConsumer accept,Runnable cancel){
        LinearLayout editor=new LinearLayout(this);editor.setOrientation(LinearLayout.VERTICAL);
        editor.setPadding(dp(3),dp(5),dp(3),dp(5));editor.setBackground(bg(0xFF293946,10));
        final int[] minutes={PanelLogic.adjustMinutes(initial,0)};
        final int[] options={15,30,45};
        final Button[] choices=new Button[3];
        LinearLayout presetsRow=row();
        for(int j=0;j<options.length;j++){
            final int m=options[j];
            Button choice=smallButton(m+" min",()->{});choice.setTextSize(16);
            LinearLayout.LayoutParams q=new LinearLayout.LayoutParams(0,dp(44),1);q.setMargins(dp(2),dp(2),dp(2),dp(2));
            presetsRow.addView(choice,q);choices[j]=choice;
        }
        editor.addView(presetsRow);
        LinearLayout line=row();line.setGravity(Gravity.CENTER_VERTICAL);
        Button minus=btn("−");minus.setTextSize(26);minus.setContentDescription("Restar 5 minutos");
        compactAction(line,minus,49,48);
        TextView value=txt("",29,Color.WHITE,true);value.setGravity(Gravity.CENTER);value.setTypeface(Typeface.MONOSPACE,Typeface.BOLD);
        value.setSingleLine(true);value.setAutoSizeTextTypeUniformWithConfiguration(17,29,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        line.addView(value,new LinearLayout.LayoutParams(0,dp(53),1));
        Button plus=btn("+");plus.setTextSize(26);plus.setContentDescription("Sumar 5 minutos");
        compactAction(line,plus,49,48);editor.addView(line);
        Runnable paint=()->{
            value.setText(PanelLogic.formatMiniDuration(minutes[0]*60L));value.setContentDescription(minutes[0]+" minutos");
            for(int j=0;j<options.length;j++){
                boolean selected=minutes[0]==options[j];choices[j].setSelected(selected);
                choices[j].setBackground(bg(selected?0xFF786336:0xFF344450,8));
                choices[j].setTextColor(selected?0xFFF3D28D:Color.WHITE);
            }
            minus.setEnabled(minutes[0]>1);plus.setEnabled(minutes[0]<PanelLogic.MAX_TIMER_MINUTES);
        };
        for(int j=0;j<options.length;j++){final int m=options[j];choices[j].setOnClickListener(v->{minutes[0]=m;paint.run();});}
        minus.setOnClickListener(v->{minutes[0]=PanelLogic.adjustMinutes(minutes[0],-5);paint.run();});
        plus.setOnClickListener(v->{minutes[0]=PanelLogic.adjustMinutes(minutes[0],5);paint.run();});
        Button save=smallButton("Aceptar",()->accept.accept(minutes[0]));save.setTextSize(16);save.setBackground(bg(0xFF2F614F,8));
        LinearLayout.LayoutParams action=new LinearLayout.LayoutParams(-1,dp(46));action.setMargins(dp(2),dp(5),dp(2),dp(2));editor.addView(save,action);
        if(cancel!=null){Button back=smallButton("Cancelar",cancel);editor.addView(back,new LinearLayout.LayoutParams(-1,dp(34)));}
        paint.run();return editor;
    }
    private void openEditor(int i) {
        refreshTimers();
        if(timerAlert[i]){toast("Finaliza el temporizador antes de cambiar el tiempo");return;}
        if(timerRunning[i]){toast("Pausa el temporizador antes de cambiar el tiempo");return;}
        if(editing>=0)closeEditor();
        finishTyping();if(!compact&&!quickNoteOpen){utility=8;menuOpen=false;drawUtility();}
        editing=i;
        int initial=presets[i]>0?PanelLogic.adjustMinutes((int)((presets[i]+59999)/60000),0):15;
        LinearLayout editor=editors[i];editor.removeAllViews();
        editor.addView(timerSelector(initial,minutes->{
            if(editing!=i||timerRunning[i]||timerAlert[i])return;
            closeEditor();startTimer(i,minutes);applyPanelMode();handler.removeCallbacks(tick);handler.post(tick);
        },this::closeEditor));
        editor.setVisibility(View.VISIBLE);
        editor.post(()->editor.requestRectangleOnScreen(new Rect(0,0,editor.getWidth(),editor.getHeight()),false));
    }
    private void closeEditor() {
        if(editing>=0){editors[editing].setVisibility(View.GONE);editors[editing].removeAllViews();}
        editing=-1;
    }
    private void finishTimer(int id){
        finishTyping();if(editing==id)closeEditor();
        timerRunning[id]=false;timerAlert[id]=false;timerSoundUntil[id]=0;
        remaining[id]=presets[id];deadline[id]=0;setTimeActive(id+2,false);
        persist();refreshTimers();syncAlarms();
        if(quickTimeIndex==id+2)minimizeQuick();else applyPanelMode();
        handler.removeCallbacks(tick);handler.post(tick);
    }
    private void refreshTimers() {
        boolean changed=false;long now=SystemClock.elapsedRealtime();
        for(int i=0;i<2;i++) {
            if(timerRunning[i]) {
                remaining[i]=PanelLogic.signedRemaining(deadline[i],now);
                if(PanelLogic.timerExpired(timerRunning[i],timerAlert[i],remaining[i])){
                    timerAlert[i]=true;timerSoundUntil[i]=PanelLogic.soundEnd(now);changed=true;
                }
            }
            if(timerText[i]!=null) {
                setTextIfChanged(timerText[i],PanelLogic.timerDisplay(remaining[i],timerAlert[i],false));
                setTextIfChanged(timerPlay[i],timerRunning[i]?"Ⅱ":"▶");
                timerPlay[i].setVisibility(timerAlert[i]?View.GONE:View.VISIBLE);
                timerReset[i].setVisibility(timerAlert[i]?View.GONE:View.VISIBLE);
                timerText[i].setTextColor(timerAlert[i]?0xFFFF8A80:0xFFFFD36B);
            }
        }
        if(changed){persist();syncAlarms();if(lp!=null)applyPanelMode();}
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
            e.putLong("timerRemaining"+i,timerRunning[i]?PanelLogic.signedRemaining(deadline[i],SystemClock.elapsedRealtime()):remaining[i]);
            e.putLong("timerDeadline"+i,deadline[i]); e.putBoolean("timerRunning"+i,timerRunning[i]);
            e.putBoolean("timerAlert"+i,timerAlert[i]);e.putLong("timerSoundUntil"+i,timerSoundUntil[i]);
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
    @Override public void onConfigurationChanged(android.content.res.Configuration config){
        super.onConfigurationChanged(config);if(lp!=null&&!closeRequested)applyPanelMode();
    }
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        String action=intent==null?null:intent.getAction();
        if(ACTION_CLOSE.equals(action)) {closePanel(false);return START_NOT_STICKY;}
        if(ACTION_STOP_ALARM.equals(action)) stopAlarms();
        return START_STICKY;
    }
    @Override public void onDestroy(){
        active=false;if(activeInstance==this)activeInstance=null;WhatsAppNotifications.maintain(this,false); handler.removeCallbacks(tick);handler.removeCallbacks(alarmAudioStop);if(gestures!=null)gestures.cancel(); if(torch!=null)torch.close(); silenceAlarm(); releaseWakeLock();
        if(batteryReceiverRegistered) unregisterReceiver(batteryReceiver);
        if(prefs!=null) persist();
        if(wm!=null && panel!=null){try{wm.removeView(panel);}catch(Exception ignored){}}
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent){return null;}
}
