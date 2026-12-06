package app.lumo.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.lumo.state.Backdrop
import app.lumo.state.Cover
import app.lumo.state.Leave
import app.lumo.state.Prefs

private val LEAVING = listOf(
    Leave.PIP to ("Mini-fenêtre" to "La vidéo continue en petit par-dessus les autres applis."),
    Leave.SOUND to ("Son en arrière-plan" to "On l'entend comme une musique ; la notification la contrôle."),
    Leave.PAUSE to ("Pause" to "La vidéo s'arrête. La musique, elle, continue toujours."),
)

private val BACKDROPS = listOf(
    Backdrop.COVER to "Pochette", Backdrop.SCENE to "Scène", Backdrop.SOUND to "Son", Backdrop.THEME to "Thème",
)
private val BACKDROP_HINTS = mapOf(
    Backdrop.COVER to "Des nappes de lumière lentes, aux couleurs de la pochette du morceau.",
    Backdrop.SCENE to "Une scène qui vit derrière la musique.",
    Backdrop.SOUND to "Un halo et des ondes qui suivent le son. Avec libVLC, le fond respire seulement.",
    Backdrop.THEME to "Les couleurs du thème de Lumo (ou de WuOS), qui glissent doucement.",
)
private val SCENES = listOf(Backdrop.JELLY to "Méduses", Backdrop.VORTEX to "Vortex")
private val COVERS = listOf(Cover.DISC to "Disque", Cover.SQUARE to "Carré", Cover.VINYL to "Vinyle", Cover.NONE to "Sans")

/**
 * Lumo's settings, a page of its own, open from the ⋮ of every screen: the
 * music player's background (seen live at the top), its cover, Android's
 * media notification, what a video does when one leaves, the updates.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(onClose: () -> Unit) {
    val c = LumoThemeTokens.colors
    val context = LocalContext.current
    val s by Prefs.settings.collectAsStateWithLifecycle()
    val play = rememberPlayState()
    var updating by remember { mutableStateOf(false) }
    if (updating) UpdateDialog { updating = false }
    BackHandler { onClose() }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        TopBar("Réglages", onBack = onClose)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Section("Lecteur de musique") {
                // The background as it will be, with the song playing now (else the theme's colours).
                val cover = rememberCover(play.uri.takeIf { !play.video })
                val tints = remember(cover, s.backdrop, c) { backdropTints(s, c, cover) }
                Box(Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(16.dp))) {
                    MusicBackdrop(s, tints, playing = play.playing || play.title == null, Modifier.fillMaxSize())
                    Box(Modifier.fillMaxSize().background(veilColour(s, c).copy(alpha = s.veil)))
                    Text(
                        if (play.title != null && !play.video) play.title!! else "Aperçu",
                        color = if (inkLight(s, c)) Color.White else c.text,
                        fontFamily = LumoThemeTokens.type.display, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 1,
                        modifier = Modifier.align(Alignment.BottomStart).padding(14.dp),
                    )
                }
                Label("Fond")
                Choices(BACKDROPS, s.backdrop) { v -> Prefs.update { it.copy(backdrop = v) } }
                Hint(BACKDROP_HINTS[s.backdrop].orEmpty())
                if (s.backdrop == Backdrop.SCENE) Choices(SCENES, s.scene) { v -> Prefs.update { it.copy(scene = v) } }
                Level("Intensité", s.intensity, 0.2f..1f, "${(s.intensity * 100).toInt()} %") { v -> Prefs.update { it.copy(intensity = v) } }
                Level("Vitesse", s.speed, 0.3f..2f, "×" + "%.1f".format(s.speed).replace('.', ',')) { v -> Prefs.update { it.copy(speed = v) } }
                Level("Voile", s.veil, 0f..0.7f, "${(s.veil * 100).toInt()} %") { v -> Prefs.update { it.copy(veil = v) } }
                Hint("Le voile assombrit le fond pour que le titre reste lisible.")
                Label("Pochette")
                Choices(COVERS, s.cover) { v -> Prefs.update { it.copy(cover = v) } }
                Label("Couleur des boutons")
                Choices(listOf(false to "Thème", true to "Pochette"), s.coverButtons) { v -> Prefs.update { it.copy(coverButtons = v) } }
            }

            Section("Volet Android") {
                Choices(listOf(false to "Pochette (sinon le fond)", true to "Fond du lecteur"), s.shadeBackdrop) { v -> Prefs.update { it.copy(shadeBackdrop = v) } }
                Hint("Android dessine lui-même ce volet : l'image y reste fixe. Elle change au morceau suivant.")
            }

            Section("En quittant une vidéo") {
                Column(Modifier.selectableGroup()) {
                    LEAVING.forEach { (key, texts) ->
                        val (name, hint) = texts
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                .clickable(role = Role.RadioButton) { Prefs.update { it.copy(onLeave = key) } }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(s.onLeave == key, onClick = null, colors = RadioButtonDefaults.colors(selectedColor = c.primary, unselectedColor = c.muted))
                            Column(Modifier.padding(start = 12.dp)) {
                                Text(name, color = c.text, fontFamily = Fonts.body, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                Text(hint, color = c.muted, fontFamily = Fonts.body, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }

            Section("Mises à jour") {
                Hint("Build ${app.lumo.BuildConfig.BUILD_NUMBER}")
                Action("Vérifier les mises à jour") { updating = true }
                Action("Télécharger la dernière version") { openUpdate(context) }
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    MemoCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, color = LumoThemeTokens.colors.text, fontFamily = LumoThemeTokens.type.display, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            content()
        }
    }
}

@Composable
private fun Label(text: String) =
    Text(text, color = LumoThemeTokens.colors.text, fontFamily = Fonts.body, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.padding(top = 4.dp))

@Composable
private fun Hint(text: String) = Text(text, color = LumoThemeTokens.colors.muted, fontFamily = Fonts.body, fontSize = 13.sp)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> Choices(options: List<Pair<T, String>>, selected: T, onPick: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (v, name) -> Chip(name, v == selected, { onPick(v) }) }
    }
}

/** A slider with its name and its value. */
@Composable
private fun Level(name: String, value: Float, range: ClosedFloatingPointRange<Float>, shown: String, onChange: (Float) -> Unit) {
    val c = LumoThemeTokens.colors
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(name, color = c.text, fontFamily = Fonts.body, fontSize = 15.sp, modifier = Modifier.weight(1f))
            Text(shown, color = c.muted, fontFamily = Fonts.grotesk, fontSize = 13.sp)
        }
        Slider(value, onChange, valueRange = range,
            colors = SliderDefaults.colors(thumbColor = c.primary, activeTrackColor = c.primary, inactiveTrackColor = c.muted.copy(alpha = 0.3f)))
    }
}

@Composable
private fun Action(text: String, onClick: () -> Unit) {
    Text(
        text, color = LumoThemeTokens.colors.primary, fontFamily = Fonts.body, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onClick).padding(vertical = 10.dp),
    )
}
