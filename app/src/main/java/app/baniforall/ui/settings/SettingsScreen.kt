package app.baniforall.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.material3.TopAppBarDefaults
import app.baniforall.ui.components.BigTitle
import app.baniforall.ui.components.SmallTitle
import app.baniforall.ui.components.appTextGrowth
import app.baniforall.ui.components.rememberBigTitleState
import androidx.compose.ui.input.nestedscroll.nestedScroll
import app.baniforall.ui.components.TopBarInsets

/**
 * The settings menu: Appearance and About, each its own page. Reading settings
 * (size, thickness) live in the reader's Aa sheet.
 */
@Composable
fun SettingsScreen(onBack: () -> Unit, onOpenAppearance: () -> Unit, onOpenAbout: () -> Unit) {
    SettingsScaffold("Settings", onBack) {
        // One rounded group: the outer corners are round, the inner ones tight.
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            SettingsLink(
                icon = Icons.Outlined.Palette,
                title = "Appearance",
                summary = "Theme, AMOLED black",
                shape = RoundedCornerShape(16.dp, 16.dp, 4.dp, 4.dp),
                onClick = onOpenAppearance,
            )
            SettingsLink(
                icon = Icons.Outlined.Info,
                title = "About",
                summary = "Version, source code, credits",
                shape = RoundedCornerShape(4.dp, 4.dp, 16.dp, 16.dp),
                onClick = onOpenAbout,
            )
        }
    }
}

/** A row that opens a settings page. */
@Composable
private fun SettingsLink(icon: ImageVector, title: String, summary: String, shape: Shape, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = shape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            IconBadge(icon, 40.dp)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(
                    summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null, // the row is the button
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** An icon in a tinted circle, as on the settings rows and About cards. */
@Composable
internal fun IconBadge(icon: ImageVector, size: Dp) {
    Box(
        Modifier.size(size).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = null, // decorative: a title always sits beside it
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(if (size < 40.dp) 20.dp else 24.dp),
        )
    }
}

/** A small heading over a group of settings, e.g. "Theme". */
@Composable
internal fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(horizontal = 4.dp),
    )
}

/**
 * The frame every settings page shares: a top bar with Back, then a scrolling
 * column. With [bigTitle] (Settings, Appearance) the page opens with its title
 * large and centered above the content, for one-handed use (see BigTitle);
 * without it (About) the title sits in the top bar as usual.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsScaffold(
    title: String,
    onBack: () -> Unit,
    bigTitle: Boolean = true,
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
