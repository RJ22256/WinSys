package com.winlator.cmod.ui.library

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BatteryFull
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import androidx.drawerlayout.widget.DrawerLayout
import com.winlator.cmod.MainActivity
import com.winlator.cmod.R
import com.winlator.cmod.container.ContainerManager
import com.winlator.cmod.ui.KeepLandscapeChromeHidden
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Date
import kotlin.math.absoluteValue

/**
 * WinSys home screen in the style of Atrium: one glowing night-sky surface, text tabs
 * across the top, a cover-art carousel with a backdrop that follows the selected game,
 * an "All games" grid, containers shown like "Who's playing?" profiles, and an
 * Essentials page for the device and tools. Used in landscape (tablets); portrait keeps
 * the classic library.
 */

internal object Atrium {
    val Night = Color(0xFF070A1C)
    val Card = Color(0xFF151935)
    val Text = Color(0xFFF4F2FB)
    val TextDim = Color(0xFFA9ABC9)
    val Peach = Color(0xFFF2B68E)
    val Indigo = Color(0xFF3E43D8)
    val Magenta = Color(0xFFB24A9A)
    val Ember = Color(0xFFE0895E)
    val Section = TextStyle(fontSize = 11.sp, letterSpacing = 3.sp, fontWeight = FontWeight.SemiBold, color = Peach)
}

private enum class AtriumTab(val label: String) { Library("Library"), AllGames("All games"), Containers("Containers"), Essentials("Essentials") }

private var atriumIntroShown = false

@Composable
internal fun AtriumHome(
    items: List<LibraryItem>,
    selectedShortcutPath: MutableState<String?>,
    cb: LibraryCallbacks,
    showAddGames: MutableState<Boolean>
) {
    val context = LocalContext.current
    val activity = context as? MainActivity
    KeepLandscapeChromeHidden(activity)
    DisposableEffect(activity) {
        val drawer = activity?.findViewById<DrawerLayout>(R.id.DrawerLayout)
        drawer?.setDrawerLockMode(DrawerLayout.LOCK_MODE_LOCKED_CLOSED)
        onDispose {
            if (activity?.resources?.configuration?.orientation != android.content.res.Configuration.ORIENTATION_LANDSCAPE) {
                drawer?.setDrawerLockMode(DrawerLayout.LOCK_MODE_UNLOCKED)
            }
        }
    }

    var tabName by rememberSaveable { mutableStateOf(AtriumTab.Library.name) }
    val tab = AtriumTab.valueOf(tabName)
    var containerFilter by rememberSaveable { mutableStateOf<String?>(null) }
    val containers by produceState(emptyList<String>()) {
        value = withContext(Dispatchers.IO) {
            runCatching { ContainerManager(context).containers.map { it.name } }.getOrDefault(emptyList())
        }
    }

    val inContainer: (LibraryItem) -> Boolean = { containerFilter == null || it.containerName == containerFilter }
    val library = remember(items, containerFilter) { filterLibraryItems(items, LibraryFilter.Recent).filter(inContainer) }
    val allGames = remember(items, containerFilter) { items.filter(inContainer).sortedBy { it.name.lowercase() } }
    val selected = library.firstOrNull { it.shortcutPath == selectedShortcutPath.value } ?: library.firstOrNull()

    Box(Modifier.fillMaxSize().background(Atrium.Night)) {
        AtriumBackdrop(if (tab == AtriumTab.Library || tab == AtriumTab.AllGames) selected else null)
        Column(Modifier.fillMaxSize().padding(horizontal = 40.dp, vertical = 18.dp)) {
            AtriumTopBar(
                tab = tab,
                onTab = { tabName = it.name },
                profile = containerFilter,
                onProfile = { tabName = AtriumTab.Containers.name },
                onSettings = { activity?.navigateToMainDestination(R.id.main_menu_settings) }
            )
            Box(Modifier.fillMaxWidth().weight(1f)) {
                Crossfade(targetState = tab, animationSpec = tween(260), label = "atrium-tab") { current ->
                    when (current) {
                        AtriumTab.Library -> AtriumLibrary(library, selected, selectedShortcutPath, cb, showAddGames)
                        AtriumTab.AllGames -> AtriumAllGames(allGames, selected, showAddGames) { item ->
                            selectedShortcutPath.value = item.shortcutPath
                            tabName = AtriumTab.Library.name
                        }
                        AtriumTab.Containers -> AtriumContainers(containers, containerFilter, items) { name ->
                            containerFilter = name
                            tabName = AtriumTab.Library.name
                        }
                        AtriumTab.Essentials -> AtriumEssentials(activity, showAddGames)
                    }
                }
            }
        }
        AtriumIntro()
    }
}

