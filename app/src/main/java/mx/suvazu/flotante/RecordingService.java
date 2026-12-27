package mx.suvazu.flotante;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.hardware.display.*;
import android.media.*;
import android.media.projection.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.util.DisplayMetrics;
import android.view.WindowManager;
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.*;

/** Explicitly authorized, local screen recording. The notification always offers Stop. */
public final class RecordingService extends Service {
    private static final String CHANNEL="flay_recording";
    private static final String TOGGLE="mx.suvazu.flotante.RECORD_TOGGLE",STOP="mx.suvazu.flotante.RECORD_STOP";
    private static RecordingService instance;
    private static boolean starting,recording,paused;
    private static long elapsed,startedAt;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private MediaProjection projection;
    private VirtualDisplay display;
    private MediaRecorder recorder;
    private ParcelFileDescriptor output;
    private Uri uri;
    private boolean finished,mic;
    static boolean busy(){return starting||recording;}
    static boolean isRecording(){return recording;}
    static boolean isPaused(){return paused;}
    static long duration(){return elapsed+(recording&&!paused?SystemClock.elapsedRealtime()-startedAt:0);}
    static String time(){long sec=duration()/1000;return sec>=3600?String.format(Locale.ROOT,"%d:%02d:%02d",sec/3600,sec/60%60,sec%60):String.format(Locale.ROOT,"%02d:%02d",sec/60,sec%60);}
    static void toggle(){if(instance!=null)instance.togglePause();}
    static void finishRecording(){if(instance!=null)instance.finish(true,"");}
    @Override public IBinder onBind(Intent i){return null;}
    @Override public void onCreate(){super.onCreate();instance=this;}
    @Override public int onStartCommand(Intent i,int flags,int id){
        String action=i==null?null:i.getAction();
        if(STOP.equals(action)){finish(true,"");return START_NOT_STICKY;}
        if(TOGGLE.equals(action)){togglePause();return START_NOT_STICKY;}
        if(busy())return START_NOT_STICKY;
        starting=true;paused=false;elapsed=0;
        OverlayService.beginManagement(this);
        try {
            mic=i!=null&&i.getBooleanExtra("mic",false);
            NotificationManager nm=getSystemService(NotificationManager.class);
            nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Grabación de pantalla",NotificationManager.IMPORTANCE_LOW));
            Notification n=notification();
            if(Build.VERSION.SDK_INT>=29)startForeground(1801,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION|(mic&&Build.VERSION.SDK_INT>=30?ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE:0));
            else startForeground(1801,n);
            if(i==null)throw new IllegalArgumentException();
            Intent consent=Build.VERSION.SDK_INT>=33?i.getParcelableExtra("consent",Intent.class):(Intent)i.getParcelableExtra("consent");
            if(consent==null)throw new IllegalArgumentException();
            projection=getSystemService(MediaProjectionManager.class).getMediaProjection(i.getIntExtra("result",0),consent);
            if(projection==null)throw new IllegalStateException();
            projection.registerCallback(new MediaProjection.Callback(){@Override public void onStop(){finish(true,"Grabación detenida por Android");}},handler);
            handler.postDelayed(this::begin,650);
        }catch(Exception e){finish(false,"No se pudo iniciar la grabación");}
        return START_NOT_STICKY;
    }
    private PendingIntent command(String action,int id){
        return PendingIntent.getService(this,id,new Intent(this,RecordingService.class).setAction(action),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }
    private Notification notification(){
        Notification.Builder b=new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle(paused?"FLAY · Grabación pausada":recording?"FLAY · Grabando pantalla":"FLAY · Preparando grabación")
            .setContentText(recording?"Duración "+time():"Espera un momento").setOngoing(true).setOnlyAlertOnce(true)
            .addAction(new Notification.Action.Builder(null,"Finalizar",command(STOP,1802)).build());
        if(recording)b.addAction(new Notification.Action.Builder(null,paused?"Continuar":"Pausar",command(TOGGLE,1803)).build());
        if(recording&&!paused)b.setUsesChronometer(true).setWhen(System.currentTimeMillis()-duration());
        return b.build();
    }
    private void refreshNotification(){try{getSystemService(NotificationManager.class).notify(1801,notification());}catch(RuntimeException ignored){}}
    private void begin(){
        if(finished)return;
        try{
            WindowManager wm=getSystemService(WindowManager.class);DisplayMetrics dm=new DisplayMetrics();wm.getDefaultDisplay().getRealMetrics(dm);
            float scale=Math.min(1f,1920f/Math.max(dm.widthPixels,dm.heightPixels));
            int width=Math.max(2,((int)(dm.widthPixels*scale)/2)*2),height=Math.max(2,((int)(dm.heightPixels*scale)/2)*2);
            ContentValues v=new ContentValues();v.put(MediaStore.Video.Media.DISPLAY_NAME,"FLAY_"+new SimpleDateFormat("yyyyMMdd_HHmmss_SSS",Locale.US).format(new Date())+".mp4");v.put(MediaStore.Video.Media.MIME_TYPE,"video/mp4");
            if(Build.VERSION.SDK_INT>=29){v.put(MediaStore.Video.Media.RELATIVE_PATH,"Movies/FLAY");v.put(MediaStore.Video.Media.IS_PENDING,1);}
            uri=getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI,v);if(uri==null)throw new IllegalStateException();
            output=getContentResolver().openFileDescriptor(uri,"w");if(output==null)throw new IllegalStateException();
            recorder=Build.VERSION.SDK_INT>=31?new MediaRecorder(this):new MediaRecorder();
            if(mic)recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            recorder.setVideoSource(MediaRecorder.VideoSource.SURFACE);recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            recorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264);recorder.setVideoSize(width,height);recorder.setVideoFrameRate(30);
            recorder.setVideoEncodingBitRate(Math.max(2000000,Math.min(10000000,width*height*4)));
            if(mic){recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);recorder.setAudioEncodingBitRate(128000);recorder.setAudioSamplingRate(44100);}
            recorder.setOutputFile(output.getFileDescriptor());recorder.setOnErrorListener((r,what,extra)->finish(false,"Error de grabación"));
            recorder.setOnInfoListener((r,what,extra)->{if(what==MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED||what==MediaRecorder.MEDIA_RECORDER_INFO_MAX_FILESIZE_REACHED)finish(true,"Límite de grabación alcanzado");});
            recorder.prepare();
            display=projection.createVirtualDisplay("FLAY video",width,height,dm.densityDpi,DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,recorder.getSurface(),null,handler);
            recorder.start();starting=false;recording=true;startedAt=SystemClock.elapsedRealtime();refreshNotification();
            OverlayService.endManagement(this);OverlayService.recordingChanged();
        }catch(Exception e){finish(false,"No se pudo iniciar el video");}
    }
    private void togglePause(){
        if(!recording||finished)return;
        try{
            if(paused){recorder.resume();startedAt=SystemClock.elapsedRealtime();paused=false;}
            else{recorder.pause();elapsed+=SystemClock.elapsedRealtime()-startedAt;paused=true;}
            refreshNotification();OverlayService.recordingChanged();
        }catch(RuntimeException e){Toast.makeText(this,"No se pudo cambiar la pausa",Toast.LENGTH_SHORT).show();}
    }
    private void finish(boolean save,String message){
        if(finished)return;finished=true;handler.removeCallbacksAndMessages(null);
        boolean valid=false;
        if(recording&&recorder!=null){try{recorder.stop();valid=save;}catch(RuntimeException ignored){}}
        starting=false;recording=false;paused=false;elapsed=0;
        if(display!=null){try{display.release();}catch(RuntimeException ignored){}display=null;}
        if(recorder!=null){try{recorder.release();}catch(RuntimeException ignored){}recorder=null;}
        if(projection!=null){MediaProjection p=projection;projection=null;try{p.stop();}catch(RuntimeException ignored){}}
        if(output!=null){try{output.close();}catch(Exception ignored){}output=null;}
        Uri saved=null;
        if(uri!=null){try{if(valid){if(Build.VERSION.SDK_INT>=29){ContentValues done=new ContentValues();done.put(MediaStore.Video.Media.IS_PENDING,0);getContentResolver().update(uri,done,null,null);}saved=uri;}else getContentResolver().delete(uri,null,null);}catch(Exception ignored){}}
        OverlayService.endManagement(this);OverlayService.recordingChanged();
        if(saved!=null)OverlayService.videoCompleted(saved);
        Toast.makeText(this,saved!=null?(message.isEmpty()?"Video guardado":message+" · video guardado"):(message.isEmpty()?"Grabación cancelada o demasiado corta":message),Toast.LENGTH_SHORT).show();
        stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();
    }
    @Override public void onDestroy(){if(!finished)finish(true,"Grabación finalizada");if(instance==this)instance=null;super.onDestroy();}
}
