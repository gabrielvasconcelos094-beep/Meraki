"""O que a cópia do iPhone tem de diferente do Android. O original nunca é alterado: tudo acontece na cópia, em build/.

- INTEIROS: arquivos do Android que têm uma versão própria para a web. Se o original mudar, a montagem para até alguém conferir.
- TROCAS: trechos trocados. O trecho antigo precisa existir uma vez só, igual.
- CORTES: do começo até antes do fim, com a soma do que sai.
- TEXTOS: frases que no iPhone precisam dizer outra coisa. A antiga é conferida.
"""
A = "app/src/main/java/app/meraki/"

# copiados como estão (menos os de FORA e INTEIROS)
PASTAS = ["core/model/src/main/kotlin/app/meraki/core/model", "designsystem/src/main/java/app/meraki/designsystem",
          A + "ui", A + "data", A + "share", A + "export"]
# não existem no iPhone: sons (só depois de confirmado o direito de distribuí-los)
FORA = [A + "ui/focus/SoundPanel.kt", "core/model/src/main/kotlin/app/meraki/core/model/sound/Synth.kt"]

INTEIROS = {
    A + "MainActivity.kt": "", A + "MerakiApplication.kt": "", A + "focus/Focus.kt": "", A + "data/MerakiStore.kt": "",
}

FOCO = A + "ui/focus/FocusScreen.kt"
AJUSTES = A + "ui/settings/SettingsScreen.kt"
APP = A + "ui/MerakiApp.kt"
FORMS = A + "ui/editors/Forms.kt"
LEMBRETES = A + "ui/editors/Reminding.kt"

def fora(*linhas): return [(l + "\n", "") for l in linhas]

TROCAS = {
    FOCO: fora(
        "import android.os.Build", "import android.Manifest", "import android.content.pm.PackageManager",
        "import androidx.activity.compose.rememberLauncherForActivityResult", "import androidx.activity.result.contract.ActivityResultContracts",
        "import androidx.core.content.ContextCompat", "import app.meraki.focus.Ambience", "import app.meraki.focus.SoundPlan",
        "import app.meraki.core.model.sound.Sound", "import app.meraki.core.model.sound.SoundMix",
        "    var canSilence by remember { mutableStateOf(Focus.canSilence(ctx)) }",
        "        canSilence = Focus.canSilence(ctx)",
        "            if (running?.silenced == true) Text(stringResource(R.string.focus_silenced), style = Meraki.type.caption, color = Meraki.colors.ink2)",
        "                        if (sound.onBreak) startSound(state?.endsAt)",
        "                        if (state?.isBreak != true || sound.onBreak) startSound(state?.endsAt)",
    ) + [
        ("state = Focus.state(ctx); justDone = null\n                startSound(state?.endsAt)\n", "state = Focus.state(ctx); justDone = null\n"),
        # reaberto depois, o foco vale para a hora em que acabou
        ("repo.logFocus(done.practiceId, done.projectId, done.totalMinutes, done.label)", "repo.logFocus(done.practiceId, done.projectId, done.totalMinutes, done.label, java.time.Instant.ofEpochMilli(done.endsAt))"),
    ],
    AJUSTES: fora(
        "import android.net.Uri", "import androidx.activity.compose.rememberLauncherForActivityResult", "import androidx.activity.result.contract.ActivityResultContracts",
        "import app.meraki.focus.Focus",
    ) + [
        (' + (if (st.silenceOnFocus) " · " + stringResource(R.string.settings_now_silence) else "")', ""),
        ('exporter.launch("meraki-backup-$date.json")', 'exporter("meraki-backup-$date.json")'),
        ('importer.launch(arrayOf("application/json", "application/octet-stream", "text/plain", "*/*"))', "importer()"),
    ],
    APP: fora("import androidx.activity.compose.rememberLauncherForActivityResult", "import androidx.activity.result.contract.ActivityResultContracts"),
    LEMBRETES: fora(
        "import android.Manifest", "import android.content.Intent", "import android.os.Build", "import android.provider.Settings as SystemSettings",
        "import androidx.activity.compose.rememberLauncherForActivityResult", "import androidx.activity.result.contract.ActivityResultContracts",
        "import app.meraki.remind.ReminderScheduler",
    ),
    FORMS: [("""                FieldLabel(stringResource(R.string.field_reminder))
                BeforeChooser(remind) { remind = it }
""", "")],
    A + "data/MerakiRepository.kt": [
        ("Dispatchers.IO", "Dispatchers.Default"),
        ("fun logFocus(practiceId: String?, projectId: String?, minutes: Int, label: String) = edit { d, now ->\n",
         "fun logFocus(practiceId: String?, projectId: String?, minutes: Int, label: String, end: Instant? = null) = edit { d, agora ->\n        val now = end ?: agora\n"),
    ],
    A + "share/GardenImage.kt": fora("import android.content.Intent", "import androidx.core.content.FileProvider", "import java.io.File"),
    A + "export/WeekPdf.kt": fora("import android.graphics.pdf.PdfDocument", "import android.net.Uri"),
}