// ------------------------------------------------------------------ backdrop & chrome

@Composable
private fun AtriumBackdrop(item: LibraryItem?) {
    Box(
        Modifier.fillMaxSize().drawBehind {
            drawRect(Brush.radialGradient(listOf(Atrium.Indigo.copy(alpha = .38f), Color.Transparent),
                center = Offset(size.width * .08f, size.height * .02f), radius = size.maxDimension * .55f))
            drawRect(Brush.radialGradient(listOf(Atrium.Magenta.copy(alpha = .26f), Color.Transparent),
                center = Offset(size.width * .92f, size.height * 1.05f), radius = size.maxDimension * .5f))
            drawRect(Brush.radialGradient(listOf(Atrium.Ember.copy(alpha = .14f), Color.Transparent),
                center = Offset(size.width * .55f, size.height * .45f), radius = size.maxDimension * .45f))
        }
    ) {
        Crossfade(targetState = item?.let { artworkFor(it, banner = true) }, animationSpec = tween(700), label = "atrium-backdrop") { path ->
            if (path != null) {
                AtriumImage(
                    path = path, fallback = null, thumbnail = false,
                    modifier = Modifier.fillMaxSize().blur(28.dp).graphicsLayer { alpha = .55f }.kenBurns(amplitude = .05f, pan = .4f)
                )
            }
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Atrium.Night.copy(alpha = .35f), Color.Transparent, Atrium.Night.copy(alpha = .92f)))))
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Atrium.Night.copy(alpha = .55f), Color.Transparent))))
    }
}

@Composable
private fun AtriumTopBar(tab: AtriumTab, onTab: (AtriumTab) -> Unit, profile: String?, onProfile: () -> Unit, onSettings: () -> Unit) {
    val context = LocalContext.current
    val clock by produceState("") {
        while (true) {
            value = android.text.format.DateFormat.getTimeFormat(context).format(Date())
            delay(15_000)
        }
    }
    Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
        AtriumTab.values().forEach { option ->
            val active = option == tab
            val color by animateColorAsState(if (active) Atrium.Text else Atrium.TextDim, label = "tab-color")
            val bar by animateDpAsState(if (active) 26.dp else 0.dp, label = "tab-bar")
            Column(
                Modifier.padding(end = 30.dp).clickable(remember { MutableInteractionSource() }, null) { onTab(option) },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(option.label, color = color, fontSize = 17.sp, fontWeight = if (active) FontWeight.Medium else FontWeight.Normal)
                Spacer(Modifier.height(5.dp))
                Box(Modifier.width(bar).height(3.dp).clip(RoundedCornerShape(2.dp)).background(Atrium.Text))
            }
        }
        Spacer(Modifier.weight(1f))
        AtriumAvatar(profile ?: "All", if (profile == null) Atrium.Indigo else avatarColor(profile), 34.dp, onProfile)
        Spacer(Modifier.width(16.dp))
        Text(clock, color = Atrium.Text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.width(14.dp))
        Icon(Icons.Outlined.Settings, "Settings", tint = Atrium.TextDim,
            modifier = Modifier.size(22.dp).clickable(remember { MutableInteractionSource() }, null, onClick = onSettings))
    }
}

