package com.metatron.assistant;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.database.Cursor;
import android.net.Uri;
import android.provider.ContactsContract;
import android.provider.MediaStore;
import java.util.*;

final class Actions {
    interface Feedback { void say(String s); }
    static void run(Context a, Command c, Feedback f) {
        try {
            switch(c.kind) {
                case OPEN: open(a,c.target,f); break;
                case GOOGLE: web(a,"https://www.google.com/search?q="+Uri.encode(c.target),null); f.say("Pesquisa aberta."); break;
                case YOUTUBE: web(a,"https://www.youtube.com/results?search_query="+Uri.encode(c.target),"com.google.android.youtube"); f.say("Resultados abertos no YouTube."); break;
                case SPOTIFY:
                    Intent play=new Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).setPackage("com.spotify.music").putExtra(android.app.SearchManager.QUERY,c.target);
                    if(launch(a,play)) f.say("Pedido de reprodução enviado ao Spotify.");
                    else { web(a,"https://open.spotify.com/search/"+Uri.encode(c.target),"com.spotify.music"); f.say("Pesquisa aberta no Spotify. Escolha a música."); }
                    break;
                case WHATSAPP: contact(a,c,f); break;
                case TIME: f.say("Agora são "+new java.text.SimpleDateFormat("HH:mm",new Locale("pt","BR")).format(new Date())+"."); break;
                case HELP: f.say("Posso abrir aplicativos, pesquisar no Google, preparar mensagens no WhatsApp e procurar músicas."); break;
                default: f.say("Ainda não conheço esse comando. Tente abrir YouTube ou pesquisar no Google.");
            }
        } catch(NeedsReview e) { throw e; } catch(Exception e) { f.say("Não consegui realizar a ação. Confira se o aplicativo está instalado e as permissões estão ativas."); }
    }
    private static boolean launch(Context a,Intent i) { try { if(!(a instanceof Activity)) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); a.startActivity(i); return true; } catch(ActivityNotFoundException | SecurityException e) { return false; } }
    private static void web(Context a,String url,String pkg) {
        Intent i=new Intent(Intent.ACTION_VIEW,Uri.parse(url));
        if(pkg!=null && launch(a,new Intent(i).setPackage(pkg))) return;
        if(!launch(a,i)) throw new ActivityNotFoundException();
    }
    private static void open(Context a,String target,Feedback f) {
        String n=Command.normalize(target); String p=null;
        switch(n) {
            case "youtube": case "you tube": p="com.google.android.youtube"; break;
            case "spotify": p="com.spotify.music"; break;
            case "whatsapp": case "whats app": p="com.whatsapp"; break;
            case "youtube music": p="com.google.android.apps.youtube.music"; break;
            case "google": web(a,"https://www.google.com",null); f.say("Google aberto."); return;
            case "camera": if(launch(a,new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))) { f.say("Câmera aberta."); return; } break;
            case "configuracoes": case "configuracao": if(launch(a,new Intent(android.provider.Settings.ACTION_SETTINGS))) { f.say("Configurações abertas."); return; } break;
        }
        PackageManager pm=a.getPackageManager();
        if(p!=null) { Intent i=pm.getLaunchIntentForPackage(p); if(i==null && p.equals("com.whatsapp")) i=pm.getLaunchIntentForPackage("com.whatsapp.w4b"); if(i!=null && launch(a,i)) {f.say("Abrindo "+target+"."); return;} }
        List<ResolveInfo> apps=pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0);
        List<ResolveInfo> exact=new ArrayList<>(), partial=new ArrayList<>();
        for(ResolveInfo r:apps) {String label=Command.normalize(r.loadLabel(pm).toString()); if(label.equals(n)) exact.add(r); else if(!n.isEmpty() && label.contains(n)) partial.add(r);}
        List<ResolveInfo> found=exact.isEmpty()?partial:exact;
        if(found.isEmpty()) {f.say("Não encontrei o aplicativo "+target+".");return;}
        if(found.size()==1) {openResolved(a,found.get(0),f);return;}
        String[] labels=found.stream().map(r->r.loadLabel(pm).toString()).toArray(String[]::new);
        if(!(a instanceof Activity)) throw new NeedsReview();
        new AlertDialog.Builder(a).setTitle("Escolha o aplicativo").setItems(labels,(d,k)->openResolved(a,found.get(k),f)).setNegativeButton("Cancelar",null).show();
    }
    private static void openResolved(Context a,ResolveInfo r,Feedback f) { Intent i=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClassName(r.activityInfo.packageName,r.activityInfo.name); f.say(launch(a,i)?"Aplicativo aberto.":"Não consegui abrir o aplicativo."); }
    private static void contact(Context a,Command c,Feedback f) {
        String direct=ContactNumbers.international(c.target); if(direct!=null) {confirm(a,c.target,direct,c.message,f); return;}
        if(a.checkSelfPermission(Manifest.permission.READ_CONTACTS)!=PackageManager.PERMISSION_GRANTED) { if(a instanceof MainActivity) ((MainActivity)a).askContacts(c); else throw new NeedsReview(); return; }
        String n=Command.normalize(c.target);
        List<String[]> exact=new ArrayList<>(),partial=new ArrayList<>(); Set<String> seen=new HashSet<>();
        Uri uri=ContactsContract.CommonDataKinds.Phone.CONTENT_URI;
        String[] projection={ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,ContactsContract.CommonDataKinds.Phone.NUMBER,ContactsContract.CommonDataKinds.Phone.NORMALIZED_NUMBER};
        try(Cursor cursor=a.getContentResolver().query(uri,projection,null,null,ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME+" ASC")) {
            if(cursor!=null) while(cursor.moveToNext()) {String name=cursor.getString(0); if(name==null) continue; String key=Command.normalize(name); if(!key.contains(n)) continue; String raw=cursor.getString(2); String phone=ContactNumbers.international(raw); if(phone==null) phone=ContactNumbers.international(cursor.getString(1)); if(phone==null || !seen.add(key+":"+phone)) continue; (key.equals(n)?exact:partial).add(new String[]{name,phone});}
        }
        List<String[]> found=exact.isEmpty()?partial:exact;
        if(found.isEmpty()) { f.say("Não encontrei um número válido para "+c.target+". Confira o nome e o DDD."); return; }
        if(found.size()==1) {String[] x=found.get(0); confirm(a,x[0],x[1],c.message,f);return;}
        String[] labels=found.stream().map(x->x[0]+" · +"+x[1]).toArray(String[]::new);
        if(!(a instanceof Activity)) throw new NeedsReview();
        new AlertDialog.Builder(a).setTitle("Qual contato?").setItems(labels,(d,i)->{String[] x=found.get(i);confirm(a,x[0],x[1],c.message,f);}).setNegativeButton("Cancelar",null).show();
    }
    private static void confirm(Context a,String name,String phone,String message,Feedback f) {
        if(!(a instanceof Activity)) { openWhatsApp(a,phone,message,f); return; }
        new AlertDialog.Builder(a).setTitle("Abrir conversa no WhatsApp").setMessage(name+" · +"+phone+(message.isEmpty()?"":"\n\nMensagem:\n"+message)+"\n\nO envio é confirmado no próprio WhatsApp.").setNegativeButton("Cancelar",null).setPositiveButton("Abrir",(d,w)->{
            openWhatsApp(a,phone,message,f);
        }).show();
    }
    private static void openWhatsApp(Context a,String phone,String message,Feedback f) {
        String url="https://wa.me/"+phone+(message.isEmpty()?"":"?text="+Uri.encode(message)); Intent i=new Intent(Intent.ACTION_VIEW,Uri.parse(url));
        if(launch(a,new Intent(i).setPackage("com.whatsapp")) || launch(a,new Intent(i).setPackage("com.whatsapp.w4b"))) f.say(message.isEmpty()?"Conversa aberta.":"Mensagem preparada. Confira e envie no WhatsApp.");
        else f.say("WhatsApp não encontrado.");
    }
    static final class NeedsReview extends RuntimeException {}
}
