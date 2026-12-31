@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class, kotlin.js.ExperimentalWasmJsInterop::class)

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.viewinterop.WebElementView
import org.w3c.dom.HTMLElement
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.ComposeViewport
import app.meraki.core.model.*
import app.meraki.designsystem.*
import app.meraki.ui.SampleData
import app.meraki.ui.art.look
import kotlin.js.*
import kotlin.math.roundToInt
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

// Página de teste: descobre, no iPhone de verdade, o que aqui não dá para provar. Os dados são descartáveis.

private fun baixar(nome: String, pronto: (Int, (Int) -> Int) -> Unit): Unit =
    js("fetch(nome).then(function(r){return r.arrayBuffer()}).then(function(b){var a=new Int8Array(b);pronto(a.length,function(i){return a[i]})})")
private fun guardados(): String = js("window.MerakiTeste.itens")
private fun soLeitura(): Boolean = js("window.MerakiTeste.soleitura")
private fun instalado(): Boolean = js("window.MerakiTeste.instalado()")
private fun gravar(texto: String, fim: (String) -> Unit): Unit = js("window.MerakiTeste.gravar(texto, fim)")
private fun campo(id: String, rotulo: String, linhas: Boolean): HTMLElement = js("window.MerakiTeste.campo(id, rotulo, linhas)")
private fun valor(id: String): String = js("window.MerakiTeste.valor(id)")
private fun limpar(id: String): Unit = js("window.MerakiTeste.limpar(id)")
private fun podeAvisar(): Boolean = js("!!navigator.share")
private fun avisar(texto: String): Unit = js("{ navigator.share({ text: texto }).catch(function () {}) }")
private fun pronto(): Unit = js("window.MerakiTeste.pronto()")

private val lista = ListSerializer(String.serializer())

fun main() {
    var faltam = R.font.all.size
    R.font.all.forEach { f ->
        baixar("letras/${f.name}.ttf") { n, ler -> f.bytes = ByteArray(n) { ler(it).toByte() }; if (--faltam == 0) abrir() }
    }
}

private fun abrir() {
    val jardim = GardenBuilder.build(SampleData.data, SampleData.today)
    pronto()
    ComposeViewport("app") {
        MerakiTheme(darkTheme = false, style = UiStyle.Illustrated) { Tela(jardim) }
    }
}

@Composable
private fun Tela(jardim: Garden) {
    val itens = remember { mutableStateListOf<String>().apply { addAll(Json.decodeFromString(lista, guardados())) } }
    var aviso by remember { mutableStateOf("") }
    var desvio by remember { mutableStateOf("") }
    var escreveu by remember { mutableStateOf(false) }
    var falta by remember { mutableStateOf("") }
    var fim by remember { mutableStateOf(false) }
    if (fim) {
        Fim(desvio == CERTO) { fim = false; escreveu = false; desvio = ""; aviso = ""; falta = "" }
        return
    }
    fun guardar() = gravar(Json.encodeToString(lista, itens.toList())) { if (it.isEmpty()) { escreveu = true; falta = "" }; aviso = if (it.isEmpty()) "Guardado." else it }

    Column(
        Modifier.fillMaxSize().background(Meraki.colors.ground).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Teste do Meraki", style = Meraki.type.display, color = Meraki.colors.ink)
        Texto("São só dois passos. É um teste: não anote nada de verdade.")
        if (!instalado()) Texto("Antes de começar: toque em Compartilhar, depois em Adicionar à Tela de Início, e abra pelo ícone.")
        if (soLeitura()) Texto("O teste está aberto em outra janela. Feche a outra para poder guardar.")
        Jardim(jardim)

        Titulo("1. Escreva e guarde")
        Texto("Escreva uma frase com acento e toque em Guardar.")
        CampoNativo("b", "Sua frase", 52)
        Botao("Guardar") { val t = valor("b"); if (t.isNotBlank()) { itens.add(0, t.trim()); limpar("b"); guardar() } }
        if (aviso.isNotEmpty()) Texto(aviso)
        itens.take(8).forEach { Texto("• $it") }

        Titulo("2. Toque no centro do círculo")
        Alvo { desvio = it; falta = "" }
        if (desvio.isNotEmpty()) Texto(desvio)

        Spacer(Modifier.height(6.dp))
        Botao("Concluir teste") {
            falta = when { !escreveu -> "Falta o passo 1: escreva uma frase e toque em Guardar."; desvio.isEmpty() -> "Falta o passo 2: toque no centro do círculo."; else -> "" }
            fim = falta.isEmpty()
        }
        if (falta.isNotEmpty()) Texto(falta)
        Spacer(Modifier.height(24.dp))
    }
}