@Composable
private fun AtriumIntro() {
    var show by remember { mutableStateOf(!atriumIntroShown) }
    LaunchedEffect(Unit) {
        if (show) {
            delay(1300)
            show = false
            atriumIntroShown = true
        }
    }
    AnimatedVisibility(visible = show, enter = fadeIn(), exit = fadeOut(tween(650))) {
        Box(
            Modifier.fillMaxSize().background(Atrium.Night).drawBehind {
                drawRect(Brush.radialGradient(listOf(Atrium.Ember.copy(alpha = .32f), Atrium.Magenta.copy(alpha = .12f), Color.Transparent),
                    center = Offset(size.width / 2f, size.height * .48f), radius = size.minDimension * .75f))
            },
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(120.dp, 76.dp).clip(RoundedCornerShape(16.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFF6A5AF0), Atrium.Ember)))
                        .border(4.dp, Color(0xFFFFF1E2), RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) { Text("WS", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.height(22.dp))
                Text("WINSYS", color = Atrium.Text, fontSize = 40.sp, fontWeight = FontWeight.Medium, letterSpacing = 12.sp)
                Spacer(Modifier.height(6.dp))
                Text("Every game opens from here.", color = Atrium.TextDim, fontSize = 15.sp)
            }
        }
    }
}

// ------------------------------------------------------------------ Library

@Composable
private fun AtriumLibrary(
    library: List<LibraryItem>,
    selected: LibraryItem?,
    selectedShortcutPath: MutableState<String?>,
    cb: LibraryCallbacks,
    showAddGames: MutableState<Boolean>
) {
    if (library.isEmpty() || selected == null) {
        AtriumEmpty("Your library is empty", "Add a game from a store or your files.") { showAddGames.value = true }
        return
    }
    var menu by remember { mutableStateOf<LibraryItem?>(null) }
    val pageCount = library.size + 1 // last page: "Add games"
    val initialPage = remember(library) { library.indexOf(selected).coerceAtLeast(0) }
    val pager = rememberPagerState(initialPage = initialPage, pageCount = { pageCount })

    LaunchedEffect(pager, library) {
        snapshotFlow { pager.currentPage }.distinctUntilChanged().collect { page ->
            library.getOrNull(page)?.let { selectedShortcutPath.value = it.shortcutPath }
        }
    }
    LaunchedEffect(selected.id) {
        if (selected.coverPath == null) cb.onArtworkNeeded(selected.shortcutPath, "cover")
        if (selected.bannerPath == null) cb.onArtworkNeeded(selected.shortcutPath, "banner")
    }
    val accent = rememberAccent(selected)

    Column(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val cardHeight = (maxHeight * .80f).coerceAtMost(330.dp)
            val cardWidth = cardHeight * (2f / 3f)
            HorizontalPager(
                state = pager,
                modifier = Modifier.fillMaxSize(),
                pageSize = PageSize.Fixed(cardWidth + 14.dp),
                contentPadding = PaddingValues(start = 0.dp, end = (maxWidth - cardWidth - 14.dp).coerceAtLeast(0.dp)),
                beyondViewportPageCount = 4,
                verticalAlignment = Alignment.CenterVertically,
                snapPosition = SnapPosition.Start,
                key = { page -> library.getOrNull(page)?.id ?: "atrium-add" }
            ) { page ->
                val offset = ((pager.currentPage - page) + pager.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
                val focus = 1f - offset
                Box(Modifier.fillMaxHeight().width(cardWidth + 14.dp), contentAlignment = Alignment.CenterStart) {
                    val item = library.getOrNull(page)
                    val cardModifier = Modifier
                        .size(cardWidth, cardHeight)
                        .graphicsLayer {
                            val s = .88f + .12f * focus
                            scaleX = s; scaleY = s
                            translationY = -10.dp.toPx() * focus
                            shadowElevation = 24f * focus
                            shape = RoundedCornerShape(16.dp)
                            clip = true
                            alpha = .72f + .28f * focus
                        }
                    if (item == null) {
                        AtriumAddTile(cardModifier) { showAddGames.value = true }
                    } else {
                        AtriumCover(item, cardModifier) {
                            if (page == pager.currentPage) cb.onOpen(item.shortcutPath)
                            else selectedShortcutPath.value = item.shortcutPath
                        }
                    }
                }
            }
            // Keep the pager on the selected game when it changes elsewhere (e.g. from All games).
            LaunchedEffect(selected.id) {
                val target = library.indexOf(selected)
                if (target >= 0 && target != pager.currentPage) pager.animateScrollToPage(target)
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(selected.name.uppercase(), color = Atrium.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(listOfNotNull(selected.containerName.takeIf { it.isNotBlank() }, selected.renderer, selected.wineVersion).joinToString("  ·  "),
            color = Atrium.TextDim, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            AtriumPill("Play", Icons.Rounded.PlayArrow, accent, Color.White) { cb.onRun(selected.shortcutPath) }
            AtriumPill("Options", Icons.Outlined.Tune, Color.White.copy(alpha = .14f), Atrium.Text) { menu = selected }
            AtriumPill("Details", null, Color.White.copy(alpha = .08f), Atrium.TextDim) { cb.onOpen(selected.shortcutPath) }
        }
        Spacer(Modifier.height(10.dp))
    }
    menu?.let { LibraryItemMenuCompat(it, cb) { menu = null } }
}

@Composable
private fun AtriumCover(item: LibraryItem, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.background(Atrium.Card).clickable(onClick = onClick)) {
        val art = artworkFor(item, banner = false)
        if (art != null || item.fallbackIcon != null) {
            AtriumImage(art, item.fallbackIcon, thumbnail = true, modifier = Modifier.fillMaxSize())
        }
        if (art == null) {
            // No cover yet: show the name on a soft gradient, like Atrium's placeholder art.
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Atrium.Night.copy(alpha = .85f)))))
            Text(item.name, color = Atrium.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp))
        }
    }
}

