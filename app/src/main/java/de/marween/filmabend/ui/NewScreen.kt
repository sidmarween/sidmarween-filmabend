package de.marween.filmabend.ui

import android.content.Intent
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ThumbDownOffAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.marween.filmabend.AppViewModel
import de.marween.filmabend.Catalog
import de.marween.filmabend.CatalogItem
import de.marween.filmabend.MediathekItem
import de.marween.filmabend.Trailers
import de.marween.filmabend.normName

@Composable
fun NewScreen(vm: AppViewModel, openDetail: (String, Int) -> Unit) {
    val seen = rememberSeen(vm)
    var chip by rememberSaveable { mutableIntStateOf(0) }
    val type = when (chip) { 0 -> 6; 1 -> 7; else -> chip - 2 }
    var mtType by rememberSaveable { mutableIntStateOf(0) }
    val movies by vm.newMovies.collectAsStateWithLifecycle()
    val shows by vm.newShows.collectAsStateWithLifecycle()
    var playing by remember { mutableStateOf<Pair<String, String>?>(null) }
    val ctx = LocalContext.current
    val t = if (type == 0) "movie" else "tv"

    LaunchedEffect(type, mtType) {
        vm.loadTrailers()
        when (type) {
            3 -> vm.loadMediathek(series = mtType == 1)
            4 -> vm.loadDiscs()
            5 -> vm.loadTvToday()
            6 -> vm.loadTv()
            2 -> {}
            0, 1 -> vm.loadNew(t)
        }
    }

    var query by rememberSaveable { mutableStateOf("") }
    Column(Modifier.fillMaxSize()) {
        CompactSearch(query, { query = it }, "Titel, Sender, Genre suchen …")
        androidx.compose.runtime.CompositionLocalProvider(LocalNewQuery provides query.trim()) {
        ChipRow(listOf("⭐ Tipp des Tages", "🆕 Neu im Stream", "Neue Filme", "Neue Serien", "Trailer", "Mediatheken", "DVD & Blu-ray", "📺 Heute im TV"), chip, { chip = it })
        val anyLoading = listOf(
            vm.trailers.collectAsStateWithLifecycle().value.loading,
            movies.loading, shows.loading,
            vm.discs.collectAsStateWithLifecycle().value.loading,
            vm.mtFilms.collectAsStateWithLifecycle().value.loading,
            vm.mtSeries.collectAsStateWithLifecycle().value.loading,
            vm.tv.collectAsStateWithLifecycle().value.loading,
            vm.tvToday.collectAsStateWithLifecycle().value.loading,
        ).any { it }
        // Aktualisieren geht über ↻ oben rechts – hier nur ein schmaler Ladebalken
        if (anyLoading) androidx.compose.material3.LinearProgressIndicator(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp).height(2.dp)
        )
        if (type == 6 && query.isNotBlank()) {
            // Beim Suchen im Tipp des Tages: alle Sendungen durchsuchen
            TvList(vm, openDetail)
        } else if (type == 6) {
            val tvState by vm.tv.collectAsStateWithLifecycle()
            val today by vm.tvToday.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) { vm.loadTvToday() }
            androidx.compose.foundation.layout.Column(Modifier.fillMaxSize().verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                Text(
                    "Was heute im Fernsehen läuft – aus dem Programm von ARD, ZDF, den Dritten, RTL, SAT.1, ProSieben, VOX & Co., ausgesucht nach dem, was ihr gut bewertet habt. Passt sie nicht? Tippt auf „Anderer Tipp“ oder wählt unten eine Alternative.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
                when {
                    today.items.isNotEmpty() -> DailyPickCard(vm, openDetail)
                    today.error == null -> Loading("Heutiges TV-Programm wird durchsucht …")
                    // Programmführer nicht erreichbar: auf die bisherigen Sendungs-Tipps ausweichen
                    tvState.items.isNotEmpty() -> DailyPickCard(vm, openDetail)
                    tvState.loading -> Loading("Alle Sender werden durchsucht …")
                    else -> EmptyHint("Kein Tipp heute", today.error ?: "", pose = TiwiPose.Surprised) {
                        TextButton(onClick = { vm.loadTvToday(force = true); vm.loadTv(force = true) }) { Text("Nochmal versuchen") }
                    }
                }
            }
        } else if (type == 5) {
            TvList(vm, openDetail)
        } else if (type == 4) {
            DiscList(vm, openDetail)
        } else if (type == 2) {
            TrailerList(vm, openDetail)
        } else if (type == 3) {
            ChipRow(listOf("Filme", "Serien"), mtType, { mtType = it }, Modifier.padding(top = 2.dp))
            MediathekList(vm, mtType == 1, onPlay = { title, url -> playing = title to url })
        } else {
            val q = LocalNewQuery.current
            val state = if (type == 0) movies else shows
            Text(
                if (type == 0) "Was gerade neu in den deutschen iTunes-Charts ist – mit deutschem Trailer."
                else "Serien, die bei Streamingdiensten gerade starten oder bald kommen.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
            when {
                state.loading && state.items.isEmpty() -> Loading(if (type == 1) "Programm wird durchsucht …" else null)
                state.error != null -> EmptyHint("Keine Neuheiten", state.error ?: "", pose = TiwiPose.Surprised) {
                    TextButton(onClick = { vm.loadNew(t, force = true) }) { Text("Nochmal versuchen") }
                }
                else -> LazyColumn(contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                            IconButton(onClick = { vm.loadNew(t, force = true) }) { Icon(Icons.Filled.Refresh, "Neu laden") }
                        }
                    }
                    items(state.items.filterNot { seen(it.item.key, it.item.title) }.filter { hit(q, it.item.title, it.item.genres.joinToString(), it.item.extra, it.item.overview) }, key = { it.item.key }) { rec ->
                        NewCard(
                            vm, rec.item,
                            onOpen = { openDetail(rec.item.type, rec.item.id) },
                            onTrailer = {
                                val url = rec.item.trailer
                                val yt = Trailers.match(vm.trailers.value.items, rec.item.title)
                                if (url != null) playing = rec.item.title to url
                                else openUrl(ctx, rec.item.ytUrl ?: yt?.url ?: Catalog.youtubeTrailer(rec.item.title, rec.item.year))
                            }
                        )
                    }
                }
            }
        }
        }
    }

    playing?.let { (title, url) -> TrailerDialog(title, url) { playing = null } }
}

