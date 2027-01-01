package com.titan.core.ui.component

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.zIndex
import com.titan.core.ui.R
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * Reordering a list by picking one item up: hold it, move it, let go.
 *
 * @param key what identifies this item across a reorder.
 * @param index where it currently sits.
 * @param content the item itself, told whether it is the one being held so it can be drawn as picked up.
 */
@Composable
fun ReorderableItem(
    state: ReorderState,
    key: Any,
    index: Int,
    modifier: Modifier = Modifier,
    content: @Composable (isHeld: Boolean) -> Unit,
) {
    val isHeld = state.heldKey == key
    val haptics = LocalHapticFeedback.current

    val moveUp = stringResource(R.string.reorder_move_up)
    val moveDown = stringResource(R.string.reorder_move_down)

    var wasHeld by remember { mutableStateOf(false) }
    LaunchedEffect(isHeld) {
        when {
            isHeld -> {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                wasHeld = true
            }

            wasHeld -> {
                haptics.performHapticFeedback(HapticFeedbackType.GestureEnd)
                wasHeld = false
            }
        }
    }

    DisposableEffect(state, key) {
        onDispose { state.forget(key) }
    }

    Box(
        modifier = modifier
            .zIndex(if (isHeld) 1f else 0f)
            .onGloballyPositioned {
                state.place(key = key, index = index, bounds = Rect(it.positionInWindow(), it.size.toSize()))
            }
            .semantics {
                customActions = buildList {
                    if (!state.isEnabled) return@buildList
                    if (index > 0) add(CustomAccessibilityAction(moveUp) { state.step(index, -1) })
                    if (index < state.lastIndex) {
                        add(CustomAccessibilityAction(moveDown) { state.step(index, 1) })
                    }
                }
            },
    ) {
        Box(modifier = Modifier.graphicsLayer { translationY = if (isHeld) state.translation else 0f }) {
            content(isHeld)
        }
    }
}

/** The gesture, on the list. */
fun Modifier.reorderable(state: ReorderState): Modifier =
    this
        .onGloballyPositioned { state.container = it }
        .pointerInput(state) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (!state.isEnabled) return@awaitEachGesture
                if (!awaitHold(down, state.holdDuration)) return@awaitEachGesture

                val container = state.container ?: return@awaitEachGesture
                val pressedAt = container.localToWindow(down.position).y
                val key = state.keyAt(pressedAt) ?: return@awaitEachGesture
                state.lift(key, pressedAt)

                dragHeld(down = down, container = container, state = state)
                state.drop()
            }
        }

/**
 * Where the reorder is: which item is held, where the finger is, and where everything sits.
 *
 * @param onMove the item at `from` should now be at `to`.
 * @param onCommit the finger came up on an order that is not the one it went down on.
 * @param isEnabled false makes the list inert: nothing can be picked up, and the move actions go with it.
 * @param listState the scroll of a lazy list, which a drag held at an edge moves. While an item is held, the list must
 * hold only the reorderable items.
 */
