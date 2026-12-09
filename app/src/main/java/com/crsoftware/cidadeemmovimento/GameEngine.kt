package com.crsoftware.cidadeemmovimento

import kotlin.math.max
import kotlin.random.Random

/**
 * Lógica pura do jogo (sem nada de Android): dá para testar com JUnit.
 *
 * Corrida PARA FRENTE, igual Subway Surfers: o boneco é visto de costas,
 * no centro embaixo da tela, correndo para dentro da tela. São 3 pistas
 * (esquerda, centro, direita). Os obstáculos e as moedas nascem lá no
 * fundo (z grande, pequenos) e vêm em direção ao boneco (z diminui).
 * Só há colisão quando o obstáculo CHEGA na altura do boneco (z perto
 * de zero) e está na mesma pista dele.
 *
 * z = distância à frente do boneco, em "metros" do jogo. z = 0 é o boneco.
 */
class GameEngine(val width: Float, val height: Float, private val random: Random = Random.Default) {

    enum class TipoObstaculo { CARRO, CONE, CAIXA, BARREIRA }
    enum class EventoSom { PULO, MOEDA, BATIDA }

    data class Obstaculo(var z: Float, val pista: Int, val tipo: TipoObstaculo, val cor: Int = 0xFFD64541.toInt())
    data class Moeda(var z: Float, val pista: Int, var pega: Boolean = false, val alturaPx: Float = 0f)

    /** Eventos para som (a View repassa para o SoundManager). Nulo = sem som. */
    var aoEventoSonoro: ((EventoSom) -> Unit)? = null

    companion object {
        /** Distância em que obstáculos e moedas nascem (lá no fundo). */
        const val Z_MAX = 60f
    }

    // ---- Estado ----
    var rodando: Boolean = false
    var pausado: Boolean = false
    var fimDeJogo: Boolean = false

    var velocidade: Float = 0f
    var distancia: Float = 0f
    var moedas: Int = 0
    var tempo: Float = 0f

    /** Pontos: distância + 5 por moeda. */
    val pontos: Int
        get() = (distancia / 2f).toInt() + moedas * 5

    // ---- Jogador ----
    var pista: Int = 1              // 0 = esquerda, 1 = centro, 2 = direita
    var pistaVisual: Float = 1f     // vai deslizando até a pista (para o desenho)
    var jogadorY: Float = 0f        // altura do pulo acima do chão (0 = no chão)
    var velocidadeY: Float = 0f
    var deslizando: Boolean = false
    private var tempoDeslize: Float = 0f
    var faseCorrida: Float = 0f     // anima as pernas do personagem

    val chaoY: Float get() = height * 0.88f
    // v1.3: o horizonte subiu para 0.52 para alinhar com o cenário de
    // fundo (foto de rua à noite): a rua da foto some no ponto de fuga
    // por volta da metade da tela, e a nossa rua desenhada começa ali.
    // Antes era 0.30 (céu de pôr do sol desenhado); mudar só este valor
    // desloca o Y dos objetos — a lógica de colisão e de pistas não muda.
    val horizonteY: Float get() = height * 0.52f
    val noChao: Boolean get() = jogadorY <= 0f

    private val gravidade: Float get() = height * 3.4f
    private val velocidadePulo: Float get() = height * 1.35f
    private val velocidadeInicial: Float get() = 14f
    private val velocidadeMaxima: Float get() = 26f

    /** Altura do pulo que limpa cada obstáculo (em pixels da tela). */
    val alturaLimiteCone: Float get() = height * 0.09f
    val alturaLimiteCaixa: Float get() = height * 0.15f

    val obstaculos = mutableListOf<Obstaculo>()
    val moedasNaTela = mutableListOf<Moeda>()

    private var proximoSpawnEm: Float = 25f

