package app.meraki.ui.garden

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.meraki.R
import app.meraki.core.model.*
import app.meraki.designsystem.*
import app.meraki.ui.art.cachedScene
import app.meraki.ui.art.garden
import app.meraki.ui.art.look
import app.meraki.ui.art.sceneScale
import app.meraki.ui.art.speciesPreview
import app.meraki.ui.common.*
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun GardenScreen(data: MerakiData, today: LocalDate, onOpenPlant: (String) -> Unit, onNewArea: () -> Unit, onOpenRespite: () -> Unit = {}) {
    val garden = data.garden(today)
    ScreenColumn {
        ScreenTitle(stringResource(R.string.garden_title))
        // em pousio, nada de chamar para a reposição
        val resting = Respites.active(data, today) != null && garden.plants.any { it.health >= Health.Thirsty }
        Text(if (resting) stringResource(R.string.garden_sentence_respite) else gardenSentence(garden, data.settings.rewards), style = Meraki.type.reading, color = Meraki.colors.ink2, modifier = Modifier.padding(horizontal = 2.dp))

        app.meraki.ui.editors.RespiteBanner(data, today, onOpenRespite)

        GardenView(garden, data.settings.teasing, onOpenPlant)
        val ctx = androidx.compose.ui.platform.LocalContext.current
        val pixel = Meraki.isPixel
        val night = Meraki.colors.isDark
        val failed = stringResource(R.string.share_garden_error)
        PillButton(stringResource(R.string.share_garden), {
            runCatching { app.meraki.share.GardenImage.share(ctx, garden, today, pixel, night) }
                .onFailure { android.widget.Toast.makeText(ctx, failed, android.widget.Toast.LENGTH_SHORT).show() }
        }, primary = false, icon = PixelIcons.Share)

        if (garden.plants.isEmpty()) {
            EmptyCard(
                stringResource(R.string.garden_empty_title),
                stringResource(R.string.garden_empty_body),
                action = { PillButton(stringResource(R.string.action_new_area), onNewArea, icon = PixelIcons.Add) },
            )
        }

        // as plantas, uma a uma
        garden.plants.forEach { p -> PlantCard(p) { onOpenPlant(p.areaId) } }

        SectionLabel(stringResource(R.string.garden_how_title), icon = PixelIcons.Garden)
        SurfaceCard(padding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                HowLine(stringResource(R.string.garden_how_area), SpeciesLook("ipe_amarelo", 4, 0, 3))
                HowLine(stringResource(R.string.garden_how_thirsty), SpeciesLook("roseira", 3, 0, 4, thirsty = true))
                HowLine(stringResource(R.string.garden_how_sick, data.careLimit(data.weekStart(today)), data.toleranceWeeks(data.weekStart(today))), SpeciesLook("laranjeira", 3, 1, 5))
                HowLine(stringResource(R.string.garden_how_dead), SpeciesLook("mangueira", 3, 3, 8))
                HowLine(data.settings.rewards.valid().let { stringResource(R.string.garden_how_week, it.bird, it.rain) }, SpeciesLook("girassol", 4, 0, 2))
                HowLine(stringResource(R.string.garden_how_respite), SpeciesLook("ipe_amarelo", 3, 0, 2))
            }
        }
    }
}

/** A frase de cada visita da semana, com o limite que a pessoa escolheu (D-056). */
@Composable
internal fun moodText(mood: Mood, rewards: RewardLimits): String {
    val l = rewards.valid()
    return when (mood) {
        Mood.FlowerRain -> if (l.rain == 100) stringResource(R.string.mood_rain) else stringResource(R.string.mood_rain_from, l.rain)
        Mood.Hummingbird -> stringResource(R.string.mood_hummingbird, l.bird)
        Mood.Ghost -> stringResource(R.string.mood_ghost, l.ghost)
        Mood.None -> stringResource(R.string.mood_none)
    }
}