@Stable
class ReorderState internal constructor(
    internal val holdDuration: Duration,
    private var onMove: (from: Int, to: Int) -> Unit,
    private var onCommit: () -> Unit,
    internal var isEnabled: Boolean = true,
    internal var itemCount: Int = 0,
    private val listState: LazyListState? = null,
) {

    /** The list's own coordinates. */
    internal var container: LayoutCoordinates? = null

    /** The item under the finger, or null when nobody is holding one. */
    var heldKey: Any? by mutableStateOf(null)
        private set

    /** Whether an item is being held. */
    val isActive: Boolean get() = heldKey != null

    /** Where each item sits, keyed the way the caller keys them. */
    private val placements = mutableStateMapOf<Any, Placement>()

    /** Where the finger is, in window coordinates. */
    private var pointerY by mutableFloatStateOf(0f)

    /** The gap the finger keeps from the middle of the row it is holding. */
    private var grab by mutableFloatStateOf(0f)

    /** How far below its middle the held row was pressed, as a fraction of its height. */
    private var pressedAt = 0f

    /** Whether the finger has moved since it picked the item up. */
    private var grabbed by mutableStateOf(false)

    /** The height of the held row that its place under the finger was last worked out for. */
    private var fittedHeight = 0f

    /** Where the held row's middle should be: the finger, less the gap it keeps from it, and never outside the list. */
    private val virtualY: Float get() = confine(pointerY - grab)

    /** Keeps a row's middle inside the stretch the list actually occupies. */
    private fun confine(centre: Float): Float {
        val held = placements[heldKey] ?: return centre
        val half = (held.bottom - held.top) / 2f
        val top = placements.values.minOf { it.top } + half
        val bottom = placements.values.maxOf { it.bottom } - half
        if (bottom < top) return (top + bottom) / 2f
        return centre.coerceIn(top, bottom)
    }

    /** The move that has been reported and not yet drawn. */
    private var awaiting: Int? = null

    /** Whether the finger came up and the held item waits for its last move to be drawn. */
    internal var isReleasing by mutableStateOf(false)
        private set

    /** The item of a lazy list just let go, as it was laid out while held. */
    private var released: LazyListItemInfo? = null

    /** The index the held item was picked up from. */
    private var liftedFrom: Int? = null

    /** The index the held item was last moved to. */
    private var movedTo: Int? = null

    /** The last index in the list, which is not the last one measured. */
    internal val lastIndex: Int get() = itemCount - 1

    /** How far the held item has to be drawn from its slot to sit where the finger has put it. */
    internal val translation: Float
        get() = virtualY - (placements[heldKey]?.centre ?: virtualY)

    internal fun place(
        key: Any,
        index: Int,
        bounds: Rect,
    ) {
        val placement = Placement(index = index, top = bounds.top, bottom = bounds.bottom)
        placements[key] = placement
        if (key != heldKey) return

        if (index == awaiting) awaiting = null
        if (!isReleasing) fit(placement)
    }

    /** Keeps the finger on the same part of the held row, and scrolls the row's slot under it when the row changed height. */
    private fun fit(placement: Placement) {
        if (placement.height == fittedHeight) return
        fittedHeight = placement.height
        grab = pressedAt * placement.height
        scrollTo(placement.index, top = pointerY - grab - placement.height / 2f)
    }

    internal fun lift(
        key: Any,
        pointerWindowY: Float,
    ) {
        isReleasing = false
        heldKey = key
        pointerY = pointerWindowY
        grab = pointerWindowY - (placements[key]?.centre ?: pointerWindowY)
        grabbed = false
        awaiting = null
        liftedFrom = placements[key]?.index
        movedTo = liftedFrom
        placements[key]?.let {
            pressedAt = if (it.height > 0f) grab / it.height else 0f
            fittedHeight = it.height
            scrollTo(it.index, it.top)
        }
    }

    /** Scrolls a lazy list so that the row at [index] has its top at [top], or at the first visible place. */
    private fun scrollTo(
        index: Int,
        top: Float,
    ) {
        val list = listState ?: return
        val contentTop = contentTop(list) ?: return
        list.requestScrollToItem(index, -(top - contentTop).coerceAtLeast(0f).roundToInt())
    }

    /** Where the rows of [list] start when it is scrolled to the top, in window coordinates. */
    private fun contentTop(list: LazyListState): Float? =
        container?.takeIf { it.isAttached }?.let { it.positionInWindow().y - list.layoutInfo.viewportStartOffset }

    /**
     * How hard a drag pulls a lazy list past its nearer edge, from -1 for up to 1 for down. 0 away from the edges, and
     * at the end of the list.
     *
     * @param edge how far from the edge the pull starts.
     */
    internal fun pull(edge: Float): Float {
        val list = listState?.takeIf { isActive && grabbed } ?: return 0f
        val top = contentTop(list) ?: return 0f
        val bottom = top + list.layoutInfo.viewportEndOffset - list.layoutInfo.afterContentPadding
        val up = (top + edge - pointerY) / edge
        val down = (pointerY - bottom + edge) / edge
        return when {
            up > 0f && up >= down && list.canScrollBackward -> -up.coerceAtMost(1f)
            down > 0f && down > up && list.canScrollForward -> down.coerceAtMost(1f)
            else -> 0f
        }
    }

    /** Scrolls the list a frame at a time for as long as the drag pulls it, taking the held row along. */
    internal suspend fun scrollWhilePulled(
        edge: Float,
        pixelsPerSecond: Float,
    ) {
        var last = withFrameNanos { it }
        while (pull(edge) != 0f) {
            val now = withFrameNanos { it }
            val elapsed = (now - last).coerceAtMost(LONGEST_FRAME_NANOS)
            listState?.dispatchRawDelta(pull(edge) * pixelsPerSecond * elapsed / NANOS_PER_SECOND)
            last = now
            if (grabbed) dragTo(pointerY)
        }
        withFrameNanos { }
        if (grabbed) dragTo(pointerY)
    }

    /**
     * Moves the finger, changing places with a neighbour once it has passed the middle of one.
     *
     * Proof: `lists/drag-lands-where-it-is-held`.
     */
    internal fun dragTo(pointerWindowY: Float) {
        if (isReleasing) return
        pointerY = pointerWindowY
        grabbed = true

        val held = heldKey
        val slot = if (held == null || awaiting != null) null else placements[held]
        if (slot == null) return
        val from = slot.index

        val target = virtualY
        val shift = if (target > slot.centre) {
            placements.values.count { it.index > from && it.centre <= target }
        } else {
            -placements.values.count { it.index < from && it.centre >= target }
        }
        val to = (from + shift).coerceIn(0, lastIndex.coerceAtLeast(0))

        if (to != from) {
            awaiting = to
            movedTo = to
            onMove(from, to)
            listState?.let { it.requestScrollToItem(it.firstVisibleItemIndex, it.firstVisibleItemScrollOffset) }
        }
    }

    /** Saves the order at once and lets go of the item, one frame later when the list is lazy. */
    internal fun drop() {
        val worthSaving = movedTo != liftedFrom
        if (listState == null) heldKey = null else isReleasing = true
        awaiting = null
        liftedFrom = null
        movedTo = null
        grabbed = false
        if (worthSaving) onCommit()
    }

    /** Lets go of the item of a lazy list, unless another one was picked up since the drop. */
    internal fun release() {
        if (!isReleasing) return
        val index = placements[heldKey]?.index
        released = listState?.layoutInfo?.visibleItemsInfo?.firstOrNull { it.index == index }
        isReleasing = false
        heldKey = null
    }

    /** Scrolls a lazy list back to the item just let go, when less of it than its held row is left in sight. */
    internal fun showReleased() {
        val item = released ?: return
        released = null
        val list = listState?.takeIf { !isActive } ?: return
        fun shown() = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == item.key }
        val bottom = list.layoutInfo.viewportEndOffset - list.layoutInfo.afterContentPadding
        if (shown()?.let { it.offset + item.size <= bottom } == true) return

        while (shown() == null && list.canScrollForward) {
            val viewport = list.layoutInfo.viewportEndOffset - list.layoutInfo.viewportStartOffset
            if (list.dispatchRawDelta(viewport.toFloat()) == 0f) break
        }
        shown()?.let { list.dispatchRawDelta((it.offset - item.offset).toFloat()) }
    }

    /**
     * The accessibility actions' move: one place, applied and saved in the same breath.
     *
     * @return true always.
     */
    internal fun step(
        from: Int,
        by: Int,
    ): Boolean {
        onMove(from, from + by)
        onCommit()
        return true
    }

    /** Which item covers [windowY], or null for a press that landed between two of them. */
    internal fun keyAt(windowY: Float): Any? =
        placements.entries
            .firstOrNull { (_, placement) -> windowY >= placement.top && windowY <= placement.bottom }
            ?.key

    /** Forgets an item that has left the list. */
    internal fun forget(key: Any) {
        placements.remove(key)
    }

    /** Keeps the callbacks, the count and the enablement current, without making them part of this object's identity. */
    internal fun update(
        onMove: (Int, Int) -> Unit,
        onCommit: () -> Unit,
        isEnabled: Boolean,
        itemCount: Int,
    ) {
        this.onMove = onMove
        this.onCommit = onCommit
        this.isEnabled = isEnabled
        this.itemCount = itemCount
    }

    /** Where one item is, in window coordinates, including any part scrolled out of sight. */
    private data class Placement(
        val index: Int,
        val top: Float,
        val bottom: Float,
    ) {
        val centre: Float get() = (top + bottom) / 2f
        val height: Float get() = bottom - top
    }
}

