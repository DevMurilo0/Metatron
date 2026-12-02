# METATRON v0.2.0

Assistente Android em português brasileiro.

## Escuta
Ative a escuta no aplicativo uma vez. O serviço com notificação permanece ao sair do aplicativo. Diga Metatron, aguarde o sinal sonoro e fale o comando em até 15 segundos; ou fale tudo junto. O reconhecimento é local e requer Android 12+ e um provedor offline compatível com pt-BR. Sem reconhecimento local, use o comando manual. O microfone não grava arquivos nem envia áudio a servidor próprio. O serviço mantém a CPU acordada enquanto ativo, podendo consumir bateria. Pare pela notificação. O Android pode interromper o serviço, especialmente após reinício, parada forçada ou uso do microfone por outros apps.

## Execução em segundo plano
Conceda a permissão opcional de exibição sobre outros aplicativos para abrir apps diretamente quando o dispositivo estiver desbloqueado. Sem a permissão ou quando houver ambiguidade de contato/aplicativo ou tela bloqueada, revise na notificação. Mensagens WhatsApp são preenchidas, mas não enviadas automaticamente.

## Voz
O app usa uma voz pt-BR local e privilegia identificadores explicitamente masculinos. Se não houver identificação de gênero, usa tom mais grave. Escolha a voz masculina pela prévia no botão Escolher e testar voz. Android não fornece gênero padronizado; instale vozes adicionais no mecanismo de síntese se necessário.

## APK
Releases contém o APK de debug. Builds podem ter chaves de assinatura diferentes; caso Android rejeite a atualização, desinstale a versão anterior primeiro. Android 8+ para comandos manuais. Testes: bash tests/run.sh; build: gradle :app:assembleDebug (JDK 17, SDK 35, Gradle 8.9).

A escuta contínua ainda é experimental e depende do dispositivo. Não é um detector dedicado de baixa potência nem um assistente padrão do sistema.