@Composable
private fun gardenSentence(g: Garden, rewards: RewardLimits): String = when {
    g.plants.isEmpty() -> stringResource(R.string.garden_sentence_empty)
    g.plants.any { it.health == Health.Dead } -> stringResource(R.string.garden_sentence_dead)
    g.plants.any { it.health >= Health.Sick } -> stringResource(R.string.garden_sentence_sick)
    g.plants.any { it.health == Health.Thirsty } -> stringResource(R.string.garden_sentence_thirsty)
    g.mood == Mood.FlowerRain || g.mood == Mood.Hummingbird -> moodText(g.mood, rewards)
    g.plants.any { it.stage == PlantStage.Peak } -> stringResource(R.string.garden_care_flourishing)
    else -> stringResource(R.string.garden_care_growing)
}

/** A cena do jardim com cada planta tocável e os bichos da semana por cima. */
@Composable
private fun GardenView(garden: Garden, teasing: Boolean, onOpenPlant: (String) -> Unit) {
    val night = Meraki.colors.isDark
    val items = remember(garden) { garden.plants.map { SceneItem.Tree(it.areaId, it.look()) } }
    val names = remember(garden) { garden.plants.associate { it.areaId to it.name } }
    val care = when {
        garden.plants.isEmpty() -> 1
        garden.plants.any { it.health == Health.Dead } -> 0
        garden.mood == Mood.FlowerRain || garden.mood == Mood.Hummingbird -> 3
        garden.plants.any { it.health >= Health.Sick } -> 1
        else -> 2
    }
    val pixel = Meraki.isPixel
    val scale = sceneScale()
    val density = LocalDensity.current
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .then(
                if (pixel) Modifier.pixelPanel(Meraki.colors.sunken, Meraki.colors.ink, Meraki.colors.shadow, radius = 16.dp, depth = 5.dp, borderWidth = 3.dp).padding(3.dp).clip(RoundedCornerShape(13.dp))
                else Modifier.pixelPanel(Meraki.colors.sunken, Meraki.colors.line, Meraki.colors.shadow, radius = 24.dp, depth = 6.dp, borderWidth = 1.dp).clip(RoundedCornerShape(29.dp)),
            ),
    ) {
        val w = maxOf(60, constraints.maxWidth / scale)
        val (h, slots) = remember(items, w) { GardenScene.layout(w, items) }
        val unit: Dp = with(density) { scale.toDp() }
        val left = (constraints.maxWidth - w * scale) / 2
        val leftDp = with(density) { left.toDp() }
        if (pixel) {
            val image = remember(items, w, h, care, night, garden.wildflowers) {
                PixelCanvas(w, h).apply { GardenScene.draw(this, GardenSpec(items, garden.wildflowers, care, night), slots) }.toImageBitmap()
            }
            Canvas(Modifier.fillMaxWidth().height(unit * h)) {
                drawImage(image, dstOffset = IntOffset(left, 0), dstSize = IntSize(w * scale, h * scale), filterQuality = FilterQuality.None)
            }
        } else {
            val illustrated = Meraki.isIllustrated
            val spec = remember(items, care, night, garden.wildflowers, illustrated) { GardenSpec(items, garden.wildflowers, care, night, illustrated = illustrated) }
            Box(
                Modifier.fillMaxWidth().height(unit * h).cachedScene(spec, slots, w, h, scale, left) {
                    OrganicScenes.garden(this, w, h, scale.toFloat(), left.toFloat(), spec, slots, OrganicScenes.Yard(critters = false))
                },
            )
            GardenLife(garden.mood, care, night, scale.toFloat(), Modifier.fillMaxWidth().height(unit * h))
        }
        slots.forEach { slot ->
            val id = slot.item.id
            val name = names[id].orEmpty()
            Box(
                Modifier
                    .offset(x = leftDp + unit * slot.x, y = unit * slot.y)
                    .size(unit * slot.w, unit * slot.h)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button) { onOpenPlant(id) }
                    .semantics { contentDescription = name },
            )
            Text(
                name,
                style = pixelLabel(0.66f),
                color = if (night && !pixel) Color(0xFFF3E9D6) else Color(0xFF3A2E26),
                maxLines = 2, // nomes longos quebram em duas linhas em vez de virar "Trabalho e carr…"
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .offset(x = leftDp + unit * (slot.x + 4), y = unit * (slot.y + slot.h + 1))
                    .width(unit * (slot.w - 8))
                    .then(
                        if (pixel) Modifier.pixelPanel(Color(0xFFFFF4D6), Color(0xFF8A6A48), Color.Transparent, radius = 4.dp, depth = 0.dp, borderWidth = 1.5.dp)
                        else Modifier.clip((if (name.length > 13) RoundedCornerShape(14.dp) else RoundedCornerShape(50))).background(if (night) Color(0xC21A1622) else Color(0xE6FFFCF6)),
                    )
                    .padding(horizontal = 3.dp, vertical = 1.dp),
            )
        }
        val sceneH = unit * h
        when (garden.mood) {
            // nos estilos vetoriais, quem voa e cai está em GardenLife
            Mood.FlowerRain -> if (pixel) { FlowerRain(maxWidth, sceneH, unit); Hummingbird(maxWidth, sceneH, unit) }
            Mood.Hummingbird -> if (pixel) Hummingbird(maxWidth, sceneH, unit)
            Mood.Ghost -> if (teasing) Ghost(maxWidth, sceneH, unit)
            Mood.None -> {}
        }
    }
}

