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
    static boolean legacyChatPreference(String key){
        return key.startsWith("chatArchive.")||key.equals("pinnedChats")||key.equals("chatHistoryEnabled")
            ||key.equals("deletedNoticeMessages")||key.equals("deletedPendingEchoes")||key.equals("closedNotices");
    }
    /** Notification scope only: no archived or inactive entries survive a snapshot. */
    static <T> void retainActive(java.util.Map<String,T> state,java.util.Set<String> active){state.keySet().retainAll(active);}
    static boolean timeShortcut(boolean showing,boolean running,boolean alert){return showing||running||alert;}
    static String[] defaults(){return new String[]{"Confirmado.","Voy en camino.","Pedido recolectado.","He llegado."};}
}
