import math, struct, subprocess, wave
from pathlib import Path

out=Path("app/src/main/assets/metatron-audio")
out.mkdir(parents=True,exist_ok=True)
phrases={
    "intro":"Olá. Eu sou Metatron. Estou pronto para receber suas instruções.",
    "open":"Certo. Abrindo.",
    "youtube":"Resultados abertos no YouTube.",
    "spotify_play":"Pedido de reprodução enviado ao Spotify.",
    "spotify_search":"Pesquisa aberta no Spotify. Escolha a música.",
    "message":"Mensagem preparada. Confira e envie no WhatsApp.",
    "chat":"Conversa aberta.",
    "not_found":"Não encontrei o aplicativo ou contato solicitado.",
    "review":"Preciso que você revise esse comando na notificação.",
    "unknown":"Ainda não conheço esse comando.",
    "help":"Posso abrir aplicativos, pesquisar e preparar mensagens.",
    "permission":"Confira as permissões do aplicativo.",
    "error":"Não consegui realizar a ação.",
    "ready":"Estou pronto.",
    "command":"Digite ou fale um comando.",
    "time":"Agora são",
    "hours":"horas e",
    "minutes":"minutos.",
}
for i in range(60):
    phrases[f"num_{i}"]=str(i)
for name,text in phrases.items():
    subprocess.run(["espeak-ng","-v","pt-br+m3","-p","24","-s","150","-w",str(out/f"{name}.wav"),text],check=True)

# Original activation signature: two rising, low electronic tones, softly enveloped.
rate=24000
with wave.open(str(out/"wake.wav"),"wb") as wav:
    wav.setparams((1,2,rate,0,"NONE","not compressed"))
    samples=[]
    for i in range(int(rate*.28)):
        t=i/rate
        j=t if t<.12 else t-.14
        if j<0 or j>.12:
            value=0
        else:
            f=360 if t<.12 else 540
            env=math.sin(math.pi*j/.12)**2
            value=env*(math.sin(2*math.pi*f*j)+.20*math.sin(2*math.pi*2*f*j))*.24
        samples.append(struct.pack("<h",int(value*32767)))
    wav.writeframes(b"".join(samples))
