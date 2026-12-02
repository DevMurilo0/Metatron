package com.metatron.assistant;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.media.*;
import android.os.*;
import android.provider.Settings;
import java.io.*;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.JSONObject;
import org.vosk.Model;
import org.vosk.Recognizer;

public final class WakeService extends Service {
    static volatile boolean running,starting;
    static volatile long suppressUntil;
    static String state="Assistente pronto";
    static WakeService instance;
    private static final String CHANNEL="metatron_silent_v3", REVIEW="metatron_review", STOP="stop";
    private static final int RATE=16000;
    private final Handler h=new Handler(Looper.getMainLooper());
    private final AtomicBoolean pending=new AtomicBoolean(false);
    private volatile boolean stopping;
    private volatile AudioRecord recorder;
    private PowerManager.WakeLock cpu;
    private Thread worker;
    private long armedUntil;
    private final Runnable expire=()->{armedUntil=0;if(running)status("Aguardando: diga Metatron");};
    @Override public IBinder onBind(Intent i){return null;}
    @Override public int onStartCommand(Intent i,int flags,int id){
        if(i!=null&&STOP.equals(i.getAction())){stopSelf();return START_NOT_STICKY;}
        if(running||starting)return START_NOT_STICKY;
        starting=true;instance=this;
        NotificationManager nm=getSystemService(NotificationManager.class);
        NotificationChannel channel=new NotificationChannel(CHANNEL,"Escuta silenciosa",NotificationManager.IMPORTANCE_LOW);
        channel.setSound(null,null);channel.enableVibration(false);nm.createNotificationChannel(channel);
        nm.createNotificationChannel(new NotificationChannel(REVIEW,"Comandos detectados",NotificationManager.IMPORTANCE_DEFAULT));
        try{
            Notification n=notification("Preparando reconhecimento offline…");
            if(Build.VERSION.SDK_INT>=29)startForeground(1,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);else startForeground(1,n);
            cpu=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"Metatron:Listening");cpu.setReferenceCounted(false);cpu.acquire();
            status("Preparando reconhecimento offline…");worker=new Thread(this::audioLoop,"Metatron-Offline");worker.start();
        }catch(RuntimeException e){problem("Não consegui iniciar o microfone. Confira as permissões.");stopSelf();}
        return START_NOT_STICKY;
    }
    private File prepareModel() throws IOException {
        File dir=new File(getFilesDir(),"vosk-pt-0.3"), ready=new File(dir,".ready");
        if(!ready.exists()){
            copyAsset("vosk-pt",dir);
            if(stopping)throw new IOException("Cancelled");
            if(!ready.createNewFile()&&!ready.exists())throw new IOException("Model marker");
        }
        return dir;
    }
    private void copyAsset(String path,File dest)throws IOException{
        if(stopping)throw new IOException("Cancelled");
        String[] list=getAssets().list(path);
        if(list!=null&&list.length>0){
            if(!dest.isDirectory()&&!dest.mkdirs())throw new IOException("Cannot create "+dest);
            for(String child:list)copyAsset(path+"/"+child,new File(dest,child));
        }else{
            byte[] buffer=new byte[65536];
            try(InputStream in=getAssets().open(path);OutputStream out=new FileOutputStream(dest)){
                int n;while(!stopping&&(n=in.read(buffer))!=-1)out.write(buffer,0,n);
            }
            if(stopping)throw new IOException("Cancelled");
        }
    }
    private void audioLoop(){
        try(Model model=new Model(prepareModel().getAbsolutePath());Recognizer recognizer=new Recognizer(model,RATE)){
            if(stopping)return;
            int failures=0;
            while(!stopping&&failures<6){
                AudioRecord rec=null;
                try{
                    int min=AudioRecord.getMinBufferSize(RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);
                    if(min<=0)throw new IOException("Audio buffer unavailable");
                    rec=new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,Math.max(min,8192));
                    recorder=rec;
                    if(rec.getState()!=AudioRecord.STATE_INITIALIZED)throw new IOException("Microphone unavailable");
                    rec.startRecording();
                    if(rec.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)throw new IOException("Microphone not recording");
                    if(stopping)break;
                    recognizer.reset();
                    h.post(()->{if(stopping)return;running=true;starting=false;status("Aguardando: diga Metatron");});
                    short[] buf=new short[1600];boolean discarded=false;
                    while(!stopping){
                        int n=rec.read(buf,0,buf.length);
                        if(n<0)throw new IOException("AudioRecord "+n);
                        if(n==0)continue;
                        failures=0;
                        boolean muted=MaleVoice.isPlaying()||SystemClock.elapsedRealtime()<suppressUntil||pending.get();
                        if(muted){if(!discarded){recognizer.reset();discarded=true;}continue;}
                        if(discarded){recognizer.reset();discarded=false;}
                        if(recognizer.acceptWaveForm(buf,n)){
                            String phrase=new JSONObject(recognizer.getResult()).optString("text","").trim();
                            if(!phrase.isEmpty()&&pending.compareAndSet(false,true)){
                                h.post(()->{try{if(!stopping)heard(phrase);}finally{pending.set(false);}});
                            }
                        }
                    }
                }catch(Exception e){
                    if(!stopping){failures++;h.post(()->{if(!stopping)status("Reconectando microfone silenciosamente…");});}
                }finally{
                    recorder=null;
                    if(rec!=null){try{rec.stop();}catch(Exception ignored){}rec.release();}
                }
                if(!stopping&&failures<6)Thread.sleep(700L*failures);
            }
            if(!stopping)h.post(()->{if(!stopping){problem("Microfone indisponível. Confira as permissões e se outro app está usando o áudio.");stopSelf();}});
        }catch(Exception | LinkageError e){
            if(!stopping)h.post(()->{if(!stopping){problem("Não consegui carregar o reconhecimento offline. Reinstale a versão completa do APK.");stopSelf();}});
        }
    }
    private void heard(String phrase){
        long now=SystemClock.elapsedRealtime();
        if(MaleVoice.isPlaying()||now<suppressUntil)return;
        if(Command.hasWake(phrase)){
            String cmd=Command.stripWake(phrase);
            if(cmd.isEmpty()){arm();return;}
            armedUntil=0;h.removeCallbacks(expire);
            status("Comando reconhecido");
            MaleVoice.cue(this,()->{if(!stopping)dispatch(cmd);});
        }else if(now<armedUntil){
            armedUntil=0;h.removeCallbacks(expire);dispatch(phrase);
        }
    }
    static void requestCommand(){if(instance!=null&&running)instance.arm();}
    private void arm(){
        h.removeCallbacks(expire);
        armedUntil=SystemClock.elapsedRealtime()+15000;
        status("Ativado. Diga seu comando.");
        MaleVoice.cue(this,()->{});
        h.postDelayed(expire,15000);
    }
    private PendingIntent home(){return PendingIntent.getActivity(this,1,new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);}
    private Notification notification(String msg){
        PendingIntent stop=PendingIntent.getService(this,2,new Intent(this,WakeService.class).setAction(STOP),PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_btn_speak_now).setContentTitle("Metatron · escuta silenciosa").setContentText(msg).setContentIntent(home()).setOngoing(true).setOnlyAlertOnce(true).setVisibility(Notification.VISIBILITY_PRIVATE).addAction(new Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel,"Parar",stop).build()).build();
    }
    private void status(String msg){state=msg;getSystemService(NotificationManager.class).notify(1,notification(msg));refresh();}
    private void refresh(){if(MainActivity.active!=null)MainActivity.active.refresh();}
    private void dispatch(String cmd){
        if(cmd.length()>2000)return;
        status("Aguardando: diga Metatron");
        suppressUntil=SystemClock.elapsedRealtime()+150;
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
    private void say(String s){status(s);MaleVoice.say(this,s,()->{if(running&&!stopping&&armedUntil==0)status("Aguardando: diga Metatron");});}
    private void review(String cmd){
        Intent i=new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("review_command",cmd);
        PendingIntent pi=PendingIntent.getActivity(this,3,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification n=new Notification.Builder(this,REVIEW).setSmallIcon(android.R.drawable.ic_btn_speak_now).setContentTitle("Metatron recebeu um comando").setContentText("Desbloqueie ou toque para revisar e executar.").setVisibility(Notification.VISIBILITY_SECRET).setContentIntent(pi).setAutoCancel(true).build();
        getSystemService(NotificationManager.class).notify(2,n);say("Preciso que você revise esse comando na notificação.");
    }
    private void problem(String msg){state=msg;getSystemService(NotificationManager.class).notify(2,new Notification.Builder(this,REVIEW).setSmallIcon(android.R.drawable.ic_btn_speak_now).setContentTitle("Metatron · atenção").setContentText(msg).setStyle(new Notification.BigTextStyle().bigText(msg)).setContentIntent(home()).setAutoCancel(true).build());refresh();}
    @Override public void onDestroy(){
        stopping=true;running=false;starting=false;instance=null;h.removeCallbacksAndMessages(null);
        AudioRecord rec=recorder;if(rec!=null){try{rec.stop();}catch(Exception ignored){}}
        if(worker!=null)worker.interrupt();
        if(cpu!=null&&cpu.isHeld())cpu.release();
        stopForeground(STOP_FOREGROUND_REMOVE);refresh();super.onDestroy();
    }
}
