package app.baniforall.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.baniforall.ui.components.settingsRepository
import kotlinx.coroutines.launch

/** App-wide settings. Reading settings (size, thickness) live in the reader's Aa sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val repo = settingsRepository()
    val scope = rememberCoroutineScope()
    val amoledBlack by repo.amoledBlack.collectAsStateWithLifecycle(initialValue = false)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(Modifier.padding(innerPadding)) {
            // The whole row is tappable, not just the switch: easier to hit, and
            // screen readers announce it as one switch with its label.
            ListItem(
                headlineContent = { Text("AMOLED black") },
                supportingContent = { Text("Pure black background in dark mode. Saves battery on AMOLED screens.") },
                trailingContent = { Switch(checked = amoledBlack, onCheckedChange = null) },
                modifier = Modifier.toggleable(
                    value = amoledBlack,
                    role = Role.Switch,
                    onValueChange = { scope.launch { repo.setAmoledBlack(it) } },
                ),
            )
        }
    }
}
