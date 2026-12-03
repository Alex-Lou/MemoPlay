package app.lumo.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.util.Size
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.lumo.media.Folder
import app.lumo.media.Library
import app.lumo.media.Media
import app.lumo.media.Streams
import app.lumo.player.Playback
import app.lumo.state.Prefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val TABS = listOf(Tab("Vidéos", Icons.video), Tab("Musique", Icons.music), Tab("En ligne", Icons.stream))

/** The videos and the music of the phone, by folder, and the links to play. */
@Composable
fun LibraryScreen(theme: String, onOpenPlayer: () -> Unit) {
    val context = LocalContext.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var folder by rememberSaveable { mutableStateOf<String?>(null) }
    var resumed by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) { resumed++; onPauseOrDispose { } }

    val video = tab == 0
    val permission = mediaPermission(video)
    var granted by remember(permission, resumed) { mutableStateOf(ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }

    val folders by produceState(emptyList<Folder>(), tab, granted, resumed) {
        value = if (tab == 2 || !granted) emptyList() else withContext(Dispatchers.IO) { Library.folders(Library.read(context, video)) }
    }
    val open = folders.firstOrNull { it.name == folder }
    BackHandler(enabled = folder != null) { folder = null }

    fun play(items: List<Media>, index: Int) {
        Playback.play(items.map(Playback::itemOf), index)
        onOpenPlayer()
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        if (open == null) {
            TopBar("Lumo", onBack = null) { ThemeToggle(theme) }
            UpdatePill()
        } else {
            TopBar(open.name, onBack = { folder = null })
        }
        Box(Modifier.weight(1f)) {
            when {
                tab == 2 -> StreamsTab { url, title -> Prefs.rememberStream(url); Playback.play(listOf(Playback.item(url, title))); onOpenPlayer() }
                !granted -> Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Empty(if (video) Icons.video else Icons.music, "Rien à montrer…", "Lumo a besoin de voir tes ${if (video) "vidéos" else "musiques"} pour les lister.")
                    PillButton("Autoriser", { ask.launch(permission) }, Modifier.padding(top = 20.dp))
                }
                open != null -> LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 120.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(open.items, key = { it.uri }) { m -> MediaRow(m) { play(open.items, open.items.indexOf(m)) } }
                }
                folders.isEmpty() -> Empty(if (video) Icons.video else Icons.music, "Aucun fichier", if (video) "Les vidéos du téléphone apparaîtront ici." else "Les musiques du téléphone apparaîtront ici.")
                else -> LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 120.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(folders, key = { it.name }) { f -> FolderRow(f, video) { folder = f.name } }
                }
            }
            MiniPlayer(Modifier.align(Alignment.BottomCenter), aboveTabs = open == null, onOpenPlayer)
        }
        if (open == null) TabBar(TABS, tab) { tab = it; folder = null }
    }
}

private fun mediaPermission(video: Boolean): String = when {
    Build.VERSION.SDK_INT >= 33 -> if (video) Manifest.permission.READ_MEDIA_VIDEO else Manifest.permission.READ_MEDIA_AUDIO
    else -> Manifest.permission.READ_EXTERNAL_STORAGE
}

@Composable
private fun FolderRow(f: Folder, video: Boolean, onClick: () -> Unit) {
    val c = MemoTheme.colors
    MemoCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(c.surface2), contentAlignment = Alignment.Center) {
                Icon(Icons.folder, null, tint = c.primary, modifier = Modifier.size(22.dp))
            }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(f.name, color = c.text, fontFamily = Fonts.body, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val n = f.items.size
                Text("$n ${if (video) (if (n > 1) "vidéos" else "vidéo") else (if (n > 1) "morceaux" else "morceau")}", color = c.muted, fontFamily = Fonts.body, fontSize = 13.sp)
            }
            Icon(Icons.chevron, null, tint = c.muted, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun MediaRow(m: Media, onClick: () -> Unit) {
    val c = MemoTheme.colors
    MemoCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            val thumb = rememberThumb(m)
            Box(
                Modifier.size(width = if (m.video) 96.dp else 52.dp, height = 54.dp).clip(RoundedCornerShape(10.dp)).background(c.surface2),
                contentAlignment = Alignment.Center,
            ) {
                if (thumb != null) Image(thumb.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                else Icon(if (m.video) Icons.video else Icons.music, null, tint = c.primary, modifier = Modifier.size(22.dp))
            }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(m.title, color = c.text, fontFamily = Fonts.body, fontWeight = FontWeight.Medium, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Library.duration(m.durationMs).takeIf { it.isNotEmpty() }?.let { Text(it, color = c.muted, fontFamily = Fonts.body, fontSize = 13.sp) }
            }
        }
    }
}

/** A small picture of the video or of the album (Android 10+); null meanwhile, or if there is none. */
@Composable
private fun rememberThumb(m: Media): Bitmap? {
    val context = LocalContext.current
    val thumb by produceState<Bitmap?>(null, m.uri) {
        if (Build.VERSION.SDK_INT >= 29) value = withContext(Dispatchers.IO) {
            runCatching { context.contentResolver.loadThumbnail(Uri.parse(m.uri), Size(320, 180), null) }.getOrNull()
        }
    }
    return thumb
}

/** « En ligne »: paste a link (a video, a radio…), and the links played lately. */
@Composable
private fun StreamsTab(onPlay: (String, String) -> Unit) {
    val c = MemoTheme.colors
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

/** What plays, at the bottom of the library: its name and play/pause. Tap: the player. */
@Composable
private fun MiniPlayer(modifier: Modifier, aboveTabs: Boolean, onOpen: () -> Unit) {
    val s = rememberPlayState()
    if (s.title == null) return
    val c = MemoTheme.colors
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
        IconBtn(if (s.playing) Icons.pause else Icons.play, if (s.playing) "Pause" else "Lecture", { Playback.player.run { if (s.playing) pause() else play() } }, tint = c.primary)
    }
}
