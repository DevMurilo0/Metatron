# METATRON

Assistente pessoal Android, em português brasileiro. Versão 0.1.0.

## Funcionalidades
- Interface nativa em preto e branco, comando por texto e voz e respostas faladas.
- Interpretador local por regras, sem API de IA ou mensalidade.
- Abertura de aplicativos, pesquisas Google e YouTube, reprodução ou busca Spotify.
- Contatos locais com seleção em caso de nomes duplicados. WhatsApp abre a conversa com a mensagem preenchida; confirme o envio no WhatsApp.
- Escuta experimental com a palavra Metatron, via serviço de primeiro plano e reconhecimento local Android 12+. Fora do app, é necessário tocar na notificação para revisar e executar.

## Instalação
Android 8+; Android 12+ com reconhecimento local compatível para escuta experimental. A escuta pode ser interrompida pelo Android ou pelo serviço de reconhecimento. O reconhecimento manual depende do provedor instalado e pode usar internet. Não há servidor próprio de áudio ou contatos.

Em Actions > Build Android APK > execução concluída > Artifacts, baixe Metatron-APK, extraia o ZIP e instale o APK. Este é um APK de debug; a chave de assinatura pode variar entre builds.

## Build local
JDK 17, Gradle 8.9, Android SDK 35 e Build Tools 34.0.0.
Execute bash tests/run.sh e gradle :app:assembleDebug.
O APK fica em app/build/outputs/apk/debug/app-debug.apk.

## Limitações
A execução no aparelho, a escuta contínua e as integrações externas requerem validação. Não é um LLM, nem um assistente padrão do Android. Futuramente: detector dedicado de palavra-chave, integração de mídia e agente autenticado para Linux/Codex.
