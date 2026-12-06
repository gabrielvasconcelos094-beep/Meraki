package app.meraki.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.meraki.designsystem.Meraki
import app.meraki.designsystem.MerakiShapes
import app.meraki.designsystem.Spacing

/** Coluna rolável padrão das telas, com margens e espaço livre para a barra flutuante. */
@Composable
fun ScreenColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.screen)
            .padding(top = 26.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        content()
        Spacer(Modifier.height(120.dp))
    }
}

@Composable
fun ScreenTitle(text: String) {
    Text(text, style = Meraki.type.display, color = Meraki.colors.ink, modifier = Modifier.semantics { heading() })
}

/** Cartão de estado vazio: frase em Fraunces e uma linha de apoio. */
@Composable
fun EmptyCard(title: String, body: String) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MerakiShapes.card)
            .background(Meraki.colors.surface)
            .padding(horizontal = 20.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(title, style = Meraki.type.reading, color = Meraki.colors.ink)
        Text(body, style = Meraki.type.support, color = Meraki.colors.ink2)
    }
}