    fun iniciar() {
        rodando = true
        pausado = false
        fimDeJogo = false
        velocidade = velocidadeInicial
        distancia = 0f
        moedas = 0
        tempo = 0f
        pista = 1
        pistaVisual = 1f
        jogadorY = 0f
        velocidadeY = 0f
        deslizando = false
        tempoDeslize = 0f
        obstaculos.clear()
        moedasNaTela.clear()
        proximoSpawnEm = 25f
    }

    fun pausar() { if (rodando && !fimDeJogo) pausado = true }
    fun continuar() { if (rodando && !fimDeJogo) pausado = false }

    /** Arrastar para a esquerda (-1) ou direita (+1): troca de pista. */
    fun trocarPista(direcao: Int) {
        if (!rodando || pausado || fimDeJogo) return
        val nova = (pista + direcao).coerceIn(0, 2)
        if (nova != pista) pista = nova
    }

    /** Tocar na tela: pula (só se estiver no chão). */
    fun pular() {
        if (!rodando || pausado || fimDeJogo) return
        if (noChao) {
            deslizando = false
            tempoDeslize = 0f
            velocidadeY = velocidadePulo
            aoEventoSonoro?.invoke(EventoSom.PULO)
        }
    }

    /** Arrastar para baixo: desliza (no chão) ou mergulha (no ar). */
    fun deslizar() {
        if (!rodando || pausado || fimDeJogo) return
        if (noChao) {
            deslizando = true
            tempoDeslize = 0.75f
        } else {
            // no ar: desce rápido
            velocidadeY = -height * 1.2f
        }
    }

    // ---- Perspectiva (matemática pura, usada pela View para desenhar) ----
    /** t: 0 = lá no fundo, 1 = no boneco. */
    private fun tDeZ(z: Float): Float = (1f - z / Z_MAX).coerceIn(0f, 1f)

    /** Fator de tamanho: 0,10 lá no fundo até 1,6 no boneco (v1.4: a
     *  estrada e os obstáculos ficavam minúsculos perto do boneco, então
     *  o máximo subiu de 1,0 para 1,6 — carros, cones, caixas, barreiras
     *  e moedas chegam GRANDES na altura do boneco). */
    fun escala(z: Float): Float {
        val t = tDeZ(z)
        return 0.10f + 1.50f * t * t
    }

    /** Y do chão na tela para um objeto a distância z. */
    fun yDoChao(z: Float): Float {
        val t = tDeZ(z)
        return horizonteY + (chaoY - horizonteY) * t * t
    }

    /** X do centro de uma pista (0, 1 ou 2, aceita valor com casa decimal para animar). */
    fun xDaPista(pistaF: Float, z: Float): Float {
        val t = tDeZ(z)
        // v1.4: estrada mais larga — topo 0,09 e base 0,60 da largura
        // (antes 0,05 e 0,45), para a rua ocupar bem mais da tela embaixo.
        val meiaRua = width * (0.09f + 0.51f * t * t)
        return width / 2f + (pistaF - 1f) * meiaRua * 2f / 3f
    }

    // ---- Colisão ----
    /**
     * CORREÇÃO v1.1: só bate quando o obstáculo CHEGOU na altura do boneco
     * (z perto de zero) E está na mesma pista. Antes a caixa era o
     * retângulo cheio e o jogo batia antes do boneco chegar no obstáculo.
     * - CARRO: alto demais, não dá para pular por cima — tem que desviar.
     * - CONE/CAIXA: passa pulando por cima (jogadorY acima do limite).
     * - BARREIRA: passa deslizando por baixo.
     */
    fun bateu(): Boolean {
        return obstaculos.any { o ->
            if (o.z < -1.2f || o.z > 1.6f) return@any false
            if (o.pista != pista) return@any false
            when (o.tipo) {
                TipoObstaculo.CARRO -> true
                TipoObstaculo.CONE -> jogadorY < alturaLimiteCone
                TipoObstaculo.CAIXA -> jogadorY < alturaLimiteCaixa
                TipoObstaculo.BARREIRA -> !deslizando
            }
        }
    }

