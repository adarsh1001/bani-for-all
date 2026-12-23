package app.baniforall.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.baniforall.BuildConfig
import app.baniforall.R
import app.baniforall.ui.components.IconBadge
import app.baniforall.ui.components.PageScaffold
import app.baniforall.ui.components.SquircleShape
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val REPO_URL = "https://github.com/adarsh1001/bani-for-all"
private const val SHABAD_OS_URL = "https://github.com/shabados/shabados"

/**
 * The app, its source code, and credit to Shabad OS for the gurbani. Links open
 * in the browser: the app itself stays offline.
 */
@Composable
fun AboutScreen(onBack: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    // With no browser installed, openUri throws: then the tap does nothing.
    val open: (String) -> Unit = { url -> runCatching { uriHandler.openUri(url) } }

    PageScaffold("About", onBack, bigTitle = false) {
        Column(
            Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AppIcon()
            Text(
                stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(top = 6.dp),
            )
            Text(
                "Version ${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tag(Icons.Outlined.WifiOff, "100% offline")
                Tag(Icons.Outlined.VerifiedUser, "No ads, no tracking")
            }
        }
        AboutCard(
            icon = Icons.Outlined.Code,
            title = "Open source",
            body = "Bani For All is free and open source, under the MIT License. " +
                "Read the code, report a problem or suggest an idea.",
        ) {
            GitHubLink("View on GitHub", "github.com/adarsh1001/bani-for-all") { open(REPO_URL) }
        }
        AboutCard(
            icon = Icons.Outlined.Storage,
            title = "Gurbani from Shabad OS",
            body = "All gurbani in this app comes from the Shabad OS database, an open project " +
                "that carefully digitizes and maintains gurbani. Many thanks to the Shabad OS " +
                "team and contributors.",
        ) {
            Text(
                "Data version: ${dataVersion()}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            GitHubLink("Shabad OS on GitHub", "github.com/shabados/shabados") { open(SHABAD_OS_URL) }
        }
    }
}

/** The launcher icon, drawn from its two layers (an adaptive icon can't be drawn directly). */
@Composable
private fun AppIcon() {
    Box(Modifier.size(72.dp).clip(RoundedCornerShape(22.dp)), contentAlignment = Alignment.Center) {
        // The layers are 108dp canvases whose central 66dp is the visible icon,
        // so draw them at 72 * 108 / 66 ≈ 118dp and let the box crop the edges.
        Image(painterResource(R.drawable.ic_launcher_background), contentDescription = null, Modifier.requiredSize(118.dp))
        Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null, Modifier.requiredSize(118.dp))
    }
}

/** A small outlined label under the app name. Not a button. */
@Composable
private fun Tag(icon: ImageVector, text: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            // At least 28dp, taller if the app text size needs it.
            Modifier.heightIn(min = 28.dp).padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(text, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun AboutCard(
    icon: ImageVector,
    title: String,
    body: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(shape = SquircleShape(38.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconBadge(icon, 36.dp)
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            Text(
                body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            content()
        }
    }
}

/** A button with the GitHub mark that opens a repository in the browser. */
@Composable
private fun GitHubLink(label: String, address: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = SquircleShape(22.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(painterResource(R.drawable.ic_github), contentDescription = null, modifier = Modifier.size(22.dp))
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelLarge)
                Text(
                    address,
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalContentColor.current.copy(alpha = 0.8f),
                )
            }
            Icon(
                Icons.AutoMirrored.Outlined.OpenInNew,
                contentDescription = "Opens in your browser",
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/** The Shabad OS commit the bundled data is built from, e.g. "14 Nov 2026 (d0f2ef3)". */
private fun dataVersion(): String {
    val date = runCatching {
        OffsetDateTime.parse(BuildConfig.SHABAD_OS_DATE)
            .format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH))
    }.getOrDefault(BuildConfig.SHABAD_OS_DATE)
    return "$date (${BuildConfig.SHABAD_OS_COMMIT.take(7)})"
}