@Composable
private fun rememberSprite(key: String, make: () -> PixelCanvas): ImageBitmap = remember(key) { make().toImageBitmap() }

/** Desenho vetorial de um bicho da cena, no tamanho [w]×[h] unidades. */
@Composable
private fun VectorSprite(w: Int, h: Int, unit: Dp, modifier: Modifier = Modifier, draw: androidx.compose.ui.graphics.drawscope.DrawScope.(k: Float) -> Unit) {
    Canvas(modifier.size(unit * w, unit * h)) { draw(size.width / w) }
}

@Composable
private fun SpriteImage(image: ImageBitmap, unit: Dp, modifier: Modifier = Modifier) {
    val w = unit * image.width; val h = unit * image.height
    Canvas(modifier.size(w, h)) {
        drawImage(image, dstOffset = IntOffset.Zero, dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.None)
    }
}

/** Beija-flor em pixels: passeia pelo jardim batendo as asas. */
@Composable
private fun Hummingbird(width: Dp, height: Dp, unit: Dp) {
    val f0 = rememberSprite("hb0") { Sprites.hummingbird(0) }
    val f1 = rememberSprite("hb1") { Sprites.hummingbird(1) }
    val t = rememberInfiniteTransition(label = "hb")
    val flap by t.animateFloat(0f, 1f, infiniteRepeatable(tween(220, easing = LinearEasing)), label = "flap")
    val path by t.animateFloat(0f, 1f, infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Reverse), label = "path")
    val x = (width - unit * 16) * path
    val y = height * 0.18f + unit * (6 * sin(path * 6 * PI)).toFloat()
    val m = Modifier.offset(x, y).graphicsLayer { scaleX = if (path > 0.5f) -1f else 1f }
    SpriteImage(if (flap < 0.5f) f0 else f1, unit, m)
}

