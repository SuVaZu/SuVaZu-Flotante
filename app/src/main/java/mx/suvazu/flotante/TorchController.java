package mx.suvazu.flotante;

import android.content.Context;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.os.Handler;

final class TorchController {
    private final CameraManager manager;
    private String id;
    private boolean on,owned,available;
    private final Runnable changed;
    private final CameraManager.TorchCallback callback=new CameraManager.TorchCallback() {
        @Override public void onTorchModeChanged(String cameraId,boolean enabled) {
            if(cameraId.equals(id)) { on=enabled; available=true; if(!enabled) owned=false; changed.run(); }
        }
        @Override public void onTorchModeUnavailable(String cameraId) {
            if(cameraId.equals(id)) { on=false; owned=false; available=false; changed.run(); }
        }
    };
    TorchController(Context c,Handler handler,Runnable changed) {
        this.changed=changed; manager=c.getSystemService(CameraManager.class);
        if(manager==null) return;
        try {
            for(String camera:manager.getCameraIdList()) {
                CameraCharacteristics a=manager.getCameraCharacteristics(camera);
                if(Boolean.TRUE.equals(a.get(CameraCharacteristics.FLASH_INFO_AVAILABLE))) {
                    id=camera;
                    if(Integer.valueOf(CameraCharacteristics.LENS_FACING_BACK).equals(a.get(CameraCharacteristics.LENS_FACING))) break;
                }
            }
            if(id!=null) { available=true; manager.registerTorchCallback(callback,handler); }
        } catch(Exception ignored) {}
    }
    boolean isOn(){return on;}
    boolean hasFlash(){return id!=null;}
    void toggle() throws Exception {setOn(!on);}
    void turnOff() throws Exception {setOn(false);}
    private void setOn(boolean next) throws Exception {
        if(id==null) throw new IllegalStateException("Este dispositivo no dispone de flash");
        if(!available) throw new IllegalStateException("La lámpara está ocupada");
        if(on==next)return;
        manager.setTorchMode(id,next);on=next;owned=next;changed.run();
    }
    void close() {
        if(manager==null || id==null) return;
        try { if(owned) manager.setTorchMode(id,false); } catch(Exception ignored) {}
        try { manager.unregisterTorchCallback(callback); } catch(Exception ignored) {}
    }
}
