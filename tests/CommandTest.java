import com.metatron.assistant.Command;
import com.metatron.assistant.ContactNumbers;
import static com.metatron.assistant.Command.Kind.*;
public class CommandTest {
    private static int count;
    static void check(boolean b,String label){if(!b)throw new AssertionError(label);count++;}
    static void cmd(String phrase,Command.Kind kind,String target,String message){Command c=Command.parse(phrase);check(c.kind==kind && c.target.equals(target) && c.message.equals(message),phrase+" => "+c.kind+" / "+c.target+" / "+c.message);}
    public static void main(String[] args){
        cmd("Metatron, abrir YouTube",OPEN,"YouTube","");
        cmd("Ei, Metátron, abra o WhatsApp!",OPEN,"WhatsApp","");
        cmd("Pesquisar Java no Google",GOOGLE,"Java","");
        cmd("Pesquisar no Google por Java",GOOGLE,"Java","");
        cmd("Mandar mensagem para Davi",WHATSAPP,"Davi","");
        cmd("Mande para Davi que vou chegar atrasado",WHATSAPP,"Davi","vou chegar atrasado");
        cmd("Mandar a seguinte mensagem para Davi quero que você mande Olá, Davi!",WHATSAPP,"Davi","Olá, Davi!");
        cmd("Enviar mensagem para Maria Silva: Até amanhã!",WHATSAPP,"Maria Silva","Até amanhã!");
        cmd("Abra a conversa com Davi",WHATSAPP,"Davi","");
        cmd("Toque Bohemian Rhapsody no Spotify",SPOTIFY,"Bohemian Rhapsody","");
        cmd("Pesquisar Daft Punk no YouTube",YOUTUBE,"Daft Punk","");
        cmd("Que horas são?",TIME,"","");
        cmd("Metatron",HELP,"","");
        cmd("Teste sem comando",UNKNOWN,"Teste sem comando","");
        check(Command.hasWake("Oi Metatron!"),"wake");check(!Command.hasWake("O nome é Metatron"),"wake false");
        check("5581991234567".equals(ContactNumbers.international("(81) 99123-4567")),"BR");
        check("351912345678".equals(ContactNumbers.international("+351 912345678")),"PT");
        check(ContactNumbers.international("99123-4567")==null,"missing DDD");
        check(ContactNumbers.international("Davi")==null,"not phone");
        check(Command.hasWake("meta trono"),"phonetic wake");
        cmd("meta tron abrir YouTube",OPEN,"YouTube","");
        check(!Command.hasWake("meta de vendas"),"ordinary phrase");
        System.out.println(count+" testes passaram.");
    }
}
