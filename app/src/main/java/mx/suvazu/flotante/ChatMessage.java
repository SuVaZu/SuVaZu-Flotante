package mx.suvazu.flotante;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/** Text that Android explicitly exposed in a notification, or a reply handed to WhatsApp. */
final class ChatMessage {
    static final int UNKNOWN=0,IN=1,OUT=2;
    final String id,sender,text,eventKey;final long time;final int direction;final boolean handedOff;
    ChatMessage(String id,String sender,String text,long time,int direction,boolean handedOff){
        this(id,sender,text,time,direction,handedOff,"");
    }
    ChatMessage(String id,String sender,String text,long time,int direction,boolean handedOff,String eventKey){
        this.id=id;this.sender=sender;this.text=text;this.time=time;this.direction=direction;this.handedOff=handedOff;this.eventKey=eventKey==null?"":eventKey;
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
    static boolean replyEcho(ChatMessage pending,ChatMessage notification){
        return pending.handedOff&&pending.direction==OUT&&!notification.handedOff&&pending.text.equals(notification.text)&&echoTime(pending.time,notification);
    }
    /** Unknown sender is only considered for a near-immediate echo, never a named incoming message. */
    static boolean echoTime(long sent,ChatMessage m){
        return !m.handedOff&&(m.direction==OUT&&Math.abs(sent-m.time)<=30000||m.direction==UNKNOWN&&m.sender.isEmpty()&&Math.abs(sent-m.time)<=8000);
    }
    static String signature(Collection<ChatMessage> messages,String fallback){
        if(messages.isEmpty())return digest(fallback);
        StringBuilder raw=new StringBuilder();for(ChatMessage m:messages)raw.append(m.id).append(';');return digest(raw.toString());
    }
    String label(){return direction==OUT?"Tú":direction==IN&&!sender.isEmpty()?sender:"Remitente no identificado";}
}
