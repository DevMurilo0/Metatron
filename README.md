# METATRON v0.3.0

Assistente Android em português brasileiro.

## Escuta silenciosa
A escuta usa AudioRecord com Vosk 0.3.47 e o modelo pequeno de português (31 MB, Apache 2.0), integrados ao APK. Não chama o reconhecedor do sistema em ciclos e não precisa baixar idiomas no aparelho. Ative a escuta uma vez; diga Metatron e aguarde o som original de ativação, depois dê o comando em até 15 segundos. Também aceita a frase completa. O modelo pequeno pode confundir o nome: algumas transcrições fonéticas são aceitas. O microfone permanece ativo com notificação visível; o Android pode interrompê-lo, especialmente com tela bloqueada, parada forçada ou disputa pelo microfone. Não grava arquivos nem envia áudio a um servidor.

## Voz masculina
Respostas faladas com clipes de voz sintética masculina e grave, gerados no CI com eSpeak NG em português do Brasil (variante m3). Não depende do TTS do sistema. Respostas dinâmicas de aplicativos/contatos usam confirmações faladas genéricas; a hora é composta por clipes de números. Texto completo permanece na interface. Voz sintética pode soar robótica. Som de ativação original de duas notas, gerado pelo script; toca somente quando a palavra de ativação ou botão de comando é aceito. Reconhecimento manual, se a escuta estiver desligada, ainda usa a caixa de voz Android.

## Permissões e bateria
Autorize microfone, notificações e opcionalmente abrir apps em segundo plano. O serviço usa wake lock, portanto pode consumir bateria. Se contato for ambíguo ou tela bloqueada, revise na notificação. Envio de WhatsApp continua confirmado no WhatsApp.

## Build
JDK 17, Gradle 8.9, SDK 35, eSpeak NG, curl, unzip e Python 3. Execute bash scripts/prepare_assets.sh antes de gradle :app:assembleDebug. GitHub Actions gera os recursos, testa o interpretador, compila, verifica a assinatura e publica APK de debug. Chave pode mudar entre builds. Modelo e clipes gerados não são versionados.

Vosk: https://alphacephei.com/vosk/models
eSpeak NG: https://github.com/espeak-ng/espeak-ng
