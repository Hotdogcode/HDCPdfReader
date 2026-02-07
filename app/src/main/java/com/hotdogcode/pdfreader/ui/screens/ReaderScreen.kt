package com.hotdogcode.pdfreader.ui.screens

import android.annotation.SuppressLint
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Image
import com.hotdogcode.pdfreader.data.db.entity.BookmarkEntity
import com.hotdogcode.pdfreader.data.db.entity.NoteEntity
import com.hotdogcode.pdfreader.ui.viewmodel.FitMode
import com.hotdogcode.pdfreader.ui.viewmodel.ReaderState
import com.hotdogcode.pdfreader.ui.viewmodel.ReaderViewModel
import android.app.Activity
import android.os.ParcelFileDescriptor
import androidx.activity.compose.BackHandler
import com.hotdogcode.pdfreader.pdf.PdfPrintHelper
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.hypot

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ReaderScreen(
    onBack: () -> Unit,
    viewModel: ReaderViewModel,
    onToggleDarkMode: () -> Unit,
    isDarkMode: Boolean
) {
    val state by viewModel.state.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // Opener: handle asset URIs (e.g. from recent list) and content URIs with clear errors.
    LaunchedEffect(Unit) {
        viewModel.openPdfWith { uri ->
            when (uri.scheme) {
                "asset" -> {
                    val assetPath = uri.path?.trimStart('/')?.takeIf { it.isNotBlank() } ?: "sample.pdf"
                    context.assets.open(assetPath).use { input ->
                        val copy = File(context.cacheDir, "reopen_${System.currentTimeMillis()}.pdf")
                        copy.outputStream().use { output -> input.copyTo(output) }
                        ParcelFileDescriptor.open(copy, ParcelFileDescriptor.MODE_READ_ONLY)
                    }
                }
                else -> {
                    try {
                        context.contentResolver.openFileDescriptor(uri, "r")
                            ?: throw SecurityException("File not accessible.")
                    } catch (e: SecurityException) {
                        throw SecurityException("File no longer accessible. Open it again from the file picker (+).", e)
                    } catch (e: Exception) {
                        throw Exception("Could not open file: ${e.message}. Try opening again from the file picker (+).", e)
                    }
                }
            }
        }
    }

    var menuExpanded by remember { mutableStateOf(false) }
    var showAddNoteDialog by remember { mutableStateOf(false) }
    var addNoteText by remember { mutableStateOf("") }
    var editingNote by remember { mutableStateOf<NoteEntity?>(null) }
    var editNoteText by remember { mutableStateOf("") }
    var selectedNote by remember { mutableStateOf<NoteEntity?>(null) }
    var showAddBookmarkScreen by remember { mutableStateOf(false) }
    var addBookmarkLabel by remember { mutableStateOf("") }
    LaunchedEffect(editingNote) {
        editNoteText = editingNote?.content ?: ""
    }
    val toolbarTitle = when {
        showAddBookmarkScreen -> "Add bookmark"
        state.showThumbnails -> "Thumbnails"
        state.showBookmarks -> "Bookmarks"
        state.showNotes -> "Notes"
        state.showSearch -> "Search"
        showAddNoteDialog -> "Add note"
        editingNote != null -> "Edit note"
        selectedNote != null -> "Note details"
        else -> "Page ${state.currentPage + 1} / ${state.pageCount.coerceAtLeast(0)}"
    }
    fun handleBack() {
        when {
            selectedNote != null -> selectedNote = null
            editingNote != null -> editingNote = null
            showAddNoteDialog -> { showAddNoteDialog = false; addNoteText = "" }
            showAddBookmarkScreen -> { showAddBookmarkScreen = false; addBookmarkLabel = "" }
            state.showSearch -> viewModel.toggleSearch()
            state.showNotes -> viewModel.toggleNotes()
            state.showBookmarks -> viewModel.toggleBookmarks()
            state.showThumbnails -> viewModel.toggleThumbnails()
            else -> onBack()
        }
    }
    BackHandler(enabled = selectedNote != null || editingNote != null || showAddNoteDialog ||
        showAddBookmarkScreen || state.showSearch || state.showNotes || state.showBookmarks || state.showThumbnails) {
        handleBack()
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        toolbarTitle,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { handleBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onToggleDarkMode) {
                        Icon(
                            if (isDarkMode) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = if (isDarkMode) "Light mode" else "Dark mode"
                        )
                    }
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Menu")
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Thumbnails") },
                                onClick = {
                                    menuExpanded = false
                                    viewModel.toggleThumbnails()
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.GridView, contentDescription = null)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Bookmarks") },
                                onClick = {
                                    menuExpanded = false
                                    viewModel.toggleBookmarks()
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.Bookmarks, contentDescription = null)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Notes") },
                                onClick = {
                                    menuExpanded = false
                                    viewModel.toggleNotes()
                                },
                                leadingIcon = {
                                    Icon(Icons.AutoMirrored.Filled.Notes, contentDescription = null)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Search") },
                                onClick = {
                                    menuExpanded = false
                                    viewModel.toggleSearch()
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.Search, contentDescription = null)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Add bookmark") },
                                onClick = {
                                    menuExpanded = false
                                    showAddBookmarkScreen = true
                                    addBookmarkLabel = ""
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.BookmarkAdd, contentDescription = null)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Add note") },
                                onClick = {
                                    menuExpanded = false
                                    showAddNoteDialog = true
                                },
                                leadingIcon = {
                                    Icon(Icons.AutoMirrored.Filled.Notes, contentDescription = null)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Print") },
                                onClick = {
                                    menuExpanded = false
                                    (context as? Activity)?.let { activity ->
                                        PdfPrintHelper.print(activity, state.documentUri)
                                    }
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.Print, contentDescription = null)
                                }
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when {
                state.openError != null -> {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "Could not open PDF",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                        Text(
                            state.openError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        TextButton(onClick = onBack) { Text("Back") }
                    }
                }
                showAddBookmarkScreen -> AddBookmarkScreen(
                    label = addBookmarkLabel,
                    onLabelChange = { addBookmarkLabel = it },
                    onSave = {
                        viewModel.addBookmark(addBookmarkLabel.trim().takeIf { t -> t.isNotBlank() })
                        showAddBookmarkScreen = false
                        addBookmarkLabel = ""
                    },
                    onDismiss = { showAddBookmarkScreen = false; addBookmarkLabel = "" }
                )
                state.showThumbnails -> ThumbnailsPanel(
                    pageCount = state.pageCount,
                    currentPage = state.currentPage,
                    thumbnails = state.thumbnails,
                    onRequestThumbnail = { viewModel.loadThumbnail(it) },
                    onPageSelected = { viewModel.loadPage(it) },
                    onDismiss = { viewModel.toggleThumbnails() }
                )
                state.showBookmarks -> BookmarksPanel(
                    bookmarks = state.bookmarks,
                    currentPage = state.currentPage,
                    onPageSelected = { viewModel.loadPage(it) },
                    onRemove = { viewModel.removeBookmark(it) },
                    onDismiss = { viewModel.toggleBookmarks() }
                )
                state.showNotes -> NotesPanel(
                    notes = state.notes,
                    currentPage = state.currentPage,
                    onNoteClick = { selectedNote = it },
                    onEdit = { editingNote = it },
                    onRemove = { viewModel.removeNote(it) },
                    onDismiss = { viewModel.toggleNotes() }
                )
                state.showSearch -> SearchPanel(
                    query = state.searchQuery,
                    onQueryChange = { viewModel.setSearchQuery(it) },
                    onJumpToPage = { viewModel.jumpToPageFromSearch(it) },
                    pageCount = state.pageCount,
                    onDismiss = { viewModel.toggleSearch() }
                )
                else -> {
                    ReaderContent(
                        state = state,
                        isDarkMode = isDarkMode,
                        onPageChange = { viewModel.loadPage(it) },
                        onSizeChanged = { w, h -> viewModel.setPageSize(w, h) },
                        onZoomChange = { viewModel.setZoom(it) },
                        onPan = { dx, dy -> viewModel.addPan(dx, dy) }
                    )
                }
            }
            if (showAddNoteDialog) {
                AddNoteDialog(
                    text = addNoteText,
                    onTextChange = { addNoteText = it },
                    onDismiss = { showAddNoteDialog = false; addNoteText = "" },
                    onConfirm = {
                        if (addNoteText.isNotBlank()) viewModel.addNote(addNoteText.trim())
                        showAddNoteDialog = false
                        addNoteText = ""
                    }
                )
            }
            editingNote?.let { note ->
                EditNoteDialog(
                    initialText = editNoteText,
                    onTextChange = { editNoteText = it },
                    onDismiss = { editingNote = null },
                    onSave = {
                        if (editNoteText.isNotBlank()) viewModel.updateNote(note.copy(content = editNoteText.trim()))
                        editingNote = null
                    }
                )
            }
            selectedNote?.let { note ->
                NoteDetailsDialog(
                    note = note,
                    onDismiss = { selectedNote = null },
                    onGoToPage = {
                        viewModel.loadPage(note.pageNumber)
                        selectedNote = null
                    },
                    onEdit = {
                        editingNote = note
                        selectedNote = null
                    },
                    onRemove = {
                        viewModel.removeNote(note)
                        selectedNote = null
                    }
                )
            }
        }
    }
}

