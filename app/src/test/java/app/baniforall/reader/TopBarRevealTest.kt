package app.baniforall.reader

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Velocity
import app.baniforall.ui.reader.RevealAfterPull
import app.baniforall.ui.reader.readerBarColor
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The reader's title bar hides on scroll (Material's enter-always behavior),
 * and once hidden only comes back after a real pull down: the slip of a
 * finger landing to stop a scroll mustn't make its icons peek out.
 */
@OptIn(ExperimentalMaterial3Api::class)
@RunWith(RobolectricTestRunner::class)
class TopBarRevealTest {
    @get:Rule
    val compose = createComposeRule()

    private val barHeight = 200f
    private val threshold = 60f

    private lateinit var behavior: TopAppBarScrollBehavior
    private lateinit var connection: NestedScrollConnection

    private fun setUp() {
        compose.setContent { behavior = TopAppBarDefaults.enterAlwaysScrollBehavior() }
        compose.runOnIdle {
            behavior.state.heightOffsetLimit = -barHeight
            connection = RevealAfterPull(behavior.nestedScrollConnection, behavior.state, threshold)
        }
    }

    /** One drag step, as a list that scrolls whatever is left to it does it. */
    private fun drag(y: Float) {
        val pre = connection.onPreScroll(Offset(0f, y), NestedScrollSource.UserInput)
        val left = y - pre.y
        connection.onPostScroll(Offset(0f, left), Offset.Zero, NestedScrollSource.UserInput)
    }

    private fun lift() = runBlocking {
        connection.onPreFling(Velocity.Zero)
        connection.onPostFling(Velocity.Zero, Velocity.Zero)
    }

    private val shown get() = barHeight + behavior.state.heightOffset

    @Test
    fun `scrolling up hides the bar as before`() {
        setUp()
        compose.runOnIdle {
            drag(-80f)
            assertEquals(barHeight - 80f, shown, 0.01f)
            drag(-500f)
            assertEquals(0f, shown, 0.01f)
        }
    }

    @Test
    fun `a small slip down leaves a hidden bar hidden`() {
        setUp()
        compose.runOnIdle {
            drag(-500f)
            drag(10f)
            drag(15f)
            assertEquals(0f, shown, 0.01f)
        }
    }

    @Test
    fun `a real pull down brings the bar back`() {
        setUp()
        compose.runOnIdle {
            drag(-500f)
            drag(40f)
            assertEquals(0f, shown, 0.01f)
            drag(30f) // past the threshold: this step moves the bar
            assertEquals(30f, shown, 0.01f)
            drag(50f)
            assertEquals(80f, shown, 0.01f)
        }
    }

    @Test
    fun `slips don't add up across touches or a turn back up`() {
        setUp()
        compose.runOnIdle {
            drag(-500f)
            drag(40f)
            lift()
            drag(40f)
            assertEquals(0f, shown, 0.01f)
            drag(-5f)
            drag(40f)
            assertEquals(0f, shown, 0.01f)
        }
    }

    @Test
    fun `a bar already partly shown follows the finger at once`() {
        setUp()
        compose.runOnIdle {
            drag(-150f) // 50 still shown
            drag(10f)
            assertEquals(60f, shown, 0.01f)
        }
    }

    @Test
    fun `the band over the notch keeps its color wherever the text stops`() {
        lateinit var list: LazyListState
        var band = Color.Unspecified
        var plain = Color.Unspecified
        var scrolledColor = Color.Unspecified
        compose.setContent {
            behavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
            list = rememberLazyListState()
            TopAppBarDefaults.topAppBarColors().let {
                plain = it.containerColor
                scrolledColor = it.scrolledContainerColor
            }
            band = readerBarColor(list)
            LazyColumn(Modifier.height(300.dp), state = list) {
                items(100) { Text("line $it", Modifier.height(40.dp)) }
            }
        }
        compose.runOnIdle { assertEquals(plain, band) }
        compose.runOnIdle { runBlocking { list.scrollToItem(30) } }
        compose.runOnIdle {
            assertEquals(scrolledColor, band)
            // What Material does when a finger stops a scroll mid-page.
            behavior.state.contentOffset = 0f
        }
        compose.runOnIdle { assertEquals(scrolledColor, band) }
        compose.runOnIdle { runBlocking { list.scrollToItem(0) } }
        compose.runOnIdle { assertEquals(plain, band) }
    }
}
