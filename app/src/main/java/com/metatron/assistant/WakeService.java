package com.metatron.assistant;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.os.*;
import android.speech.*;
import java.util.*;

/** Experimental repeated local speech sessions, not a dedicated low-power hotword engine. */
public final class WakeService extends Service implements RecognitionListener {
    static boolean running;
    static long suppressUntil;
    private static final String CHANNEL="metatron_listen", REVIEW="metatron_review", STOP="stop";
    private final Handler h=new Handler(Looper.getMainLooper());
    private SpeechRecognizer recognizer;
    private long armedUntil;
    private int failures;
    private boolean stopping;
    @Override public IBinder onBind(Intent i){return null;}
    @Override public int onStartCommand(Intent i,int flags,int id){
        if(i!=null&&STOP.equals(i.getAction())){stopSelf();return START_NOT_STICKY;}
        if(running)return START_NOT_STICKY;
        NotificationManager nm=getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Escuta de voz",NotificationManager.IMPORTANCE_LOW));
        nm.createNotificationChannel(new NotificationChannel(REVIEW,"Comandos detectados",NotificationManager.IMPORTANCE_DEFAULT));
        try{Notification n=notification("Escutando localmente","Diga Metatron para ativar.");if(Build.VERSION.SDK_INT>=29)startForeground(1,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);else startForeground(1,n);}catch(RuntimeException e){stopSelf();return START_NOT_STICKY;}
        if(Build.VERSION.SDK_INT<31||!SpeechRecognizer.isOnDeviceRecognitionAvailable(this)){stopSelf();return START_NOT_STICKY;}
        try{recognizer=SpeechRecognizer.createOnDeviceSpeechRecognizer(this);recognizer.setRecognitionListener(this);running=true;refresh();schedule(300);}catch(RuntimeException e){stopSelf();}
        return START_NOT_STICKY;
    }
    private PendingIntent home(){return PendingIntent.getActivity(this,1,new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);}
    private Notification notification(String title,String msg){PendingIntent stop=PendingIntent.getService(this,2,new Intent(this,WakeService.class).setAction(STOP),PendingIntent.FLAG_IMMUTABLE);return new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_btn_speak_now).setContentTitle(title).setContentText(msg).setContentIntent(home()).setOngoing(true).setVisibility(Notification.VISIBILITY_PRIVATE).addAction(new Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel,"Parar",stop).build()).build();}
    private void status(String msg){getSystemService(NotificationManager.class).notify(1,notification("Metatron · escuta experimental",msg));}
    private void refresh(){if(MainActivity.active!=null)MainActivity.active.refresh();}
    private void schedule(long delay){if(!stopping&&running){h.removeCallbacksAndMessages(null);h.postDelayed(this::listen,delay);}}
    private void listen(){if(!running||stopping||recognizer==null)return;long now=SystemClock.elapsedRealtime();if(now<suppressUntil){schedule(suppressUntil-now+150);return;}Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE,"pt-BR").putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true).putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,3);try{recognizer.startListening(i);}catch(RuntimeException e){onError(SpeechRecognizer.ERROR_CLIENT);}}
    @Override public void onResults(Bundle b){if(!running||stopping)return;failures=0;ArrayList<String> list=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);long now=SystemClock.elapsedRealtime();if(now>=suppressUntil&&list!=null&&!list.isEmpty()){
        String phrase=list.get(0);for(String s:list)if(Command.hasWake(s)){phrase=s;break;}
        if(Command.hasWake(phrase)){String cmd=Command.stripWake(phrase);if(cmd.isEmpty()){armedUntil=now+12000;status("Ativado. Diga seu comando.");}else {armedUntil=0;dispatch(cmd);}}
        else if(now<armedUntil){armedUntil=0;dispatch(phrase);}
    }schedule(450);}
    private void dispatch(String cmd){if(cmd.length()>2000)return;status("Diga Metatron para ativar.");suppressUntil=SystemClock.elapsedRealtime()+1200;
        if(MainActivity.active!=null){MainActivity.active.receiveWake(cmd);return;}
        Intent i=new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("review_command",cmd);
        PendingIntent pi=PendingIntent.getActivity(this,3,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification n=new Notification.Builder(this,REVIEW).setSmallIcon(android.R.drawable.ic_btn_speak_now).setContentTitle("Metatron recebeu um comando").setContentText("Toque para revisar e executar.").setVisibility(Notification.VISIBILITY_SECRET).setContentIntent(pi).setAutoCancel(true).build();getSystemService(NotificationManager.class).notify(2,n);
    }
    @Override public void onError(int code){if(!running||stopping)return;if(code==SpeechRecognizer.ERROR_NO_MATCH||code==SpeechRecognizer.ERROR_SPEECH_TIMEOUT){failures=0;schedule(700);return;}if(++failures>=4){getSystemService(NotificationManager.class).notify(2,new Notification.Builder(this,REVIEW).setSmallIcon(android.R.drawable.ic_btn_speak_now).setContentTitle("Escuta interrompida").setContentText("Confira o reconhecimento local e reative no aplicativo.").setContentIntent(home()).setAutoCancel(true).build());stopSelf();return;}schedule(1200L*failures);}
    @Override public void onReadyForSpeech(Bundle b){} @Override public void onBeginningOfSpeech(){} @Override public void onRmsChanged(float f){} @Override public void onBufferReceived(byte[] b){} @Override public void onEndOfSpeech(){} @Override public void onPartialResults(Bundle b){} @Override public void onEvent(int n,Bundle b){}
    @Override public void onDestroy(){stopping=true;running=false;h.removeCallbacksAndMessages(null);if(recognizer!=null){recognizer.cancel();recognizer.destroy();}stopForeground(STOP_FOREGROUND_REMOVE);refresh();super.onDestroy();}
}
