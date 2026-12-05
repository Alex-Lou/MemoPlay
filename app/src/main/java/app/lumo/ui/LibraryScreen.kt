package app.lumo.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.lumo.media.FilePicker
import app.lumo.media.Folder
import app.lumo.media.Library
import app.lumo.media.Media
import app.lumo.media.Opened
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
    var settingsOpen by remember { mutableStateOf(false) }
    var updating by remember { mutableStateOf(false) }
    if (settingsOpen) SettingsDialog(onUpdates = { settingsOpen = false; updating = true }) { settingsOpen = false }
    if (updating) UpdateDialog { updating = false }
    LifecycleResumeEffect(Unit) { resumed++; onPauseOrDispose { } }

    val video = tab == 0
    val permission = mediaPermission(video)
    var granted by remember(permission, resumed) { mutableStateOf(ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    // Any video or song of the phone: chosen in Fold-Up (our files app), Android's picker only without it.
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data ?: result.data?.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
        if (result.resultCode == android.app.Activity.RESULT_OK && uri != null) {
            Playback.play(listOf(Opened.item(context, uri, result.data?.type))); onOpenPlayer()
        }
    }

    val media by produceState(emptyList<Media>(), tab, granted, resumed) {
        value = if (tab == 2 || !granted) emptyList() else withContext(Dispatchers.IO) { Library.read(context, video) }
    }
    val folders = remember(media) { Library.folders(media) }
    val open = folders.firstOrNull { it.name == folder }
    BackHandler(enabled = folder != null) { folder = null }
    // The search looks in the videos AND the music, from either tab (each kind only if Lumo may see it).
    var query by rememberSaveable { mutableStateOf("") }
    val searching = query.isNotBlank()
    fun allowed(v: Boolean) = ContextCompat.checkSelfPermission(context, mediaPermission(v)) == PackageManager.PERMISSION_GRANTED
    val seesVideos = remember(granted, resumed) { allowed(true) }
    val seesMusic = remember(granted, resumed) { allowed(false) }
    // null while it is being read, so « Rien trouvé » never flashes before the list.
    val everything by produceState<List<Media>?>(null, searching, seesVideos, seesMusic, resumed) {
        value = if (!searching) null else withContext(Dispatchers.IO) {
            (if (seesVideos) Library.read(context, true) else emptyList()) + (if (seesMusic) Library.read(context, false) else emptyList())
        }
    }
    val results = remember(everything, query) {
        if (query.isBlank()) emptyList()
        else everything.orEmpty().filter { it.title.contains(query.trim(), ignoreCase = true) }.sortedBy { it.title.lowercase() }
    }

    // A file opened from the search: the keyboard goes away with it.
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    fun play(items: List<Media>, index: Int) {
        keyboard?.hide()
        focus.clearFocus()
        Playback.play(items.map(Playback::itemOf), index)
        onOpenPlayer()
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        if (open == null) {
            TopBar("Lumo", onBack = null) {
                IconBtn(Icons.openFile, "Ouvrir un fichier", { pick.launch(FilePicker.intent(context)) })
                ThemeToggle(theme)
                IconBtn(Icons.more, "Réglages", { settingsOpen = true })
            }
            UpdatePill()
        } else {
            TopBar(open.name, onBack = { folder = null })
        }
        if (open == null && tab != 2 && (seesVideos || seesMusic)) SearchBar(query) { query = it }
        Box(Modifier.weight(1f)) {
            when {
                tab == 2 -> StreamsTab { url, title -> Prefs.rememberStream(url); Playback.play(listOf(Playback.item(url, title))); onOpenPlayer() }
                searching -> if (everything == null) Unit else if (results.isEmpty()) {
                    Empty(Icons.search, "Rien trouvé", "Aucune vidéo ni musique ne contient « $query ».")
                } else LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 120.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(results, key = { it.uri }) { m ->
                        // It plays with the results of its kind, and the library behind the player is on its tab.
                        MediaRow(m) {
                            val same = results.filter { it.video == m.video }
                            tab = if (m.video) 0 else 1; folder = null; query = ""
                            play(same, same.indexOf(m))
                        }
                    }
                }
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

/** Filters the videos and the music by title; « ✕ » clears it. */
@Composable
private fun SearchBar(query: String, onQuery: (String) -> Unit) {
    val c = LumoThemeTokens.colors
    OutlinedTextField(
        value = query, onValueChange = onQuery, singleLine = true,
        placeholder = { Text("Chercher une vidéo ou une musique", color = c.muted) },
        leadingIcon = { Icon(Icons.search, null, tint = c.muted, modifier = Modifier.size(20.dp)) },
        trailingIcon = {
            if (query.isNotEmpty()) Text(
                "✕", color = c.muted, fontSize = 18.sp,
                modifier = Modifier.clickable(onClickLabel = "Effacer la recherche") { onQuery("") }.padding(horizontal = 12.dp),
            )
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = c.primary, unfocusedBorderColor = c.border, cursorColor = c.primary,
            focusedTextColor = c.text, unfocusedTextColor = c.text,
        ),
    )
}

@Composable
private fun FolderRow(f: Folder, video: Boolean, onClick: () -> Unit) {
    val c = LumoThemeTokens.colors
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
    val c = LumoThemeTokens.colors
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
