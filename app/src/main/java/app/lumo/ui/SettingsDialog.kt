package app.lumo.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.lumo.state.Leave
import app.lumo.state.Prefs

private val CHOICES = listOf(
    Leave.PIP to ("Mini-fenêtre" to "La vidéo continue en petit par-dessus les autres applis."),
    Leave.SOUND to ("Son en arrière-plan" to "On l'entend comme une musique ; la notification la contrôle."),
    Leave.PAUSE to ("Pause" to "La vidéo s'arrête. La musique, elle, continue toujours."),
)

/** Lumo's only setting: what a video does when the user leaves the app. */
@Composable
fun SettingsDialog(onUpdates: () -> Unit, onDismiss: () -> Unit) {
    val c = LumoThemeTokens.colors
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.bg2,
        title = { Text("En quittant une vidéo", color = c.text, fontFamily = LumoThemeTokens.type.display, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.selectableGroup()) {
                CHOICES.forEach { (key, texts) ->
                    val (name, hint) = texts
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .clickable(role = Role.RadioButton) { Prefs.update { it.copy(onLeave = key) } }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(settings.onLeave == key, onClick = null, colors = RadioButtonDefaults.colors(selectedColor = c.primary, unselectedColor = c.muted))
                        Column(Modifier.padding(start = 12.dp)) {
                            Text(name, color = c.text, fontFamily = Fonts.body, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            Text(hint, color = c.muted, fontFamily = Fonts.body, fontSize = 13.sp)
                        }
                    }
                }
                Text(
                    "Vérifier les mises à jour",
                    color = c.primary, fontFamily = Fonts.body, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button, onClick = onUpdates).padding(vertical = 10.dp),
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("OK", color = c.primary, fontWeight = FontWeight.SemiBold) } },
    )
}
