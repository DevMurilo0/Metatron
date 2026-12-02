package com.metatron.assistant;

import java.util.regex.Pattern;

public final class ContactNumbers {
    private ContactNumbers() {}
    /** Brazilian default only for national numbers with DDD. International numbers require +. */
    public static String international(String input) {
        if(input==null || !Pattern.matches("[+0-9() .-]+",input.trim())) return null;
        String s=input.trim(), d=s.replaceAll("[^0-9]","");
        if(s.startsWith("+")) return d.matches("[1-9][0-9]{7,14}")?d:null;
        if(d.startsWith("00") && d.substring(2).matches("[1-9][0-9]{7,14}")) return d.substring(2);
        if(d.matches("55[1-9][0-9]{9,10}")) return d;
        if(d.matches("[1-9][0-9]{9,10}")) return "55"+d;
        return null;
    }
}