/** Fantasma com a plaquinha "Shame on you", flutuando. */
@Composable
internal fun Ghost(width: Dp, height: Dp, unit: Dp) {
    val ghost = rememberSprite("ghost") { Sprites.ghost() }
    val sign = rememberSprite("sign") { Sprites.sign(36) }
    val t = rememberInfiniteTransition(label = "ghost")
    val bob by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bob")
    val drift by t.animateFloat(0f, 1f, infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Reverse), label = "drift")
    // lambda: a posição muda a cada quadro sem recompor
    Box(Modifier.offset { IntOffset(((width - unit * 60) * drift).roundToPx(), (height * 0.12f + unit * (4 * bob)).roundToPx()) }) {
        // a placa fica atrás: o fantasma a segura pela estaca e o rosto dele aparece inteiro
        Box(Modifier.offset(x = unit * 22, y = unit * 1)) {
            if (Meraki.isPixel) SpriteImage(sign, unit) else VectorSprite(36, 20, unit) { k -> OrganicScenes.sign(this, k, 36) }
            Box(Modifier.size(unit * 36, unit * 12), contentAlignment = Alignment.Center) {
                Text(
                    "SHAME ON YOU",
                    style = PixelLabel.copy(fontSize = (unit.value * 3.3f).sp, lineHeight = (unit.value * 3.6f).sp, fontWeight = FontWeight.Bold),
                    color = Color(0xFFB0302A),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }
        if (Meraki.isPixel) SpriteImage(ghost, unit, Modifier.graphicsLayer { alpha = 0.95f })
        else VectorSprite(30, 28, unit, Modifier.graphicsLayer { alpha = 0.96f }) { k -> OrganicScenes.ghost(this, k) }
    }
}

/** Chuva de flores em pixels: a semana foi completa. */
@Composable
private fun FlowerRain(width: Dp, height: Dp, unit: Dp) {
    val flower = rememberSprite("yflower") { Sprites.yellowFlower() }
    val t = rememberInfiniteTransition(label = "rain")
    val fall by t.animateFloat(0f, 1f, infiniteRepeatable(tween(5200, easing = LinearEasing)), label = "fall")
    val flakes = remember { List(16) { i -> Triple((i * 37 % 100) / 100f, (i * 53 % 100) / 100f, 0.7f + (i % 4) * 0.15f) } }
    flakes.forEach { (x0, phase, speed) ->
        val p = (fall * speed + phase) % 1f
        val x = (width - unit * 7) * ((x0 + 0.04f * sin(p * 2 * PI * 2).toFloat() + 1f) % 1f)
        val y = (height + unit * 8) * p - unit * 8
        SpriteImage(flower, unit, Modifier.offset(x, y).rotate(p * 360f))
    }
}

/** A visita da semana em miniatura, no estilo em uso, sobre um fundo de noite ou de céu. */
@Composable
internal fun MoodIcon(mood: Mood, size: Dp) {
    val back = if (mood == Mood.Ghost) Color(0xFF4A4668) else if (Meraki.colors.isDark) Color(0xFF2F4A46) else Color(0xFFD5EBDD)
    Box(Modifier.size(size).clip(RoundedCornerShape(if (Meraki.isPixel) 8.dp else 14.dp)).background(back), contentAlignment = Alignment.Center) {
        if (Meraki.isPixel) {
            val image = rememberSprite("icon$mood") { when (mood) { Mood.Ghost -> Sprites.ghost(); Mood.FlowerRain -> Sprites.yellowFlower(); else -> Sprites.hummingbird(0) } }
            SpriteImage(image, size * 0.8f / maxOf(image.width, image.height))
        } else Canvas(Modifier.size(size)) {
            val u = this.size.width
            when (mood) {
                Mood.FlowerRain -> listOf(Triple(0.08f, 0.34f, 0.075f), Triple(0.5f, 0.06f, 0.055f), Triple(0.52f, 0.54f, 0.06f)).forEachIndexed { i, (x, y, k) ->
                    translate(u * x, u * y) { OrganicScenes.petal(this, u * k, listOf(0, 3, 2)[i]) }
                }
                Mood.Ghost -> translate(u * 0.14f, u * 0.08f) { OrganicScenes.ghost(this, u * 0.03f) }
                else -> translate(u * 0.08f, u * 0.14f) { OrganicScenes.hummingbird(this, u * 0.05f, 0.2f) }
            }
        }
    }
}

/** Uma planta com o que ela precisa: estágio, saúde e a semana da área. */
@Composable
private fun PlantCard(p: AreaPlant, onClick: () -> Unit) {
    val look = p.look()
    Row(
        Modifier.fillMaxWidth().panel().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SpeciesPlant(look, Modifier.size(width = 64.dp, height = 74.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(p.name, style = Meraki.type.bodyStrong.copy(fontFamily = Meraki.type.accent, fontSize = Meraki.type.reading.fontSize), color = Meraki.colors.ink)
            Text(speciesName(p.species) + " · " + stageName(p.stage, p.species), style = Meraki.type.support, color = Meraki.colors.ink2)
            HealthTag(p)
            p.week?.let { w ->
                val r = w.ratio ?: 0.0
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) { ShareBar(r, 0.0, height = 6.dp) }
                    // a linha de cima fala da semana passada; a barra, desta
                    Text(stringResource(R.string.garden_this_week, (r * 100 + 1e-6).toInt()), style = Meraki.type.caption, color = Meraki.colors.ink3)
                }
            }
        }
        PixelIcon(PixelIcons.Next, Meraki.colors.ink3, size = 16.dp)
    }
}

