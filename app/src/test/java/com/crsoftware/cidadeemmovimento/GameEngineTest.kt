package com.crsoftware.cidadeemmovimento

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Testes da lógica do jogo (pura, sem Android): corrida para frente em
 * 3 pistas, pulo, deslize, colisão só quando o obstáculo chega, moedas,
 * pontos, dificuldade e eventos de som.
 */
class GameEngineTest {

    private fun engine(seed: Int = 42) = GameEngine(1080f, 1920f, Random(seed))

    /** Avança o jogo em passos de 0,05 s (o update limita o dt a 0,05). */
    private fun avancar(e: GameEngine, segundos: Float) {
        val passos = (segundos / 0.05f).toInt()
        repeat(passos) { e.update(0.05f) }
    }

    @Test
    fun `pontos comecam em zero e crescem com a distancia`() {
        val e = engine()
        e.iniciar()
        assertEquals(0, e.pontos)
        avancar(e, 1f)
        assertTrue(e.pontos > 0)
        val pontos1s = e.pontos
        avancar(e, 1f)
        assertTrue(e.pontos > pontos1s)
    }

    @Test
    fun `velocidade aumenta com o tempo`() {
        val e = engine()
        e.iniciar()
        val v0 = e.velocidade
        avancar(e, 5f)
        assertTrue(e.velocidade > v0)
    }

    @Test
    fun `pulo sobe e volta ao chao`() {
        val e = engine()
        e.iniciar()
        e.pular()
        assertTrue(e.jogadorY > 0f || e.velocidadeY > 0f)
        var noAr = false
        repeat(60) { // 1 segundo de jogo (o pulo dura ~0,8 s)
            e.update(1f / 60f)
            if (e.jogadorY > 0f) noAr = true
        }
        assertTrue("o personagem chegou a sair do chão", noAr)
        assertTrue("o personagem voltou ao chão", e.noChao)
        assertEquals(0f, e.jogadorY, 0.001f)
    }

    @Test
    fun `nao pula duas vezes no ar`() {
        val e = engine()
        e.iniciar()
        e.pular()
        e.update(0.05f)
        val vyNoAr = e.velocidadeY
        e.pular()
        assertEquals(vyNoAr, e.velocidadeY, 0.001f)
    }

    @Test
    fun `deslize dura pouco e termina sozinho`() {
        val e = engine()
        e.iniciar()
        e.deslizar()
        assertTrue(e.deslizando)
        avancar(e, 1f) // 1 segundo de jogo
        assertFalse(e.deslizando)
    }

    @Test
    fun `troca de pista para os lados e nao passa das bordas`() {
        val e = engine()
        e.iniciar()
        assertEquals(1, e.pista) // começa no centro
        e.trocarPista(-1)
        assertEquals(0, e.pista)
        e.trocarPista(-1) // já na esquerda, fica nela
        assertEquals(0, e.pista)
        e.trocarPista(1)
        e.trocarPista(1)
        assertEquals(2, e.pista)
        e.trocarPista(1) // já na direita, fica nela
        assertEquals(2, e.pista)
    }

    @Test
    fun `obstaculo longe nao bate`() {
        val e = engine()
        e.iniciar()
        // Carro na mesma pista, mas ainda lá no fundo (z = 30).
        e.obstaculos.add(GameEngine.Obstaculo(30f, 1, GameEngine.TipoObstaculo.CARRO))
        assertFalse("longe, ainda não pode bater", e.bateu())
        avancar(e, 0.5f) // anda um pouco, o carro continua longe
        assertFalse("ainda longe, o jogo continua", e.fimDeJogo)
    }

    @Test
    fun `obstaculo em outra pista nao bate mesmo chegando`() {
        val e = engine()
        e.iniciar()
        e.obstaculos.add(GameEngine.Obstaculo(0.5f, 0, GameEngine.TipoObstaculo.CARRO))
        assertFalse("outra pista, não bate", e.bateu())
    }