@Composable
private fun AtriumAddTile(modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.background(Color.White.copy(alpha = .05f)).border(1.dp, Color.White.copy(alpha = .12f), RoundedCornerShape(16.dp)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Outlined.Add, null, tint = Atrium.Text, modifier = Modifier.size(42.dp))
            Spacer(Modifier.height(6.dp))
            Text("Add games", color = Atrium.TextDim, fontSize = 13.sp)
        }
    }
}

// ------------------------------------------------------------------ All games

@Composable
private fun AtriumAllGames(all: List<LibraryItem>, selected: LibraryItem?, showAddGames: MutableState<Boolean>, onPick: (LibraryItem) -> Unit) {
    if (all.isEmpty()) {
        AtriumEmpty("No games yet", "Add one from a store or your files.") { showAddGames.value = true }
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(128.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 18.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        items(all, key = { it.id }) { item ->
            val isSelected = item.id == selected?.id
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AtriumCover(
                    item,
                    Modifier.fillMaxWidth().aspectRatio(2f / 3f)
                        .border(if (isSelected) 3.dp else 0.dp, if (isSelected) Color.White else Color.Transparent, RoundedCornerShape(14.dp))
                        .padding(if (isSelected) 4.dp else 0.dp)
                        .clip(RoundedCornerShape(12.dp))
                ) { onPick(item) }
                Spacer(Modifier.height(6.dp))
                Text(item.name, color = if (isSelected) Atrium.Text else Atrium.TextDim, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

// ------------------------------------------------------------------ Containers ("Who's playing?")

@Composable
private fun AtriumContainers(containers: List<String>, current: String?, items: List<LibraryItem>, onPick: (String?) -> Unit) {
    val activity = LocalContext.current as? MainActivity
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("Which container?", color = Atrium.Text, fontSize = 28.sp, fontWeight = FontWeight.Normal)
        Spacer(Modifier.height(6.dp))
        Text("Pick one to see only its games, or All to see everything.", color = Atrium.TextDim, fontSize = 14.sp)
        Spacer(Modifier.height(30.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(26.dp), contentPadding = PaddingValues(horizontal = 24.dp)) {
            item {
                AtriumProfile("All", "${items.size} games", Atrium.Indigo, current == null) { onPick(null) }
            }
            items(containers) { name ->
                val count = items.count { it.containerName == name }
                AtriumProfile(name, "$count ${if (count == 1) "game" else "games"}", avatarColor(name), current == name) { onPick(name) }
            }
            item {
                AtriumProfile("+", "New container", Color.White.copy(alpha = .08f), false, plain = true) {
                    activity?.navigateToMainDestination(R.id.main_menu_containers)
                }
            }
        }
        Spacer(Modifier.height(30.dp))
        AtriumPill("Manage containers", Icons.Outlined.Dns, Color.White.copy(alpha = .10f), Atrium.Text) {
            activity?.navigateToMainDestination(R.id.main_menu_containers)
        }
    }
}

@Composable
private fun AtriumProfile(name: String, caption: String, color: Color, active: Boolean, plain: Boolean = false, onClick: () -> Unit) {
    val ring by animateDpAsState(if (active) 3.dp else 0.dp, label = "profile-ring")
    val scale by animateFloatAsState(if (active) 1.08f else 1f, label = "profile-scale")
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(104.dp)) {
        Box(
            Modifier.size(84.dp).graphicsLayer { scaleX = scale; scaleY = scale }
                .border(ring, Color.White, CircleShape).padding(if (active) 5.dp else 0.dp)
                .clip(CircleShape).background(color).clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Text(if (plain) name else initialOf(name), color = Color.White, fontSize = if (plain) 30.sp else 28.sp, fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.height(8.dp))
        Text(name.takeIf { !plain } ?: caption, color = if (active) Atrium.Text else Atrium.TextDim, fontSize = 14.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (!plain) Text(caption, color = Atrium.TextDim.copy(alpha = .7f), fontSize = 12.sp)
    }
}

// ------------------------------------------------------------------ Essentials

@Composable
private fun AtriumEssentials(activity: MainActivity?, showAddGames: MutableState<Boolean>) {
    val context = LocalContext.current
    val device by produceState(DeviceInfo()) { value = withContext(Dispatchers.IO) { readDeviceInfo(context, activity) } }
    Column(Modifier.fillMaxSize().padding(top = 20.dp)) {
        Text("THIS DEVICE", style = Atrium.Section)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            AtriumTile(Icons.Outlined.Memory, "Chip", device.chip, Modifier.weight(1f))
            AtriumTile(if (device.charging) Icons.Outlined.BatteryChargingFull else Icons.Outlined.BatteryFull, "Battery",
                device.battery, Modifier.weight(1f), progress = device.batteryLevel)
            AtriumTile(Icons.Outlined.DesktopWindows, "Display", device.display, Modifier.weight(1f))
        }
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Atrium.Card.copy(alpha = .78f)).padding(horizontal = 22.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Outlined.Storage, null, tint = Atrium.TextDim, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Text("Storage", color = Atrium.Text, fontSize = 15.sp)
            Spacer(Modifier.width(22.dp))
            Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = .12f))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(device.storageUsed).clip(RoundedCornerShape(3.dp)).background(Color(0xFF5B8CFF)))
            }
            Spacer(Modifier.width(22.dp))
            Text(device.storageFree, color = Atrium.TextDim, fontSize = 14.sp)
        }
        Spacer(Modifier.height(22.dp))
        Text("TOOLS", style = Atrium.Section)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
            AtriumApp("Add games", Icons.Outlined.Add, Color(0xFF7B5CF0)) { showAddGames.value = true }
            AtriumApp("Files", Icons.Outlined.FolderOpen, Color(0xFFB0478F)) { activity?.navigateToMainDestination(R.id.main_menu_file_manager) }
            AtriumApp("Controls", Icons.Outlined.SportsEsports, Color(0xFF4F63D8)) { activity?.navigateToMainDestination(R.id.main_menu_input_controls) }
            AtriumApp("Steam", Icons.Outlined.Storefront, Color(0xFF2E7FB8)) { activity?.navigateToMainDestination(R.id.main_menu_steam) }
            AtriumApp("Containers", Icons.Outlined.Dns, Color(0xFF3B9C7A)) { activity?.navigateToMainDestination(R.id.main_menu_containers) }
            AtriumApp("Settings", Icons.Outlined.Settings, Color(0xFFC07A45)) { activity?.navigateToMainDestination(R.id.main_menu_settings) }
            AtriumApp("About", Icons.Outlined.Info, Color(0xFF6C6F8F)) { activity?.navigateToMainDestination(R.id.main_menu_about) }
        }
    }
}

