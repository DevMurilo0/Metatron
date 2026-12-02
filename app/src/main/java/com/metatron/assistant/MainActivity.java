package com.metatron.assistant;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.view.*;
import android.widget.*;
import java.util.*;

public final class MainActivity extends Activity {
    private static final int MIC=11, CONTACTS=12, NOTIFICATIONS=13, SPEECH=14;
    private static final int BG=0xff101010, PANEL=0xff1c1c1c, WHITE=0xffededed, MUTED=0xffa3a3a3;
    private EditText input;
    private TextView status, response;
    private Button wakeButton;
    private TextToSpeech tts;
    private boolean ttsReady, askingWake;
    private Command pendingContact;
    static MainActivity active;

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(BG); getWindow().setNavigationBarColor(BG);
        ScrollView scroll=new ScrollView(this); scroll.setFillViewport(true); scroll.setBackgroundColor(BG);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(24),dp(24),dp(24),dp(24));
        scroll.addView(root);setContentView(scroll);
        scroll.setOnApplyWindowInsetsListener((v,insets)-> { if(Build.VERSION.SDK_INT>=30) { android.graphics.Insets x=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()); root.setPadding(dp(24)+x.left,dp(24)+x.top,dp(24)+x.right,dp(24)+x.bottom); } return insets; });
        ImageView logo=new ImageView(this);logo.setImageResource(com.metatron.assistant.R.drawable.ic_metatron); LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(78),dp(78));lp.gravity=Gravity.CENTER_HORIZONTAL;root.addView(logo,lp);
        TextView title=text("M E T A T R O N",25,WHITE);title.setTypeface(Typeface.DEFAULT,Typeface.BOLD);title.setGravity(Gravity.CENTER);root.addView(title);
        TextView sub=text("PERSONAL ASSISTANT  /  V0.2",11,MUTED);sub.setGravity(Gravity.CENTER);sub.setLetterSpacing(.13f);add(root,sub,8);
        status=text("●  Assistente pronto",14,MUTED);status.setPadding(dp(16),dp(14),dp(16),dp(14));status.setBackground(shape(PANEL,14));add(root,status,30);
        input=new EditText(this);input.setTextColor(WHITE);input.setHintTextColor(MUTED);input.setHint("Digite um comando…");input.setTextSize(16);input.setPadding(dp(14),dp(12),dp(14),dp(12));input.setBackground(shape(PANEL,14));input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);input.setMinLines(2);add(root,input,16);
        Button execute=button("Executar comando",true);execute.setOnClickListener(v->execute(input.getText().toString()));add(root,execute,10);
        Button mic=button("Falar agora",false);mic.setOnClickListener(v->requestMic(false));add(root,mic,8);
        wakeButton=button("Ativar escuta em segundo plano",false);wakeButton.setOnClickListener(v->{if(WakeService.running||WakeService.starting){stopService(new Intent(this,WakeService.class));refresh();}else requestMic(true);});add(root,wakeButton,8);
        Button overlay=button("Permitir abrir apps em segundo plano",false);
        overlay.setOnClickListener(v->{try{startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,android.net.Uri.parse("package:"+getPackageName())));}catch(Exception e){say("Abra Configurações e autorize exibir sobre outros aplicativos.");}});add(root,overlay,8);
        Button voice=button("Escolher e testar voz",false);voice.setOnClickListener(v->chooseVoice());add(root,voice,8);
        response=text("Aguardando instruções.",16,WHITE);response.setPadding(dp(16),dp(18),dp(16),dp(18));response.setBackground(shape(PANEL,14));add(root,response,20);
        add(root,text("EXPERIMENTE",12,MUTED),24);
        for(String example:new String[]{"Abrir YouTube","Pesquisar Java no Google","Mandar mensagem para Davi: vou chegar atrasado","Tocar Daft Punk no Spotify","Que horas são?"}) { TextView line=text(example,14,WHITE);line.setPadding(dp(12),dp(12),dp(12),dp(12));line.setBackground(shape(PANEL,10));line.setOnClickListener(v->input.setText(example));add(root,line,8); }
        add(root,text("Ative a escuta uma vez e saia do aplicativo. Diga Metatron, aguarde o sinal e fale o comando. Autorize abrir apps em segundo plano para execução direta. O Android pode interromper o microfone; o reconhecimento local precisa do idioma português.",12,MUTED),20);
        tts=new TextToSpeech(this,code->{ if(code==TextToSpeech.SUCCESS && tts!=null){ttsReady=VoiceOutput.configure(this,tts);} });
        readIntent(getIntent());
    }
    private int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private TextView text(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);return t;}
    private GradientDrawable shape(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private Button button(String s,boolean primary){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextSize(15);b.setTextColor(primary?BG:WHITE);b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x33aaaaaa),shape(primary?WHITE:PANEL,14),null));b.setMinHeight(dp(48));return b;}
    private void add(LinearLayout r,View v,int top){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(top);r.addView(v,p);}
    @Override protected void onResume(){super.onResume();active=this;refresh();}
    @Override protected void onPause(){if(active==this)active=null;super.onPause();}
    @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);readIntent(i);}
    private void readIntent(Intent i){String s=i.getStringExtra("review_command");if(s!=null && s.length()<=2000){input.setText(s);response.setText("Revise o comando e toque em Executar.");i.removeExtra("review_command");}}
    void refresh(){if(status==null)return;status.setText(WakeService.running?"●  Escuta local experimental ativa":"●  Assistente pronto");wakeButton.setText(WakeService.running?"Desativar escuta":"Ativar escuta experimental");}
    void receiveWake(String s){input.setText(s);response.setText("Comando detectado.");execute(s);}
    private void execute(String s){if(s.trim().isEmpty()){say("Digite ou fale um comando.");return;}Actions.run(this,Command.parse(s),this::say);}
    private void chooseVoice(){
        if(!ttsReady||tts==null){say("Instale os dados de voz em português brasileiro nas configurações do Android.");return;}
        java.util.List<android.speech.tts.Voice> voices=VoiceOutput.available(tts);
        if(voices.isEmpty()){say("Nenhuma voz offline em português brasileiro está instalada.");return;}
        String[] names=new String[voices.size()];for(int i=0;i<names.length;i++)names[i]="Voz "+(i+1)+" · "+voices.get(i).getName();
        new AlertDialog.Builder(this).setTitle("Escolha uma voz masculina pela prévia").setItems(names,(d,i)->{
            VoiceOutput.choose(this,voices.get(i));say("Olá. Eu sou Metatron. Estou pronto para receber suas instruções.");
        }).setNegativeButton("Cancelar",null).show();
    }
    private void say(String s){response.setText(s);if(ttsReady && tts!=null){VoiceOutput.configure(this,tts);WakeService.suppressUntil=SystemClock.elapsedRealtime()+Math.max(2500,s.length()*85L);tts.speak(s,TextToSpeech.QUEUE_FLUSH,null,"response");}}
    void askContacts(Command c){pendingContact=c;requestPermissions(new String[]{Manifest.permission.READ_CONTACTS},CONTACTS);}
    private void requestMic(boolean wake){askingWake=wake;if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},MIC);return;}if(wake) checkNotifications();else manualSpeech();}
    private void checkNotifications(){if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},NOTIFICATIONS);return;}startWake();}
    private void startWake(){if(Build.VERSION.SDK_INT<31 || !android.speech.SpeechRecognizer.isOnDeviceRecognitionAvailable(this)){say("Escuta local não disponível. Use Falar agora. Pode ser necessário instalar o reconhecimento de voz offline em português.");return;}try{startForegroundService(new Intent(this,WakeService.class));status.setText("Iniciando escuta local…");}catch(RuntimeException e){say("Não consegui iniciar o microfone em segundo plano.");}}
    private void manualSpeech(){if(WakeService.running){say("Diga Metatron e depois o comando. A escuta já está ativa.");return;}Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE,"pt-BR").putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true).putExtra(RecognizerIntent.EXTRA_PROMPT,"Fale um comando para Metatron");try{startActivityForResult(i,SPEECH);}catch(ActivityNotFoundException e){say("Nenhum serviço de reconhecimento de voz encontrado.");}}
    @Override protected void onActivityResult(int r,int result,Intent data){super.onActivityResult(r,result,data);if(r==SPEECH&&result==RESULT_OK&&data!=null){ArrayList<String> list=data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);if(list!=null&&!list.isEmpty()){input.setText(list.get(0));execute(list.get(0));}}}
    @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);boolean ok=g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED;if(r==MIC){if(ok){if(askingWake)checkNotifications();else manualSpeech();}else say("Permissão de microfone negada.");}else if(r==CONTACTS){Command c=pendingContact;pendingContact=null;if(ok&&c!=null)Actions.run(this,c,this::say);else say("Permissão de contatos negada. Você pode usar o número com DDD.");}else if(r==NOTIFICATIONS){if(ok)startWake();else say("Ative as notificações para usar a escuta em segundo plano com segurança.");}}
    @Override protected void onDestroy(){if(active==this)active=null;if(tts!=null){tts.stop();tts.shutdown();}super.onDestroy();}
}
