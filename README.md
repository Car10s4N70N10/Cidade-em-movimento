# Cidade em Movimento — versão 1.4

**Novidades da v1.4 (4 consertos pedidos pelo Carlos depois de testar a v1.3):**
1. **Boneco menor:** o sprite agora tem 0,17 da altura da tela (era 0,27) — a caixa de colisão não mudou, só o desenho ficou menor.
2. **Estrada e obstáculos maiores:** a estrada em perspectiva ficou mais larga (ocupa bem mais da tela embaixo) e os obstáculos e as moedas chegam bem maiores quando se aproximam do boneco (escala máxima de 1,0 para 1,6).
3. **Animação do boneco correndo:** agora são 3 frames de corrida (boneco_correndo, boneco_correndo2 e boneco_correndo3, todos com fundo transparente e o mesmo tamanho), trocando a cada 120 ms no ciclo 1-2-3-2 enquanto ele corre no chão. No pulo usa o frame 1 e no deslize o sprite achatado, como antes.
4. **Som consertado:** o jogo calava tudo quando o celular estava em Não Perturbe (lua na barra) — essa trava foi tirada, porque o jogo usa volume de mídia, não de toque. O som agora só respeita o botão ligar/desligar dentro do app. Além disso, os efeitos agora esperam o carregamento terminar (antes os primeiros sons se perdiam), a música subiu de 0,35 para 0,7, os efeitos estão no máximo e os WAVs foram normalizados para o pico perto de 0,95. E tem botão novo **“🔊 TESTAR SOM”** no menu inicial: toca o som de moeda na hora, para conferir se o som está saindo antes de jogar (se não ouvir, aumente o volume de mídia do celular).

**Novidades da v1.3:** o boneco agora é um sprite desenhado no estilo

Jogo Android de corrida infinita 2D da **C.R Software**, para a CR App Store.
Feito no **Android Studio, em projeto Android padrão** (Kotlin, telas em
Views e corrida desenhada com Canvas dentro do próprio app — sem Godot,
sem outro programa de jogos).

**Novidades da v1.3:** o boneco agora é um sprite desenhado no estilo
da referência que o Carlos mandou — menino de cabelo castanho
bagunçado, colete vermelho-laranja sobre camisa branca, calça escura
e tênis vermelhos, correndo de costas — com o fundo branco removido
(transparente), no lugar do boneco desenhado com formas. E o cenário
agora é uma rua de cidade à noite no estilo da foto de referência do
Carlos: lua cheia, prédios dos dois lados com janelas amarelas acesas,
árvores, postes de luz e asfalto escuro, usada como fundo do jogo e
do menu inicial (escurecida). A rua desenhada em perspectiva continua
por cima da foto, alinhada com a rua dela, e a jogabilidade não mudou:
corrida para frente em 3 pistas, som, atualização dentro do app e site
dentro do jogo.

## O que o jogo tem (v1.1)

- **Corrida para frente em 3 pistas:** o personagem corre sozinho pela
  cidade, visto de costas; os obstáculos nascem lá no fundo, pequenos,
  e vão crescendo e descendo conforme chegam perto. O jogo só acaba
  quando ele bate em um obstáculo que chegou na altura dele.
- **Controles de toque, com uma mão só:** arrastar para o lado = trocar
  de pista; tocar na tela = pular (cones e caixas); arrastar para baixo
  = deslizar (barreiras). Carros não dá para pular por cima — tem que
  desviar de pista!
- **Obstáculos da cidade:** carros parados no caminho (vistos de trás),
  cones, caixas e barreiras, misturados nas 3 pistas. O posto de
  combustível é só cenário de fundo, não é obstáculo.
- **Moedas** no caminho, **pontuação** que sobe com a distância e
  **dificuldade crescente:** o jogo vai ficando mais rápido.
- **Som:** efeitos de pulo, moeda, batida, clique e novo recorde, mais
  música de fundo em loop durante a corrida (para na pausa e no fim de
  jogo). Botão de som ligar/desligar no menu inicial e na pausa — a
  escolha fica salva no celular.