private data class DeviceInfo(
    val chip: String = "…",
    val battery: String = "…",
    val batteryLevel: Float? = null,
    val charging: Boolean = false,
    val display: String = "…",
    val storageFree: String = "…",
    val storageUsed: Float = 0f
)

private fun readDeviceInfo(context: Context, activity: MainActivity?): DeviceInfo {
    val chip = (if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL else null)?.takeIf { it.isNotBlank() && it != Build.UNKNOWN }
        ?: Build.HARDWARE
    val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
    val status = battery?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
    val pct = if (level >= 0 && scale > 0) level * 100f / scale else null
    val metrics = context.resources.displayMetrics
    var w = metrics.widthPixels
    var h = metrics.heightPixels
    var hz = 60f
    if (Build.VERSION.SDK_INT >= 30 && activity != null) {
        runCatching {
            val bounds = activity.windowManager.maximumWindowMetrics.bounds
            w = bounds.width(); h = bounds.height()
            hz = activity.display?.refreshRate ?: hz
        }
    }
    val stat = runCatching { StatFs(Environment.getExternalStorageDirectory().path) }.getOrNull()
    val total = stat?.totalBytes ?: 0L
    val free = stat?.availableBytes ?: 0L
    return DeviceInfo(
        chip = chip,
        battery = pct?.let { "${it.toInt()}%" + if (charging) " · charging" else "" } ?: "Unknown",
        batteryLevel = pct?.div(100f),
        charging = charging,
        display = "${maxOf(w, h)} × ${minOf(w, h)} · ${hz.toInt()} Hz",
        storageFree = if (total > 0) "%.0f GB free of %.0f GB".format(free / 1e9, total / 1e9) else "Unknown",
        storageUsed = if (total > 0) ((total - free).toFloat() / total).coerceIn(0f, 1f) else 0f
    )
}

