package mx.suvazu.flotante;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/** Text that Android explicitly exposed in a notification, or a reply handed to WhatsApp. */
final class ChatMessage {
    static final int UNKNOWN=0,IN=1,OUT=2;
    final String id,sender,text,eventKey;final long time,postedAt;final int direction;final boolean handedOff,replyHint;
    // null for pre-2.1 outgoing records; non-null for a snapshot taken immediately before a send.
    final Set<String> seenBefore;
    ChatMessage(String id,String sender,String text,long time,int direction,boolean handedOff){
        this(id,sender,text,time,direction,handedOff,"");
    }
    ChatMessage(String id,String sender,String text,long time,int direction,boolean handedOff,String eventKey){
        this(id,sender,text,time,direction,handedOff,eventKey,0,false,null);
    }
    ChatMessage(String id,String sender,String text,long time,int direction,boolean handedOff,String eventKey,long postedAt,boolean replyHint,Collection<String> seenBefore){
        this.id=id;this.sender=sender;this.text=text;this.time=time;this.direction=direction;this.handedOff=handedOff;this.eventKey=eventKey==null?"":eventKey;
        this.postedAt=postedAt;this.replyHint=replyHint;this.seenBefore=seenBefore==null?null:Collections.unmodifiableSet(new HashSet<>(seenBefore));
    }
    static String digest(String value){
        try{byte[] bytes=MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));StringBuilder s=new StringBuilder();for(byte b:bytes){int v=b&255;s.append("0123456789abcdef".charAt(v>>>4)).append("0123456789abcdef".charAt(v&15));}return s.toString();}
        catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    static String messageId(long time,String senderIdentity,String body,int direction,int occurrence){
        return digest(time+"\0"+senderIdentity+"\0"+direction+"\0"+body+"\0"+occurrence);
    }
    static int direction(boolean hasSender,boolean selfKnown,boolean sameSelfIdentity,boolean ambiguousSelfName,boolean named){
        if(selfKnown&&(!hasSender||sameSelfIdentity))return OUT;
        return hasSender&&named&&!ambiguousSelfName?IN:UNKNOWN;
    }
    static int structuredDirection(boolean messagingStyle,boolean hasSender,boolean selfKnown,boolean sameSelfIdentity,boolean ambiguousSelfName,boolean named){
        return messagingStyle&&!hasSender?OUT:direction(hasSender,selfKnown,sameSelfIdentity,ambiguousSelfName,named);
    }
    static String eventId(long time,String senderIdentity,String body,int occurrence){return digest(time+"\0"+senderIdentity+"\0"+body+"\0"+occurrence);}
    static String deletionFingerprint(String scope,ChatMessage m){return digest(scope+"|stable|"+m.time+"|"+m.sender+"|"+m.text);}
    static String comparableText(String text){
        return java.text.Normalizer.normalize(text.replace("\r\n","\n").replace('\r','\n').trim(),java.text.Normalizer.Form.NFC);
    }
    static boolean sameText(ChatMessage a,ChatMessage b){return comparableText(a.text).equals(comparableText(b.text));}
    private static String timeText(ChatMessage m){return digest(m.time+"|"+comparableText(m.text));}
    static Set<String> beforeSend(long sent,Collection<ChatMessage> previous){
        Set<String> keys=new HashSet<>();
        for(ChatMessage m:previous)if(!m.handedOff&&Math.abs(sent-m.time)<=180000){
            keys.add("i:"+m.id);
            if(!m.eventKey.isEmpty())keys.add("e:"+m.eventKey);
            // A re-post may change the ID or sender classification but preserve timestamp/text.
            keys.add("t:"+timeText(m));
        }
        return keys;
    }
    static ChatMessage outgoing(String text,long sent,Collection<ChatMessage> previous){
        return new ChatMessage(UUID.randomUUID().toString(),"Tú",text,sent,OUT,true,"",0,false,beforeSend(sent,previous));
    }
    private static boolean existed(Set<String> before,ChatMessage m){
        return before!=null&&(before.contains("i:"+m.id)||!m.eventKey.isEmpty()&&before.contains("e:"+m.eventKey)||before.contains("t:"+timeText(m)));
    }
    static boolean replyEcho(ChatMessage pending,ChatMessage notification){
        return pending.handedOff&&pending.direction==OUT&&sameText(pending,notification)&&echoCandidate(pending.time,pending.seenBefore,notification);
    }
    static int echoPriority(ChatMessage m){return m.direction==OUT?0:m.replyHint?1:2;}
    /** Only outgoing or genuinely unidentified events are eligible. A known incoming message is never merged. */
    static boolean echoCandidate(long sent,Set<String> before,ChatMessage m){
        if(m.handedOff||m.direction==IN||existed(before,m))return false;
        long delta=m.time-sent;
        // Legacy records lack a pre-send snapshot. Require a close timestamp; allow self-name ambiguity
        // (WhatsApp sometimes supplies the self display name without a durable Person identifier).
        if(before==null)return delta>=-2000&&delta<=60000;
        // New sends can distinguish already observed messages. Permit delayed updates and minute-rounded
        // timestamps only when a new notification was actually posted after the request.
        if(delta>=-2000&&delta<=120000)return true;
        return delta>=-60000&&delta< -2000&&m.postedAt>=sent-2000&&m.postedAt<=sent+120000;
    }
    static boolean echoTime(long sent,ChatMessage m){return echoCandidate(sent,null,m);}
    static String signature(Collection<ChatMessage> messages,String fallback){
        if(messages.isEmpty())return digest(fallback);
        StringBuilder raw=new StringBuilder();for(ChatMessage m:messages)raw.append(m.id).append(';');return digest(raw.toString());
    }
    String label(){return direction==OUT?"Tú":direction==IN&&!sender.isEmpty()?sender:"Remitente no identificado";}
}
