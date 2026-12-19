package com.ember.reader.ui.reader.common
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ember.reader.R
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import com.ember.reader.core.model.BrightnessSwipeSide
import com.ember.reader.core.model.BrightnessSwipeWidth
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import org.readium.r2.shared.publication.Locator

/** How long the brightness level stays on screen after the finger lifts. */
private const val BRIGHTNESS_INDICATOR_LINGER_MS = 1_000L

@Composable
fun ReaderScaffold(
    title: String,
    chromeVisible: Boolean,
    currentLocator: Locator?,
    hasBookmarkAtCurrentPosition: Boolean,
    onNavigateBack: () -> Unit,
    onToggleBookmark: () -> Unit,
    /** Opens the contents; null where the book has none, which leaves the button out. */
    onOpenTableOfContents: (() -> Unit)?,
    onOpenPreferences: () -> Unit,
    /** Null where the reader cannot search, which leaves the button out. */
    onOpenSearch: (() -> Unit)? = null,
    /** Null where the reader has no highlights, which leaves the button out. */
    onOpenHighlights: (() -> Unit)? = null,
    onOpenBookmarks: () -> Unit = {},
    onSeekToProgression: (Float) -> Unit = {},
    /** Starts the page moving by itself; null where that is not offered. */
    onStartAutoScroll: (() -> Unit)? = null,
    /** Starts reading the book aloud; null where that is not offered. */
    onStartReadAloud: (() -> Unit)? = null,
    brightness: Float = -1f,
    onBrightnessChange: (Float) -> Unit = {},
    /** Whether dragging up and down a strip along the edge changes the brightness. */
    edgeBrightnessSwipe: Boolean = true,
    brightnessSwipeSide: BrightnessSwipeSide = BrightnessSwipeSide.LEFT,
    /** The share of the page's width the brightness strip covers. */
    brightnessSwipeWidth: Float = BrightnessSwipeWidth.MEDIUM.fraction,
    streaming: Boolean = false,
    showProgressIndicator: Boolean = true,
    /** Drawn over the page and under the bars, such as the auto-scroll controls. */
    overlay: @Composable BoxScope.() -> Unit = {},
    content: @Composable () -> Unit
) {
    // Read through these inside the gesture, which outlives any one composition: a drag
    // must start from the level now held and keep the other settings as they are now.
    val currentBrightness by rememberUpdatedState(brightness)
    val currentOnBrightnessChange by rememberUpdatedState(onBrightnessChange)
    var showBrightnessIndicator by remember { mutableStateOf(false) }
    var brightnessDragging by remember { mutableStateOf(false) }
    var displayBrightness by remember { mutableFloatStateOf(if (brightness >= 0) brightness else 0.5f) }
    LaunchedEffect(brightnessDragging) {
        if (!brightnessDragging) {
            delay(BRIGHTNESS_INDICATOR_LINGER_MS)
            showBrightnessIndicator = false
        }
    }

    val swipeEnabled = !chromeVisible && edgeBrightnessSwipe
    val density = LocalDensity.current
    val topInsetPx = WindowInsets.statusBars.getTop(density).toFloat()
    val bottomInsetPx = WindowInsets.navigationBars.getBottom(density).toFloat()
    val haptics = LocalHapticFeedback.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            // The brightness strip watches touches on their way to the page (the Initial
            // pass) and takes one only once it moves mostly up or down. Taps and sideways
            // swipes reach the page untouched; a taken touch is cancelled for the page.
            .pointerInput(swipeEnabled, brightnessSwipeSide, brightnessSwipeWidth, topInsetPx, bottomInsetPx) {
                if (!swipeEnabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val inStrip = isInBrightnessStrip(
                        x = down.position.x,
                        y = down.position.y,
                        pageWidthPx = size.width.toFloat(),
                        pageHeightPx = size.height.toFloat(),
                        side = brightnessSwipeSide,
                        widthFraction = brightnessSwipeWidth,
                        topInsetPx = topInsetPx,
                        bottomInsetPx = bottomInsetPx,
                    )
                    if (!inStrip) return@awaitEachGesture
                    val tracker = BrightnessDragTracker(viewConfiguration.touchSlop)
                    val stripHeightPx = size.height - topInsetPx - bottomInsetPx
                    var startBrightness = 0.5f
                    var anchorY = 0f

                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        val locked = tracker.decision == BrightnessDragDecision.BRIGHTNESS
                        if (!change.pressed) {
                            if (locked) {
                                change.consume()
                                brightnessDragging = false
                            }
                            break
                        }
                        if (!locked) {
                            // A second finger means a pinch, which belongs to the page.
                            if (event.changes.size > 1) break
                            val offset = change.position - down.position
                            when (tracker.onMove(offset.x, offset.y)) {
                                BrightnessDragDecision.UNDECIDED -> continue
                                BrightnessDragDecision.PASS_THROUGH -> break
                                BrightnessDragDecision.BRIGHTNESS -> {
                                    change.consume()
                                    startBrightness = currentBrightness.takeIf { it >= 0 } ?: 0.5f
                                    anchorY = change.position.y
                                    displayBrightness = startBrightness
                                    showBrightnessIndicator = true
                                    brightnessDragging = true
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                        } else {
                            event.changes.forEach { it.consume() }
                            val newBrightness = computeBrightnessFromAnchor(
                                startBrightness = startBrightness,
                                anchorY = anchorY,
                                currentY = change.position.y,
                                heightPx = stripHeightPx,
                            )
                            if (newBrightness != displayBrightness) {
                                displayBrightness = newBrightness
                                currentOnBrightnessChange(newBrightness)
                            }
                        }
                    }
                    // Cancelled or lifted, a drag that was taken no longer holds the indicator.
                    brightnessDragging = false
                }
            }
    ) {
        // Content fills the entire screen — bars overlay on top
        content()
        overlay()

        if (swipeEnabled) {
            val view = LocalView.current
            // Keep the system's back swipe off the strip, and give the edge back when the
            // strip goes. Android honours at most 200dp of height per edge; the strip
            // itself works the full height either way.
            DisposableEffect(view) {
                onDispose {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        view.systemGestureExclusionRects = emptyList()
                    }
                }
            }
            // Only marks out the strip; it takes no touches.
            Box(
                modifier = Modifier
                    .align(
                        if (brightnessSwipeSide == BrightnessSwipeSide.LEFT) Alignment.CenterStart else Alignment.CenterEnd,
                    )
                    .fillMaxHeight()
                    .fillMaxWidth(brightnessSwipeWidth)
                    .onGloballyPositioned { coordinates ->
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            val bounds = coordinates.boundsInWindow()
                            view.systemGestureExclusionRects = listOf(
                                android.graphics.Rect(
                                    bounds.left.roundToInt(),
                                    bounds.top.roundToInt(),
                                    bounds.right.roundToInt(),
                                    bounds.bottom.roundToInt(),
                                ),
                            )
                        }
                    }
            )
        }

        // Brightness indicator, beside the strip
        if (showBrightnessIndicator) {
            val onLeft = brightnessSwipeSide == BrightnessSwipeSide.LEFT
            Box(
                modifier = Modifier
                    .align(if (onLeft) Alignment.CenterStart else Alignment.CenterEnd)
                    .padding(start = if (onLeft) 24.dp else 0.dp, end = if (onLeft) 0.dp else 24.dp)
                    .width(36.dp)
                    .height(140.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f))
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                // Background track
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f))
                )
                // Fill level
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .fillMaxHeight(displayBrightness)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.primary)
                )
                // Percentage label
                Text(
                    text = "${(displayBrightness * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = (-4).dp)
                )
            }
        }

        // Bookmark ribbon indicator hanging from top-right
        if (hasBookmarkAtCurrentPosition) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 16.dp)
                    .width(24.dp)
                    .height(40.dp)
                    .background(
                        MaterialTheme.colorScheme.primary,
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(
                            bottomStart = 4.dp,
                            bottomEnd = 4.dp
                        )
                    )
            )
        }

        // Top bar overlaid at the top
        AnimatedVisibility(
            visible = chromeVisible,
            enter = slideInVertically { -it },
            exit = slideOutVertically { -it },
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            ReaderTopBar(
                title = title,
                hasBookmark = hasBookmarkAtCurrentPosition,
                onNavigateBack = onNavigateBack,
                onToggleBookmark = onToggleBookmark,
                onOpenTableOfContents = onOpenTableOfContents,
                onOpenHighlights = onOpenHighlights,
                onOpenBookmarks = onOpenBookmarks,
                onOpenPreferences = onOpenPreferences,
                onOpenSearch = onOpenSearch,
                streaming = streaming
            )
        }

        // Bottom bar overlaid at the bottom
        AnimatedVisibility(
            visible = chromeVisible,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            ReaderBottomBar(
                currentLocator = currentLocator,
                onSeekToProgression = onSeekToProgression,
                onStartAutoScroll = onStartAutoScroll,
                onStartReadAloud = onStartReadAloud
            )
        }

        if (showProgressIndicator && !chromeVisible && currentLocator != null) {
            val progression = currentLocator.locations.totalProgression?.toFloat() ?: 0f
            Text(
                text = "${(progression * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 6.dp, bottom = 4.dp)
                    .background(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                        shape = RoundedCornerShape(4.dp),
                    )
                    .padding(horizontal = 5.dp, vertical = 1.dp),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ReaderTopBar(
    title: String,
    hasBookmark: Boolean,
    onNavigateBack: () -> Unit,
    onToggleBookmark: () -> Unit,
    onOpenTableOfContents: (() -> Unit)?,
    onOpenHighlights: (() -> Unit)?,
    onOpenBookmarks: () -> Unit,
    onOpenPreferences: () -> Unit,
    onOpenSearch: (() -> Unit)?,
    streaming: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.95f))
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onNavigateBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (streaming) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.CloudQueue,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Streaming \u2014 not saved to device",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (onOpenSearch != null) {
            IconButton(onClick = onOpenSearch) {
                Icon(Icons.Default.Search, contentDescription = stringResource(R.string.search_cd))
            }
        }
        if (onOpenTableOfContents != null) {
            IconButton(onClick = onOpenTableOfContents) {
                Icon(
                    Icons.Default.FormatListBulleted,
                    contentDescription = stringResource(R.string.table_of_contents_cd)
                )
            }
        }
        Icon(
            if (hasBookmark) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
            contentDescription = stringResource(R.string.bookmark_cd),
            modifier = Modifier
                .combinedClickable(
                    onClick = onToggleBookmark,
                    onLongClick = onOpenBookmarks
                )
                .padding(12.dp)
                .size(24.dp)
        )
        if (onOpenHighlights != null) {
            IconButton(onClick = onOpenHighlights) {
                Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.highlights_cd))
            }
        }
        IconButton(onClick = onOpenPreferences) {
            Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.reader_settings_cd))
        }
    }
}

@Composable
private fun ReaderBottomBar(
    currentLocator: Locator?,
    onSeekToProgression: (Float) -> Unit = {},
    onStartAutoScroll: (() -> Unit)? = null,
    onStartReadAloud: (() -> Unit)? = null
) {
    val progression = currentLocator?.locations?.totalProgression?.toFloat() ?: 0f
    val chapterTitle = currentLocator?.title
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.95f))
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        if (chapterTitle != null) {
            Text(
                text = chapterTitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onStartAutoScroll != null) {
                IconButton(onClick = onStartAutoScroll) {
                    Icon(Icons.Default.PlayArrow, contentDescription = stringResource(R.string.auto_scroll_start_cd))
                }
            }
            if (onStartReadAloud != null) {
                IconButton(onClick = onStartReadAloud) {
                    Icon(
                        Icons.Default.RecordVoiceOver,
                        contentDescription = stringResource(R.string.read_aloud_start_cd)
                    )
                }
            }
            Slider(
                value = if (dragging) dragValue else progression,
                onValueChange = { value ->
                    dragging = true
                    dragValue = value
                },
                onValueChangeFinished = {
                    onSeekToProgression(dragValue)
                    dragging = false
                },
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "${((if (dragging) dragValue else progression) * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