@Composable
private fun AtriumTile(icon: ImageVector, title: String, value: String, modifier: Modifier, progress: Float? = null) {
    Column(modifier.clip(RoundedCornerShape(18.dp)).background(Atrium.Card.copy(alpha = .78f)).padding(horizontal = 20.dp, vertical = 16.dp)) {
        Icon(icon, null, tint = Atrium.TextDim, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = Atrium.Text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.weight(1f))
            if (progress != null) {
                Box(Modifier.width(80.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = .14f))) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(progress.coerceIn(0f, 1f)).background(Color.White))
                }
                Spacer(Modifier.width(10.dp))
            }
            Text(value, color = Atrium.TextDim, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun AtriumApp(label: String, icon: ImageVector, color: Color, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(84.dp).clickable(onClick = onClick)) {
        Box(Modifier.size(78.dp).clip(RoundedCornerShape(20.dp)).background(Atrium.Card.copy(alpha = .85f)), contentAlignment = Alignment.Center) {
            Box(Modifier.size(50.dp).clip(RoundedCornerShape(14.dp)).background(color), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = Color.White, modifier = Modifier.size(26.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(label, color = Atrium.TextDim, fontSize = 13.sp, maxLines = 1)
    }
}

// ------------------------------------------------------------------ shared bits

@Composable
private fun AtriumPill(label: String, icon: ImageVector?, background: Color, content: Color, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(50), color = background, contentColor = content,
        border = BorderStroke(1.dp, Color.White.copy(alpha = .08f))) {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(label, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun AtriumAvatar(name: String, color: Color, size: Dp, onClick: () -> Unit) {
    Box(Modifier.size(size).clip(CircleShape).background(color).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(initialOf(name), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun AtriumEmpty(title: String, body: String, onAdd: () -> Unit) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(title, color = Atrium.Text, fontSize = 26.sp)
        Spacer(Modifier.height(6.dp))
        Text(body, color = Atrium.TextDim, fontSize = 14.sp)
        Spacer(Modifier.height(20.dp))
        AtriumPill("Add games", Icons.Outlined.Add, Atrium.Ember, Color.White, onAdd)
    }
}

@Composable
private fun AtriumImage(path: String?, fallback: Bitmap?, thumbnail: Boolean, modifier: Modifier) {
    val revision = LibraryImageCache.revision
    val key = remember(path, revision, thumbnail) { if (thumbnail) LibraryImageCache.thumbnailKeyFor(path) else LibraryImageCache.keyFor(path) }
    val image by produceState<Bitmap?>(LibraryImageCache.peek(key) ?: fallback, key, fallback) {
        value = withContext(Dispatchers.IO) {
            path?.takeIf { File(it).isFile }?.let { if (thumbnail) LibraryImageCache.loadThumbnail(it) else LibraryImageCache.load(it) } ?: fallback
        }
    }
    image?.let { Image(it.asImageBitmap(), null, modifier, contentScale = ContentScale.Crop) }
}

/** Play-button colour taken from the game's cover, kept bright enough to read on the night background. */
@Composable
private fun rememberAccent(item: LibraryItem): Color {
    val path = artworkFor(item, banner = false)
    val accent by produceState(Atrium.Ember, path) {
        value = withContext(Dispatchers.IO) {
            val bmp = path?.let { LibraryImageCache.loadThumbnail(it) } ?: item.fallbackIcon
            if (bmp == null) Atrium.Ember else runCatching {
                val one = Bitmap.createScaledBitmap(bmp, 1, 1, true)
                val hsl = FloatArray(3)
                ColorUtils.colorToHSL(one.getPixel(0, 0), hsl)
                if (one !== bmp) one.recycle()
                hsl[1] = hsl[1].coerceIn(.35f, .75f)
                hsl[2] = hsl[2].coerceIn(.42f, .58f)
                Color(ColorUtils.HSLToColor(hsl))
            }.getOrDefault(Atrium.Ember)
        }
    }
    return accent
}

private fun artworkFor(item: LibraryItem, banner: Boolean): String? {
    val user = item.iconPath?.takeIf { it.endsWith(".user.png", ignoreCase = true) }
    return if (banner) user ?: item.bannerPath ?: item.coverPath
    else user ?: item.coverPath ?: item.bannerPath ?: item.iconPath
}

private fun initialOf(name: String): String = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"

private fun avatarColor(name: String): Color {
    val palette = listOf(Color(0xFF3E43D8), Color(0xFFB0478F), Color(0xFF2F8F6B), Color(0xFFC0703F), Color(0xFF6A4FD8), Color(0xFF2E7FB8))
    return palette[(name.hashCode() and Int.MAX_VALUE) % palette.size]
}
