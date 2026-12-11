package app.baniforall.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.baniforall.data.db.BaniEntity
import app.baniforall.ui.components.repository
import app.baniforall.ui.theme.BaniTheme
import app.baniforall.ui.theme.GurmukhiSmallStyle

/** Connects the ViewModel to the UI. Everything visual is in [HomeContent]. */
@Composable
fun HomeScreen(onOpenBani: (String) -> Unit, onOpenSearch: () -> Unit, onOpenSettings: () -> Unit) {
    val repo = repository()
    val vm = viewModel { HomeViewModel(repo) }
    val state by vm.state.collectAsStateWithLifecycle()
    HomeContent(state, onOpenBani, onOpenSearch, onOpenSettings)
}

// Kept separate from the ViewModel so it can be previewed with fake data.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeContent(
    state: HomeState,
    onOpenBani: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    // The large title collapses into a small bar as you scroll.
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text("Bani For All") },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Outlined.Settings, contentDescription = "Settings")
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
        // The main action floats bottom-right, within thumb reach. Its default
        // color is the theme's primaryContainer, so it follows Material You.
        floatingActionButton = {
            FloatingActionButton(onClick = onOpenSearch) {
                Icon(Icons.Default.Search, contentDescription = "Search shabads")
            }
        },
    ) { innerPadding ->
        when (state) {
            HomeState.Loading -> Box(Modifier.fillMaxSize().padding(innerPadding), Alignment.Center) {
                CircularProgressIndicator()
            }
            is HomeState.Loaded -> LazyColumn(
                contentPadding = PaddingValues(
                    start = 16.dp, end = 16.dp,
                    top = innerPadding.calculateTopPadding(),
                    bottom = innerPadding.calculateBottomPadding() + 88.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (group in state.groups) {
                    if (group.banis.isEmpty()) continue
                    item(key = "header-${group.title}") {
                        Text(
                            group.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
                        )
                    }
                    items(group.banis, key = { "${group.title}-${it.id}" }) { bani ->
                        BaniCard(bani, onClick = { onOpenBani(bani.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun BaniCard(bani: BaniEntity, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(bani.nameGuru, style = GurmukhiSmallStyle)
            Text(
                bani.nameLatn,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HomePreview() {
    BaniTheme {
        HomeContent(
            state = HomeState.Loaded(
                listOf(
                    BaniGroup(
                        "Nitnem",
                        listOf(
                            BaniEntity("JAPJ", "Jap Ji Sahib", "ਜਪੁ ਜੀ ਸਾਹਿਬ", 1),
                            BaniEntity("JAAP", "Jaap Sahib", "ਜਾਪੁ ਸਾਹਿਬ", 2),
                        ),
                    ),
                )
            ),
            onOpenBani = {},
            onOpenSearch = {},
            onOpenSettings = {},
        )
    }
}
