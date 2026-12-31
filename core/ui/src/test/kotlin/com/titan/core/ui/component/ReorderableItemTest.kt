package com.titan.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.titan.core.ui.theme.TitanTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Picking an item up, moving it, and letting go. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp")
class ReorderableItemTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val moves = mutableListOf<Pair<Int, Int>>()
    private var commits = 0
    private var held: Any? = null
    private var reorder: ReorderState? = null

    @Test
    fun `the items are drawn in the order they are given`() {
        setList()

        composeTestRule.onNodeWithText("Bench press").assertExists()
        composeTestRule.onNodeWithText("Cable fly").assertExists()
    }

    @Test
    fun `a press that outlasts the hold picks the item up`() {
        setList()

        composeTestRule.onNodeWithText("Bench press").performTouchInput {
            down(center)
            advanceEventTime(HELD_LONG_ENOUGH)
            moveBy(Offset.Zero)
        }
        composeTestRule.waitForIdle()

        assertEquals("Bench press", held)
    }

    @Test
    fun `a press let go before the hold picks nothing up`() {
        setList()

        composeTestRule.onNodeWithText("Bench press").performTouchInput {
            down(center)
            advanceEventTime(TOO_SHORT)
            up()
        }
        composeTestRule.waitForIdle()

        assertEquals(null, held)
        assertTrue(moves.isEmpty())
    }

    @Test
    fun `a press that moves before the hold is a scroll, not a pick-up`() {
        setList()

        composeTestRule.onNodeWithText("Bench press").performTouchInput {
            down(center)
            advanceEventTime(TOO_SHORT)
            moveBy(Offset(0f, ROW_HEIGHT.value * 2))
            advanceEventTime(HELD_LONG_ENOUGH)
            up()
        }
        composeTestRule.waitForIdle()

        assertEquals(null, held)
        assertTrue(moves.isEmpty())
    }

    @Test
    fun `dragging a held item over its neighbour changes places with it`() {
        setList()

        composeTestRule.onNodeWithText("Bench press").performTouchInput {
            down(center)
            advanceEventTime(HELD_LONG_ENOUGH)
            moveBy(Offset(0f, rowStep() * 0.6f))
            moveBy(Offset(0f, rowStep() * 0.6f))
            up()
        }
        composeTestRule.waitForIdle()

        assertEquals(listOf(0 to 1), moves)
        assertEquals(1, commits)
    }

    @Test
    fun `dragging past two neighbours crosses both and saves once`() {
        setList()

        val row = rowStep()
        composeTestRule.onNodeWithText("Bench press").performTouchInput {
            down(center)
            advanceEventTime(HELD_LONG_ENOUGH)
            moveBy(Offset(0f, row * 1.2f))
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Bench press").performTouchInput {
            moveBy(Offset(0f, row))
            up()
        }
        composeTestRule.waitForIdle()

        assertEquals(listOf(0 to 1, 1 to 2), moves)
        assertEquals(1, commits)
    }

    @Test
    fun `dragging upwards crosses the other way`() {
        setList()

        composeTestRule.onNodeWithText("Cable fly").performTouchInput {
            down(center)
            advanceEventTime(HELD_LONG_ENOUGH)
            moveBy(Offset(0f, -rowStep() * 0.6f))
            moveBy(Offset(0f, -rowStep() * 0.6f))
            up()
        }
        composeTestRule.waitForIdle()

        assertEquals(listOf(2 to 1), moves)
    }

    @Test
    fun `a drag past the end of the list stops at the last slot`() {
        setList()

        composeTestRule.onNodeWithText("Bench press").performTouchInput {
            down(center)
            advanceEventTime(HELD_LONG_ENOUGH)
            moveBy(Offset(0f, rowStep() * 10))
        }
        composeTestRule.waitForIdle()

        assertEquals(listOf(0 to 2), moves)
        assertEquals(0f, reorder!!.translation, 1f)
    }

    @Test
    fun `a drag past the top of the list stops at the first slot`() {
        setList()

        composeTestRule.onNodeWithText("Cable fly").performTouchInput {
            down(center)
            advanceEventTime(HELD_LONG_ENOUGH)
            moveBy(Offset(0f, -rowStep() * 10))
        }
        composeTestRule.waitForIdle()

        assertEquals(listOf(2 to 0), moves)
        assertEquals(0f, reorder!!.translation, 1f)
    }

    @Test
    fun `letting go is the end of it`() {
        setList()

        composeTestRule.onNodeWithText("Bench press").performTouchInput {
            down(center)
            advanceEventTime(HELD_LONG_ENOUGH)
            moveBy(Offset(0f, rowStep() * 1.1f))
            up()
        }
        composeTestRule.waitForIdle()

        assertEquals(null, held)
    }

    @Test
    fun `a hold that never moves saves nothing`() {
        setList()

        composeTestRule.onNodeWithText("Bench press").performTouchInput {
            down(center)
            advanceEventTime(HELD_LONG_ENOUGH)
            up()
        }
        composeTestRule.waitForIdle()

        assertTrue(moves.isEmpty())
        assertEquals(0, commits)
    }

    @Test
    fun `a drag that wanders and comes back saves nothing`() {
        setList()

        composeTestRule.onNodeWithText("Bench press").performTouchInput {
            down(center)
            advanceEventTime(HELD_LONG_ENOUGH)
            moveBy(Offset(0f, rowStep() * 0.3f))
            moveBy(Offset(0f, -rowStep() * 0.3f))
            up()
        }
        composeTestRule.waitForIdle()

        assertTrue(moves.isEmpty())
        assertEquals(0, commits)
    }

    @Test
    fun `every item offers the moves it has somewhere to make`() {
        setList()

        assertEquals(listOf("Move down"), items()[0].moveLabels())
        assertEquals(listOf("Move up", "Move down"), items()[1].moveLabels())
        assertEquals(listOf("Move up"), items()[2].moveLabels())
    }

    @Test
    fun `a move action reports the move and saves it in one go`() {
        setList()

        move(item = 1, label = "Move up")

        assertEquals(listOf(1 to 0), moves)
        assertEquals(1, commits)
    }

    @Test
    fun `an inert list can be neither held nor moved by an action`() {
        setList(enabled = false)

        composeTestRule.onNodeWithText("Bench press").performTouchInput {
            down(center)
            advanceEventTime(HELD_LONG_ENOUGH)
            moveBy(Offset(0f, rowStep() * 1.1f))
            up()
        }
        composeTestRule.waitForIdle()

        assertEquals(null, held)
        assertTrue(moves.isEmpty())
        assertTrue(items().first().moveLabels().isEmpty())
    }

    @Test
    fun `holding an item is what tells the screen to change shape`() {
        setList()

        composeTestRule.onNodeWithText("Bench press").performTouchInput {
            down(center)
            advanceEventTime(HELD_LONG_ENOUGH)
            moveBy(Offset.Zero)
        }
        composeTestRule.waitForIdle()
        val whileHeld = held != null

        composeTestRule.onNodeWithText("Bench press").performTouchInput { up() }
        composeTestRule.waitForIdle()

        assertTrue(whileHeld)
        assertFalse(held != null)
    }

    @Test
    fun `an item held in a scrolled list moves past its neighbour, not to the top`() {
        val names = List(SCROLLED_ROWS) { "Exercise $it" }
        composeTestRule.setContent {
            TitanTheme {
                LazyReorderableList(names)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Exercise 18").performTouchInput {
            down(center)
            advanceEventTime(HELD_LONG_ENOUGH)
            moveBy(Offset(0f, ROW_HEIGHT.toPx() * 1.1f))
            up()
        }
        composeTestRule.waitForIdle()

        assertEquals(listOf(18 to 19), moves)
    }

    @Test
    fun `the first visible item of a scrolled list moves down one place and stays under the finger`() {
        dragInScrolledList(row = 0, rows = 1.1f)

        assertEquals(listOf(SCROLLED_TO to SCROLLED_TO + 1), moves)
    }

    @Test
    fun `an item dragged up to the first visible place of a scrolled list stays under the finger`() {
        dragInScrolledList(row = 1, rows = -1f)

        assertEquals(listOf(SCROLLED_TO + 1 to SCROLLED_TO), moves)
        composeTestRule.onNodeWithText("Exercise ${SCROLLED_TO + 1}").assertIsDisplayed()
    }

    @Test
    fun `an item dragged up onto a partly hidden one takes its place`() {
        dragInScrolledList(row = 1, rows = -1.1f, hidden = 0.75f)

        assertEquals(SCROLLED_TO + 1 to SCROLLED_TO, moves.first())
    }

    @Test
    fun `an item held at the bottom edge scrolls the list and goes to its end`() {
        dragInScrolledList(row = 1, rows = 40f)

        assertEquals(SCROLLED_ROWS - 1, moves.last().second)
        assertEquals(moves.map { it.second }.dropLast(1), moves.map { it.first }.drop(1))
        composeTestRule.onNodeWithText("Exercise ${SCROLLED_TO + 1}").assertIsDisplayed()
    }

    @Test
    fun `an item held at the top edge scrolls the list and goes to its start`() {
        dragInScrolledList(row = 1, rows = -10f)

        assertEquals(0, moves.last().second)
        composeTestRule.onNodeWithText("Exercise ${SCROLLED_TO + 1}").assertIsDisplayed()
    }

    @Test
    fun `a tall item held near its bottom shrinks to a row under the finger`() {
        composeTestRule.setContent {
            TitanTheme {
                CollapsingList()
            }
        }
        composeTestRule.waitForIdle()

        val list = composeTestRule.onNodeWithTag(LIST)
        val finger = with(composeTestRule.density) { (TOP_PADDING + CARD_HEIGHT * 2 - CARD_SCROLL).toPx() - 1f }
        list.performTouchInput {
            down(Offset(centerX, finger))
            advanceEventTime(HELD_LONG_ENOUGH)
            moveBy(Offset(0f, 1f))
            moveBy(Offset(0f, -1f))
        }
        composeTestRule.waitForIdle()

        val top = topOf("Exercise ${SCROLLED_TO + 1}")
        assertTrue(
            "$finger is not on the row at $top",
            finger in top..top + with(composeTestRule.density) { ROW_HEIGHT.toPx() },
        )
        list.performTouchInput { up() }
        composeTestRule.waitForIdle()

        assertTrue(moves.isEmpty())
    }

    @Test
    fun `a measured item far above the visible ones does not change where a drag lands`() {
        val state = ReorderState(DEFAULT_HOLD, { from, to -> moves += from to to }, {}, itemCount = SCROLLED_ROWS)
        state.place(key = 0, index = 0, bounds = Rect(0f, -100f, 1f, 0f))
        for (row in 0..3) {
            val index = SCROLLED_TO + row
            state.place(key = index, index = index, bounds = Rect(0f, row * 100f, 1f, (row + 1) * 100f))
        }

        state.lift(SCROLLED_TO + 1, 150f)
        state.dragTo(155f)
        assertEquals(emptyList<Pair<Int, Int>>(), moves)

        state.dragTo(255f)
        assertEquals(listOf(SCROLLED_TO + 1 to SCROLLED_TO + 2), moves)
    }

    @Test
    fun `an item let go where it was picked up saves nothing`() {
        val state = ReorderState(DEFAULT_HOLD, { from, to -> moves += from to to }, { commits++ }, itemCount = 2)
        fun place(vararg keys: String) =
            keys.forEachIndexed { index, key ->
                state.place(key = key, index = index, bounds = Rect(0f, index * 100f, 1f, (index + 1) * 100f))
            }

        place("a", "b")
        state.lift("a", 50f)
        state.dragTo(150f)
        place("b", "a")
        state.dragTo(50f)
        place("a", "b")
        state.drop()

        assertEquals(listOf(0 to 1, 1 to 0), moves)
        assertEquals(0, commits)
    }

    @Test
    fun `an item held in a scrolled list stays in sight when the rows collapse`() {
        composeTestRule.setContent {
            TitanTheme {
                CollapsingList()
            }
        }
        composeTestRule.waitForIdle()

        val list = composeTestRule.onNodeWithTag(LIST)
        list.performTouchInput {
            down(Offset(centerX, CARD_HEIGHT.toPx() * 1.5f - CARD_SCROLL.toPx()))
            advanceEventTime(HELD_LONG_ENOUGH)
            moveBy(Offset.Zero)
        }
        composeTestRule.waitForIdle()

        assertEquals("Exercise ${SCROLLED_TO + 1}", held)
        val (rowTop, rowHeight) = with(composeTestRule.density) {
            val finger = CARD_HEIGHT * 1.5f - CARD_SCROLL
            val intoCard = (finger - (TOP_PADDING + CARD_HEIGHT - CARD_SCROLL)) / CARD_HEIGHT
            (finger - ROW_HEIGHT * intoCard).toPx() to ROW_HEIGHT.toPx()
        }
        assertEquals(rowTop, topOf("Exercise ${SCROLLED_TO + 1}"), 1f)
        assertEquals(rowTop + rowHeight, topOf("Exercise ${SCROLLED_TO + 2}"), 1f)

        list.performTouchInput {
            moveBy(Offset(0f, ROW_HEIGHT.toPx() * 1.1f))
            up()
        }
        composeTestRule.waitForIdle()

        assertEquals(listOf(SCROLLED_TO + 1 to SCROLLED_TO + 2), moves)
    }

    @Test
    fun `an item moved and let go in the same frame leaves the list where it is`() {
        composeTestRule.setContent {
            TitanTheme {
                CollapsingList()
            }
        }
        composeTestRule.waitForIdle()

        val list = composeTestRule.onNodeWithTag(LIST)
        list.performTouchInput {
            down(Offset(centerX, (TOP_PADDING + CARD_HEIGHT - CARD_SCROLL).toPx() + 1f))
            advanceEventTime(HELD_LONG_ENOUGH)
            moveBy(Offset.Zero)
        }
        composeTestRule.waitForIdle()
        val firstTop = topOf("Exercise $SCROLLED_TO")

        list.performTouchInput {
            moveBy(Offset(0f, ROW_HEIGHT.toPx() * 1.1f), delayMillis = 0)
            up()
        }
        composeTestRule.waitForIdle()

        assertEquals(null, held)
        assertEquals(1, commits)
        assertEquals(firstTop, topOf("Exercise $SCROLLED_TO"), 1f)
    }

    @Test
    fun `a list that goes away during a drag lets go of the item and saves the order`() {
        var isShown by mutableStateOf(true)
        composeTestRule.setContent {
            TitanTheme {
                ReorderableList(enabled = true, isShown = isShown)
            }
        }

        composeTestRule.onNodeWithText("Bench press").performTouchInput {
            down(center)
            advanceEventTime(HELD_LONG_ENOUGH)
            moveBy(Offset(0f, rowStep() * 1.1f))
        }
        composeTestRule.waitForIdle()
        assertEquals("Bench press", held)

        isShown = false
        composeTestRule.waitForIdle()

        assertEquals(null, held)
        assertEquals(1, commits)
    }

    @Test
    fun `an item removed after the state was replaced cannot be picked up`() {
        var hold by mutableStateOf(DEFAULT_HOLD)
        var names by mutableStateOf(EXERCISES)
        lateinit var state: ReorderState
        composeTestRule.setContent {
            state = rememberReorderState(names.size, { _, _ -> }, {}, holdDuration = hold)
            Column {
                names.forEachIndexed { index, name ->
                    key(name) {
                        ReorderableItem(state, name, index) { Box(Modifier.fillMaxWidth().height(ROW_HEIGHT)) }
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        hold = DEFAULT_HOLD * 2
        composeTestRule.waitForIdle()
        val lastRow = with(composeTestRule.density) { ROW_HEIGHT.toPx() * 2.5f }
        assertEquals("Cable fly", state.keyAt(lastRow))

        names = EXERCISES.dropLast(1)
        composeTestRule.waitForIdle()

        assertEquals(null, state.keyAt(lastRow))
    }

    /** The top of the row tagged [tag], from the top of the screen. */
    private fun topOf(tag: String): Float = composeTestRule.onNodeWithTag(tag).fetchSemanticsNode().positionInRoot.y

    /** Tall cards under a header, which become short rows alone in the list while one is held. */
    @Composable
    private fun CollapsingList() {
        var items by remember { mutableStateOf(List(SCROLLED_ROWS) { "Exercise $it" }) }
        val listState = rememberLazyListState(
            initialFirstVisibleItemIndex = SCROLLED_TO + 1,
            initialFirstVisibleItemScrollOffset = with(LocalDensity.current) { CARD_SCROLL.roundToPx() },
        )
        val state = rememberReorderState(
            itemCount = items.size,
            onMove = { from, to ->
                moves += from to to
                items = items.toMutableList().apply { add(to, removeAt(from)) }
            },
            onCommit = { commits++ },
            listState = listState,
        )
        held = state.heldKey

        LazyColumn(
            state = listState,
            modifier = Modifier.testTag(LIST).reorderable(state),
            contentPadding = PaddingValues(top = TOP_PADDING),
        ) {
            if (!state.isActive) item(key = "header") { Text(text = "Header") }
            itemsIndexed(items, key = { _, name -> name }) { index, name ->
                ReorderableItem(state = state, key = name, index = index) {
                    Box(
                        modifier = Modifier
                            .testTag(name)
                            .fillMaxWidth()
                            .height(if (state.isActive) ROW_HEIGHT else CARD_HEIGHT),
                    )
                }
            }
        }
    }

    /**
     * Drags the visible [row] of a scrolled list by [rows] rows, then a little further in small moves.
     *
     * @param hidden how much of the first visible row is scrolled out of sight, as a fraction of it.
     */
    private fun dragInScrolledList(
        row: Int,
        rows: Float,
        hidden: Float = 0f,
    ) {
        val names = List(SCROLLED_ROWS) { "Exercise $it" }
        composeTestRule.setContent {
            TitanTheme {
                LazyReorderableList(names, hidden)
            }
        }
        composeTestRule.waitForIdle()

        val list = composeTestRule.onNodeWithTag(LIST)
        list.performTouchInput {
            down(Offset(centerX, ROW_HEIGHT.toPx() * (row + 0.5f - hidden)))
            advanceEventTime(HELD_LONG_ENOUGH)
            moveBy(Offset(0f, ROW_HEIGHT.toPx() * rows))
        }
        composeTestRule.waitForIdle()
        repeat(3) {
            list.performTouchInput { moveBy(Offset(0f, if (rows > 0) 1f else -1f)) }
            composeTestRule.waitForIdle()
        }
    }

    /** Rows in a lazy list scrolled to its middle, so the first ones are not measured. */
    @Composable
    private fun LazyReorderableList(
        names: List<String>,
        hidden: Float = 0f,
    ) {
        var items by remember { mutableStateOf(names) }
        val listState = rememberLazyListState(
            initialFirstVisibleItemIndex = SCROLLED_TO,
            initialFirstVisibleItemScrollOffset = with(LocalDensity.current) { (ROW_HEIGHT * hidden).roundToPx() },
        )
        val state = rememberReorderState(
            itemCount = items.size,
            onMove = { from, to ->
                moves += from to to
                items = items.toMutableList().apply { add(to, removeAt(from)) }
            },
            onCommit = { commits++ },
            listState = listState,
        )

        LazyColumn(
            state = listState,
            modifier = Modifier.testTag(LIST).reorderable(state),
        ) {
            itemsIndexed(items, key = { _, name -> name }) { index, name ->
                ReorderableItem(state = state, key = name, index = index) {
                    Box(modifier = Modifier.fillMaxWidth().height(ROW_HEIGHT)) {
                        Text(text = name, modifier = Modifier.align(Alignment.Center))
                    }
                }
            }
        }
    }

    /** Three rows of a fixed height, with the list hoisted the way a caller's is. */
    private fun setList(enabled: Boolean = true) {
        composeTestRule.setContent {
            TitanTheme {
                ReorderableList(enabled = enabled)
            }
        }
    }

    @Composable
    private fun ReorderableList(
        enabled: Boolean,
        isShown: Boolean = true,
    ) {
        var items by remember { mutableStateOf(EXERCISES) }
        val state = rememberReorderState(
            itemCount = items.size,
            onMove = { from, to ->
                moves += from to to
                items = items.toMutableList().apply { add(to, removeAt(from)) }
            },
            onCommit = { commits++ },
            enabled = enabled,
        )
        held = state.heldKey
        reorder = state
        if (!isShown) return

        Column(modifier = Modifier.reorderable(state)) {
            items.forEachIndexed { index, name ->
                key(name) {
                    ReorderableItem(state = state, key = name, index = index) { isHeld ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(ROW_HEIGHT)
                                .background(
                                    if (isHeld) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    },
                                ),
                        ) {
                            Text(text = name, modifier = Modifier.align(Alignment.Center))
                        }
                    }
                }
            }
        }
    }

    /** The reorderable items, in the order they are drawn. */
    private fun items(): List<SemanticsNodeInteraction> {
        val matcher = SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions)
        val count = composeTestRule.onAllNodes(matcher).fetchSemanticsNodes().size
        return (0 until count).map { composeTestRule.onAllNodes(matcher)[it] }
    }

    /** Performs one of an item's own move actions, the way an assistive technology would. */
    private fun move(
        item: Int,
        label: String,
    ) {
        val action = items()[item].moveActions().first { it.label == label }
        composeTestRule.runOnUiThread { action.action() }
        composeTestRule.waitForIdle()
    }

    private fun SemanticsNodeInteraction.moveActions(): List<CustomAccessibilityAction> =
        fetchSemanticsNode().config.getOrElse(SemanticsActions.CustomActions) { emptyList() }

    private fun SemanticsNodeInteraction.moveLabels(): List<String> =
        moveActions().map(CustomAccessibilityAction::label)

    /** How far apart two rows' middles are, in the pixels a touch is expressed in. */
    private fun rowStep(): Float = items().first().fetchSemanticsNode().size.height.toFloat()

    private companion object {
        val EXERCISES = listOf("Bench press", "Incline dumbbell press", "Cable fly")
        val ROW_HEIGHT = 64.dp
        val CARD_HEIGHT = 400.dp
        val CARD_SCROLL = 350.dp
        val TOP_PADDING = 24.dp
        const val LIST = "list"
        const val SCROLLED_ROWS = 40
        const val SCROLLED_TO = 14

        /** Past the hold, with room for the frame the timeout lands on. */
        const val HELD_LONG_ENOUGH = 1_400L

        /** A tap, in other words. */
        const val TOO_SHORT = 200L
    }
}