- **Recorde salvo no celular** (mesmo fechando o jogo).
- **Telas:** menu inicial, jogo, pausa, fim de partida e Sobre.
- **Site dentro do jogo:** cartão-anúncio clicável do site c.rsoftware New
  na tela inicial e na tela Sobre, levando para
  https://crsoftwarenews.pages.dev
- **Sobre • C.R Software:** marca, e-mail clicável
  (unbrellagames@gmail.com) e link clicável do site.
- **Atualização dentro do app:** quando o celular tem internet, o jogo
  verifica a Release mais recente no GitHub e avisa (veja abaixo).
- Visual da C.R Software: rua de cidade à noite (lua cheia, janelas amarelas acesas), laranja forte, letras grandes, personagem em sprite e cenário de fundo.

## Como jogar

1. Toque em **JOGAR**.
2. **Arraste para o lado** para trocar de pista (são 3: esquerda, centro
   e direita).
3. **Toque na tela** para **pular** (cones e caixas); **arraste para
   baixo** para **deslizar** (barreiras).
4. Desvie dos **carros** trocando de pista — por cima deles não dá para
   pular.
5. Pegue as moedas e desvie dos cones, caixas e barreiras.
6. Bateu em um obstáculo? A partida acaba e aparece a pontuação, as
   moedas e o recorde — toque em **Jogar de novo**.

## Som

- Efeitos de pulo, moeda, batida, clique nos botões e novo recorde, e
  música de fundo leve em loop durante a corrida.
- Botão **“🔊 SOM: LIGADO / 🔇 SOM: DESLIGADO”** no menu inicial e na
  tela de pausa. A escolha fica salva no celular e vale na próxima vez
  que abrir o jogo.
- Botão **“🔊 TESTAR SOM”** no menu inicial: toca o som de moeda na
  hora, para conferir se o som está saindo antes de jogar.
- Desde a v1.4, o modo Não Perturbe (lua) do celular **não** cala mais o
  jogo: o som usa volume de mídia, e só o botão dentro do app
  liga/desliga. Se não ouvir nada, aumente o volume de mídia do celular.
- Se o som falhar, o jogo continua normal — o som nunca trava a corrida.

## Como instalar o APK no celular

1. Envie o arquivo `cidade-em-movimento.apk` para o celular (WhatsApp,
   cabo USB, e-mail etc.).
2. No celular, toque no arquivo para instalar.
3. Se o Android pedir, autorize **“Instalar apps desconhecidos”** para o
   app que você usou para abrir o arquivo (Arquivos, WhatsApp etc.) —
   isso é normal para APK instalado fora da Play Store.
4. Toque em **Instalar** e depois em **Abrir**.

## Atualização dentro do app

Quando o celular tem internet, o jogo verifica sozinho, na abertura, se
saiu uma versão nova na Release do GitHub:

1. Ele consulta `api.github.com/repos/<repositório>/releases/latest` e
   compara a versão da tag com a versão instalada.
2. Se houver versão nova, aparece o aviso **“Nova versão disponível”**
   com os botões **Atualizar** e **Depois**. O jogo **nunca atualiza
   sozinho e escondido**.
3. Tocando em **Atualizar**, ele baixa o APK da Release e abre a tela
   para você tocar em **Instalar**.
4. Na primeira atualização, o Android pede para liberar **“Instalar apps
   desconhecidos”** para o jogo — libere e volte para tocar em
   Atualizar de novo. Isso só acontece uma vez.
5. O botão **“Verificar atualização”** na tela Sobre faz a mesma
   verificação na hora, com mensagem do resultado.
6. **Sem internet ou se o GitHub não responder, o jogo continua normal**
   — a verificação nunca trava o jogo.

### O repositório do jogo no GitHub

O repositório do jogo é https://github.com/Car10s4N70N10/Cidade-em-movimento.
No código, o repositório é uma constante em
`app/src/main/java/com/crsoftware/cidadeemmovimento/UpdateChecker.kt`:

```kotlin
const val UPDATE_REPO = "Car10s4N70N10/Cidade-em-movimento"
```

Quando sair uma Release nova com APK, a verificação de atualização dentro
do app passa a encontrar a versão nova.

