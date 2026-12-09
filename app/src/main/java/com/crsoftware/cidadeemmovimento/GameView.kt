package com.crsoftware.cidadeemmovimento

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.SystemClock
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Tela do jogo, corrida PARA FRENTE igual Subway Surfers: o boneco é
 * visto de costas, no centro embaixo da tela, correndo para dentro da
 * tela. São 3 pistas; os obstáculos nascem lá no fundo, pequenos, e vão
 * crescendo e descendo conforme chegam perto.
 *
 * Visual v1.2 (inspirado na referência "Runner Runner", sem copiar o
 * personagem deles): pôr do sol rosa/roxo/laranja, rua escura de 3
 * faixas em perspectiva, prédios dos dois lados com janelas acesas,
 * postes de luz amarela, moedas douradas com brilho e obstáculos
 * detalhados (carros de trás, cones, caixas, barreiras).
 *
 * v1.3: o personagem agora é um SPRITE desenhado no estilo da
 * referência que o Carlos mandou — menino de cabelo castanho
 * bagunçado, colete vermelho-laranja sobre camisa branca, calça
 * escura e tênis vermelhos, correndo de costas — com o fundo branco
 * removido (transparente). O desenho antigo feito com formas foi
 * substituído pelo sprite; a caixa de colisão do GameEngine não mudou.
 *
 * v1.4: boneco menor (0,17 da tela), estrada mais larga, obstáculos
 * e moedas bem maiores quando chegam perto (escala máxima 1,6) e
 * animação de corrida com 3 frames trocando a cada 120 ms.
 *
 * Controles: arrastar para a esquerda/direita = trocar de pista,
 * tocar na tela = pular, arrastar para baixo = deslizar.
 */
