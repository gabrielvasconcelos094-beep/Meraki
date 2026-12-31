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
private fun aberturas(): Int = js("window.MerakiTeste.aberturas")
private fun tipo(): String = js("window.MerakiTeste.tipo")
private fun persistente(): String = js("window.MerakiTeste.persistente")
private fun soLeitura(): Boolean = js("window.MerakiTeste.soleitura")
private fun instalado(): Boolean = js("window.MerakiTeste.instalado()")
private fun offline(): Boolean = js("window.MerakiTeste.offline()")
private fun gravar(texto: String, fim: (String) -> Unit): Unit = js("window.MerakiTeste.gravar(texto, fim)")
private fun compartilhar(nome: String, texto: String, fim: (String) -> Unit): Unit = js("window.MerakiTeste.compartilhar(nome, texto, fim)")
private fun aparelho(): String = js("navigator.userAgent")
private fun campo(id: String, rotulo: String, linhas: Boolean): HTMLElement = js("window.MerakiTeste.campo(id, rotulo, linhas)")
private fun valor(id: String): String = js("window.MerakiTeste.valor(id)")
private fun limpar(id: String): Unit = js("window.MerakiTeste.limpar(id)")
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
    var nome by remember { mutableStateOf("") }
    var nota by remember { mutableStateOf("") }
    var aviso by remember { mutableStateOf("") }
    var desvio by remember { mutableStateOf("ainda não tocou") }
    var envio by remember { mutableStateOf("ainda não testou") }
    fun guardar() = gravar(Json.encodeToString(lista, itens.toList())) { aviso = if (it.isEmpty()) "Guardado." else it }

    Column(
        Modifier.fillMaxSize().background(Meraki.colors.ground).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Teste do Meraki", style = Meraki.type.display, color = Meraki.colors.ink)
        Texto("Isto é só um teste: não anote nada de verdade. Leva uns dois minutos.")
        if (!instalado()) Texto("Antes de começar: toque em Compartilhar, depois em Adicionar à Tela de Início, e abra pelo ícone.")
        if (soLeitura()) Texto("O teste está aberto em outra janela. Feche a outra para poder guardar.")
        Jardim(jardim)

        Titulo("1. Escreva e guarde")
        Texto("Escreva uma frase com acento nos dois campos, sem pressa e depois rápido. Toque em Guardar após cada um.")
        Campo(nome, "Campo A") { nome = it }
        Botao("Guardar A") { if (nome.isNotBlank()) { itens.add(0, "A: " + nome.trim()); nome = ""; guardar() } }
        CampoNativo("b", "Campo B", 52)
        Botao("Guardar B") { val t = valor("b"); if (t.isNotBlank()) { itens.add(0, "B: " + t.trim()); limpar("b"); guardar() } }
        if (aviso.isNotEmpty()) Texto(aviso)
        itens.take(8).forEach { Texto("• $it") }

        Titulo("2. Toque no centro do círculo")
        Alvo { desvio = it }
        Texto("Distância: $desvio")

        Titulo("3. Abra a folha de compartilhar")
        Botao("Compartilhar um arquivo") { compartilhar("meraki-teste.txt", itens.joinToString("\n").ifEmpty { "teste" }) { envio = it } }
        Texto("Resultado: $envio")

        Titulo("4. Escreva aqui embaixo")
        Texto("Cada campo precisa continuar visível com o teclado aberto. Feche o teclado e veja se a tela volta ao lugar.")
        Campo(nota, "Campo A", linhas = 3) { nota = it }
        CampoNativo("c", "Campo B", 110)

        Titulo("5. Feche e abra de novo")
        Texto("Feche o app por completo, ligue o modo avião e abra pelo ícone. As frases do passo 1 precisam continuar lá.")

        Titulo("6. Mande uma foto desta parte")
        Texto(
            "Aberturas: ${aberturas()}\nFrases guardadas: ${itens.size}\nPelo ícone: ${if (instalado()) "sim" else "não"}\n" +
                "Pronto para abrir sem internet: ${if (offline()) "sim" else "ainda não"}\nArmazenamento protegido: ${persistente()}\n" +
                "Versão: ${if (tipo() == "js") "compatível" else "rápida"}\nDistância do toque: $desvio\nCompartilhar: $envio\n${aparelho()}",
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable private fun Titulo(t: String) = Text(t, style = Meraki.type.title, color = Meraki.colors.ink, modifier = Modifier.padding(top = 10.dp))
@Composable private fun Texto(t: String) = Text(t, style = Meraki.type.body, color = Meraki.colors.ink)
@Composable private fun Botao(t: String, acao: () -> Unit) = Button(acao, Modifier.heightIn(min = 48.dp)) { Text(t, style = Meraki.type.bodyStrong, color = Meraki.colors.ground) }
@Composable private fun Campo(v: String, rotulo: String, linhas: Int = 1, muda: (String) -> Unit) =
    TextField(v, muda, Modifier.fillMaxWidth(), label = { Text(rotulo) }, singleLine = linhas == 1, minLines = linhas, textStyle = Meraki.type.body.copy(fontSize = 17.sp))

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
                tocou("$x para o lado, $y para baixo")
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
