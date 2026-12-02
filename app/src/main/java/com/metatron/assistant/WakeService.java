package com.metatron.assistant;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.*;
import android.provider.Settings;
import android.speech.*;
import android.speech.tts.TextToSpeech;
import java.util.*;

public final class WakeService extends Service implements RecognitionListener {
    static boolean running, starting;
    static long suppressUntil;
    static String state="Assistente pronto";
    private static final String CHANNEL="metatron_listen", REVIEW="metatron_review", STOP="stop";
    private final Handler h=new Handler(Looper.getMainLooper());
    private SpeechRecognizer recognizer;
    private TextToSpeech tts;
    private boolean voiceReady, stopping, listening;
    private ToneGenerator tone;
    private PowerManager.WakeLock cpu;
    private long armedUntil;
    private int failures;
    private final Runnable next=this::listen;
    private final Runnable watchdog=()->{if(listening&&!stopping){listening=false;recreate(500);}};
    @Override public IBinder onBind(Intent i){return null;}
    @Override public int onStartCommand(Intent i,int flags,int id){
        if(i!=null&&STOP.equals(i.getAction())){stopSelf();return START_NOT_STICKY;}
        if(running||starting)return START_NOT_STICKY;
        starting=true;
        NotificationManager nm=getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Escuta de voz",NotificationManager.IMPORTANCE_LOW));
        nm.createNotificationChannel(new NotificationChannel(REVIEW,"Comandos detectados",NotificationManager.IMPORTANCE_DEFAULT));
        try{
            Notification n=notification("Inicializando reconhecimento local…");
            if(Build.VERSION.SDK_INT>=29)startForeground(1,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);else startForeground(1,n);
            if(Build.VERSION.SDK_INT<31||!SpeechRecognizer.isOnDeviceRecognitionAvailable(this)){problem("Reconhecimento offline indisponível. Instale o idioma português no reconhecimento de voz do Android.");stopSelf();return START_NOT_STICKY;}
            cpu=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"Metatron:Listening");cpu.setReferenceCounted(false);cpu.acquire();
            tone=new ToneGenerator(AudioManager.STREAM_MUSIC,55);
            tts=new TextToSpeech(this,code->{if(!stopping&&code==TextToSpeech.SUCCESS&&tts!=null)voiceReady=VoiceOutput.configure(this,tts);});
            running=true;starting=false;recreate(100);status("Aguardando: diga Metatron");
        }catch(RuntimeException e){problem("Não consegui iniciar a escuta. Confira as permissões e o reconhecimento local.");stopSelf();}
        return START_NOT_STICKY;
    }
    private PendingIntent home(){return PendingIntent.getActivity(this,1,new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);}
    private Notification notification(String msg){
        PendingIntent stop=PendingIntent.getService(this,2,new Intent(this,WakeService.class).setAction(STOP),PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_btn_speak_now).setContentTitle("Metatron · escuta ativa").setContentText(msg).setContentIntent(home()).setOngoing(true).setOnlyAlertOnce(true).setVisibility(Notification.VISIBILITY_PRIVATE).addAction(new Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel,"Parar",stop).build()).build();
    }
    private void status(String msg){state=msg;getSystemService(NotificationManager.class).notify(1,notification(msg));refresh();}
    private void refresh(){if(MainActivity.active!=null)MainActivity.active.refresh();}
    private void schedule(long delay){h.removeCallbacks(next);if(!stopping&&running)h.postDelayed(next,delay);}
    private void recreate(long delay){
        h.removeCallbacks(watchdog);listening=false;
        if(recognizer!=null){try{recognizer.cancel();recognizer.destroy();}catch(RuntimeException ignored){}recognizer=null;}
        if(stopping||!running)return;
        try{recognizer=SpeechRecognizer.createOnDeviceSpeechRecognizer(this);recognizer.setRecognitionListener(this);schedule(delay);}
        catch(RuntimeException e){problem("Reconhecimento local indisponível.");stopSelf();}
    }
    private void listen(){
        if(!running||stopping||recognizer==null||listening)return;
        long now=SystemClock.elapsedRealtime();
        if(now<suppressUntil){schedule(suppressUntil-now+100);return;}
        if(armedUntil>0&&now>=armedUntil){armedUntil=0;status("Aguardando: diga Metatron");}
        Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE,"pt-BR").putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true).putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,5).putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true);
        try{listening=true;recognizer.startListening(i);h.removeCallbacks(watchdog);h.postDelayed(watchdog,25000);}catch(RuntimeException e){listening=false;onError(SpeechRecognizer.ERROR_CLIENT);}
    }
    private void endSession(){listening=false;h.removeCallbacks(watchdog);}
    private void arm(){
        armedUntil=SystemClock.elapsedRealtime()+15000;status("Ativado. Diga seu comando.");
        if(tone!=null){try{tone.startTone(ToneGenerator.TONE_PROP_BEEP,150);}catch(RuntimeException ignored){}}
    }
    @Override public void onResults(Bundle b){
        if(!running||stopping)return;endSession();failures=0;
        ArrayList<String> list=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        long now=SystemClock.elapsedRealtime();
        if(now>=suppressUntil&&list!=null&&!list.isEmpty()){
            String phrase=list.get(0);
            for(String s:list)if(Command.hasWake(s)){phrase=s;break;}
            if(Command.hasWake(phrase)){
                String cmd=Command.stripWake(phrase);
                if(cmd.isEmpty()){arm();schedule(200);return;}
                armedUntil=0;dispatch(cmd);
            } else if(now<armedUntil&&!phrase.trim().isEmpty()){armedUntil=0;dispatch(phrase);}
        }
        schedule(160);
    }
    private void dispatch(String cmd){
        if(cmd.length()>2000)return;status("Aguardando: diga Metatron");
        suppressUntil=SystemClock.elapsedRealtime()+350;
        if(MainActivity.active!=null){MainActivity.active.receiveWake(cmd);return;}
        Command parsed=Command.parse(cmd);
        boolean external=parsed.kind==Command.Kind.OPEN||parsed.kind==Command.Kind.GOOGLE||parsed.kind==Command.Kind.YOUTUBE||parsed.kind==Command.Kind.SPOTIFY||parsed.kind==Command.Kind.WHATSAPP;
        if(!external){Actions.run(this,parsed,this::say);return;}
        KeyguardManager km=getSystemService(KeyguardManager.class);
        if(Settings.canDrawOverlays(this)&&!km.isKeyguardLocked()){
            try{Actions.run(this,parsed,this::say);return;}catch(Actions.NeedsReview ignored){}
        }
        review(cmd);
    }
    private void say(String s){
        status(s);suppressUntil=SystemClock.elapsedRealtime()+Math.max(2200,s.length()*90L);
        if(voiceReady&&tts!=null){VoiceOutput.configure(this,tts);tts.speak(s,TextToSpeech.QUEUE_FLUSH,null,"background");}
        h.postDelayed(()->{if(running&&!stopping&&armedUntil==0)status("Aguardando: diga Metatron");},Math.max(2400,s.length()*90L));
    }
    private void review(String cmd){
        Intent i=new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("review_command",cmd);
        PendingIntent pi=PendingIntent.getActivity(this,3,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification n=new Notification.Builder(this,REVIEW).setSmallIcon(android.R.drawable.ic_btn_speak_now).setContentTitle("Metatron recebeu um comando").setContentText("Desbloqueie ou toque para revisar e executar.").setVisibility(Notification.VISIBILITY_SECRET).setContentIntent(pi).setAutoCancel(true).build();
        getSystemService(NotificationManager.class).notify(2,n);say("Preciso que você revise esse comando na notificação.");
    }
    private void problem(String msg){state=msg;getSystemService(NotificationManager.class).notify(2,new Notification.Builder(this,REVIEW).setSmallIcon(android.R.drawable.ic_btn_speak_now).setContentTitle("Metatron · atenção").setContentText(msg).setStyle(new Notification.BigTextStyle().bigText(msg)).setContentIntent(home()).setAutoCancel(true).build());refresh();}
    @Override public void onError(int code){
        if(!running||stopping)return;endSession();
        if(code==SpeechRecognizer.ERROR_NO_MATCH||code==SpeechRecognizer.ERROR_SPEECH_TIMEOUT){failures=0;schedule(220);return;}
        if(code==SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS||code==12||code==13){problem("Confira a permissão do microfone e o idioma português offline.");stopSelf();return;}
        failures++;
        status("Reconectando o microfone…");
        if(failures>=8){problem("Microfone interrompido repetidamente. Abra o Metatron e reative a escuta.");stopSelf();return;}
        recreate(Math.min(10000L,700L*failures));
    }
    @Override public void onReadyForSpeech(Bundle b){if(failures>0){failures=0;status(armedUntil>SystemClock.elapsedRealtime()?"Ativado. Diga seu comando.":"Aguardando: diga Metatron");}}
    @Override public void onBeginningOfSpeech(){} @Override public void onRmsChanged(float f){} @Override public void onBufferReceived(byte[] b){} @Override public void onEndOfSpeech(){} @Override public void onPartialResults(Bundle b){} @Override public void onEvent(int n,Bundle b){}
    @Override public void onDestroy(){
        stopping=true;running=false;starting=false;h.removeCallbacksAndMessages(null);
        if(recognizer!=null){try{recognizer.cancel();recognizer.destroy();}catch(RuntimeException ignored){}}
        if(tts!=null){tts.stop();tts.shutdown();}if(tone!=null)tone.release();if(cpu!=null&&cpu.isHeld())cpu.release();
        stopForeground(STOP_FOREGROUND_REMOVE);refresh();super.onDestroy();
    }
}