CORTES = {
    FOCO: [
        ("    val notifPermission = remember", "    ScreenColumn(bottomSpace = 48.dp) {\n        TopBar(onBack", "", ""),
        ("            SectionLabel(stringResource(R.string.sound_section)", "            PillButton(stringResource(R.string.focus_start), {", "",
         "            Text(stringResource(R.string.web_focus_note), style = Meraki.type.support, color = Meraki.colors.ink2)\n"),
        ("                // o pedido de notificação só existe", "                val t = target\n", "", ""),
        ("            if (sound.layers.isNotEmpty() && running.pausedLeft", "            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {\n                if (running.pausedLeft == null) {", "", ""),
    ],
    AJUSTES: [
        ("    val exporter = rememberLauncher", "    if (page == null) {\n        SettingsIndex(", "", '''    val exporter = { name: String ->
        val text = Backup.export(repo.data.value, BuildConfig.VERSION_NAME, Instant.now())
        app.meraki.web.Navegador.entregar(name, "application/json", text.encodeToByteArray()) { r ->
            if (r == "ok") { repo.updateSettings { it.copy(lastBackupOn = repo.today(), backupSnoozedUntil = null) }; message = exportedMsg } // só depois de entregue
            else if (r != "cancelado") message = failedMsg
        }
    }
    val importer = {
        app.meraki.web.Navegador.escolherArquivo { text ->
            when (val r = Backup.parse(text)) {
                is BackupResult.Ok -> pending = r.backup
                BackupResult.NotABackup -> message = notBackupMsg
                BackupResult.NewerVersion -> message = newerMsg
            }
        }
    }

'''),
        ("                                ToggleRow(stringResource(R.string.focus_silence_toggle)", "                            }\n                        }\n                }\n                SettingsPage.Backup -> {", "", ""),
        ("                        SectionLabel(stringResource(R.string.settings_widget_title)", "                }\n                SettingsPage.Garden -> {", "", ""),
        # nome e e-mail do criador são dados pessoais: não vão para o site
        ("                            Text(stringResource(R.string.about_creator_title)", "                            Spacer(Modifier.height(12.dp))\n                            Text(stringResource(R.string.about_version", "", ""),
    ],
    APP: [
        ("    val pdfFailed = stringResource", "    var selectedDay by rememberSaveable(today)", "", "    val pdfFileName = stringResource(R.string.pdf_file_name)\n    val pdfFailed = stringResource(R.string.pdf_failed)\n    val pdfDone = stringResource(R.string.pdf_done)\n"),
        ("    val exportPdf: () -> Unit = ", "\n    // Voltar desfaz um passo", "", '''    val exportPdf: () -> Unit = {
        val pdf = runCatching { WeekPdf.pdf(ctx, repo.data.value, repo.today()) }.getOrNull()
        if (pdf == null) Toast.makeText(ctx, pdfFailed, Toast.LENGTH_LONG).show()
        else app.meraki.web.Navegador.entregar(pdfFileName, "application/pdf", pdf) { r ->
            if (r != "cancelado") Toast.makeText(ctx, if (r == "ok") pdfDone else pdfFailed, Toast.LENGTH_SHORT).show()
        }
    }
'''),
    ],
    LEMBRETES: [("/** Quantos minutos antes do horário lembrar", "/** Os passos de uma atividade", "", "")],
    FORMS: [("        FieldLabel(stringResource(R.string.field_reminder))\n        if (timed > 0)", "        FieldLabel(stringResource(R.string.field_project))\n        ProjectChooser(data, projectId, { projectId = it }, stringResource(R.string.project_none))", "", "")],
    A + "ui/common/Components.kt": [
        ("    val c = Meraki.colors\n    BasicTextField(", "@Composable\nfun ColorSwatch(", "",
         "    app.meraki.web.CampoNativo(value, onValueChange, placeholder, modifier, style, singleLine, minLines, number, keyboardActions?.onDone)\n}\n\n"),
    ],
    A + "share/GardenImage.kt": [
        ("    /** Grava a imagem no cache", "}\n<fim>", "", '''    /** Entrega a imagem à folha de compartilhamento do iPhone. */
    fun share(ctx: Context, garden: Garden, today: LocalDate, pixel: Boolean, night: Boolean) {
        app.meraki.web.Navegador.entregar("meraki-jardim-$today.png", "image/png", render(ctx, garden, today, pixel, night).png()) {}
    }
'''),
    ],
    A + "export/WeekPdf.kt": [
        ("    /** Desenha tudo antes e só então grava", "    /** O cronograma como imagem, para a prévia", "",
         "    /** Uma folha A4 com o mesmo desenho, em alta resolução. */\n    fun pdf(ctx: Context, data: MerakiData, today: LocalDate): ByteArray = app.meraki.web.pdfDeImagem(bitmap(ctx, data, today, 4f), W, H)\n\n"),
    ],
}

