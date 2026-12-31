@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
package app.meraki.web

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardActionScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.meraki.designsystem.Fraunces
import app.meraki.designsystem.Meraki
import app.meraki.designsystem.Pixelify
import app.meraki.ui.common.pixelPanel
import kotlin.js.js
import kotlinx.coroutines.delay

private fun ligar(digitou: (String) -> Unit, pronto: () -> Unit, saiu: () -> Unit, altura: (Double) -> Unit): Unit = js("window.MerakiCampo.ligar(digitou, pronto, saiu, altura)")
private fun abrir(valor: String, dica: String, linhas: Boolean, numero: Boolean, fecha: Boolean, estilo: String): Unit = js("window.MerakiCampo.abrir(valor, dica, linhas, numero, fecha, estilo)")
private fun lugar(x: Double, y: Double, w: Double, h: Double, corte: String): Unit = js("window.MerakiCampo.lugar(x, y, w, h, corte)")
private fun valor(v: String): Unit = js("window.MerakiCampo.valor(v)")
private fun fechar(): Unit = js("window.MerakiCampo.fechar()")

/**
 * O campo que está sendo escrito. Há um só elemento de texto do navegador, posto por cima do campo ativo; os outros são
 * desenhados. O campo de texto do Compose embaralha as letras no Safari, e um elemento por campo ficaria na frente das caixas de diálogo.
 */
private object Ativo {
    var id by mutableIntStateOf(0)
    /** Muda a cada letra: o campo confere se o valor aceito é o que está escrito (um filtro pode ter tirado algo). */
    var batida by mutableIntStateOf(0)
    var altura by mutableStateOf(0.0)
    var escrito = ""
    var mudou: (String) -> Unit = {}
    var pronto: (() -> Unit)? = null
    var proximo = 1
    init {
        ligar(
            { t -> escrito = t; mudou(t); batida++ },
            { pronto?.invoke() ?: fechar() },
            { id = 0 },
            { altura = it },
        )
    }
}

private object SemEscopo : KeyboardActionScope { override fun defaultKeyboardAction(imeAction: ImeAction) {} }

private fun css(c: Color): String { val v = c.toArgb(); return "rgba(${v shr 16 and 255},${v shr 8 and 255},${v and 255},${(v ushr 24) / 255.0})" }

@Composable
fun CampoNativo(
    value: String, onValueChange: (String) -> Unit, placeholder: String, modifier: Modifier, style: TextStyle,
    singleLine: Boolean, minLines: Int, number: Boolean, onDone: (KeyboardActionScope.() -> Unit)?,
) {
    val c = Meraki.colors
    val id = remember { Ativo.proximo++ }
    val ativo = Ativo.id == id
    // abaixo de 16 o Safari aproxima a página ao focar; o desenho usa o mesmo tamanho para o texto não pular
    val estilo = if (style.fontSize.value < 16f) style.copy(fontSize = 16.sp, lineHeight = 22.sp) else style
    val densidade = LocalDensity.current.density
    val mudou by rememberUpdatedState(onValueChange)
    val pronto by rememberUpdatedState(onDone)
    val onde = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val avista = remember { BringIntoViewRequester() }

    fun colocar() {
        val l = onde[0]?.takeIf { it.isAttached } ?: return
        val p = l.positionInWindow(); val v = l.boundsInWindow()
        val w = l.size.width; val h = l.size.height
        val corte = if (v.isEmpty) "inset(100%)" else listOf(v.top - p.y, p.x + w - v.right, p.y + h - v.bottom, v.left - p.x)
            .joinToString(" ", "inset(", ")") { (if (it > 1f) it / densidade else -2f).toString() + "px" }
        lugar(p.x / densidade.toDouble(), p.y / densidade.toDouble(), w / densidade.toDouble(), h / densidade.toDouble(), corte)
    }
    fun ativar() {
        Ativo.mudou = { mudou(it) }; Ativo.pronto = if (pronto != null) ({ pronto?.invoke(SemEscopo) }) else null
        Ativo.escrito = value; Ativo.altura = 0.0
        val familia = when (estilo.fontFamily) { Pixelify -> "MkJersey"; Fraunces -> "MkFraunces"; else -> "MkFigtree" }
        abrir(value, placeholder, !singleLine, number, onDone != null || singleLine,
            "color:${css(c.ink)};caret-color:${css(c.ink)};--dica:${css(c.ink3)};font:${estilo.fontWeight?.weight ?: 400} ${estilo.fontSize.value}px/${if (estilo.lineHeight.isSp) "${estilo.lineHeight.value}px" else "1.4"} $familia,system-ui,sans-serif")
        Ativo.id = id
        colocar()
    }

    if (ativo) {
        val batida = Ativo.batida
        SideEffect { if (batida >= 0 && value != Ativo.escrito) { Ativo.escrito = value; valor(value) } }
        // o teclado encolhe a tela: o campo volta a ficar à vista
        val tela = LocalWindowInfo.current.containerSize
        LaunchedEffect(tela, Ativo.altura) { delay(80); avista.bringIntoView() }
    }
    DisposableEffect(id) { onDispose { if (Ativo.id == id) { Ativo.id = 0; fechar() } } }

    Box(
        modifier.fillMaxWidth()
            .bringIntoViewRequester(avista)
            .pixelPanel(c.sunken, if (ativo) c.ink3 else c.line, Color.Transparent, radius = 12.dp, depth = 0.dp)
            .clickable(remember { MutableInteractionSource() }, indication = null) { ativar() }
            .semantics { contentDescription = placeholder }
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(
            value.ifEmpty { placeholder }, style = estilo, color = if (value.isEmpty()) c.ink3 else c.ink,
            minLines = if (singleLine) 1 else minLines, maxLines = if (singleLine) 1 else Int.MAX_VALUE, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
                .heightIn(min = if (ativo && !singleLine) Ativo.altura.dp else 0.dp)
                .alpha(if (ativo) 0f else 1f)
                .onGloballyPositioned { onde[0] = it; if (Ativo.id == id) colocar() },
        )
    }
}
