package mx.suvazu.flotante;

import java.math.BigDecimal;
import java.math.MathContext;

/** Decimal calculator with normal operator precedence. */
public final class CalculatorLogic {
    private final String s;
    private int i;
    private CalculatorLogic(String input) { s=input.replace('×','*').replace('÷','/').replace('−','-').replace(" ",""); }
    public static String evaluate(String input) {
        if(input==null || input.length()>80) throw new IllegalArgumentException("Operación muy larga");
        CalculatorLogic p=new CalculatorLogic(input);
        BigDecimal value=p.sum();
        if(p.i!=p.s.length()) throw new IllegalArgumentException("Operación incompleta");
        String text=value.stripTrailingZeros().toPlainString();
        if(text.length()>80) throw new IllegalArgumentException("Resultado muy largo");
        return text;
    }
    private boolean eat(char c) { if(i<s.length() && s.charAt(i)==c) {i++; return true;} return false; }
    private BigDecimal sum() {
        BigDecimal v=product();
        while(true) { if(eat('+')) v=v.add(product(),MathContext.DECIMAL64); else if(eat('-')) v=v.subtract(product(),MathContext.DECIMAL64); else return v; }
    }
    private BigDecimal product() {
        BigDecimal v=number();
        while(true) { if(eat('*')) v=v.multiply(number(),MathContext.DECIMAL64); else if(eat('/')) v=v.divide(number(),MathContext.DECIMAL64); else return v; }
    }
    private BigDecimal number() {
        boolean neg=eat('-'); if(!neg) eat('+');
        int start=i; while(i<s.length() && (Character.isDigit(s.charAt(i)) || s.charAt(i)=='.')) i++;
        if(start==i) throw new IllegalArgumentException("Falta número");
        BigDecimal v=new BigDecimal(s.substring(start,i));
        if(eat('%')) v=v.movePointLeft(2);
        return neg?v.negate():v;
    }
}