private const val CERTO = "Deu certo: o toque caiu no círculo."

@Composable
private fun Fim(toqueCerto: Boolean, deNovo: () -> Unit) = Column(
    Modifier.fillMaxSize().background(Meraki.colors.ground).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 48.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
) {
    Text("Teste concluído", style = Meraki.type.display, color = Meraki.colors.ink)
    Texto("Escrever e guardar: funcionou.")
    Texto(if (toqueCerto) "Toque na tela: funcionou." else "Toque na tela: caiu fora do lugar.")
    if (podeAvisar()) {
        Texto("Se quiser, avise quem te pediu o teste.")
        Botao("Enviar resultado") { avisar("Terminei o teste do Meraki. Escrever e guardar: funcionou. Toque na tela: " + if (toqueCerto) "funcionou." else "caiu fora do lugar.") }
    }
    Texto("Valeu pela ajuda! Já pode fechar e apagar o ícone.")
    TextButton(deNovo, Modifier.heightIn(min = 48.dp)) { Text("Fazer de novo", style = Meraki.type.bodyStrong, color = Meraki.colors.ink) }
}

@Composable private fun Titulo(t: String) = Text(t, style = Meraki.type.title, color = Meraki.colors.ink, modifier = Modifier.padding(top = 10.dp))
@Composable private fun Texto(t: String) = Text(t, style = Meraki.type.body, color = Meraki.colors.ink)
@Composable private fun Botao(t: String, acao: () -> Unit) = Button(acao, Modifier.heightIn(min = 48.dp)) { Text(t, style = Meraki.type.bodyStrong, color = Meraki.colors.ground) }

/** O campo de texto do próprio navegador, posto por cima do desenho. */
@Composable private fun CampoNativo(id: String, rotulo: String, altura: Int) =
    WebElementView(factory = { campo(id, rotulo, altura > 60) }, modifier = Modifier.fillMaxWidth().height(altura.dp))

@Composable
private fun Alvo(tocou: (String) -> Unit) {
    val d = LocalDensity.current.density
    var ponto by remember { mutableStateOf<Offset?>(null) }
    val tinta = Meraki.colors.ink
    Canvas(
        Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(20.dp)).background(Meraki.colors.surface).pointerInput(Unit) {
            detectTapGestures { p ->
                ponto = p
                val x = ((p.x - size.width / 2f) / d).roundToInt(); val y = ((p.y - size.height / 2f) / d).roundToInt()
                tocou(if (x * x + y * y <= 26 * 26) CERTO else "O toque caiu fora do círculo. Tente de novo; se repetir, avise.")
            }
        },
    ) {
        drawCircle(tinta, 26.dp.toPx(), style = Stroke(3.dp.toPx())); drawCircle(tinta, 3.dp.toPx())
        ponto?.let { drawCircle(tinta.copy(alpha = 0.35f), 9.dp.toPx(), it) }
    }
}

@Composable
private fun Jardim(jardim: Garden) {
    val escala = maxOf(2, (LocalDensity.current.density * 2f).roundToInt())
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val w = constraints.maxWidth / escala
        val plantas = remember { jardim.plants.map { SceneItem.Tree(it.areaId, it.look()) } }
        val (h, lugares) = remember(w) { GardenScene.layout(w, plantas) }
        val unidade = with(LocalDensity.current) { escala.toDp() }
        // Pintado uma vez só: redesenhar a cada letra atrasava a tela, e a digitação embaralhava.
        val imagem = remember(w, h) {
            ImageBitmap(constraints.maxWidth, h * escala).also { alvo ->
                CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(alvo), Size(alvo.width.toFloat(), alvo.height.toFloat())) {
                    OrganicScenes.garden(this, w, h, escala.toFloat(), 0f, GardenSpec(plantas, jardim.wildflowers, 2, false, illustrated = true), lugares, OrganicScenes.Yard(critters = false))
                }
            }
        }
        Canvas(Modifier.fillMaxWidth().height(unidade * h).clip(RoundedCornerShape(24.dp))) { drawImage(imagem) }
    }
}
