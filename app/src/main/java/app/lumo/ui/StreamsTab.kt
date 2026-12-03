package app.lumo.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.lumo.media.Streams
import app.lumo.state.Prefs

/** « En ligne »: paste a link (a video, a radio…), and the links played lately. */
@Composable
internal fun StreamsTab(onPlay: (String, String) -> Unit) {
    val c = LumoThemeTokens.colors
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    var text by rememberSaveable { mutableStateOf("") }
    val url = Streams.normalize(text)
    val go = { url?.let { onPlay(it, Streams.title(it)); text = "" } }
    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            OutlinedTextField(
                value = text, onValueChange = { text = it }, singleLine = true,
                placeholder = { Text("Colle un lien : vidéo, radio…", color = c.muted) },
                isError = text.isNotBlank() && url == null,
                supportingText = { if (text.isNotBlank() && url == null) Text("Ce n'est pas un lien web (http…)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { go() }),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = c.primary, unfocusedBorderColor = c.border, cursorColor = c.primary,
                    focusedTextColor = c.text, unfocusedTextColor = c.text,
                ),
            )
        }
        item { PillButton("Lire", { go() }, Modifier.fillMaxWidth(), icon = Icons.play, enabled = url != null) }
        if (settings.streams.isNotEmpty()) item { SectionLabel("Écoutés récemment", Modifier.padding(top = 12.dp)) }
        items(settings.streams, key = { it }) { link ->
            MemoCard(Modifier.fillMaxWidth(), onClick = { onPlay(link, Streams.title(link)) }) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.stream, null, tint = c.primary, modifier = Modifier.size(22.dp))
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(Streams.title(link), color = c.text, fontFamily = Fonts.body, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(link, color = c.muted, fontFamily = Fonts.body, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