@Composable
fun HealthTag(p: AreaPlant) {
    val dark = Meraki.colors.isDark
    val (text, color) = when (p.health) {
        Health.Healthy -> stringResource(R.string.health_ok) to Meraki.colors.brand
        Health.Thirsty -> plural(R.plurals.health_thirsty, p.failing, p.failing, p.items) to (if (dark) Color(0xFFD3C26A) else Color(0xFF75661A))
        Health.Sick -> (if (p.idle) stringResource(R.string.health_sick_idle) else sickText(R.string.health_sick, p)) to (if (dark) Color(0xFFE8B84E) else Color(0xFF8A5A00))
        Health.VerySick -> (if (p.idle) stringResource(R.string.health_very_sick_idle) else sickText(R.string.health_very_sick, p)) to (if (dark) Color(0xFFF0986A) else Color(0xFFA5481C))
        Health.Dead -> stringResource(R.string.health_dead) to (if (dark) Color(0xFFF08A82) else Color(0xFF8C3A34))
    }
    Text(text, style = Meraki.type.caption, color = color)
}

/** O motivo da doença em números: a semana passada contra o mínimo, ou a recuperação em curso (D-057). */
@Composable
private fun sickText(name: Int, p: AreaPlant): String {
    val w = p.lastWeek ?: return stringResource(name)
    return if (w.enough) stringResource(R.string.health_recovering, stringResource(name), w.percent)
    else stringResource(R.string.health_last_week, stringResource(name), w.percent, w.limit)
}

@Composable
fun speciesName(s: Species): String = stringResource(
    when (s) {
        Species.Cacto -> R.string.sp_cacto
        Species.Goiabeira -> R.string.sp_goiabeira
        Species.Mangueira -> R.string.sp_mangueira
        Species.Roseira -> R.string.sp_roseira
        Species.Begonia -> R.string.sp_begonia
        Species.Girassol -> R.string.sp_girassol
        Species.Margarida -> R.string.sp_margarida
        Species.Lirio -> R.string.sp_lirio
        Species.Cajueiro -> R.string.sp_cajueiro
        Species.IpeAmarelo -> R.string.sp_ipe_amarelo
        Species.IpeRosa -> R.string.sp_ipe_rosa
        Species.Flamboyant -> R.string.sp_flamboyant
        Species.AlecrimDourado -> R.string.sp_alecrim
        Species.Jaqueira -> R.string.sp_jaqueira
        Species.Laranjeira -> R.string.sp_laranjeira
        Species.Salgueiro -> R.string.sp_salgueiro
        Species.Carvalho -> R.string.sp_carvalho
        Species.Cerejeira -> R.string.sp_cerejeira
        Species.Coqueiro -> R.string.sp_coqueiro
        Species.PalmeiraReal -> R.string.sp_palmeira_real
        Species.Tulipa -> R.string.sp_tulipa
        Species.Lavanda -> R.string.sp_lavanda
        Species.Hortensia -> R.string.sp_hortensia
        Species.Papoula -> R.string.sp_papoula
        Species.Orquidea -> R.string.sp_orquidea
    },
)