    @Test
    fun `carro chegando na mesma pista bate ate pulando`() {
        val e = engine()
        e.iniciar()
        e.obstaculos.add(GameEngine.Obstaculo(0.5f, 1, GameEngine.TipoObstaculo.CARRO))
        assertTrue("carro na pista, bate em pé", e.bateu())
        // Pulando alto: do carro não dá para passar por cima.
        e.jogadorY = e.height * 0.3f
        assertTrue("carro é alto demais para pular por cima", e.bateu())
    }

    @Test
    fun `cone e caixa batem em pe mas nao no pulo alto`() {
        val e = engine()
        e.iniciar()
        val cone = GameEngine.Obstaculo(0.5f, 1, GameEngine.TipoObstaculo.CONE)
        e.obstaculos.add(cone)
        assertTrue("em pé, o cone bate", e.bateu())
        // Pulo no alto: passa por cima do cone.
        e.jogadorY = e.height * 0.3f
        assertFalse("no alto do pulo, passa por cima do cone", e.bateu())
        // Caixa também passa no pulo alto.
        e.obstaculos.clear()
        e.obstaculos.add(GameEngine.Obstaculo(0.5f, 1, GameEngine.TipoObstaculo.CAIXA))
        assertFalse("no alto do pulo, passa por cima da caixa", e.bateu())
        e.jogadorY = 0f
        assertTrue("em pé, a caixa bate", e.bateu())
    }

    @Test
    fun `barreira so passa deslizando`() {
        val e = engine()
        e.iniciar()
        // Barreira parada bem na frente do jogador (já chegou).
        val barreira = GameEngine.Obstaculo(0.5f, 1, GameEngine.TipoObstaculo.BARREIRA)
        e.obstaculos.add(barreira)
        assertTrue("em pé, a barreira bate", e.bateu())
        e.deslizar()
        assertFalse("deslizando, passa por baixo da barreira", e.bateu())
    }

    @Test
    fun `moeda na pista do jogador e pega, em outra pista nao`() {
        val e = engine()
        e.iniciar()
        e.moedasNaTela.add(GameEngine.Moeda(0f, 1, false, 0f))
        e.update(0.01f)
        assertEquals(1, e.moedas)
        // Moeda em outra pista fica lá.
        e.moedasNaTela.add(GameEngine.Moeda(0f, 0, false, 0f))
        e.update(0.01f)
        assertEquals(1, e.moedas)
    }

    @Test
    fun `colisao termina o jogo`() {
        val e = engine()
        e.iniciar()
        e.obstaculos.add(GameEngine.Obstaculo(0.5f, 1, GameEngine.TipoObstaculo.CAIXA))
        e.update(0.01f)
        assertTrue(e.fimDeJogo)
    }

    @Test
    fun `eventos de som do jogo`() {
        val e = engine()
        val eventos = mutableListOf<GameEngine.EventoSom>()
        e.aoEventoSonoro = { eventos.add(it) }
        e.iniciar()
        e.pular()
        assertTrue("pulo avisa som de pulo", eventos.contains(GameEngine.EventoSom.PULO))
        e.moedasNaTela.add(GameEngine.Moeda(0f, 1, false, 0f))
        e.update(0.01f)
        assertTrue("moeda avisa som de moeda", eventos.contains(GameEngine.EventoSom.MOEDA))
        e.obstaculos.add(GameEngine.Obstaculo(0.5f, 1, GameEngine.TipoObstaculo.CAIXA))
        e.update(0.01f)
        assertTrue("batida avisa som de batida", eventos.contains(GameEngine.EventoSom.BATIDA))
    }

    @Test
    fun `comparacao de versao da atualizacao`() {
        assertTrue(UpdateChecker.versaoMaisNova("1.0", "1.1"))
        assertTrue(UpdateChecker.versaoMaisNova("1.0", "2.0"))
        assertTrue(UpdateChecker.versaoMaisNova("1.9", "1.10"))
        assertFalse(UpdateChecker.versaoMaisNova("1.1", "1.1"))
        assertFalse(UpdateChecker.versaoMaisNova("1.1", "1.0"))
        assertFalse(UpdateChecker.versaoMaisNova("1.0", "v1.0"))
        assertTrue(UpdateChecker.versaoMaisNova("1.0", "v1.2"))
    }
}
