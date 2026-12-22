package app.meraki.ui.editors

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.SnapshotStateMap
import app.meraki.data.MerakiJson
import kotlinx.serialization.KSerializer
import kotlinx.serialization.serializer

/** Guarda como texto o que o Android não sabe guardar sozinho, para sobreviver à rotação da tela. */
internal inline fun <reified T : Any> jsonSaver(serializer: KSerializer<T> = serializer()): Saver<T, String> = Saver(
    save = { MerakiJson.encodeToString(serializer, it) },
    restore = { MerakiJson.decodeFromString(serializer, it) },
)

/** Os formulários abertos na folha que têm algo escrito e ainda não salvo. */
internal val LocalDrafts = compositionLocalOf<SnapshotStateMap<String, Boolean>?> { null }

/** Compara o formulário com o que ele era ao abrir; a folha pergunta antes de jogar fora uma mudança. */
@Composable
internal fun TrackChanges(form: String, fields: List<Any?>) {
    val now = fields.toString()
    val first = rememberSaveable { now }
    val drafts = LocalDrafts.current ?: return
    SideEffect { if (drafts[form] != (now != first)) drafts[form] = now != first }
}