@Composable
fun stageName(stage: PlantStage, s: Species): String = stringResource(
    when (stage) {
        PlantStage.Seed -> R.string.stage_seed
        PlantStage.Sprout -> R.string.stage_sprout
        PlantStage.Young -> R.string.stage_young
        PlantStage.Adult -> R.string.stage_adult
        PlantStage.Peak -> if (s.fruits) R.string.stage_fruit else R.string.stage_bloom
    },
)

@Composable
private fun HowLine(text: String, look: SpeciesLook) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        SpeciesPlant(look, Modifier.size(width = 52.dp, height = 60.dp))
        Spacer(Modifier.width(14.dp))
        Text(text, style = Meraki.type.support, color = Meraki.colors.ink2, modifier = Modifier.weight(1f))
    }
}

/** Seletor de espécie: as plantas no auge, para escolher a da área. */
@Composable
fun SpeciesPicker(selected: String, onSelect: (String) -> Unit) {
    val rows = Species.entries.chunked(3)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { sp ->
                    val isSel = sp.key == selected
                    val look = speciesPreview(sp)
                    val name = speciesName(sp)
                    Column(
                        Modifier
                            .weight(1f)
                            .pixelPanel(
                                if (isSel) Meraki.colors.brand.copy(alpha = 0.18f) else Meraki.colors.sunken,
                                if (isSel) Meraki.colors.brand else Meraki.colors.line,
                                Color.Transparent, radius = 10.dp, depth = 0.dp, borderWidth = if (isSel) 3.dp else 2.dp,
                            )
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(role = Role.RadioButton) { onSelect(sp.key) }
                            .semantics { contentDescription = name }
                            .padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        SpeciesPlant(look, Modifier.size(width = 56.dp, height = 64.dp))
                        Text(name, style = Meraki.type.caption, color = Meraki.colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/**
 * A vergonha: quando uma planta morre, o sino toca e o jardim inteiro repete "SHAME! SHAME! SHAME!".
 * Aparece uma vez por morte; dá para replantar na hora.
 */
@Composable
fun ShameOverlay(plant: AreaPlant, onReplant: () -> Unit, onDismiss: () -> Unit) {
    val bell = rememberSprite("bell") { Sprites.bell() }
    val look = plant.look()
    val t = rememberInfiniteTransition(label = "shame")
    val swing by t.animateFloat(-18f, 18f, infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "swing")
    var shown by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { repeat(3) { kotlinx.coroutines.delay(650); shown++ } }
    val shake by t.animateFloat(-1f, 1f, infiniteRepeatable(tween(70), RepeatMode.Reverse), label = "shake")
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xEE14100E))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
        contentAlignment = Alignment.Center,
    ) {
        Column(Modifier.padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (Meraki.isPixel) SpriteImage(bell, 5.dp, Modifier.rotate(swing))
            else Canvas(Modifier.size(90.dp, 100.dp).rotate(swing)) { OrganicScenes.bell(this) }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                repeat(shown) {
                    Text(
                        "SHAME!",
                        style = Meraki.type.display.copy(fontSize = 44.sp, lineHeight = 48.sp),
                        color = Color(0xFFE5483C),
                        modifier = Modifier.offset { IntOffset((shake * 4).dp.roundToPx(), 0) },
                    )
                }
            }
            SpeciesPlant(look, Modifier.size(width = 120.dp, height = 140.dp))
            Text(stringResource(R.string.shame_body, plant.name), style = Meraki.type.reading, color = Color(0xFFF6EDD6), textAlign = TextAlign.Center)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PillButton(stringResource(R.string.shame_later), onDismiss, primary = false)
                PillButton(stringResource(R.string.plant_replant), onReplant, icon = PixelIcons.Flower)
            }
        }
    }
}
