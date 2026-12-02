package com.metatron.assistant;

import android.content.Context;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import java.util.*;

final class VoiceOutput {
    private static final Locale PT=new Locale("pt","BR");
    private static final String PREF="voice_name";
    static List<Voice> available(TextToSpeech tts) {
        List<Voice> out=new ArrayList<>();
        Set<Voice> voices=tts.getVoices();
        if(voices!=null) for(Voice v:voices) if("pt".equals(v.getLocale().getLanguage()) && "BR".equalsIgnoreCase(v.getLocale().getCountry()) && !v.isNetworkConnectionRequired() && !v.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)) out.add(v);
        out.sort(Comparator.comparing(Voice::getName));return out;
    }
    static boolean configure(Context c,TextToSpeech tts) {
        if(tts.setLanguage(PT)<TextToSpeech.LANG_AVAILABLE) return false;
        String saved=c.getSharedPreferences("metatron",0).getString(PREF,"");
        List<Voice> list=available(tts);
        Voice choice=null;
        for(Voice v:list) if(v.getName().equals(saved)) {choice=v;break;}
        if(choice==null) for(Voice v:list) {
            String n=v.getName().toLowerCase(Locale.ROOT);
            if(n.matches(".*(?:^|[-_ ])(?:male|masculino|homem)(?:$|[-_ ]).*")) {choice=v;break;}
        }
        if(choice!=null) tts.setVoice(choice);
        // Gender is not exposed by Android Voice. Lower pitch is a fallback, not a gender guarantee.
        tts.setPitch(choice==null?0.72f:0.9f);
        tts.setSpeechRate(0.95f);return true;
    }
    static void choose(Context c,Voice v){c.getSharedPreferences("metatron",0).edit().putString(PREF,v.getName()).apply();}
}
