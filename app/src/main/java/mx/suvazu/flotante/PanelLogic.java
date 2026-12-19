package mx.suvazu.flotante;

import java.util.Locale;

/** Small deterministic helpers independent of Android. */
public final class PanelLogic {
    public static final int[] THRESHOLDS = {30,20,10,5};
    private PanelLogic() {}
    public static String formatDuration(long seconds) {
        seconds=Math.max(0,seconds);
        return String.format(Locale.US,"%02d:%02d:%02d",seconds/3600,(seconds/60)%60,seconds%60);
    }
    public static String formatDigits(String digits) {
        String s=String.format(Locale.US,"%06d",digits.isEmpty()?0:Integer.parseInt(digits));
        return s.substring(0,2)+":"+s.substring(2,4)+":"+s.substring(4,6);
    }
    public static long parseDigits(String digits) {
        if (digits.length()>6 || !digits.matches("[0-9]*")) return -1;
        int n=digits.isEmpty()?0:Integer.parseInt(digits);
        int h=n/10000, m=n/100%100, s=n%100;
        if(m>=60 || s>=60) return -1;
        return (h*3600L+m*60L+s)*1000L;
    }
    public static int rearmBattery(int mask,int percent) {
        for(int i=0;i<THRESHOLDS.length;i++) if(percent>THRESHOLDS[i]) mask &= ~(1<<i);
        return mask;
    }
    public static int crossedBattery(int mask,int percent) {
        int trigger=0;
        for(int i=0;i<THRESHOLDS.length;i++) if(percent<=THRESHOLDS[i] && (mask&(1<<i))==0) trigger=THRESHOLDS[i];
        return trigger;
    }
    public static int markBattery(int mask,int percent) {
        for(int i=0;i<THRESHOLDS.length;i++) if(percent<=THRESHOLDS[i]) mask |= 1<<i;
        return mask;
    }
}
