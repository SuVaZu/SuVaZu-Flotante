package mx.suvazu.flotante;

public class PanelLogicTest {
    static void expect(boolean valid,String message) { if(!valid) throw new AssertionError(message); }
    public static void main(String[] args) {
        expect(PanelLogic.parseDigits("1500")==900000,"15 minutes");
        expect(PanelLogic.parseDigits("5")==5000,"5 seconds");
        expect(PanelLogic.parseDigits("123456")==45296000L,"12:34:56");
        expect(PanelLogic.parseDigits("006000")==-1,"invalid minute");
        expect(PanelLogic.parseDigits("99")==-1,"invalid second");
        expect(PanelLogic.parseDigits("")==0,"clear");
        expect(PanelLogic.formatDigits("1500").equals("00:15:00"),"display");
        expect(PanelLogic.formatDuration(3601).equals("01:00:01"),"duration");
        int mask=0;
        expect(PanelLogic.crossedBattery(mask,31)==0,"above levels");
        expect(PanelLogic.crossedBattery(mask,30)==30,"first threshold");
        mask=PanelLogic.markBattery(mask,30);
        expect(PanelLogic.crossedBattery(mask,30)==0,"no repeat");
        expect(PanelLogic.crossedBattery(mask,20)==20,"second threshold");
        mask=PanelLogic.markBattery(mask,20);
        expect(PanelLogic.crossedBattery(mask,10)==10,"third threshold");
        mask=PanelLogic.markBattery(mask,10);
        expect(PanelLogic.crossedBattery(mask,5)==5,"fourth threshold");
        mask=PanelLogic.markBattery(mask,5);
        expect(PanelLogic.crossedBattery(mask,4)==0,"no repeat at 4");
        expect(PanelLogic.crossedBattery(0,9)==10,"jump to critical");
        mask=PanelLogic.rearmBattery(mask,21);
        expect(PanelLogic.crossedBattery(mask,20)==20,"recharged threshold");
        expect(PanelLogic.crossedBattery(mask,30)==0,"30 not rearmed below 31");
        mask=PanelLogic.rearmBattery(mask,31);
        expect(PanelLogic.crossedBattery(mask,30)==30,"recharged above 30");
        expect(CalculatorLogic.evaluate("12.5+2×3").equals("18.5"),"operator precedence");
        expect(CalculatorLogic.evaluate("0.1+0.2").equals("0.3"),"decimal exactness");
        expect(CalculatorLogic.evaluate("100×15%").equals("15"),"percentage");
        expect(CalculatorLogic.evaluate("10÷4").equals("2.5"),"division");
        expect(CalculatorLogic.evaluate("−5+9").equals("4"),"negative");
        boolean zero=false;try{CalculatorLogic.evaluate("1÷0");}catch(ArithmeticException e){zero=true;}
        expect(zero,"zero division rejected");
        expect(NoteLogic.append("1 hamburguesa\n$50","Portón negro").equals("1 hamburguesa\n$50\nPortón negro"),"paste append");
        expect(NoteLogic.append("a\n","b").equals("a\nb"),"preserve line breaks");
        expect(NoteLogic.legacy("Cliente","49",new String[]{"2 tacos","✓ Salsa"},"Refresco").equals("Cliente\n2 tacos\n✓ Salsa\nRefresco\nCobrar: $49"),"legacy note migration");
        expect(NoteLogic.afterDelete(2,1)==1,"active note tracks removal before");
        expect(NoteLogic.afterDelete(2,2)==-1,"active note removed");
        expect(NoteLogic.afterDelete(1,2)==1,"active note unchanged");
        expect(NoteLogic.clampFont(50)==30 && NoteLogic.clampFont(1)==14,"font bounds");
        boolean note1=NoteLogic.activeAfterEdit(false,"","Pedido 1",false);
        boolean note2=NoteLogic.activeAfterEdit(false,"","Pedido 2",true);
        expect(note1&&note2,"multiple notes active independently");
        note1=NoteLogic.activeAfterEdit(note1,"Pedido 1","",false);
        expect(!note1&&note2,"clearing one note leaves other active");
        expect(!NoteLogic.activeAfterEdit(false,"old","edited",false),"inactive note stays inactive until explicit activation");
        expect(NoteLogic.activeAfterEdit(false,"old","pasted",true),"paste activates note");
        String wa=MessageLogic.identity("com.whatsapp","contacto","k1");
        expect(wa.equals(MessageLogic.identity("com.whatsapp","contacto","k2")),"stable conversation shortcut");
        expect(!wa.equals(MessageLogic.identity("com.whatsapp.w4b","contacto","k1")),"separate WA and WB");
        expect(!MessageLogic.identity("com.whatsapp",null,"k1").equals(MessageLogic.identity("com.whatsapp",null,"k2")),"no title based merge");
        expect(MessageLogic.sameRecipient(wa,"k1","Ana",wa,"k1","Ana"),"exact reply target");
        expect(!MessageLogic.sameRecipient(wa,"k1","Ana",wa,"k2","Ana"),"changed notification blocks reply");
        expect(!MessageLogic.sameRecipient(wa,"k1","Ana",wa,"k1","Otro"),"changed recipient blocks reply");
        expect(MessageLogic.timeShortcut(false,true,false),"running tool appears");
        expect(MessageLogic.timeShortcut(false,false,true),"expired timer appears");
        expect(MessageLogic.timeShortcut(true,false,false),"selected stopped tool appears");
        expect(!MessageLogic.timeShortcut(false,false,false),"unused tool hidden");
        expect(MessageLogic.defaults().length==4,"four customizable replies");
        expect(ReplyLogic.fields("Hola {nombre}, {tiempo} min. {nombre}").size()==2,"deduplicate variable fields");
        java.util.Map<String,String> vars=new java.util.HashMap<>();vars.put("nombre","SuVaZu");vars.put("tiempo","15");vars.put("importe","$50");
        expect(ReplyLogic.render("Hola {nombre}: {tiempo} min, {importe}",vars).equals("Hola SuVaZu: 15 min, $50"),"render custom variables");
        boolean incomplete=false;try{ReplyLogic.render("{dirección}",vars);}catch(IllegalArgumentException e){incomplete=true;}expect(incomplete,"missing variables rejected");
        expect(ReplyLogic.phone("+52 229 123 4567").equals("522291234567"),"international phone validation");
        expect(ReplyLogic.phone("Cliente 1").isEmpty(),"do not infer numbers from labels");
        expect(ReplyLogic.initials("Mary Pollo").equals("MP"),"pin initials");
        System.out.println("PanelLogic: todas las comprobaciones aprobadas");
    }
}