/** Schmales Suchfeld (eine Zeile, wenig Platz) */
@Composable
private fun CompactSearch(value: String, onChange: (String) -> Unit, hint: String) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp).height(40.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f), androidx.compose.foundation.shape.RoundedCornerShape(50))
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.Search, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Box(Modifier.weight(1f).padding(horizontal = 8.dp), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) Text(hint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            androidx.compose.foundation.text.BasicTextField(
                value, onChange, singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(Gold),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (value.isNotEmpty()) Icon(Icons.Filled.Close, "Leeren", Modifier.size(20.dp).clickable { onChange("") }, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Suchbegriff aus dem Suchfeld unter „Neu“ – gilt für den jeweils offenen Bereich. */
val LocalNewQuery = androidx.compose.runtime.compositionLocalOf { "" }

/** Passt einer der Texte zum Suchbegriff? (Groß-/Kleinschreibung egal) */
private fun hit(q: String, vararg texts: String?): Boolean =
    q.isBlank() || q.split(" ").filter { it.isNotBlank() }.all { w -> texts.any { it?.contains(w, ignoreCase = true) == true } }

fun openUrl(ctx: android.content.Context, url: String) {
    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}

@Composable
private fun TrailerList(vm: AppViewModel, openDetail: (String, Int) -> Unit) {
    val q = LocalNewQuery.current
    val seen = rememberSeen(vm)
    val state by vm.trailers.collectAsStateWithLifecycle()
    val hh by vm.household.collectAsStateWithLifecycle()
    val uid by vm.uid.collectAsStateWithLifecycle()
    val partner = hh?.partnerOf(uid)
    val ctx = LocalContext.current
    var provider by rememberSaveable { mutableIntStateOf(0) }
    val providers = listOf("Alle") + (listOf("Neue Filme", "Neue Serien") + Trailers.channels.keys).filter { p -> state.items.any { it.provider == p } }
    val shown = if (provider == 0 || provider >= providers.size) state.items else state.items.filter { it.provider == providers[provider] }

    Text(
        "${state.items.size} Trailer: die neuesten von Netflix, Prime Video, Disney+, Paramount+, Sky, RTL+, ARD, ZDF & Kino – plus Trailer zu allen neuen Filmen & Serien.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
    )
    when {
        state.loading && state.items.isEmpty() -> Loading("Trailer werden geladen …")
        state.error != null -> EmptyHint("Keine Trailer", state.error ?: "", pose = TiwiPose.Surprised) {
            TextButton(onClick = { vm.loadTrailers(force = true) }) { Text("Nochmal versuchen") }
        }
        else -> {
            ChipRow(providers, provider, { provider = it })
            LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(shown.filterNot { seen(null, it.show) }.filter { hit(q, it.show, it.title, it.provider) }, key = { it.videoId }) { tr ->
                    Card(colors = CardDefaults.cardColors(containerColor = CardBg), modifier = Modifier.fillMaxWidth().clickable { openUrl(ctx, tr.url) }) {
                        Column {
                            Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Color.Black), contentAlignment = Alignment.Center) {
                                coil.compose.AsyncImage(
                                    model = tr.thumb, contentDescription = null,
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Icon(
                                    Icons.Filled.PlayArrow, "Abspielen", tint = Color.White,
                                    modifier = Modifier.background(Color.Black.copy(alpha = 0.55f), androidx.compose.foundation.shape.CircleShape)
                                        .padding(10.dp)
                                )
                            }
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        tr.provider, style = MaterialTheme.typography.labelMedium, color = Color.Black,
                                        modifier = Modifier.background(Gold, androidx.compose.foundation.shape.RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                    if (tr.published > 0) Text(
                                        "vom " + dayFmt.format(java.util.Date(tr.published * 1000)),
                                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(tr.show, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(tr.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    FilledTonalButton(onClick = { openUrl(ctx, tr.url) }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                                        Icon(Icons.Filled.PlayArrow, null); Text("Trailer ansehen")
                                    }
                                    Spacer(Modifier.weight(1f))
                                    IconButton(onClick = { vm.withTrailerTitle(tr) { vm.setRejected(it.info, true) } }) {
                                        Icon(Icons.Filled.ThumbDownOffAlt, "Nicht mein Fall", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { vm.withTrailerTitle(tr) { vm.setWatchlist(it.info, true); vm.message.value = "„${it.title}“ gemerkt" } }) {
                                        Icon(Icons.Filled.BookmarkBorder, "Merken", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { vm.withTrailerTitle(tr) { openDetail(it.type, it.id) } }) {
                                        Icon(Icons.Filled.Info, "Details", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                PartnerButtons(vm, tr.show, null, { cb -> vm.withTrailerTitle(tr) { cb(it.info) } })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TvList(vm: AppViewModel, openDetail: (String, Int) -> Unit) {
    val q = LocalNewQuery.current
    val seen = rememberSeen(vm)
    val state by vm.tvGuide.collectAsStateWithLifecycle()
    var info by androidx.compose.runtime.remember { mutableStateOf<de.marween.filmabend.TvRec?>(null) }
    info?.let { r -> EpgInfoDialog(vm, r, openDetail) { info = null } }
    var time by rememberSaveable { mutableIntStateOf(1) }
    var which by rememberSaveable { mutableIntStateOf(0) }
    var kind by rememberSaveable { mutableIntStateOf(0) }
    val ctx = LocalContext.current
    val zone = java.time.ZoneId.of("Europe/Berlin")
    val nowSec = System.currentTimeMillis() / 1000
    val today = java.time.LocalDate.now(zone)
    fun at(d: java.time.LocalDate, h: Int, m: Int = 0) = d.atTime(h, m).atZone(zone).toEpochSecond()
    val times = listOf("⭐ Für euch", "Läuft jetzt", "Heute 20:15", "Heute Abend", "Morgen")
    val byTime = when (time) {
        0 -> state.items.filter { it.show.nextAir < at(today.plusDays(1), 3) }.sortedByDescending { it.score }.distinctBy { normName(it.show.item.title) }
        1 -> state.items.filter { it.show.nextAir <= nowSec && it.show.endAir > nowSec }.sortedByDescending { it.score }
        2 -> state.items.filter { it.show.nextAir in at(today, 19, 55)..at(today, 20, 45) }.sortedByDescending { it.score }
        3 -> state.items.filter { it.show.nextAir in maxOf(nowSec - 600, at(today, 18))..at(today.plusDays(1), 3) }
        else -> state.items.filter { it.show.nextAir in at(today.plusDays(1), 5)..at(today.plusDays(2), 3) }
    }
    val byNet = when (which) {
        1 -> byTime.filter { it.show.public }
        2 -> byTime.filter { !it.show.public }
        else -> byTime
    }
    val kinds = listOf("Alle Arten") + byNet.groupingBy { it.show.kind }.eachCount().entries.sortedByDescending { it.value }.take(10).map { it.key }
    val shown = if (kind == 0 || kind >= kinds.size) byNet else byNet.filter { it.show.kind == kinds[kind] }
    val hm = java.time.format.DateTimeFormatter.ofPattern("HH:mm")

    Text(
        "Das aktuelle TV-Programm von ARD, ZDF, den Dritten, arte, 3sat, RTL, SAT.1, ProSieben, VOX, kabel eins & Co.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
    )
    when {
        state.items.isEmpty() && state.error == null -> Loading("Heutiges TV-Programm wird geladen …")
        state.items.isEmpty() -> EmptyHint("Kein Programm", state.error ?: "", pose = TiwiPose.Surprised) {
            TextButton(onClick = { vm.loadTvToday(force = true) }) { Text("Nochmal versuchen") }
        }
        else -> {
            ChipRow(times, time, { time = it; kind = 0 })
            ChipRow(listOf("Alle Sender", "Öffentlich-rechtlich", "Privat"), which, { which = it; kind = 0 }, Modifier.padding(top = 2.dp))
            if (kinds.size > 2) ChipRow(kinds, kind, { kind = it }, Modifier.padding(top = 2.dp))
            val list = shown.filterNot { seen(it.show.item.key, it.show.item.title) }
                .filter { hit(q, it.show.item.title, it.show.network, it.show.kind, it.show.item.genres.joinToString(), it.show.item.overview) }
            if (list.isEmpty()) EmptyHint("Nichts gefunden", "Probier eine andere Uhrzeit oder einen anderen Filter.", pose = TiwiPose.Sleeping)
            LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(list.take(400), key = { it.show.network + it.show.nextAir + it.show.item.title }) { r ->
                    val s = r.show
                    val start = airLabel(s.nextAir)
                    val end = if (s.endAir > 0) "–" + hm.format(java.time.Instant.ofEpochSecond(s.endAir).atZone(zone)) else ""
                    val running = s.nextAir <= nowSec && s.endAir > nowSec
                    val item = s.item.copy(
                        extra = (if (running) "🔴 Läuft gerade · " else "📺 ") + "$start$end · ${s.network}\n${s.kind}" + (if (r.reason.isNotBlank()) " · ${r.reason}" else ""),
                    )
                    NewCard(
                        vm, item,
                        onOpen = { info = r },
                        onTrailer = {
                            openUrl(ctx, item.ytUrl ?: Trailers.match(vm.trailers.value.items, item.title)?.url ?: Catalog.youtubeTrailer(item.title))
                        },
                        tv = s
                    )
                }
            }
        }
    }
}

@Composable
private fun StreamNewList(vm: AppViewModel, openDetail: (String, Int) -> Unit) {
    val seen = rememberSeen(vm)
    val state by vm.streamNew.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    var prov by rememberSaveable { mutableIntStateOf(0) }
    var kind by rememberSaveable { mutableIntStateOf(0) }
    val provs = listOf("Alle") + de.marween.filmabend.NewOnStreaming.providers.values.filter { p -> state.items.any { it.item.extra.contains("bei $p ") } }
    val shown = state.items
        .filter { prov == 0 || prov >= provs.size || it.item.extra.contains("bei ${provs[prov]} ") }
        .filter { typeMatches(kind, it.item.type) }
        .filterNot { seen(it.item.key, it.item.title) }

    Text(
        "Was in den letzten 14 Tagen neu bei Netflix, Prime Video, Disney+, Apple TV+, Paramount+, Sky/WOW, RTL+, Joyn, ARD & ZDF dazukam – neueste zuerst.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
    )
    when {
        state.loading && state.items.isEmpty() -> Loading("Neuheiten aller Anbieter werden geladen …")
        state.error != null -> EmptyHint("Keine Neuheiten", state.error ?: "") {
            TextButton(onClick = { vm.loadStreamNew(force = true) }) { Text("Nochmal versuchen") }
        }
        else -> {
            ChipRow(provs, prov, { prov = it })
            ChipRow(TypeFilters, kind, { kind = it }, Modifier.padding(top = 2.dp))
            LazyColumn(contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(shown, key = { it.item.key }) { rec ->
                    NewCard(
                        vm, rec.item,
                        onOpen = { openDetail(rec.item.type, rec.item.id) },
                        onTrailer = { openUrl(ctx, rec.item.ytUrl ?: Trailers.match(vm.trailers.value.items, rec.item.title)?.url ?: Catalog.youtubeTrailer(rec.item.title, rec.item.year)) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DiscList(vm: AppViewModel, openDetail: (String, Int) -> Unit) {
    val q = LocalNewQuery.current
    val seen = rememberSeen(vm)
    val state by vm.discs.collectAsStateWithLifecycle()
    var format by rememberSaveable { mutableIntStateOf(0) }
    val formats = listOf("Alle", "4K", "Blu-ray", "DVD")
    val shown = if (format == 0) state.items else state.items.filter { formats[format] in it.formats }
    val weekFmt = java.text.SimpleDateFormat("dd.MM.yyyy", java.util.Locale.GERMANY)

    Text(
        "Neu auf DVD, Blu-ray & 4K – die letzten 8 Wochen, neueste Woche zuerst.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
    )
    when {
        state.loading && state.items.isEmpty() -> Loading("Neuheiten werden geladen …")
        state.error != null -> EmptyHint("Keine Neuheiten", state.error ?: "", pose = TiwiPose.Surprised) {
            TextButton(onClick = { vm.loadDiscs(force = true) }) { Text("Nochmal versuchen") }
        }
        else -> {
            ChipRow(formats, format, { format = it })
            LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val groups = shown.filterNot { seen(null, it.title) }.filter { hit(q, it.title, it.formats.joinToString()) }.groupBy { it.weekStart }
                groups.forEach { (week, list) ->
                    item(key = "w$week") {
                        Text(
                            "Woche vom ${weekFmt.format(java.util.Date(week * 1000))} · ${list.size} Titel",
                            style = MaterialTheme.typography.titleSmall, color = Gold,
                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                        )
                    }
                    items(list, key = { it.key }) { d -> DiscCard(vm, d, openDetail) }
                }
                item {
                    Text(
                        "Quelle: AREA DVD (areadvd.de) – „Neuheiten der Woche“",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DiscCard(vm: AppViewModel, d: de.marween.filmabend.DiscRelease, openDetail: (String, Int) -> Unit) {
    var hit by remember(d.key) { mutableStateOf<CatalogItem?>(null) }
    var looked by remember(d.key) { mutableStateOf(false) }
    val ctx = LocalContext.current
    LaunchedEffect(d.key) {
        hit = de.marween.filmabend.TitleLookup.find(d.title)
        looked = true
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = CardBg),
        modifier = Modifier.fillMaxWidth().clickable { vm.withTitle(d.title) { openDetail(it.type, it.id) } }
    ) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Poster(d.cover ?: hit?.poster, hit?.type ?: "movie", Modifier.width(76.dp), corner = 6.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(d.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    d.formats.take(4).forEach { f ->
                        Text(
                            f, style = MaterialTheme.typography.labelSmall, color = Color.Black,
                            modifier = Modifier.background(if (f == "4K") Gold else Color(0xFFBDB3CC), androidx.compose.foundation.shape.RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
                hit?.let { h ->
                    val sub = listOfNotNull(if (h.type == "tv") "Serie" else "Film", h.year.ifBlank { null }, h.genres.firstOrNull()).joinToString(" · ")
                    Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (looked && hit == null) Text("Keine weiteren Infos gefunden", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = {
                            val yt = Trailers.match(vm.trailers.value.items, d.title)
                            openUrl(ctx, hit?.ytUrl ?: yt?.url ?: Catalog.youtubeTrailer(d.title))
                        },
                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp)
                    ) { Icon(Icons.Filled.PlayArrow, null); Text("Trailer") }
                    Spacer(Modifier.weight(1f))
                    // Unter dem DVD-Namen ablehnen (Genres vom gefundenen Titel fürs Geschmacksprofil)
                    IconButton(onClick = {
                        vm.setRejected(
                            de.marween.filmabend.TitleInfo(
                                -((("mt:" + normName(d.title)).hashCode() and 0x3fffffff) + 1),
                                hit?.type ?: "movie", d.title, hit?.year ?: "", d.cover ?: hit?.poster, hit?.overview ?: "",
                                hit?.genres ?: emptyList()
                            ), true
                        )
                    }) { Icon(Icons.Filled.ThumbDownOffAlt, "Nicht mein Fall", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                PartnerButtons(vm, d.title, hit?.key, { cb -> vm.withTitle(d.title) { cb(it.info) } })
            }
        }
    }
}

@Composable
private fun Loading(text: String?) = TiwiLoading(text)

@Composable
private fun MediathekList(vm: AppViewModel, series: Boolean, onPlay: (String, String) -> Unit) {
    val q = LocalNewQuery.current
    val seen = rememberSeen(vm)
    val films by vm.mtFilms.collectAsStateWithLifecycle()
    val shows by vm.mtSeries.collectAsStateWithLifecycle()
    val state = if (series) shows else films
    var channel by rememberSaveable { mutableIntStateOf(0) }
    val channels = listOf("Alle") + state.items.map { it.channel }.distinct().sorted()
    val shown = if (channel == 0 || channel >= channels.size) state.items else state.items.filter { it.channel == channels[channel] }

    Text(
        if (series) "Serien mit neuen Folgen bei ARD, ZDF & Co. – neue Serien zuerst. Kostenlos direkt anschauen."
        else "Neue Filme (inkl. Tatort & Polizeiruf) in ARD, ZDF, arte, 3sat & den Dritten – kostenlos.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
    )
    when {
        state.loading && state.items.isEmpty() -> Loading("Mediatheken werden durchsucht …")
        state.error != null -> EmptyHint("Keine Einträge", state.error ?: "", pose = TiwiPose.Surprised) {
            TextButton(onClick = { vm.loadMediathek(series, force = true) }) { Text("Nochmal versuchen") }
        }
        else -> {
            if (channels.size > 2) ChipRow(channels, channel, { channel = it })
            LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(shown.filterNot { seen(it.key, it.name) }.filter { hit(q, it.name, it.title, it.topic, it.channel, it.description) }, key = { it.key + it.video }) { m -> MediathekCard(vm, m, onPlay) }
            }
        }
    }
}

private val dayFmt = java.text.SimpleDateFormat("dd.MM.", java.util.Locale.GERMANY)

@Composable
private fun MediathekCard(vm: AppViewModel, m: MediathekItem, onPlay: (String, String) -> Unit) {
    val uid by vm.uid.collectAsStateWithLifecycle()
    val hh by vm.household.collectAsStateWithLifecycle()
    val titles by vm.titles.collectAsStateWithLifecycle()
    val partner = hh?.partnerOf(uid)
    val t = titles.firstOrNull { it.key == m.key }
    val watched = t?.isWatched(uid) == true
    val listed = t?.onWatchlist(uid) == true
    val ctx = LocalContext.current
    var expanded by remember { mutableStateOf(false) }

    Card(colors = CardDefaults.cardColors(containerColor = CardBg), modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded }) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    m.channel, style = MaterialTheme.typography.labelMedium, color = Color.Black,
                    modifier = Modifier.background(Gold, androidx.compose.foundation.shape.RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 1.dp)
                )
                val info = buildList {
                    if (m.isSeries) { if (m.season == 1) add("Neue Serie") else add("Staffel ${m.season}"); add("${m.episodes} Folge${if (m.episodes == 1) "" else "n"}") }
                    add("${m.durationMin} Min.")
                    add("seit ${dayFmt.format(java.util.Date(m.timestamp * 1000))}")
                }.joinToString(" · ")
                Text(info, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(m.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (m.isSeries && m.title.isNotBlank()) Text(m.title, style = MaterialTheme.typography.labelMedium, color = Gold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (m.description.isNotBlank()) GermanText(m.description, style = MaterialTheme.typography.bodySmall, maxLines = if (expanded) 30 else 3)
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilledTonalButton(onClick = { onPlay(m.name, m.video) }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                    Icon(Icons.Filled.PlayArrow, null)
                    Text(if (m.isSeries) "Folge ansehen" else "Ansehen")
                }
                if (m.trailer != null) {
                    TextButton(onClick = { onPlay("Trailer: ${m.name}", m.trailer) }) { Text("Trailer") }
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { vm.setRejected(t?.info ?: m.info, true) }) {
                    Icon(Icons.Filled.ThumbDownOffAlt, "Nicht mein Fall", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { if (t != null) vm.setWatchlist(t.info, !listed) else vm.setWatchlist(m.info, true) }) {
                    Icon(if (listed) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder, "Merken", tint = if (listed) Rose else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { if (t != null) vm.setWatched(t.info, !watched) else vm.setWatched(m.info, true) }) {
                    Icon(if (watched) Icons.Filled.CheckCircle else Icons.Filled.CheckCircleOutline, "Gesehen", tint = if (watched) Gold else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row {
                if (m.website.isNotBlank()) TextButton(onClick = {
                    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(m.website))) }
                }) { Text("In der Mediathek öffnen") }
            }
            PartnerButtons(vm, m.name, m.key, { cb -> cb(m.info) })
        }
    }
}

@Composable
private fun NewCard(vm: AppViewModel, item: CatalogItem, onOpen: () -> Unit, onTrailer: () -> Unit, tv: de.marween.filmabend.TvShow? = null) {
    val uid by vm.uid.collectAsStateWithLifecycle()
    val hh by vm.household.collectAsStateWithLifecycle()
    val titles by vm.titles.collectAsStateWithLifecycle()
    val partner = hh?.partnerOf(uid)
    val t = titles.firstOrNull { it.key == item.key }
        ?: titles.firstOrNull { it.type == item.type && normName(it.title) == normName(item.title) }
    val watched = t?.isWatched(uid) == true
    val listed = t?.onWatchlist(uid) == true

    Card(colors = CardDefaults.cardColors(containerColor = CardBg), modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (tv != null) TvPoster(tv, Modifier.width(92.dp), corner = 8.dp)
            else Poster(item.poster, item.type, Modifier.width(92.dp), corner = 8.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (item.extra.isNotBlank()) Text(item.extra, style = MaterialTheme.typography.labelMedium, color = Gold)
                if (item.genres.isNotEmpty()) Text(item.genres.joinToString(", "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (item.overview.isNotBlank()) GermanText(item.overview, style = MaterialTheme.typography.bodySmall, maxLines = 3)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalButton(onClick = onTrailer, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                        Icon(Icons.Filled.PlayArrow, null)
                        Text("Trailer")
                    }
                    Spacer(Modifier.weight(1f))
                    RejectButton(vm, item)
                    IconButton(onClick = { if (t != null) vm.setWatchlist(t.info, !listed) else vm.setWatchlist(item.info, true) }) {
                        Icon(if (listed) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder, "Merken", tint = if (listed) Rose else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { if (t != null) vm.setWatched(t.info, !watched) else vm.setWatched(item.info, true) }) {
                        Icon(if (watched) Icons.Filled.CheckCircle else Icons.Filled.CheckCircleOutline, "Gesehen", tint = if (watched) Gold else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                PartnerButtons(vm, item.title, item.key, { cb -> if (item.resolved) cb(item.info) else vm.withResolved(item) { cb(it.info) } })
            }
        }
    }
}

/** 👎 „Nicht mein Fall“ – lehnt den Titel ab (fließt ins Geschmacksprofil, kommt nicht mehr). */
@Composable
fun RejectButton(vm: AppViewModel, item: CatalogItem) {
    IconButton(onClick = { if (item.resolved) vm.setRejected(item.info, true) else vm.withResolved(item) { vm.setRejected(it.info, true) } }) {
        Icon(Icons.Filled.ThumbDownOffAlt, "Nicht mein Fall", tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Spielt den Apple-Trailer direkt in der App ab. */
@Composable
fun TrailerDialog(title: String, url: String, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxWidth().background(Color.Black).padding(bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(start = 16.dp)) {
                Text(title, color = Color.White, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Schließen", tint = Color.White) }
            }
            AndroidView(
                factory = { c ->
                    VideoView(c).apply {
                        val mc = MediaController(c)
                        mc.setAnchorView(this)
                        setMediaController(mc)
                        setVideoURI(Uri.parse(url))
                        setOnPreparedListener { start() }
                    }
                },
                onRelease = { it.stopPlayback() },
                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
            )
        }
    }
}

/** Was ich schon gesehen habe – wird unter „Neu“ ausgeblendet. */
@Composable
fun rememberSeen(vm: AppViewModel): (String?, String) -> Boolean {
    val uid by vm.uid.collectAsStateWithLifecycle()
    val titles by vm.titles.collectAsStateWithLifecycle()
    val set = remember(titles, uid) {
        // Ausblenden: was du schon gesehen hast – und was schon auf eurer gemeinsamen Liste steht
        titles.filter { it.isWatched(uid) || it.together || it.isRejected(uid) }.flatMap { listOf(it.key, "n:" + normName(it.title)) }.toHashSet()
    }
    return { key, title -> (key != null && key in set) || ("n:" + normName(title)) in set }
}
