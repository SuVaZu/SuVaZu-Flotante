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
    static boolean timeShortcut(boolean showing,boolean running,boolean alert){return showing||running||alert;}
    static String[] defaults(){return new String[]{"Confirmado.","Voy en camino.","Pedido recolectado.","He llegado."};}
}