class GameView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    interface Ouvinte {
        fun aoFimDeJogo(pontos: Int, moedas: Int)
    }

    var ouvinte: Ouvinte? = null

    /** Repassado para o SoundManager (pulo, moeda, batida). */
    var aoEventoSonoro: ((GameEngine.EventoSom) -> Unit)? = null

    private var engine: GameEngine? = null
    private var emLoop = false
    private var ultimoTempo = 0L
    private var avisouFim = false
    // BUG v1.0: GameActivity chamava iniciarJogo() no onCreate, antes da
    // View ter tamanho, então engine ainda era null e o jogo nunca
    // começava — tudo ficava estático. Agora o pedido fica pendente e
    // o loop começa assim que a engine é criada no onSizeChanged.
    private var iniciarPendente = false

    // Toque: arrastar p/ os lados = trocar de pista, tocar = pular,
    // arrastar p/ baixo = deslizar.
    private var toqueXInicial = 0f
    private var toqueYInicial = 0f
    private var trocouPistaNoToque = false
    private var deslizouNoToque = false

    // Sprites do boneco (v1.3 frame 1, v1.4 frames 2 e 3): PNGs com fundo
    // transparente, carregados uma vez só, todos com a mesma altura
    // (900 px) e alinhados embaixo, para a animação não tremer. Ficam em
    // drawable-nodpi para o Android não reescalonar por densidade — o
    // tamanho na tela é controlado aqui no desenho. A animação alterna
    // os 3 frames a cada 120 ms no ciclo 1-2-3-2 enquanto ele corre.
    private val spritesBoneco: List<Bitmap?> by lazy {
        listOf(
            R.drawable.boneco_correndo,
            R.drawable.boneco_correndo2,
            R.drawable.boneco_correndo3
        ).map { id ->
            try {
                BitmapFactory.decodeResource(resources, id)
            } catch (e: Exception) {
                null
            }
        }
    }
    private val spriteBoneco: Bitmap? get() = spritesBoneco.firstOrNull { it != null }
    private val pinturaBitmap = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        isFilterBitmap = true
    }

    // Cenário de fundo (v1.3): rua de cidade à noite gerada no estilo da
    // foto de referência do Carlos (lua cheia, prédios com janelas
    // amarelas, árvores, postes). Fica em drawable-nodpi para o Android
    // não reescalonar por densidade. Se falhar ao carregar, o jogo volta
    // para o céu/cenário desenhados da v1.2 (fallback).
    private val bitmapCenario: Bitmap? by lazy {
        try {
            BitmapFactory.decodeResource(resources, R.drawable.cenario_noite)
        } catch (e: Exception) {
            null
        }
    }

    private val pintura = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pinturaTexto = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
    }
    private val pinturaTextoEscuro = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#16181D")
        textAlign = Paint.Align.CENTER
    }

    // Cores dos prédios do cenário (tons de pôr do sol / cidade à noite).
    private val coresPredio = intArrayOf(
        0xFF5B4A8A.toInt(), 0xFF3E4A6B.toInt(), 0xFF7A4A6B.toInt(),
        0xFF4A3A5E.toInt(), 0xFF6B4A3A.toInt(), 0xFF2F3A55.toInt()
    )

    // Cenário dos lados (prédios e um posto de combustível de fundo):
    // cada item tem uma distância z que vem para perto e volta para o fundo.
    private data class ItemCenario(var z: Float, val lado: Int, val tipo: Int, val altura: Float, val cor: Int)
    private val cenario = mutableListOf<ItemCenario>()
    private val randomCenario = Random(99)

    private val loop = object : Runnable {
        override fun run() {
            val agora = SystemClock.uptimeMillis()
            val dt = ((agora - ultimoTempo) / 1000f).coerceIn(0f, 0.05f)
            ultimoTempo = agora
            val e = engine
            if (e != null) {
                e.update(dt)
                atualizarCenario(e, dt)
                if (e.fimDeJogo && !avisouFim) {
                    avisouFim = true
                    emLoop = false
                    invalidate()
                    ouvinte?.aoFimDeJogo(e.pontos, e.moedas)
                    return
                }
            }
            invalidate()
            if (emLoop) postDelayed(this, 16)
        }
    }

    private fun atualizarCenario(e: GameEngine, dt: Float) {
        if (cenario.isEmpty()) {
            // 6 itens de cada lado, espalhados na distância.
            for (i in 0 until 12) {
                cenario.add(
                    ItemCenario(
                        z = 8f + i * 5f,
                        lado = if (i % 2 == 0) -1 else 1,
                        tipo = if (i % 5 == 4) 1 else 0, // 1 = posto, 0 = prédio
                        altura = 0.25f + randomCenario.nextFloat() * 0.25f,
                        cor = coresPredio[randomCenario.nextInt(coresPredio.size)]
                    )
                )
            }
        }
        val dz = e.velocidade * dt
        for (item in cenario) {
            item.z -= dz
            if (item.z < 2f) item.z += GameEngine.Z_MAX
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0 && engine == null) {
            engine = GameEngine(w.toFloat(), h.toFloat()).also {
                it.aoEventoSonoro = aoEventoSonoro
            }
            // Se alguém pediu para começar antes da View ter tamanho,
            // começa agora que a engine existe.
            if (iniciarPendente) {
                iniciarPendente = false
                iniciarJogo()
            }
        }
    }

    fun iniciarJogo() {
        val e = engine
        if (e == null) {
            // View ainda sem tamanho: guarda o pedido para quando
            // onSizeChanged criar a engine. Sem isso o jogo nunca sai do lugar.
            iniciarPendente = true
            return
        }
        iniciarPendente = false
        e.aoEventoSonoro = aoEventoSonoro
        e.iniciar()
        avisouFim = false
        emLoop = true
        ultimoTempo = SystemClock.uptimeMillis()
        removeCallbacks(loop)
        post(loop)
    }

    fun pausarJogo() {
        engine?.pausar()
        emLoop = false
        removeCallbacks(loop)
        invalidate()
    }

    fun continuarJogo() {
        val e = engine ?: return
        if (e.fimDeJogo) return
        e.continuar()
        emLoop = true
        ultimoTempo = SystemClock.uptimeMillis()
        removeCallbacks(loop)
        post(loop)
    }

    fun jogoPausado(): Boolean = engine?.pausado == true
    fun jogoTerminado(): Boolean = engine?.fimDeJogo == true

    override fun onTouchEvent(evento: MotionEvent): Boolean {
        val e = engine ?: return true
        if (!e.rodando || e.pausado || e.fimDeJogo) return true
        when (evento.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                toqueXInicial = evento.x
                toqueYInicial = evento.y
                trocouPistaNoToque = false
                deslizouNoToque = false
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = evento.x - toqueXInicial
                val dy = evento.y - toqueYInicial
                if (!trocouPistaNoToque && abs(dx) > 120f) {
                    trocouPistaNoToque = true
                    e.trocarPista(if (dx > 0) 1 else -1)
                } else if (!deslizouNoToque && dy > 120f) {
                    deslizouNoToque = true
                    e.deslizar()
                }
            }
            MotionEvent.ACTION_UP -> {
                if (!trocouPistaNoToque && !deslizouNoToque) e.pular()
            }
        }
        return true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val e = engine ?: return

        // Fundo: a foto do cenário cobre a tela (com um balanço lateral
        // bem leve conforme a corrida, para não parecer uma imagem parada
        // colada). A rua desenhada vai por cima, alinhada com a rua da
        // foto, e os prédios/postes da foto substituem os desenhados.
        if (bitmapCenario != null) {
            desenharFundoCenario(canvas, w, h, e)
        } else {
            desenharCeu(canvas, w, h, e)
            desenharPostes(canvas, e, w, h)
            desenharCenario(canvas, e, w, h)
        }
        desenharRua(canvas, e, w, h)
        desenharMoedas(canvas, e)
        desenharObstaculos(canvas, e)
        desenharJogador(canvas, e)
        desenharHud(canvas, e, w, h)
    }

    /** Foto do cenário cobrindo a tela (center-crop) com balanço leve. */
    private fun desenharFundoCenario(canvas: Canvas, w: Float, h: Float, e: GameEngine) {
        val bmp = bitmapCenario ?: return
        val escala = maxOf(w / bmp.width.toFloat(), h / bmp.height.toFloat())
        val larg = bmp.width * escala
        val alt = bmp.height * escala
        // Balanço lateral de no máximo 1% da largura, devagar, para dar
        // sensação de movimento sem enjoar e sem mostrar borda da foto.
        val balancoX = sin(e.distancia * 0.06f) * w * 0.008f
        val left = (w - larg) / 2f + balancoX
        val top = (h - alt) / 2f
        canvas.drawBitmap(bmp, null, RectF(left, top, left + larg, top + alt), pinturaBitmap)
        // Véu escuro leve em cima da foto no terço de cima, para o HUD
        // (pontos/moedas) continuar legível sobre a lua e as janelas.
        pintura.shader = LinearGradient(
            0f, 0f, 0f, h * 0.22f,
            intArrayOf(Color.argb(110, 10, 8, 30), Color.argb(0, 10, 8, 30)),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h * 0.22f, pintura)
        pintura.shader = null
    }

    // ---------- Céu: pôr do sol rosa / roxo / laranja ----------

    private fun desenharCeu(canvas: Canvas, w: Float, h: Float, e: GameEngine) {
        val horizonte = e.horizonteY
        // Gradiente vertical: rosa no topo, roxo no meio, laranja no horizonte.
        pintura.shader = LinearGradient(
            0f, 0f, 0f, horizonte,
            intArrayOf(
                Color.parseColor("#FF7EB6"),
                Color.parseColor("#9B5DE5"),
                Color.parseColor("#FF8A3D")
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, horizonte + 2f, pintura)
        pintura.shader = null
        // Sol poente com brilho, baixo perto do horizonte.
        val solX = w * 0.72f
        val solY = horizonte - h * 0.045f
        val solR = w * 0.075f
        pintura.color = Color.argb(70, 255, 200, 90)
        canvas.drawCircle(solX, solY, solR * 2.1f, pintura)
        pintura.color = Color.argb(110, 255, 170, 60)
        canvas.drawCircle(solX, solY, solR * 1.5f, pintura)
        pintura.color = Color.parseColor("#FFD93D")
        canvas.drawCircle(solX, solY, solR, pintura)
        pintura.color = Color.parseColor("#FFF3C4")
        canvas.drawCircle(solX, solY, solR * 0.62f, pintura)
        // Nuvens rosadas.
        pintura.color = Color.argb(220, 255, 180, 210)
        desenharNuvem(canvas, w * 0.18f, h * 0.06f, w * 0.085f)
        pintura.color = Color.argb(190, 255, 150, 190)
        desenharNuvem(canvas, w * 0.45f, h * 0.12f, w * 0.06f)
        // Silhueta da cidade ao longe, roxa escura.
        pintura.color = Color.parseColor("#4A2A6B")
        var x = 0f
        var i = 0
        while (x < w) {
            val largura = w * 0.08f + (i * 37 % 50)
            val altura = h * (0.03f + (i * 53 % 40) / 1000f)
            canvas.drawRect(x, horizonte - altura, x + largura, horizonte, pintura)
            // Janelinhas acesas ao longe.
            pintura.color = Color.argb(200, 255, 210, 110)
            canvas.drawRect(x + largura * 0.3f, horizonte - altura * 0.6f, x + largura * 0.42f, horizonte - altura * 0.45f, pintura)
            pintura.color = Color.parseColor("#4A2A6B")
            x += largura + 4f
            i++
        }
    }

    private fun desenharNuvem(canvas: Canvas, x: Float, y: Float, r: Float) {
        canvas.drawCircle(x, y, r, pintura)
        canvas.drawCircle(x + r, y + r * 0.25f, r * 0.8f, pintura)
        canvas.drawCircle(x - r, y + r * 0.25f, r * 0.8f, pintura)
    }

    // ---------- Rua escura em perspectiva, 3 faixas ----------

    private fun desenharRua(canvas: Canvas, e: GameEngine, w: Float, h: Float) {
        val horizonte = e.horizonteY
        val cx = w / 2f
        // v1.4: estrada mais larga — topo 0,09 e base 0,60 da largura
        // (antes 0,05 e 0,46). Embaixo ela quase encosta nas bordas da tela.
        val meiaTopo = w * 0.09f
        val meiaBase = w * 0.60f
        // Calçadas dos lados (cinza-lilás, mais claras que o asfalto).
        pintura.color = Color.parseColor("#8D7FA8")
        val calcadaEsq = Path().apply {
            moveTo(0f, horizonte)
            lineTo(cx - meiaTopo, horizonte)
            lineTo(cx - meiaBase, h)
            lineTo(0f, h)
            close()
        }
        val calcadaDir = Path().apply {
            moveTo(w, horizonte)
            lineTo(cx + meiaTopo, horizonte)
            lineTo(cx + meiaBase, h)
            lineTo(w, h)
            close()
        }
        canvas.drawPath(calcadaEsq, pintura)
        canvas.drawPath(calcadaDir, pintura)
        // Meio-fio laranja nas bordas da rua.
        pintura.color = Color.parseColor("#E67E00")
        pintura.strokeWidth = 5f
        canvas.drawLine(cx - meiaTopo, horizonte, cx - meiaBase, h, pintura)
        canvas.drawLine(cx + meiaTopo, horizonte, cx + meiaBase, h, pintura)
        // Asfalto escuro: trapézio estreito no fundo e largo embaixo.
        pintura.color = Color.parseColor("#2B2F36")
        val rua = Path().apply {
            moveTo(cx - meiaTopo, horizonte)
            lineTo(cx + meiaTopo, horizonte)
            lineTo(cx + meiaBase, h)
            lineTo(cx - meiaBase, h)
            close()
        }
        canvas.drawPath(rua, pintura)
        // Brilho do pôr do sol no meio do asfalto.
        pintura.shader = LinearGradient(
            0f, horizonte, 0f, h,
            intArrayOf(Color.argb(0, 255, 140, 60), Color.argb(46, 255, 140, 60)),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawPath(rua, pintura)
        pintura.shader = null
        // Linhas brancas que separam as 3 pistas, tracejadas e andando
        // com a corrida (o traço desce conforme a distância aumenta).
        for (fronteira in floatArrayOf(0.5f, 1.5f)) {
            desenharLinhaTracejada(canvas, e, w, h, fronteira)
        }
        // Faixa amarela no centro da rua, andando com a corrida.
        pintura.color = Color.parseColor("#FFC93C")
        val passo = h * 0.09f
        val desloc = (e.distancia * 22f) % passo
        var y = horizonte + passo - desloc
        while (y < h) {
            val t = ((y - horizonte) / (e.chaoY - horizonte)).coerceIn(0f, 1f)
            val larg = 4f + 14f * t
            canvas.drawRect(cx - larg / 2f, y, cx + larg / 2f, y + passo * 0.45f, pintura)
            y += passo
        }
    }

    /** Linha tracejada de uma fronteira entre pistas, em perspectiva. */
    private fun desenharLinhaTracejada(canvas: Canvas, e: GameEngine, w: Float, h: Float, fronteira: Float) {
        // O traço anda: o deslocamento em z vem da distância percorrida.
        val offsetZ = (e.distancia % 6f)
        var z = -offsetZ
        pintura.color = Color.argb(230, 255, 255, 255)
        while (z < GameEngine.Z_MAX) {
            val zFim = (z + 3f).coerceAtMost(GameEngine.Z_MAX)
            if (zFim > 0f && z < GameEngine.Z_MAX) {
                val x1 = e.xDaPista(fronteira, z.coerceAtLeast(0f))
                val y1 = e.yDoChao(z.coerceAtLeast(0f))
                val x2 = e.xDaPista(fronteira, zFim)
                val y2 = e.yDoChao(zFim)
                // A linha vai do fundo (fino) para perto (grosso): desenha
                // como um trapézio entre os dois pontos.
                val grossura1 = 2f + 7f * e.escala(z.coerceAtLeast(0f))
                val grossura2 = 2f + 7f * e.escala(zFim)
                val caminho = Path().apply {
                    moveTo(x1 - grossura1 / 2f, y1)
                    lineTo(x1 + grossura1 / 2f, y1)
                    lineTo(x2 + grossura2 / 2f, y2)
                    lineTo(x2 - grossura2 / 2f, y2)
                    close()
                }
                canvas.drawPath(caminho, pintura)
            }
            z += 6f
        }
    }

    /** Postes de luz amarela nas calçadas, passando com a corrida. */
    private fun desenharPostes(canvas: Canvas, e: GameEngine, w: Float, h: Float) {
        val offsetZ = (e.distancia % 10f)
        var z = 10f - offsetZ
        while (z < GameEngine.Z_MAX) {
            val s = e.escala(z)
            if (s > 0.15f) {
                val yChao = e.yDoChao(z)
                for (lado in intArrayOf(-1, 1)) {
                    val x = e.xDaPista(if (lado < 0) -0.35f else 2.35f, z)
                    val alturaPoste = h * 0.16f * s + 10f
                    // Brilho da lâmpada.
                    pintura.color = Color.argb(90, 255, 210, 110)
                    canvas.drawCircle(x, yChao - alturaPoste, alturaPoste * 0.28f, pintura)
                    // Poste e braço.
                    pintura.color = Color.parseColor("#3A3F44")
                    pintura.strokeWidth = (4f * s + 2f)
                    canvas.drawLine(x, yChao, x, yChao - alturaPoste, pintura)
                    canvas.drawLine(x, yChao - alturaPoste, x - lado * alturaPoste * 0.35f, yChao - alturaPoste, pintura)
                    // Lâmpada acesa.
                    pintura.color = Color.parseColor("#FFD93D")
                    canvas.drawCircle(x - lado * alturaPoste * 0.35f, yChao - alturaPoste, alturaPoste * 0.10f, pintura)
                }
            }
            z += 10f
        }
    }

    // ---------- Prédios dos lados, com janelas acesas ----------

    private fun desenharCenario(canvas: Canvas, e: GameEngine, w: Float, h: Float) {
        val cx = w / 2f
        for (item in cenario) {
            val s = e.escala(item.z)
            if (s < 0.15f) continue
            val yChao = e.yDoChao(item.z)
            val meiaRua = w * (0.09f + 0.51f * (1f - item.z / GameEngine.Z_MAX).let { it * it })
            val x = cx + item.lado * (meiaRua + w * 0.06f * s)
            val alturaPx = h * item.altura * s
            val larguraPx = w * 0.10f * s + 10f
            if (item.tipo == 1) {
                desenharPostoFundo(canvas, x - larguraPx / 2f, yChao, larguraPx, alturaPx)
            } else {
                // Prédio com cor própria e sombra lateral.
                pintura.color = item.cor
                canvas.drawRect(x - larguraPx / 2f, yChao - alturaPx, x + larguraPx / 2f, yChao, pintura)
                pintura.color = Color.argb(60, 0, 0, 0)
                canvas.drawRect(x + larguraPx * 0.22f, yChao - alturaPx, x + larguraPx / 2f, yChao, pintura)
                // Telhado.
                pintura.color = Color.argb(90, 0, 0, 0)
                canvas.drawRect(x - larguraPx / 2f, yChao - alturaPx, x + larguraPx / 2f, yChao - alturaPx + alturaPx * 0.05f, pintura)
                // Janelas: metade acesas (amarelo quente), metade apagadas.
                var fileira = 0
                var wy = yChao - alturaPx + alturaPx * 0.14f
                while (wy < yChao - alturaPx * 0.08f) {
                    for (coluna in 0..1) {
                        val acesa = (fileira * 2 + coluna + item.z.toInt()) % 3 != 0
                        pintura.color = if (acesa) Color.parseColor("#FFD93D") else Color.parseColor("#2E4057")
                        val wx0 = if (coluna == 0) x - larguraPx * 0.32f else x + larguraPx * 0.06f
                        canvas.drawRect(wx0, wy, wx0 + larguraPx * 0.26f, wy + alturaPx * 0.07f, pintura)
                    }
                    wy += alturaPx * 0.24f
                    fileira++
                }
            }
        }
    }

    private fun desenharPostoFundo(canvas: Canvas, x: Float, chaoY: Float, largura: Float, altura: Float) {
        // Posto de combustível só como cenário de fundo (não é obstáculo).
        val topo = chaoY - altura
        pintura.color = Color.parseColor("#E67E00")
        canvas.drawRect(x, topo, x + largura, topo + altura * 0.22f, pintura)
        // Letreiro amarelo no topo.
        pintura.color = Color.parseColor("#FFD93D")
        canvas.drawRect(x + largura * 0.06f, topo + altura * 0.05f, x + largura * 0.94f, topo + altura * 0.18f, pintura)
        pintura.color = Color.WHITE
        canvas.drawRect(x + largura * 0.08f, topo + altura * 0.22f, x + largura * 0.16f, chaoY, pintura)
        canvas.drawRect(x + largura * 0.84f, topo + altura * 0.22f, x + largura * 0.92f, chaoY, pintura)
        pinturaTexto.textSize = (altura * 0.13f).coerceAtLeast(10f)
        pinturaTexto.color = Color.parseColor("#C96A00")
        canvas.drawText("POSTO", x + largura / 2f, topo + altura * 0.165f, pinturaTexto)
        pinturaTexto.color = Color.WHITE
    }

    // ---------- Moedas douradas, com brilho e giro ----------

    private fun desenharMoedas(canvas: Canvas, e: GameEngine) {
        for (m in e.moedasNaTela) {
            if (m.pega) continue
            val s = e.escala(m.z)
            if (s < 0.12f) continue
            val x = e.xDaPista(m.pista.toFloat(), m.z)
            val y = e.yDoChao(m.z) - m.alturaPx * s
            val raio = width * 0.034f * s + 5f
            // Giro: a moeda "afina" e volta, como se girasse.
            val giro = abs(cos(e.tempo * 4f + m.z * 0.35f)).coerceIn(0.25f, 1f)
            val rx = raio * giro
            // Brilho ao redor.
            pintura.color = Color.argb(70, 255, 210, 90)
            canvas.drawCircle(x, y, raio * 1.6f, pintura)
            // Disco dourado com gradiente.
            pintura.shader = RadialGradient(
                x - raio * 0.3f, y - raio * 0.3f, raio * 1.2f,
                intArrayOf(Color.parseColor("#FFF3C4"), Color.parseColor("#FFC93C"), Color.parseColor("#E67E00")),
                floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP
            )
            canvas.drawOval(RectF(x - rx, y - raio, x + rx, y + raio), pintura)
            pintura.shader = null
            // Borda e símbolo.
            pintura.color = Color.parseColor("#B96A00")
            pintura.style = Paint.Style.STROKE
            pintura.strokeWidth = 3f
            canvas.drawOval(RectF(x - rx, y - raio, x + rx, y + raio), pintura)
            pintura.style = Paint.Style.FILL
            if (giro > 0.55f) {
                pinturaTexto.textSize = raio * 1.05f
                pinturaTexto.color = Color.parseColor("#B96A00")
                canvas.drawText("$", x, y + raio * 0.38f, pinturaTexto)
                pinturaTexto.color = Color.WHITE
            }
            // Brilhinho (estrela de 4 pontas) ao lado.
            val brilho = (sin(e.tempo * 5f + m.z) * 0.5f + 0.5f)
            if (brilho > 0.6f) {
                pintura.color = Color.argb((200 * brilho).toInt(), 255, 255, 255)
                val bx = x + raio * 1.1f
                val by = y - raio * 0.9f
                val b = raio * 0.35f
                canvas.drawLine(bx - b, by, bx + b, by, pintura)
                canvas.drawLine(bx, by - b, bx, by + b, pintura)
            }
        }
    }

    // ---------- Obstáculos detalhados ----------

    private fun desenharObstaculos(canvas: Canvas, e: GameEngine) {
        // Desenha do mais longe para o mais perto (o perto cobre o longe).
        for (o in e.obstaculos.sortedByDescending { it.z }) {
            val s = e.escala(o.z)
            if (s < 0.12f) continue
            val x = e.xDaPista(o.pista.toFloat(), o.z)
            val yChao = e.yDoChao(o.z)
            when (o.tipo) {
                GameEngine.TipoObstaculo.CONE -> desenharCone(canvas, x, yChao, s)
                GameEngine.TipoObstaculo.CAIXA -> desenharCaixa(canvas, x, yChao, s)
                GameEngine.TipoObstaculo.BARREIRA -> desenharBarreira(canvas, x, yChao, s)
                GameEngine.TipoObstaculo.CARRO -> desenharCarro(canvas, x, yChao, s, o.cor)
            }
        }
    }

    private fun desenharCone(canvas: Canvas, x: Float, yChao: Float, s: Float) {
        val base = width * 0.11f * s + 8f
        val altura = height * 0.085f * s + 8f
        // Sombra no chão.
        pintura.color = Color.argb(80, 0, 0, 0)
        canvas.drawOval(RectF(x - base * 0.6f, yChao - 4f, x + base * 0.6f, yChao + 6f), pintura)
        // Corpo laranja com luz na esquerda e sombra na direita.
        val caminho = Path().apply {
            moveTo(x - base / 2f, yChao)
            lineTo(x, yChao - altura)
            lineTo(x + base / 2f, yChao)
            close()
        }
        pintura.color = Color.parseColor("#FF7A1A")
        canvas.drawPath(caminho, pintura)
        pintura.color = Color.argb(70, 255, 255, 255)
        val luz = Path().apply {
            moveTo(x - base / 2f, yChao)
            lineTo(x - base * 0.08f, yChao - altura)
            lineTo(x + base * 0.05f, yChao - altura)
            lineTo(x - base * 0.28f, yChao)
            close()
        }
        canvas.drawPath(luz, pintura)
        // Faixa branca refletiva.
        pintura.color = Color.WHITE
        val faixaY = yChao - altura * 0.48f
        canvas.drawRect(x - base * 0.30f, faixaY, x + base * 0.30f, faixaY + altura * 0.20f, pintura)
        pintura.color = Color.parseColor("#E67E00")
        canvas.drawRect(x - base * 0.30f, faixaY + altura * 0.20f, x + base * 0.30f, faixaY + altura * 0.24f, pintura)
        // Base preta.
        pintura.color = Color.parseColor("#2B2F36")
        canvas.drawRoundRect(RectF(x - base / 2f - 5f, yChao - 9f, x + base / 2f + 5f, yChao), 4f, 4f, pintura)
    }

    private fun desenharCaixa(canvas: Canvas, x: Float, yChao: Float, s: Float) {
        val larg = width * 0.12f * s + 8f
        val altura = height * 0.12f * s + 8f
        // Sombra no chão.
        pintura.color = Color.argb(80, 0, 0, 0)
        canvas.drawOval(RectF(x - larg * 0.6f, yChao - 4f, x + larg * 0.6f, yChao + 6f), pintura)
        // Papelão com luz em cima e sombra do lado.
        pintura.color = Color.parseColor("#C08A4A")
        canvas.drawRect(x - larg / 2f, yChao - altura, x + larg / 2f, yChao, pintura)
        pintura.color = Color.parseColor("#E0B57E")
        canvas.drawRect(x - larg / 2f, yChao - altura, x + larg / 2f, yChao - altura + altura * 0.12f, pintura)
        pintura.color = Color.argb(60, 0, 0, 0)
        canvas.drawRect(x + larg * 0.28f, yChao - altura, x + larg / 2f, yChao, pintura)
        // Fita e abas.
        pintura.color = Color.parseColor("#8A6D3B")
        canvas.drawRect(x - larg * 0.08f, yChao - altura, x + larg * 0.08f, yChao, pintura)
        canvas.drawLine(x - larg / 2f, yChao - altura, x + larg / 2f, yChao - altura, pintura)
        // Etiqueta branca.
        pintura.color = Color.WHITE
        canvas.drawRect(x - larg * 0.30f, yChao - altura * 0.62f, x + larg * 0.02f, yChao - altura * 0.38f, pintura)
        pintura.color = Color.parseColor("#D64541")
        canvas.drawRect(x - larg * 0.30f, yChao - altura * 0.62f, x + larg * 0.02f, yChao - altura * 0.56f, pintura)
        // Contorno.
        pintura.color = Color.parseColor("#6E4420")
        pintura.strokeWidth = 4f
        pintura.style = Paint.Style.STROKE
        canvas.drawRect(x - larg / 2f + 2f, yChao - altura + 2f, x + larg / 2f - 2f, yChao - 2f, pintura)
        pintura.style = Paint.Style.FILL
    }

    private fun desenharBarreira(canvas: Canvas, x: Float, yChao: Float, s: Float) {
        val larg = width * 0.30f * s + 10f
        val altura = height * 0.055f * s + 9f
        val vao = height * 0.07f * s
        val topo = yChao - vao - altura
        // Sombra no chão.
        pintura.color = Color.argb(80, 0, 0, 0)
        canvas.drawOval(RectF(x - larg * 0.55f, yChao - 4f, x + larg * 0.55f, yChao + 6f), pintura)
        // Postes cinza com base.
        pintura.color = Color.parseColor("#3A3F44")
        canvas.drawRect(x - larg / 2f + 2f, topo, x - larg / 2f + 16f, yChao, pintura)
        canvas.drawRect(x + larg / 2f - 16f, topo, x + larg / 2f - 2f, yChao, pintura)
        canvas.drawRect(x - larg / 2f - 2f, yChao - 8f, x - larg / 2f + 20f, yChao, pintura)
        canvas.drawRect(x + larg / 2f - 20f, yChao - 8f, x + larg / 2f + 2f, yChao, pintura)
        // Tabuleiro listrado vermelho/branco, com borda e brilho.
        val listras = 6
        val larguraListra = larg / listras
        for (i in 0 until listras) {
            pintura.color = if (i % 2 == 0) Color.parseColor("#E63A2E") else Color.WHITE
            canvas.drawRect(x - larg / 2f + i * larguraListra, topo, x - larg / 2f + (i + 1) * larguraListra, topo + altura, pintura)
        }
        pintura.color = Color.argb(80, 255, 255, 255)
        canvas.drawRect(x - larg / 2f, topo, x + larg / 2f, topo + altura * 0.25f, pintura)
        pintura.color = Color.parseColor("#8A1F16")
        pintura.strokeWidth = 4f
        pintura.style = Paint.Style.STROKE
        canvas.drawRect(x - larg / 2f, topo, x + larg / 2f, topo + altura, pintura)
        pintura.style = Paint.Style.FILL
        // Pontos refletivos.
        pintura.color = Color.parseColor("#FFD93D")
        canvas.drawCircle(x - larg * 0.25f, topo + altura / 2f, altura * 0.18f, pintura)
        canvas.drawCircle(x + larg * 0.25f, topo + altura / 2f, altura * 0.18f, pintura)
    }

    private fun desenharCarro(canvas: Canvas, x: Float, yChao: Float, s: Float, cor: Int) {
        val larg = width * 0.26f * s + 10f
        val altura = height * 0.14f * s + 10f
        // Sombra no chão.
        pintura.color = Color.argb(90, 0, 0, 0)
        canvas.drawOval(RectF(x - larg * 0.58f, yChao - 4f, x + larg * 0.58f, yChao + 8f), pintura)
        // Rodas (atrás do corpo): pretas com calota cinza.
        pintura.color = Color.parseColor("#16181D")
        canvas.drawCircle(x - larg * 0.32f, yChao - altura * 0.04f, altura * 0.11f, pintura)
        canvas.drawCircle(x + larg * 0.32f, yChao - altura * 0.04f, altura * 0.11f, pintura)
        pintura.color = Color.parseColor("#9AA0A8")
        canvas.drawCircle(x - larg * 0.32f, yChao - altura * 0.04f, altura * 0.055f, pintura)
        canvas.drawCircle(x + larg * 0.32f, yChao - altura * 0.04f, altura * 0.055f, pintura)
        // Corpo: carro visto de trás, com teto.
        pintura.color = cor
        val corpo = RectF(x - larg / 2f, yChao - altura * 0.62f, x + larg / 2f, yChao - altura * 0.06f)
        canvas.drawRoundRect(corpo, altura * 0.12f, altura * 0.12f, pintura)
        // Luz no teto e na lateral esquerda do corpo.
        pintura.color = Color.argb(70, 255, 255, 255)
        canvas.drawRoundRect(RectF(x - larg / 2f, yChao - altura * 0.62f, x - larg * 0.28f, yChao - altura * 0.06f), altura * 0.12f, altura * 0.12f, pintura)
        val teto = RectF(x - larg * 0.36f, yChao - altura, x + larg * 0.36f, yChao - altura * 0.55f)
        pintura.color = cor
        canvas.drawRoundRect(teto, altura * 0.12f, altura * 0.12f, pintura)
        // Vidro traseiro azul escuro com reflexo branco na diagonal.
        pintura.color = Color.parseColor("#1E3A55")
        canvas.drawRect(x - larg * 0.30f, yChao - altura * 0.92f, x + larg * 0.30f, yChao - altura * 0.62f, pintura)
        pintura.color = Color.argb(120, 255, 255, 255)
        val reflexo = Path().apply {
            moveTo(x - larg * 0.18f, yChao - altura * 0.92f)
            lineTo(x - larg * 0.02f, yChao - altura * 0.92f)
            lineTo(x - larg * 0.14f, yChao - altura * 0.62f)
            lineTo(x - larg * 0.30f, yChao - altura * 0.62f)
            close()
        }
        canvas.drawPath(reflexo, pintura)
        // Lanternas vermelhas com brilho.
        pintura.color = Color.argb(90, 255, 60, 50)
        canvas.drawRoundRect(RectF(x - larg / 2f - 2f, yChao - altura * 0.56f, x - larg * 0.18f, yChao - altura * 0.30f), 6f, 6f, pintura)
        canvas.drawRoundRect(RectF(x + larg * 0.18f, yChao - altura * 0.56f, x + larg / 2f + 2f, yChao - altura * 0.30f), 6f, 6f, pintura)
        pintura.color = Color.parseColor("#E63A2E")
        canvas.drawRoundRect(RectF(x - larg / 2f + 4f, yChao - altura * 0.52f, x - larg * 0.22f, yChao - altura * 0.34f), 6f, 6f, pintura)
        canvas.drawRoundRect(RectF(x + larg * 0.22f, yChao - altura * 0.52f, x + larg / 2f - 4f, yChao - altura * 0.34f), 6f, 6f, pintura)
        // Para-choque, placa e escapamento.
        pintura.color = Color.parseColor("#23272E")
        canvas.drawRoundRect(RectF(x - larg / 2f, yChao - altura * 0.12f, x + larg / 2f, yChao - altura * 0.01f), 6f, 6f, pintura)
        pintura.color = Color.WHITE
        canvas.drawRoundRect(RectF(x - larg * 0.16f, yChao - altura * 0.32f, x + larg * 0.16f, yChao - altura * 0.18f), 4f, 4f, pintura)
        pinturaTextoEscuro.textSize = (altura * 0.10f).coerceAtLeast(8f)
        canvas.drawText("CR-1234", x, yChao - altura * 0.20f, pinturaTextoEscuro)
        pintura.color = Color.parseColor("#9AA0A8")
        canvas.drawCircle(x + larg * 0.32f, yChao - altura * 0.06f, altura * 0.03f, pintura)
    }

    // ---------- Personagem: sprite do boneco (v1.3) ----------

    /** Animação da corrida (v1.4): 3 frames, ciclo 1-2-3-2, trocando a
     *  cada 120 ms enquanto o boneco corre no chão. No pulo usa o
     *  frame 1; no deslize o sprite achatado, como antes. */
    private fun frameCorrida(e: GameEngine): Bitmap? {
        val frames = spritesBoneco.filterNotNull()
        if (frames.isEmpty()) return null
        if (!e.rodando || e.pausado || e.fimDeJogo) return frames[0]
        if (e.jogadorY > 1f || e.deslizando) return frames[0]
        val ciclo = intArrayOf(0, 1, 2, 1)
        val passo = ((e.tempo * 1000f) / 120f).toInt()
        return frames[ciclo[passo % ciclo.size]]
    }

    private fun desenharJogador(canvas: Canvas, e: GameEngine) {
        val sprite = frameCorrida(e) ?: return
        // O boneco corre de costas, no centro embaixo, na pista visual.
        val x = e.xDaPista(e.pistaVisual, 0f)
        // bottom = pé do boneco (sobe quando pula); chao = chão da pista.
        val chao = e.chaoY
        val bottom = chao - e.jogadorY
        // v1.4: boneco MENOR — altura 0,17 da tela (era 0,27 na v1.3, e o
        // Carlos achou grande demais). A largura acompanha a proporção
        // do PNG (641x900), então ele continua cabendo na pista — a
        // caixa de colisão do GameEngine não mudou.
        val alturaSprite = height * 0.17f
        val larguraSprite = alturaSprite * sprite.width.toFloat() / sprite.height.toFloat()

        // Sombra no chão (encolhe quando ele pula).
        val sombraFator = (1f - (e.jogadorY / (height * 0.35f)).coerceIn(0f, 0.6f))
        pintura.color = Color.argb((100 * sombraFator).toInt(), 0, 0, 0)
        canvas.drawOval(
            RectF(
                x - larguraSprite * 0.32f * sombraFator, chao - 4f,
                x + larguraSprite * 0.32f * sombraFator, chao + 12f
            ),
            pintura
        )

        // No pulo ele sobe e inclina um pouco; no deslize fica achatado
        // e mais largo, com o pé no chão; correndo, balanço vertical leve.
        val balanco = sin(e.faseCorrida).toFloat()
        canvas.save()
        canvas.translate(x, bottom)
        when {
            e.deslizando -> {
                canvas.scale(1.18f, 0.55f)
                canvas.rotate(-4f)
            }
            e.jogadorY > 1f -> {
                canvas.rotate(-5f)
                canvas.scale(1.03f, 1.03f)
            }
            else -> {
                canvas.translate(0f, -balanco * alturaSprite * 0.015f)
                canvas.scale(1f + 0.02f * balanco, 1f - 0.02f * balanco)
            }
        }
        canvas.drawBitmap(
            sprite,
            null,
            RectF(-larguraSprite / 2f, -alturaSprite, larguraSprite / 2f, 0f),
            pinturaBitmap
        )
        canvas.restore()
    }

    // ---------- HUD: pílulas escuras, sem texto gigante no meio ----------

    private fun desenharHud(canvas: Canvas, e: GameEngine, w: Float, h: Float) {
        // Pílula central com os pontos (branco, com sombra).
        val textoPontos = e.pontos.toString()
        pinturaTexto.textSize = 58f
        val largTexto = pinturaTexto.measureText(textoPontos)
        val pillW = largTexto + 64f
        val pillH = 84f
        val pillX = w / 2f - pillW / 2f
        val pillY = 18f
        pintura.color = Color.argb(150, 20, 16, 40)
        canvas.drawRoundRect(RectF(pillX, pillY, pillX + pillW, pillY + pillH), pillH / 2f, pillH / 2f, pintura)
        pinturaTexto.setShadowLayer(4f, 0f, 2f, Color.BLACK)
        canvas.drawText(textoPontos, w / 2f, pillY + 62f, pinturaTexto)
        pinturaTexto.clearShadowLayer()
        // Pílula da direita com a moeda e a quantidade.
        val textoMoedas = e.moedas.toString()
        pinturaTexto.textSize = 40f
        val largMoedas = pinturaTexto.measureText(textoMoedas)
        val coinW = largMoedas + 96f
        val coinX = w - coinW - 16f
        pintura.color = Color.argb(150, 20, 16, 40)
        canvas.drawRoundRect(RectF(coinX, pillY, w - 16f, pillY + pillH), pillH / 2f, pillH / 2f, pintura)
        pintura.color = Color.parseColor("#FFC93C")
        canvas.drawCircle(coinX + 42f, pillY + pillH / 2f, 22f, pintura)
        pintura.color = Color.parseColor("#B96A00")
        pinturaTexto.textSize = 30f
        canvas.drawText("$", coinX + 42f, pillY + pillH / 2f + 11f, pinturaTexto)
        pinturaTexto.textSize = 40f
        pinturaTexto.textAlign = Paint.Align.LEFT
        pinturaTexto.setShadowLayer(4f, 0f, 2f, Color.BLACK)
        canvas.drawText(textoMoedas, coinX + 74f, pillY + 56f, pinturaTexto)
        pinturaTexto.clearShadowLayer()
        pinturaTexto.textAlign = Paint.Align.CENTER
        // Dica pequena no começo, numa pílula discreta abaixo do HUD.
        if (e.tempo < 3f && e.rodando) {
            pinturaTexto.textSize = 30f
            val dica = "Arraste p/ trocar de pista  •  Toque p/ pular"
            val dw = pinturaTexto.measureText(dica) + 48f
            pintura.color = Color.argb(140, 20, 16, 40)
            canvas.drawRoundRect(RectF(w / 2f - dw / 2f, pillY + pillH + 14f, w / 2f + dw / 2f, pillY + pillH + 66f), 26f, 26f, pintura)
            canvas.drawText(dica, w / 2f, pillY + pillH + 50f, pinturaTexto)
        }
    }
}