TEXTOS = {
    "backup_body": ("Seus dados ficam só neste aparelho. Exporte um backup de vez em quando e guarde onde preferir (Drive, e-mail, computador). Para restaurar, escolha um arquivo de backup: ele substitui todo o conteúdo atual.",
                    "Seus dados ficam só neste iPhone, dentro do ícone do Meraki: apagar o ícone apaga tudo. Exporte um backup de vez em quando e guarde fora do app (em Arquivos, no iCloud ou por e-mail). Para restaurar, escolha um arquivo de backup: ele substitui todo o conteúdo atual."),
    "backup_due_since": ("O último foi %1$s. Se o aparelho se perder, só o backup traz tudo de volta.", "O último foi %1$s. Se o ícone for apagado ou o iPhone se perder, só o backup traz tudo de volta."),
    "backup_due_never": ("Não há registro de nenhum. Se o aparelho se perder, só o backup traz tudo de volta.", "Não há registro de nenhum. Se o ícone for apagado ou o iPhone se perder, só o backup traz tudo de volta."),
    "copies_body": ("O app guarda sozinho como tudo estava no começo de cada um dos últimos 7 dias de uso, e há cerca de uma hora. Elas ficam neste aparelho e somem com ele. Toque numa cópia para voltar a ela.",
                    "O app guarda sozinho como tudo estava no começo de cada um dos últimos 7 dias de uso, e há cerca de uma hora. Elas ficam dentro do ícone do Meraki e somem se ele for apagado. Toque numa cópia para voltar a ela."),
    "abbr_help": ("Aparece no widget e no quadro da parede. Ajuda a distinguir coisas da mesma área.", "Aparece no quadro da parede. Ajuda a distinguir coisas da mesma área."),
    "settings_theme_body": ("Automático segue o claro/escuro do celular. O widget mantém as cores claras.", "Automático segue o claro/escuro do iPhone."),
    "pdf_done": ("PDF salvo.", "PDF pronto."),
}
NOVOS = {
    "web_focus_note": "O iPhone não deixa o Meraki tocar nem avisar com a tela bloqueada ou em outro app. O tempo continua contando, e o foco é registrado quando você voltar.",
}