/**
 * A [ReorderState] for one list, remembered across recompositions.
 *
 * @param itemCount how many items the list holds.
 * @param enabled false makes the whole list inert.
 * @param holdDuration how long the finger has to stay still before the item lifts.
 * @param listState the state of the lazy list holding the items, or null when the list is not lazy. While an item is
 * held, the list must hold only the reorderable items.
 */
@Composable
fun rememberReorderState(
    itemCount: Int,
    onMove: (from: Int, to: Int) -> Unit,
    onCommit: () -> Unit,
    enabled: Boolean = true,
    holdDuration: Duration = DEFAULT_HOLD,
    listState: LazyListState? = null,
): ReorderState {
    val state = remember(holdDuration, listState) {
        ReorderState(holdDuration, onMove, onCommit, listState = listState)
    }
    state.update(
        onMove = onMove,
        onCommit = onCommit,
        isEnabled = enabled,
        itemCount = itemCount,
    )
    LaunchedEffect(state, state.isReleasing) {
        if (!state.isReleasing) return@LaunchedEffect
        withFrameNanos { }
        state.release()
    }
    LaunchedEffect(state, state.isActive) {
        if (state.isActive) return@LaunchedEffect
        withFrameNanos { }
        state.showReleased()
    }
    val density = LocalDensity.current
    LaunchedEffect(state, density) {
        val edge = with(density) { SCROLL_EDGE.toPx() }
        val pixelsPerSecond = with(density) { SCROLL_PER_SECOND.toPx() }
        while (true) {
            snapshotFlow { state.pull(edge) }.first { it != 0f }
            state.scrollWhilePulled(edge, pixelsPerSecond)
        }
    }
    return state
}

