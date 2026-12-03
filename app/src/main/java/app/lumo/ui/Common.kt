package app.lumo.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lumo.wu.WuLook
import app.lumo.state.Prefs
import app.lumo.update.UpdateCheck
import kotlinx.coroutines.delay

// ---------------------------------------------------------------- Header --

/** A top bar: optional back, a title (or any content), trailing actions. */
@Composable
fun TopBar(title: String, onBack: (() -> Unit)?, actions: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(start = if (onBack != null) 4.dp else 20.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) IconBtn(Icons.back, "Retour", onBack)
        if (onBack == null) ScreenTitle(title, Modifier.weight(1f))
        else Text(
            title, color = MemoTheme.colors.text, fontFamily = MemoTheme.type.display, fontWeight = FontWeight.Bold,
            fontSize = 22.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 4.dp),
        )
        actions()
    }
}

@Composable
fun IconBtn(icon: ImageVector, label: String, onClick: () -> Unit, tint: Color = MemoTheme.colors.muted, enabled: Boolean = true) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = if (enabled) tint else tint.copy(alpha = 0.35f), modifier = Modifier.size(22.dp)) }
}

/** Night → paper → WuOS's theme (when WuOS is there) → night. */
@Composable
fun ThemeToggle(theme: String) {
    val wuThere = WuLook.look != null
    val follow = Prefs.settings.value.followWuos && wuThere
    val (icon, label) = when {
        follow -> Icons.moon to "Thème de WuOS ; passer au thème nuit"
        theme == "neo" -> Icons.sun to "Passer au thème papier"
        wuThere -> Icons.link to "Suivre le thème de WuOS"
        else -> Icons.moon to "Passer au thème nuit"
    }
    IconBtn(icon, label, {
        Prefs.update {
            when {
                follow -> it.copy(followWuos = false, theme = "neo")
                theme == "neo" -> it.copy(followWuos = false, theme = "scrapbook")
                wuThere -> it.copy(followWuos = true)
                else -> it.copy(followWuos = false, theme = "neo")
            }
        }
    })
}

/** A small uppercase section label (as Kit-nNote's "ÉPINGLÉES"). */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(), color = MemoTheme.colors.muted, fontFamily = Fonts.body, fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp, letterSpacing = 1.sp, modifier = modifier.padding(start = 20.dp, top = 16.dp, bottom = 8.dp),
    )
}

// ---------------------------------------------------------------- Toast --

class ToastState {
    var message by mutableStateOf<String?>(null); private set
    var action by mutableStateOf<Pair<String, () -> Unit>?>(null); private set
    var error by mutableStateOf(false); private set
    var id by mutableIntStateOf(0); private set

    fun show(message: String, action: Pair<String, () -> Unit>? = null, error: Boolean = false) {
        this.message = message; this.action = action; this.error = error; id++
    }
    fun hide() { message = null; action = null }
}

@Composable
fun MemoToast(state: ToastState, modifier: Modifier = Modifier) {
    val c = MemoTheme.colors
    LaunchedEffect(state.id) {
        if (state.message != null) { delay(if (state.action != null) 6000 else 3000); state.hide() }
    }
    AnimatedVisibility(state.message != null, modifier, enter = fadeIn() + slideInVertically { it / 2 }, exit = fadeOut() + slideOutVertically { it / 2 }) {
        Row(
            Modifier.widthIn(max = 440.dp).clip(CircleShape).background(c.surface2).border(1.dp, c.border, CircleShape)
                .padding(start = 20.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                state.message.orEmpty(), color = if (state.error) c.danger else c.text, fontFamily = Fonts.body, fontSize = 14.sp,
                modifier = Modifier.weight(1f, fill = false).padding(vertical = 8.dp),
            )
            state.action?.let { (label, run) ->
                Text(
                    label, color = c.primary, fontFamily = Fonts.body, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
                    modifier = Modifier.padding(start = 8.dp).clip(CircleShape).clickable(role = Role.Button) { run(); state.hide() }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}

// ---------------------------------------------------------------- Empty --

/** Empty state: a big soft icon, a title in the script font, a hint. */
@Composable
fun Empty(icon: ImageVector, title: String, hint: String) {
    val c = MemoTheme.colors
    Column(Modifier.fillMaxWidth().padding(top = 48.dp, start = 32.dp, end = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, tint = c.primary.copy(alpha = 0.7f), modifier = Modifier.size(64.dp))
        Text(title, color = c.primary, fontFamily = Fonts.script, fontSize = 30.sp, modifier = Modifier.padding(top = 8.dp))
        Text(hint, color = c.muted, fontFamily = Fonts.body, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

// --------------------------------------------------------------- Dialogs --

@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val c = MemoTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.bg2,
        title = { Text(title, color = c.text, fontFamily = MemoTheme.type.display, fontWeight = FontWeight.Bold) },
        text = { Text(text, color = c.muted, fontFamily = Fonts.body) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirm, color = c.danger, fontWeight = FontWeight.SemiBold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler", color = c.muted) } },
    )
}

// ---------------------------------------------------------- Update pill --

@Composable
fun UpdatePill() {
    val context = LocalContext.current
    var available by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { available = UpdateCheck.isUpdateAvailable() }
    if (!available) return
    val c = MemoTheme.colors
    Row(
        Modifier.padding(start = 16.dp, top = 4.dp).clip(CircleShape).background(c.surface).border(1.dp, c.border, CircleShape)
            .clickable(role = Role.Button) {
                // Through WuOS (it downloads, Android asks « Mettre à jour ? »); else the browser.
                try {
                    context.startActivity(Intent("app.wuos.action.UPDATE_APP").setPackage("app.wuos").putExtra("package", context.packageName))
                } catch (_: ActivityNotFoundException) {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(UpdateCheck.APK_URL)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.download, null, tint = c.primary, modifier = Modifier.size(14.dp))
        Text("Nouvelle version disponible", color = c.primary, fontFamily = Fonts.body, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, modifier = Modifier.padding(start = 6.dp))
    }
}