> ⚠️ **As imagens (PNG) e os sons (WAV) NÃO estão no GitHub.** O
> GitHub aqui só aceita arquivos de texto, então os PNGs do boneco e do
> cenário (`app/src/main/res/drawable-nodpi/`, `app/src/main/res/mipmap-*/`),
> os WAVs (`app/src/main/res/raw/`) e a keystore (`keystore/`) ficam fora
> do repositório. O projeto **completo**, com imagens, sons e keystore,
> está no zip `cidade-em-movimento-projeto.zip` entregue no chat — use
> esse zip para abrir o projeto completo no Android Studio. Sem os PNGs
> e WAVs, o projeto do GitHub não compila o jogo completo.

**Permissões que a atualização usa** (já no `AndroidManifest.xml`):

- `INTERNET` — para verificar a Release e baixar o APK.
- `ACCESS_NETWORK_STATE` — para só verificar quando tiver internet.
- `REQUEST_INSTALL_PACKAGES` — para o Android permitir instalar a
  atualização baixada (o usuário ainda libera “Instalar apps
  desconhecidos” na primeira vez).

## Como abrir o projeto no Android Studio

1. Descompacte `cidade-em-movimento-projeto.zip` no seu PC.
2. Abra o **Android Studio** → **Open** → selecione a pasta do projeto
   (`cidade-em-movimento`).
3. Aguarde o Android Studio baixar o Gradle e as dependências (precisa
   de internet nessa primeira vez) e sincronizar
   (`Sync Project with Gradle Files`).
4. Conecte o celular com **Depuração USB** ativada (ou crie um emulador)
   e clique em **Run ▶** para instalar e testar.

- Package: `com.crsoftware.cidadeemmovimento` · versionName 1.4
  (versionCode 5) · minSdk 26 (Android 8+) · targetSdk 34
- **Correções da v1.1:** (1) o jogo não começava — a tela do jogo chamava
  o início antes da View ter tamanho e o loop nunca ligava; agora o
  pedido fica pendente e o jogo começa assim que a View fica pronta.
  (2) a colisão batia antes do boneco chegar no obstáculo; agora só bate
  quando o obstáculo chega na altura do boneco e na mesma pista dele.
- Linguagem: Kotlin, telas em Views (XML) e corrida em Canvas
  (`GameView.kt`); lógica do jogo em `GameEngine.kt` (classe pura, com
  testes em `app/src/test/`).
- **Assinatura:** o projeto usa a chave fixa em
  `keystore/cidade-em-movimento.keystore` (configurada no
  `app/build.gradle`), então qualquer build — aqui ou no seu Android
  Studio — sai com a mesma assinatura da v1.

> ⚠️ **A keystore NÃO vai para repositório público (GitHub).** A pasta
> `keystore/` está no zip entregue diretamente ao Carlos, mas, na hora
> de subir o projeto no GitHub, **não suba a keystore** (nem o zip com
> ela). Sem a chave, as próximas versões não instalam por cima da v1 —
> guarde uma cópia em lugar seguro. Há uma cópia de segurança em
> `~/workspace/tools/signing/` neste computador.

## Estrutura rápida

- `app/src/main/java/com/crsoftware/cidadeemmovimento/` — código
  (telas: `MainActivity`, `GameActivity`, `SobreActivity`; jogo:
  `GameView.kt`, `GameEngine.kt`; som: `SoundManager.kt`; marca e
  links: `Util.kt`; atualização: `UpdateChecker.kt`)
- `app/src/main/res/raw/` — sons do jogo, gerados no próprio projeto
  (`pulo`, `moeda`, `batida`, `clique`, `recorde` e `musica` em loop)
- `app/src/test/java/com/crsoftware/cidadeemmovimento/GameEngineTest.kt`
  — testes da lógica do jogo (pulo, deslize, colisão, moedas, pontos,
  dificuldade e comparação de versão da atualização)
- `app/src/main/res/layout/` e `app/src/main/res/drawable/` — telas e
  o visual (cartões, botões, cartão-anúncio do site)
- `app/src/main/res/mipmap-*dpi/` — ícone do jogo (corredor branco em
  fundo laranja)
- `keystore/` — chave de assinatura fixa do jogo (não apague e não
  suba para o GitHub)
