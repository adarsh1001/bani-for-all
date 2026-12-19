package app.baniforall.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.test.getAlignmentLinePosition
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.baniforall.ui.components.BaniNames
import app.baniforall.ui.components.CAP_HEIGHT
import app.baniforall.ui.components.sharpGurmukhi
import app.baniforall.ui.reader.AshtpadiButton
import app.baniforall.ui.theme.GurmukhiSmallStyle
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A bani's two names: 14dp from the Gurmukhi letters to the English capitals, everywhere. */
@RunWith(RobolectricTestRunner::class)
class BaniNamesTest {
    @get:Rule
    val compose = createComposeRule()

    private fun assertGap(gurmukhi: String, english: String, englishSize: TextUnit) {
        val top = compose.onNodeWithText(gurmukhi, useUnmergedTree = true)
        val under = compose.onNodeWithText(english, useUnmergedTree = true)
        val letters = top.getUnclippedBoundsInRoot().top + top.getAlignmentLinePosition(LastBaseline)
        val capitals = under.getUnclippedBoundsInRoot().top + under.getAlignmentLinePosition(FirstBaseline) -
            (englishSize.value * CAP_HEIGHT).dp
        assertEquals(14f, (capitals - letters).value, 1f)
    }

    @Test
    fun `14dp apart in lists and titles`() {
        compose.setContent {
            MaterialTheme {
                BaniNames(
                    englishSize = 14.sp,
                    gurmukhi = { Text("ਜਪੁ ਜੀ ਸਾਹਿਬ", style = sharpGurmukhi(GurmukhiSmallStyle)) },
                    english = { Text("Japji Sahib", style = MaterialTheme.typography.bodyMedium) },
                )
            }
        }
        assertGap("ਜਪੁ ਜੀ ਸਾਹਿਬ", "Japji Sahib", 14.sp)
    }

    @Test
    fun `the same beside Sukhmani Sahib's Ashtpadi button`() {
        compose.setContent {
            MaterialTheme {
                BaniNames(
                    englishSize = 12.sp,
                    gurmukhi = { Text("ਸੁਖਮਨੀ ਸਾਹਿਬ", style = sharpGurmukhi(GurmukhiSmallStyle)) },
                    english = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Sukhmani Sahib", style = MaterialTheme.typography.labelMedium)
                            AshtpadiButton(9) {}
                        }
                    },
                )
            }
        }
        assertGap("ਸੁਖਮਨੀ ਸਾਹਿਬ", "Sukhmani Sahib", 12.sp)
    }
}
