package mx.suvazu.flotante;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.media.projection.*;
import android.os.*;
import android.widget.Toast;
/** System permission is requested for each user-initiated screenshot. */
public final class CaptureActivity extends Activity {
    private boolean handedOff,video,mic;
    @Override protected void onCreate(Bundle saved){
        super.onCreate(saved);OverlayService.beginManagement(this);
        if(saved!=null){finish();return;}
        video=getIntent().getBooleanExtra("video",false);mic=video&&getIntent().getBooleanExtra("mic",false);
        if(RecordingService.busy()){Toast.makeText(this,"Finaliza la grabación primero",Toast.LENGTH_SHORT).show();finish();return;}
        if(Build.VERSION.SDK_INT<29&&checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)!=PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE},40);return;
        }
        checkMicrophone();
    }
    private void checkMicrophone(){if(mic&&checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},42);return;}requestCapture();}
    private void requestCapture(){
        try{MediaProjectionManager m=getSystemService(MediaProjectionManager.class);
            Intent i=Build.VERSION.SDK_INT>=34?m.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay()):m.createScreenCaptureIntent();
            startActivityForResult(i,41);
        }catch(RuntimeException e){Toast.makeText(this,"No se pudo solicitar la captura",Toast.LENGTH_SHORT).show();finish();}
    }
    @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(r==40){if(g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED)checkMicrophone();else finish();}else if(r==42){if(g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED)requestCapture();else{Toast.makeText(this,"Permiso de micrófono no concedido",Toast.LENGTH_SHORT).show();finish();}}}
    @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(req!=41)return;
        if(result==RESULT_OK&&data!=null)try{startForegroundService(new Intent(this,video?RecordingService.class:CaptureService.class).putExtra("result",result).putExtra("consent",data).putExtra("mic",mic));handedOff=true;}catch(RuntimeException e){Toast.makeText(this,"No se pudo iniciar la captura",Toast.LENGTH_SHORT).show();}
        finish();
    }
    @Override protected void onDestroy(){if(!handedOff)OverlayService.endManagement(this);super.onDestroy();}
}
