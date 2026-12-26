package mx.suvazu.flotante;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.hardware.display.*;
import android.media.*;
import android.media.projection.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.util.DisplayMetrics;
import android.view.WindowManager;
import android.widget.Toast;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.text.SimpleDateFormat;
import java.util.*;
/** One-shot projection: no recording, network, or background capture. */
public final class CaptureService extends Service {
    private final Handler handler=new Handler(Looper.getMainLooper());
    private MediaProjection projection;private VirtualDisplay display;private ImageReader reader;
    private boolean finished;private int width,height;private long timeout;
    @Override public IBinder onBind(Intent i){return null;}
    @Override public int onStartCommand(Intent i,int flags,int id){
        if(projection!=null)return START_NOT_STICKY;
        OverlayService.beginManagement(this);
        try{
            NotificationManager nm=getSystemService(NotificationManager.class);nm.createNotificationChannel(new NotificationChannel("flay_capture","Captura de pantalla",NotificationManager.IMPORTANCE_LOW));
            Notification n=new Notification.Builder(this,"flay_capture").setSmallIcon(android.R.drawable.ic_menu_camera).setContentTitle("FLAY · Capturando pantalla").setOngoing(true).build();
            if(Build.VERSION.SDK_INT>=29)startForeground(1702,n,android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);else startForeground(1702,n);
            if(i==null)throw new IllegalArgumentException();Intent consent=Build.VERSION.SDK_INT>=33?i.getParcelableExtra("consent",Intent.class):(Intent)i.getParcelableExtra("consent");if(consent==null)throw new IllegalArgumentException();
            projection=getSystemService(MediaProjectionManager.class).getMediaProjection(i.getIntExtra("result",0),consent);
            if(projection==null)throw new IllegalStateException();
            projection.registerCallback(new MediaProjection.Callback(){@Override public void onStop(){done(null,"Captura cancelada");}},handler);
            handler.postDelayed(this::beginCapture,650);
        }catch(RuntimeException e){done(null,"No se pudo iniciar la captura");}
        return START_NOT_STICKY;
    }
    private void beginCapture(){
        if(finished)return;
        try{
            WindowManager wm=getSystemService(WindowManager.class);DisplayMetrics dm=new DisplayMetrics();wm.getDefaultDisplay().getRealMetrics(dm);
            width=dm.widthPixels;height=dm.heightPixels;if(width<=0||height<=0)throw new IllegalStateException();
            reader=ImageReader.newInstance(width,height,PixelFormat.RGBA_8888,3);
            display=projection.createVirtualDisplay("FLAY screenshot",width,height,dm.densityDpi,DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,reader.getSurface(),null,handler);
            timeout=SystemClock.elapsedRealtime()+5500;handler.postDelayed(this::readFrame,750);
        }catch(RuntimeException e){done(null,"No se pudo capturar esta pantalla");}
    }
    private void readFrame(){
        if(finished)return;
        try(Image image=reader.acquireLatestImage()){
            if(image==null){if(SystemClock.elapsedRealtime()<timeout)handler.postDelayed(this::readFrame,200);else done(null,"No se obtuvo una imagen");return;}
            Image.Plane plane=image.getPlanes()[0];ByteBuffer buffer=plane.getBuffer();int stride=plane.getRowStride(),limit=buffer.limit();
            ByteBuffer packed=ByteBuffer.allocateDirect(width*height*4);
            for(int y=0;y<height;y++){buffer.limit(limit);buffer.position(y*stride);buffer.limit(y*stride+width*4);packed.put(buffer);}
            packed.flip();Bitmap bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);bitmap.copyPixelsFromBuffer(packed);
            Uri uri=save(bitmap);bitmap.recycle();done(uri,uri==null?"No se pudo guardar":"Captura guardada");
        }catch(Exception e){done(null,"No se pudo guardar la captura");}
    }
    private Uri save(Bitmap bitmap)throws Exception{
        ContentValues v=new ContentValues();v.put(MediaStore.Images.Media.DISPLAY_NAME,"FLAY_"+new SimpleDateFormat("yyyyMMdd_HHmmss_SSS",Locale.US).format(new Date())+".png");v.put(MediaStore.Images.Media.MIME_TYPE,"image/png");
        if(Build.VERSION.SDK_INT>=29){v.put(MediaStore.Images.Media.RELATIVE_PATH,"Pictures/FLAY");v.put(MediaStore.Images.Media.IS_PENDING,1);}
        Uri uri=getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,v);if(uri==null)return null;
        try(OutputStream out=getContentResolver().openOutputStream(uri)){if(out==null||!bitmap.compress(Bitmap.CompressFormat.PNG,100,out))throw new java.io.IOException("No image");}
        catch(Exception ex){getContentResolver().delete(uri,null,null);throw ex;}
        if(Build.VERSION.SDK_INT>=29){ContentValues ready=new ContentValues();ready.put(MediaStore.Images.Media.IS_PENDING,0);getContentResolver().update(uri,ready,null,null);}
        return uri;
    }
    private void done(Uri uri,String message){
        if(finished)return;finished=true;handler.removeCallbacksAndMessages(null);
        if(display!=null){display.release();display=null;}if(reader!=null){reader.close();reader=null;}if(projection!=null){MediaProjection p=projection;projection=null;try{p.stop();}catch(RuntimeException ignored){}}
        OverlayService.endManagement(this);if(uri!=null)OverlayService.captureCompleted(uri);
        Toast.makeText(this,message,Toast.LENGTH_SHORT).show();stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();
    }
    @Override public void onDestroy(){if(!finished)done(null,"Captura cancelada");super.onDestroy();}
}
