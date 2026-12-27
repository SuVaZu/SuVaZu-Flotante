package mx.suvazu.flotante;

import java.util.Objects;

/** Does not guess contact identity from names; binds a reply to its exact notification. */
final class MessageLogic {
    private MessageLogic(){}
    static String identity(String pkg,String shortcut,String notificationKey){
        return pkg+"|"+(shortcut!=null&&!shortcut.isEmpty()?"shortcut:"+shortcut:"key:"+notificationKey);
    }
    static boolean sameRecipient(String expectedId,String expectedKey,String expectedTitle,String currentId,String currentKey,String currentTitle){
        return Objects.equals(expectedId,currentId)&&Objects.equals(expectedKey,currentKey)&&Objects.equals(expectedTitle,currentTitle);
    }
    /** A stable, package-scoped Android shortcut can survive notification replacement. No name-only matching. */
    static boolean sameConversation(String id,String key,String title,String otherId,String otherKey,String otherTitle){
        return sameRecipient(id,key,title,otherId,otherKey,otherTitle)||(id!=null&&id.contains("|shortcut:")&&id.equals(otherId));
    }
    // A reply is only counted when handed off from FLAY; outgoing messages
    // observed from WhatsApp itself do not prove a FLAY reply.
    static boolean historyResponded(java.util.List<ChatMessage> messages){
        long received=Long.MIN_VALUE,replied=Long.MIN_VALUE;
        for(ChatMessage m:messages){
            if(m.direction!=ChatMessage.OUT)received=Math.max(received,m.time);
            if(m.direction==ChatMessage.OUT&&m.handedOff)replied=Math.max(replied,m.time);
        }
        return replied!=Long.MIN_VALUE&&replied>=received;
    }
    static boolean historyFilter(java.util.List<ChatMessage> messages,int filter){
        return filter==0||(filter==2)==historyResponded(messages);
    }
    static boolean matchesHistory(String query,String title,java.util.Collection<String> texts){
        String q=query.trim().toLowerCase(java.util.Locale.ROOT);
        if(q.isEmpty()||title.toLowerCase(java.util.Locale.ROOT).contains(q))return true;
        for(String text:texts)if(text.toLowerCase(java.util.Locale.ROOT).contains(q))return true;
        return false;
    }
    static boolean timeShortcut(boolean showing,boolean running,boolean alert){return showing||running||alert;}
    static String[] defaults(){return new String[]{"Confirmado.","Voy en camino.","Pedido recolectado.","He llegado."};}
}