private val InvertColorMatrix = ColorMatrix(floatArrayOf(
    -1f, 0f, 0f, 0f, 255f,
    0f, -1f, 0f, 0f, 255f,
    0f, 0f, -1f, 0f, 255f,
    0f, 0f, 0f, 1f, 0f
))

@SuppressLint("UnusedBoxWithConstraintsScope")
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ReaderContent(
    state: ReaderState,
    isDarkMode: Boolean,
    onPageChange: (Int) -> Unit,
    onSizeChanged: (Int, Int) -> Unit,
    onZoomChange: (Float) -> Unit,
    onPan: (Float, Float) -> Unit
) {
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    // Local scale for pinch: avoid cancelling gesture when state.zoomScale updates (pointerInput(Unit)).
    var pinchScale by remember { mutableFloatStateOf(state.zoomScale) }
    LaunchedEffect(state.zoomScale) {
        pinchScale = state.zoomScale
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it }
    ) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx().toInt() }
        val heightPx = with(density) { maxHeight.toPx().toInt() }
        val pageCount = state.pageCount.coerceAtLeast(0)
        if (pageCount == 0) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                if (state.isOpen) CircularProgressIndicator()
            }
            return@BoxWithConstraints
        }

        val pagerState = rememberPagerState(
            initialPage = state.currentPage.coerceIn(0, pageCount - 1),
            pageCount = { pageCount }
        )
        LaunchedEffect(state.currentPage) {
            if (pagerState.currentPage != state.currentPage) {
                pagerState.animateScrollToPage(state.currentPage)
            }
        }
        LaunchedEffect(pagerState.settledPage) {
            onPageChange(pagerState.settledPage)
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            userScrollEnabled = state.zoomScale == 1f
        ) { page ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp)
            ) {
                if (state.isLoadingPage && state.currentPage == page) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
                if (state.pageBitmapPage == page) {
                    state.pageBitmap?.let { bitmap ->
                        LaunchedEffect(widthPx, heightPx) {
                            if (widthPx > 0 && heightPx > 0) onSizeChanged(widthPx, heightPx)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(4.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .graphicsLayer {
                                    translationX = state.panOffsetX
                                    translationY = state.panOffsetY
                                }
                                .pointerInput(state.zoomScale) {
                                    var lastPinchDist = 0f
                                    var lastTapTime = 0L
                                    var pointerDownTime = 0L
                                    var pointerDownPos = Offset.Zero
                                    awaitEachGesture {
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            when (event.changes.size) {
                                                0 -> {
                                                    lastPinchDist = 0f
                                                    break
                                                }
                                                1 -> {
                                                    val zoomed = state.zoomScale != 1f
                                                    when (event.type) {
                                                        PointerEventType.Press -> {
                                                            pointerDownTime = System.currentTimeMillis()
                                                            pointerDownPos = event.changes[0].position
                                                        }
                                                        PointerEventType.Move -> {
                                                            if (zoomed) {
                                                                event.changes.forEach { it.consume() }
                                                                val change = event.changes[0]
                                                                val delta = change.position - change.previousPosition
                                                                onPan(delta.x, delta.y)
                                                            }
                                                        }
                                                        PointerEventType.Release -> {
                                                            val change = event.changes[0]
                                                            val duration = System.currentTimeMillis() - pointerDownTime
                                                            val moveDist = hypot(
                                                                change.position.x - pointerDownPos.x,
                                                                change.position.y - pointerDownPos.y
                                                            )
                                                            if (duration < 300 && moveDist < 100f) {
                                                                val now = System.currentTimeMillis()
                                                                if (lastTapTime > 0 && now - lastTapTime < 400) {
                                                                    onZoomChange(1f)
                                                                    lastTapTime = 0
                                                                } else {
                                                                    lastTapTime = now
                                                                }
                                                            }
                                                            break
                                                        }
                                                        else -> { }
                                                    }
                                                    if (!zoomed) {
                                                        // Don't consume: let HorizontalPager get the swipe for page change
                                                    }
                                                }
                                                2 -> {
                                                    event.changes.forEach { it.consume() }
                                                    val p1 = event.changes[0].position
                                                    val p2 = event.changes[1].position
                                                    val dist = hypot(p2.x - p1.x, p2.y - p1.y)
                                                    if (dist > 0f) {
                                                        if (lastPinchDist > 0f) {
                                                            pinchScale = (pinchScale * dist / lastPinchDist).coerceIn(0.5f, 5f)
                                                            onZoomChange(pinchScale)
                                                        }
                                                        lastPinchDist = dist
                                                    }
                                                }
                                                else -> {
                                                    event.changes.forEach { it.consume() }
                                                    lastPinchDist = 0f
                                                }
                                            }
                                        }
                                    }
                                }
                        ) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = "Page ${page + 1}",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .scale(state.zoomScale)
                                    .align(Alignment.Center),
                                contentScale = ContentScale.Fit,
                                colorFilter = if (isDarkMode) ColorFilter.colorMatrix(InvertColorMatrix) else null
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddBookmarkScreen(
    label: String,
    onLabelChange: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp)
    ) {
        OutlinedTextField(
            value = label,
            onValueChange = onLabelChange,
            label = { Text("Label (optional)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        Spacer(modifier = Modifier.height(24.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onDismiss) { Text("Cancel") }
            Spacer(modifier = Modifier.width(8.dp))
            TextButton(onClick = onSave) { Text("Save") }
        }
    }
}

@Composable
private fun ThumbnailsPanel(
    pageCount: Int,
    currentPage: Int,
    thumbnails: Map<Int, android.graphics.Bitmap>,
    onRequestThumbnail: (Int) -> Unit,
    onPageSelected: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp)
    ) {
        Text(
            "Thumbnails",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        LazyVerticalGrid(
            columns = GridCells.Adaptive(100.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed((0 until pageCount).toList()) { index, _ ->
                LaunchedEffect(index) { onRequestThumbnail(index) }
                Card(
                    onClick = {
                        onPageSelected(index)
                        onDismiss()
                    },
                    colors = CardDefaults.cardColors(
                        if (index == currentPage) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(0.7f),
                            contentAlignment = Alignment.Center
                        ) {
                            thumbnails[index]?.let { bitmap ->
                                Image(
                                    bitmap = bitmap.asImageBitmap(),
                                    contentDescription = "Page ${index + 1}",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Fit
                                )
                            } ?: run {
                                Text("${index + 1}", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        Text(
                            text = "Page ${index + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BookmarksPanel(
    bookmarks: List<BookmarkEntity>,
    currentPage: Int,
    onPageSelected: (Int) -> Unit,
    onRemove: (BookmarkEntity) -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Bookmarks", style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = onDismiss) { Text("Done") }
        }
        if (bookmarks.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text("No bookmarks", color = MaterialTheme.colorScheme.outline)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(1),
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(bookmarks) { _, b ->
                    Card(
                        onClick = { onPageSelected(b.pageNumber) },
                        colors = CardDefaults.cardColors(
                            if (b.pageNumber == currentPage) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Page ${b.pageNumber + 1}", style = MaterialTheme.typography.titleSmall)
                                b.label?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                            }
                            IconButton(onClick = { onRemove(b) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove bookmark")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddNoteDialog(
    text: String,
    onTextChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add note") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                label = { Text("Note") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                maxLines = 6
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun EditNoteDialog(
    initialText: String,
    onTextChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit note") },
        text = {
            OutlinedTextField(
                value = initialText,
                onValueChange = onTextChange,
                label = { Text("Note") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                maxLines = 6
            )
        },
        confirmButton = {
            TextButton(onClick = onSave) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun NoteDetailsDialog(
    note: NoteEntity,
    onDismiss: () -> Unit,
    onGoToPage: () -> Unit,
    onEdit: () -> Unit,
    onRemove: () -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Note details") },
        text = {
            Column {
                Text(
                    "Page ${note.pageNumber + 1}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    dateFormat.format(Date(note.updatedAt)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline
                )
                Spacer(modifier = Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .heightIn(max = 240.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        note.content,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onGoToPage) { Text("Go to page") }
                TextButton(onClick = onEdit) { Text("Edit") }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onRemove) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    )
}

@Composable
private fun NotesPanel(
    notes: List<NoteEntity>,
    currentPage: Int,
    onNoteClick: (NoteEntity) -> Unit,
    onEdit: (NoteEntity) -> Unit,
    onRemove: (NoteEntity) -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Notes", style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = onDismiss) { Text("Done") }
        }
        if (notes.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text("No notes", color = MaterialTheme.colorScheme.outline)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(1),
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(notes) { _, n ->
                    Card(
                        onClick = { onNoteClick(n) },
                        colors = CardDefaults.cardColors(
                            if (n.pageNumber == currentPage) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Page ${n.pageNumber + 1}", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    n.content,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row {
                                IconButton(onClick = { onEdit(n) }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit note")
                                }
                                IconButton(onClick = { onRemove(n) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove note")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchPanel(
    query: String,
    onQueryChange: (String) -> Unit,
    onJumpToPage: (Int) -> Unit,
    pageCount: Int,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Jump to page", style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = onDismiss) { Text("Done") }
        }
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            label = { Text("Page number") },
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            singleLine = true
        )
        Text(
            "Enter a page number (1–$pageCount) and tap Go.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline
        )
        Spacer(modifier = Modifier.height(16.dp))
        val pageNum = query.toIntOrNull()
        if (pageNum != null && pageNum in 1..pageCount) {
            TextButton(onClick = { onJumpToPage(pageNum) }) {
                Text("Go to page $pageNum")
            }
        }
    }
}
