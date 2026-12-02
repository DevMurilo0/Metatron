package com.metatron.assistant;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.*;

/** Pure local command interpreter. No remote model or API key. */
public final class Command {
    public enum Kind { OPEN, GOOGLE, WHATSAPP, YOUTUBE, SPOTIFY, TIME, HELP, UNKNOWN }
    public final Kind kind;
    public final String target, message;
    private Command(Kind k, String t, String m) { kind=k; target=t; message=m; }
    static Command of(Kind k, String t) { return new Command(k,t,""); }
    public static String normalize(String s) { return Normalizer.normalize(s,Normalizer.Form.NFD).replaceAll("\\p{M}+","").toLowerCase(Locale.ROOT).trim(); }
    private static final String WAKE="(?iu)^\\s*(?:oi[ ,]+|ei[ ,]+)?(?:met[aá]tr[oó]n|metatrom|metatrão|meta\\s+tr[oó]n(?:o)?|meta\\s+tr[ãa]o|meta\\s+trom|meta\\s+tom)\\b[\\s,:;.!-]*";
    public static boolean hasWake(String s) { return Pattern.compile(WAKE).matcher(s).find(); }
    public static String stripWake(String s) { return s.replaceFirst(WAKE, "").trim(); }
    private static Matcher match(String regex, String s) { return Pattern.compile(regex,Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE).matcher(s); }
    public static Command parse(String raw) {
        String s=stripWake(raw).trim().replaceFirst("(?iu)^por favor[, ]+", "");
        if(s.isEmpty()) return of(Kind.HELP, "");
        Matcher m=match("^(?:mande|manda|mandar|envie|enviar|escreva|escrever)\\s+(?:(?:a\\s+)?(?:seguinte\\s+)?mensagem\\s+)?(?:para|pra|pro)\\s+(.+?)(?:(?:\\s*[:,]\\s*|\\s+(?:dizendo(?: que)?|que|com a mensagem|quero que (?:voc[eê] )?mande)\\s+)(.+))?$",s);
        if(m.matches()) return new Command(Kind.WHATSAPP,m.group(1).trim(),m.group(2)==null?"":m.group(2).trim());
        m=match("^(?:abra|abrir|abre)\\s+(?:a\\s+)?(?:conversa|chat)\\s+(?:com|de|do|da)\\s+(.+)$",s);
        if(m.matches()) return of(Kind.WHATSAPP,m.group(1).trim());
        m=match("^(?:toque|tocar|toca|reproduza|reproduzir|coloque|colocar|pesquise|pesquisar|procure|procurar)\\s+(.+?)\\s+(?:no|na|em)\\s+(spotify|youtube(?: music)?|google)[.!]?$",s);
        if(m.matches()) { String platform=normalize(m.group(2)); return of(platform.equals("spotify")?Kind.SPOTIFY:platform.equals("google")?Kind.GOOGLE:Kind.YOUTUBE,m.group(1).trim()); }
        m=match("^(?:pesquise|pesquisar|pesquisa|procure|procurar|busque|buscar)\\s+(?:(?:no google|na internet)\\s+(?:por\\s+)?)?(.+)$",s);
        if(m.matches()) return of(Kind.GOOGLE,m.group(1).trim());
        m=match("^(?:toque|tocar|toca|reproduza|reproduzir|coloque|colocar)\\s+(.+)$",s);
        if(m.matches()) return of(Kind.SPOTIFY,m.group(1).trim());
        m=match("^(?:abra|abrir|abre|inicie|iniciar|execute)\\s+(?:(?:o|a|os|as)\\s+)?(.+)$",s);
        if(m.matches()) return of(Kind.OPEN,m.group(1).trim().replaceFirst("[.!?]+$",""));
        String n=normalize(s).replaceFirst("[.!?]+$","");
        if(n.matches("(?:que horas sao|qual (?:e )?a hora|me diga as horas)")) return of(Kind.TIME, "");
        if(n.matches("(?:ajuda|comandos|o que voce faz)")) return of(Kind.HELP, "");
        return of(Kind.UNKNOWN,s);
    }
}