/** Long enough not to fire on a steadying thumb, short enough not to feel broken. */
val DEFAULT_HOLD: Duration = 700.milliseconds

/** How close to an edge of the list a drag starts to scroll it. */
private val SCROLL_EDGE = 24.dp

/** How far a drag past the edge scrolls the list in a second. */
private val SCROLL_PER_SECOND = 800.dp

private const val NANOS_PER_SECOND = 1_000_000_000f

/** The longest frame time a drag scrolls the list for. */
private const val LONGEST_FRAME_NANOS = 50_000_000L

/** Follows the held item, once the finger has moved away from [down], until it comes up. */
private suspend fun AwaitPointerEventScope.dragHeld(
    down: PointerInputChange,
    container: LayoutCoordinates,
    state: ReorderState,
) {
    var hasMoved = false
    while (true) {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        val change = event.changes.firstOrNull { it.id == down.id } ?: return
        if (!change.pressed) return
        if (change.positionChange() == Offset.Zero) continue

        hasMoved = hasMoved || (change.position - down.position).getDistance() > viewConfiguration.touchSlop
        if (hasMoved) state.dragTo(container.localToWindow(change.position).y)
        change.consume()
    }
}

/** Whether the finger stayed put long enough to be a hold. */
private suspend fun AwaitPointerEventScope.awaitHold(
    down: PointerInputChange,
    holdDuration: Duration,
): Boolean =
    try {
        withTimeout(holdDuration.inWholeMilliseconds) {
            while (true) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                if (change == null || !change.pressed) return@withTimeout false
                if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                    return@withTimeout false
                }
            }
            @Suppress("UNREACHABLE_CODE")
            false
        }
    } catch (_: PointerEventTimeoutCancellationException) {
        true
    }

/** The grab glyph: a hint that a row is one of the ones that move. */
@Composable
fun DragHandle(
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Icon(
        imageVector = Icons.Filled.DragIndicator,
        contentDescription = null,
        tint = tint,
        modifier = modifier,
    )
}
