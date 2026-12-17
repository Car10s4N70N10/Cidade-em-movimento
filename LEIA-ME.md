# Cidade em Movimento — Godot (v3.0, endless runner 3D)

Evolucao profissional pedida pelo Carlos em 17/12/2026, sobre a v2.0
(codigo 2D preservado em `backup-v2/main_v2.gd.txt`, fora do APK).

## O que entrou na v3.0
- Personagem humano 3D animado (~1,72 m, cabelo/roupa/rosto) com
  animacoes Run, Jump, Roll (deslize) e Death (colisao); velocidade da
  corrida sincronizada com a velocidade do jogo.
- Veiculos proporcionais em escala real (faixas de 3,5 m): popular
  3,9 m, sedan 4,7 m, SUV 4,6 m, caminhonete 5,3 m, onibus 10,5 m e
  caminhao, com rodas/pneus/calotas, vidros, farois, lanternas,
  retrovisores e para-choques.
- Estrada de 3 faixas com acostamento/calçada, faixas tracejadas,
  linhas de borda, sombras e iluminacao (sol + ceu procedural).
- Cidade 3D: predios de alturas variadas, arvores, postes com luz,
  placas de transito, segmentos reciclados com variacao.
- Jogabilidade da v2.0 preservada: desviar, moedas, distancia,
  pontuacao, colisao, pulo, deslize, velocidade e dificuldade
  progressivas (sempre uma pista livre), recorde salvo.
- Interface: HUD moedas/distancia/pontos, pausa, menu inicial,
  game over com reiniciar/menu, marca C.R Software, e-mail
  unbrellagames@gmail.com e portal https://crsoftwarenews.pages.dev
  clicaveis. Controles por deslize/toque e teclado (setas/WASD).
- Mesmo package `com.crsoftware.cidadeemmovimento`, versionCode 8,
  assinado com a mesma chave da v1.5/v2.0: instala por cima.

## Modelos e licencas (CC0)
- Personagem: Quaternius "Casual Female" (Ultimate Animated
  Characters), CC0 — https://quaternius.com
- Predios/arvores/moeda/caminhao: Kenney (City Builder, 3D Platformer,
  Racing starter kits), CC0 — https://kenney.nl
- Veiculos de passeio/onibus: modelados no codigo (`main.gd`) com
  perfil extrudado e pecas detalhadas, em dimensoes reais.
- CR Ads ainda nao entrou na versao Godot (menu traz marca e portal).

## Como exportar de novo
Godot 4.8 em `~/workspace/tools/godot/` (ver LEIA-ME-godot.md la).
Chave pela variavel de ambiente `GODOT_ANDROID_KEYSTORE_RELEASE_PATH`
/ `_USER` / `_PASSWORD` (nunca escrever a senha no projeto).
Previa: rodar com `-- preview` salva PNG em user://.
