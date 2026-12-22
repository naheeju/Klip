package com.klip.app.feature.clipboard.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.text.format.DateFormat
import android.text.format.Formatter
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.klip.app.R
import com.klip.app.core.ui.softTick
import com.klip.app.feature.clipboard.domain.model.ClipItem
import com.klip.app.feature.clipboard.domain.model.ClipSource
import com.klip.app.feature.clipboard.domain.model.HistoryEntry
import java.util.Date
import org.koin.androidx.compose.koinViewModel
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The history list items, plus the swipe gesture the hosting list has to apply. */
class HistorySection(
    val swipeModifier: Modifier,
    val content: LazyListScope.() -> Unit,
)

/** The history section, as list items that the home screen places under the laptop card. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun historyContent(viewModel: HistoryViewModel = koinViewModel()): HistorySection {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    // Horizontal shift of the rows while the finger drags them.
    val offset = remember { Animatable(0f) }

    val swipeModifier = Modifier.pointerInput(viewModel) {
        val threshold = SWIPE_THRESHOLD.toPx()
        var dragged = 0f
        detectHorizontalDragGestures(
            onDragStart = { dragged = 0f },
            onDragCancel = { scope.launch { offset.animateTo(0f) } },
            onDragEnd = {
                // Swiping left goes to the next filter, right to the previous one.
                val step = when {
                    dragged <= -threshold -> 1
                    dragged >= threshold -> -1
                    else -> 0
                }
                val next = HistoryFilter.entries.getOrNull(viewModel.state.value.filter.ordinal + step)
                scope.launch {
                    if (step != 0 && next != null) {
                        haptics.softTick()
                        viewModel.onFilter(next)
                        // The new list slides in from the side the finger came from.
                        offset.snapTo(step * size.width * 0.3f)
                    }
                    offset.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                }
            },
        ) { change, amount ->
            change.consume()
            dragged += amount
            scope.launch { offset.snapTo(dragged * DRAG_RESISTANCE) }
        }
    }
    val shift = Modifier.graphicsLayer { translationX = offset.value }

    return HistorySection(swipeModifier) {
        item(key = "filters") {
            SingleChoiceSegmentedButtonRow(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp, bottom = 12.dp),
            ) {
                HistoryFilter.entries.forEachIndexed { index, filter ->
                    SegmentedButton(
                        selected = state.filter == filter,
                        onClick = {
                            haptics.softTick()
                            viewModel.onFilter(filter)
                        },
                        shape = SegmentedButtonDefaults.itemShape(index, HistoryFilter.entries.size),
                        icon = {
                            Icon(
                                painterResource(filter.icon()),
                                contentDescription = null,
                                modifier = Modifier.size(SegmentedButtonDefaults.IconSize),
                            )
                        },
                        label = { Text(stringResource(filter.label())) },
                    )
                }
            }
        }
        if (state.entries.isEmpty()) {
            item(key = "empty") {
                Text(
                    stringResource(R.string.history_empty),
                    modifier = shift
                        .fillMaxWidth()
                        .padding(32.dp),
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        itemsIndexed(state.entries, key = { _, entry -> entry.id }) { index, entry ->
            // Large corners close the group, small ones separate its rows.
            val top = if (index == 0) 24.dp else 6.dp
            val bottom = if (index == state.entries.lastIndex) 24.dp else 6.dp
            HistoryRow(
                entry = entry,
                top = top,
                bottom = bottom,
                onCopy = { viewModel.onCopy(entry) },
                modifier = shift.padding(bottom = 3.dp),
            )
        }
    }
}

@Composable
private fun HistoryRow(
    entry: HistoryEntry,
    top: Dp,
    bottom: Dp,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1_500.milliseconds)
            copied = false
        }
    }
    val time = DateFormat.getTimeFormat(context).format(Date(entry.copiedAtMillis))
    val source = when (entry.source) {
        ClipSource.Phone -> R.string.history_from_phone
        ClipSource.Laptop -> R.string.history_from_laptop
    }

    val haptics = LocalHapticFeedback.current
    val interactions = remember { MutableInteractionSource() }
    val pressed = rememberPressed(interactions)
    val bounce = spring<Float>(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow)
    val morph = spring<Dp>(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow)
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, bounce, label = "scale")
    val topCorner by animateDpAsState(if (pressed) PRESSED_CORNER else top, morph, label = "top")
    val bottomCorner by animateDpAsState(
        if (pressed) PRESSED_CORNER else bottom,
        morph,
        label = "bottom"
    )

    // Tapping the card only expands it; copying is left to the copy button.
    Surface(
        onClick = {
            haptics.softTick()
            expanded = !expanded
        },
        shape = RoundedCornerShape(topCorner, topCorner, bottomCorner, bottomCorner),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        interactionSource = interactions,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
    ) {
        Column(
            Modifier
                .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Leading(entry.clip)
                Column(Modifier.weight(1f)) {
                    Text(
                        when (val clip = entry.clip) {
                            // Only the start is shown, so a huge clip is not laid out in full.
                            is ClipItem.Text ->
                                if (expanded) stringResource(R.string.history_text)
                                else clip.text.take(200).trim()

                            is ClipItem.Image -> stringResource(
                                R.string.history_image,
                                Formatter.formatShortFileSize(context, clip.bytes.size.toLong()),
                            )
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        stringResource(source, time),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = {
                        haptics.softTick()
                        onCopy()
                        copied = true
                    },
                ) {
                    Icon(
                        painterResource(if (copied) R.drawable.ic_check else R.drawable.ic_copy),
                        contentDescription = stringResource(R.string.history_copy),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            if (expanded) ExpandedClip(entry.clip)
        }
    }
}

/** The whole clip: the full text, or the full picture at its own aspect ratio. */
@Composable
private fun ExpandedClip(clip: ClipItem) {
    when (clip) {
        is ClipItem.Text -> {
            Text(clip.text.take(MAX_EXPANDED_CHARS), style = MaterialTheme.typography.bodyMedium)
            if (clip.text.length > MAX_EXPANDED_CHARS) {
                Text(
                    stringResource(R.string.history_truncated),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        is ClipItem.Image -> {
            val image by produceState<Bitmap?>(null, clip) {
                value = withContext(Dispatchers.Default) { decodeFull(clip.bytes) }
            }
            image?.let {
                Image(
                    it.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(it.width.toFloat() / it.height)
                        .clip(RoundedCornerShape(16.dp)),
                )
            }
        }
    }
}

/**
 * Like collectIsPressedAsState, but a quick tap stays pressed long enough for
 * the animation to be seen.
 */
@Composable
private fun rememberPressed(interactions: InteractionSource): Boolean {
    var pressed by remember { mutableStateOf(false) }
    LaunchedEffect(interactions) {
        interactions.interactions.collect {
            when (it) {
                is PressInteraction.Press -> pressed = true
                is PressInteraction.Release -> {
                    delay(MIN_PRESS_MILLIS.milliseconds)
                    pressed = false
                }

                is PressInteraction.Cancel -> pressed = false
            }
        }
    }
    return pressed
}

private val PRESSED_CORNER = 32.dp
private const val MIN_PRESS_MILLIS = 110L

private val SWIPE_THRESHOLD = 64.dp
private const val DRAG_RESISTANCE = 0.4f

// Keeps a huge clip (up to 1 MiB) from freezing the list while it is laid out.
private const val MAX_EXPANDED_CHARS = 20_000
private const val MAX_EXPANDED_WIDTH = 1080
private const val MAX_EXPANDED_PIXELS = 4_000_000

/** A thumbnail for images, an icon for text. */
@Composable
private fun Leading(clip: ClipItem) {
    val thumbnail by produceState<Bitmap?>(null, clip) {
        if (clip is ClipItem.Image) value = withContext(Dispatchers.Default) { decode(clip.bytes) }
    }
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        val bitmap = thumbnail
        if (bitmap != null) {
            Image(
                bitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxSize()
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painterResource(if (clip is ClipItem.Image) R.drawable.ic_image else R.drawable.ic_text),
                        contentDescription = null,
                    )
                }
            }
        }
    }
}

private fun decode(bytes: ByteArray): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    var sample = 1
    while (minOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 144) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
}

/** Downsampled to about screen width, and capped so very tall images fit in memory. */
private fun decodeFull(bytes: ByteArray): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    var sample = 1
    while (
        bounds.outWidth / (sample * 2) >= MAX_EXPANDED_WIDTH ||
        (bounds.outWidth / sample).toLong() * (bounds.outHeight / sample) > MAX_EXPANDED_PIXELS
    ) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
}

private fun HistoryFilter.icon(): Int = when (this) {
    HistoryFilter.All -> R.drawable.ic_all
    HistoryFilter.Text -> R.drawable.ic_text
    HistoryFilter.Images -> R.drawable.ic_image
}

private fun HistoryFilter.label(): Int = when (this) {
    HistoryFilter.All -> R.string.history_all
    HistoryFilter.Text -> R.string.history_text
    HistoryFilter.Images -> R.string.history_images
}