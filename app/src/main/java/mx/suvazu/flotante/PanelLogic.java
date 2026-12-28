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
    public static String formatMiniDuration(long seconds){
        seconds=Math.max(0,seconds);
        return seconds>=3600?formatDuration(seconds):String.format(Locale.US,"%02d:%02d",seconds/60,seconds%60);
    }
    public static long signedRemaining(long deadline,long now){return deadline-now;}
    public static boolean timerExpired(boolean running,boolean alreadyAlerted,long remaining){
        return running&&!alreadyAlerted&&remaining<=0;
    }
    public static long soundEnd(long now){return now+5000;}
    public static boolean soundActive(long until,long now){return until>now;}
    public static String timerDisplay(long remaining,boolean overdue,boolean mini){
        // Countdown rounds up, elapsed delay rounds down. At the boundary +00:00 is already overdue.
        long seconds=overdue?Math.max(0,-remaining)/1000:Math.max(0,remaining+999)/1000;
        return (overdue?"+":"")+(mini?formatMiniDuration(seconds):formatDuration(seconds));
    }
    public static String shortTitle(String value,String fallback){
        String s=value==null?"":value.trim();
        if(s.isEmpty())return fallback;
        int count=s.codePointCount(0,s.length());
        return count>12?s.substring(0,s.offsetByCodePoints(0,12))+"…":s;
    }
    public static boolean isDoubleTap(long previousUp,long now,long timeout,double distance,int slop){
        return previousUp>=0&&now>=previousUp&&now-previousUp<=timeout&&distance<=slop;
    }
    // Only the selected instrument section is visible; this never changes its running state.
    public static boolean timeSectionVisible(boolean compact,boolean quickOpen,int quickIndex,boolean menuOpen,int utility,int index){
        if(menuOpen)return false;
        if(quickOpen)return quickIndex==index;
        return utility==7&&index<2||utility==8&&index>=2;
    }
    public static int clampDisplaySize(int value){return Math.max(0,Math.min(2,value));}
    public static int nextDisplaySize(int value){return (clampDisplaySize(value)+1)%3;}
    public static String displaySizeLabel(int value){return new String[]{"Compacto","Normal","Ampliado"}[clampDisplaySize(value)];}
    public static int scaled(int value,int size){
        int[] percent={85,100,145};
        return (int)Math.round(value*percent[clampDisplaySize(size)]/100.0);
    }
    // Render the active strip in both modes. Tool bodies retain their normal widths.
    public static int panelWidth(boolean compact,boolean quickOpen,boolean menuOpen,int utility,boolean hasNotices,boolean lamp,int chipWidth){
        return panelWidth(compact,quickOpen,menuOpen,utility,hasNotices,lamp,chipWidth,1);
    }
    public static int panelWidth(boolean compact,boolean quickOpen,boolean menuOpen,int utility,boolean hasNotices,boolean lamp,int chipWidth,int size){
        int head=compact?scaled(38,size)+4:14+scaled(86,size)+scaled(54,size)+scaled(42,size);
        int bodyWidth=menuOpen?300:utility==1||utility==5?350:quickOpen||utility!=0||hasNotices&&!compact?302:0;
        if(bodyWidth>0)return Math.max(head,bodyWidth);
        int actions=(lamp?scaled(43,size):0)+Math.max(0,chipWidth);
        int limit=Math.max(302,scaled(302,size));
        return compact?Math.min(limit,head+actions):Math.min(limit,Math.max(head,actions+14));
    }
    /** Half of the usable screen including header, with a small-screen safety floor. */
    public static int halfBodyHeight(int screen,int chrome,int minimum,int available){
        return Math.max(0,Math.min(available,Math.max(minimum,screen/2-chrome)));
    }
    public static int firstFree(boolean selected1,boolean running1,boolean overdue1,boolean selected2,boolean running2,boolean overdue2){
        if(!selected1&&!running1&&!overdue1)return 0;
        if(!selected2&&!running2&&!overdue2)return 1;
        return -1;
    }
    public static final int MAX_TIMER_MINUTES=5999;
    public static int adjustMinutes(int value,int step){
        return (int)Math.max(1,Math.min(MAX_TIMER_MINUTES,(long)value+step));
    }
    public static long minutesToMillis(int value){
        return adjustMinutes(value,0)*60000L;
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
