package app.lumo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lumo.player.Playback

/** What plays, at the bottom of the library: its name and play/pause. Tap: the player. */
@Composable
internal fun MiniPlayer(modifier: Modifier, aboveTabs: Boolean, onOpen: () -> Unit) {
    val s = rememberPlayState()
    if (s.title == null) return
    val c = LumoThemeTokens.colors
    Row(
        modifier
            .then(if (aboveTabs) Modifier else Modifier.navigationBarsPadding())
            .padding(12.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(c.surface)
            .clickable(onClickLabel = "Ouvrir le lecteur", onClick = onOpen)
            .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (s.video) Icons.video else Icons.music, null, tint = c.primary, modifier = Modifier.size(20.dp))
        Text(s.title, color = c.text, fontFamily = Fonts.body, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 10.dp))
        Box(Modifier.width(4.dp))
        IconBtn(if (s.playing) Icons.pause else Icons.play, if (s.playing) "Pause" else "Lecture", { if (s.playing) Playback.player.pause() else Playback.resume() }, tint = c.primary)
    }
}
