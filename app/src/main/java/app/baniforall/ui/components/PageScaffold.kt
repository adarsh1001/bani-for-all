package app.baniforall.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp

/**
 * The frame most pages share (Settings and its pages, the bani lists,
 * Bookmarks, Track): a top bar with Back, then a scrolling column. With
 * [bigTitle] (Settings, Appearance) the page opens with its title large and
 * centered above the content, for one-handed use (see BigTitle); without it
 * (About) the title sits in the top bar as usual. [actions]: icon buttons at
 * the top bar's end.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PageScaffold(
    title: String,
    onBack: () -> Unit,
    bigTitle: Boolean = true,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val titleState = rememberBigTitleState()
    val scrollBehavior = if (bigTitle) TopAppBarDefaults.pinnedScrollBehavior() else null
    Scaffold(
        modifier = if (scrollBehavior != null) Modifier.nestedScroll(scrollBehavior.nestedScrollConnection) else Modifier,
        topBar = {
            TopAppBar(
                title = { if (bigTitle) SmallTitle(title, titleState) else Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = actions,
                // Taller when the app text size makes the title taller.
                expandedHeight = TopAppBarDefaults.TopAppBarExpandedHeight + appTextGrowth(MaterialTheme.typography.titleLarge),
                windowInsets = TopBarInsets,
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState()),
        ) {
            if (bigTitle) {
                BigTitle(
                    title,
                    titleState,
                    topBarBottom = innerPadding.calculateTopPadding(),
                    firstItemInset = 8.dp, // the content's top padding, below
                )
            }
            Column(
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        }
    }
}
