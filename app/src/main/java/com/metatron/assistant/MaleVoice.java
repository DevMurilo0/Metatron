package com.metatron.assistant;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.SystemClock;
import java.util.*;
import java.util.regex.*;

/** Bundled, deliberately low male synthetic voice. Never falls back to the system TTS. */
final class MaleVoice {
    private static volatile boolean playing;
    private static MediaPlayer player;
    private static int generation;
    static boolean isPlaying(){return playing;}
    static void cue(Context c,Runnable done){play(c,Collections.singletonList("wake"),done);}
    static void say(Context c,String text,Runnable done){play(c,clips(text),done);}
    private static List<String> clips(String text){
        String n=Command.normalize(text);
        Matcher time=Pattern.compile("^agora sao (\\d{2}):(\\d{2})\\.$").matcher(n);
        if(time.matches())return Arrays.asList("time","num_"+Integer.parseInt(time.group(1)),"hours","num_"+Integer.parseInt(time.group(2)),"minutes");
        String id;
        if(n.startsWith("ola. eu sou metatron"))id="intro";
        else if(n.startsWith("abrindo")||n.equals("aplicativo aberto.")||n.endsWith(" aberto.")||n.endsWith(" aberta."))id="open";
        else if(n.startsWith("resultados abertos"))id="youtube";
        else if(n.startsWith("pedido de reproducao"))id="spotify_play";
        else if(n.startsWith("pesquisa aberta no spotify"))id="spotify_search";
        else if(n.startsWith("mensagem preparada"))id="message";
        else if(n.startsWith("conversa aberta"))id="chat";
        else if(n.startsWith("nao encontrei")||n.startsWith("whatsapp nao encontrado"))id="not_found";
        else if(n.startsWith("preciso que voce revise"))id="review";
        else if(n.startsWith("ainda nao conheco"))id="unknown";
        else if(n.startsWith("posso abrir"))id="help";
        else if(n.startsWith("permissao")||n.startsWith("autorize")||n.startsWith("ative as notificacoes"))id="permission";
        else if(n.startsWith("nao consegui")||n.startsWith("nenhum")||n.startsWith("escuta local nao disponivel"))id="error";
        else if(n.startsWith("diga metatron"))id="ready";
        else if(n.startsWith("digite ou fale"))id="command";
        else id="ready";
        return Collections.singletonList(id);
    }
    private static void release(){if(player!=null){try{player.release();}catch(Exception ignored){}player=null;}}
    private static void play(Context c,List<String> ids,Runnable done){
        int current=++generation;release();playing=true;
        next(c.getApplicationContext(),ids,0,current,done);
    }
    private static void next(Context c,List<String> ids,int index,int current,Runnable done){
        if(current!=generation)return;
        if(index>=ids.size()){
            release();WakeService.suppressUntil=SystemClock.elapsedRealtime()+180;playing=false;
            if(done!=null)done.run();return;
        }
        try(AssetFileDescriptor afd=c.getAssets().openFd("metatron-audio/"+ids.get(index)+".wav")){
            player=new MediaPlayer();
            player.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
            player.setDataSource(afd.getFileDescriptor(),afd.getStartOffset(),afd.getLength());
            player.setOnPreparedListener(p->{if(current==generation&&p==player)p.start();});
            player.setOnCompletionListener(p->{if(current==generation){release();next(c,ids,index+1,current,done);}});
            player.setOnErrorListener((p,w,e)->{if(current==generation){release();next(c,ids,index+1,current,done);}return true;});
            player.prepareAsync();
        }catch(Exception e){release();next(c,ids,index+1,current,done);}
    }
}