    fun update(dt: Float) {
        if (!rodando || pausado || fimDeJogo) return
        val dtSeguro = dt.coerceIn(0f, 0.05f)
        tempo += dtSeguro

        // Dificuldade: fica mais rápido com o tempo.
        velocidade = minOf(velocidadeMaxima, velocidadeInicial + tempo * 0.35f)
        distancia += velocidade * dtSeguro
        faseCorrida += dtSeguro * (6f + velocidade * 0.4f)

        // A pista visual vai deslizando até a pista atual.
        pistaVisual += (pista - pistaVisual) * minOf(1f, dtSeguro * 14f)

        // Física do pulo.
        if (!noChao || velocidadeY > 0f) {
            velocidadeY -= gravidade * dtSeguro
            jogadorY += velocidadeY * dtSeguro
            if (jogadorY <= 0f) {
                jogadorY = 0f
                velocidadeY = 0f
            }
        }
        // Tempo do deslize.
        if (deslizando) {
            tempoDeslize -= dtSeguro
            if (tempoDeslize <= 0f) deslizando = false
        }

        // Criar obstáculos e moedas.
        if (distancia >= proximoSpawnEm) {
            spawnLinha()
            val gap = 16f + random.nextFloat() * 10f
            proximoSpawnEm = distancia + gap
        }

        // O mundo vem em direção ao boneco (z diminui).
        val dz = velocidade * dtSeguro
        obstaculos.forEach { it.z -= dz }
        moedasNaTela.forEach { it.z -= dz }
        obstaculos.removeAll { it.z < -3f }
        moedasNaTela.removeAll { it.z < -3f || it.pega }

        // Pegar moedas: mesma pista, perto do boneco e na altura certa.
        moedasNaTela.forEach { m ->
            if (!m.pega && m.pista == pista && m.z in -1.5f..1.5f &&
                kotlin.math.abs(jogadorY - m.alturaPx) < height * 0.07f
            ) {
                m.pega = true
                moedas++
                aoEventoSonoro?.invoke(EventoSom.MOEDA)
            }
        }

        // Bateu? Fim de jogo.
        if (bateu()) {
            fimDeJogo = true
            rodando = false
            aoEventoSonoro?.invoke(EventoSom.BATIDA)
        }
    }

    private val coresCarro = listOf(
        0xFFD64541.toInt(), 0xFF2E6FB7.toInt(), 0xFF3AA655.toInt(),
        0xFFF2C230.toInt(), 0xFF8E44AD.toInt()
    )

    private fun tipoAleatorio(): TipoObstaculo {
        return when (random.nextInt(100)) {
            in 0..29 -> TipoObstaculo.CARRO
            in 30..54 -> TipoObstaculo.CONE
            in 55..74 -> TipoObstaculo.CAIXA
            else -> TipoObstaculo.BARREIRA
        }
    }

    /** Uma "linha" do jogo: 1 ou 2 obstáculos em pistas diferentes, e às vezes moedas numa pista livre. */
    private fun spawnLinha() {
        val sorteio = random.nextInt(100)
        val pistas = listOf(0, 1, 2).shuffled(random)
        val ocupadas = mutableListOf<Int>()
        val qtd = when {
            sorteio < 55 -> 1
            sorteio < 85 -> 2
            else -> 0
        }
        repeat(qtd) { i ->
            val pista = pistas[i]
            val tipo = tipoAleatorio()
            val cor = if (tipo == TipoObstaculo.CARRO) coresCarro.random(random) else 0xFFD64541.toInt()
            obstaculos.add(Obstaculo(Z_MAX, pista, tipo, cor))
            ocupadas.add(pista)
        }
        // Moedas numa pista livre (fileira no chão ou arco na altura do pulo).
        if (random.nextFloat() < 0.55f) {
            val livre = (listOf(0, 1, 2) - ocupadas.toSet()).random(random)
            val arco = random.nextBoolean()
            val altura = if (arco) height * 0.18f else 0f
            for (i in 0 until 3) {
                moedasNaTela.add(Moeda(Z_MAX + i * 2.5f, livre, false, altura))
            }
        }
    }
}
