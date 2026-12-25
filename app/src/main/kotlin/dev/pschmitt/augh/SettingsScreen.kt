@file:OptIn(ExperimentalMaterial3Api::class)

package dev.pschmitt.augh

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
private fun TitledScreen(
    title: String,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    BackHandler(onBack = onBack)
    Scaffold(
        topBar = {
            TopAppBar(
                { Text(title, fontFamily = WideFont, fontWeight = FontWeight.Black) },
                navigationIcon = { SymbolButton(R.drawable.ic_left, "Back", onBack) },
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .padding(horizontal = 18.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = 640.dp).fillMaxWidth(), content = content)
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        Modifier.padding(top = 20.dp, bottom = 4.dp).semantics { heading() },
        MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
private fun RowText(title: String, subtitle: String, modifier: Modifier) {
    Column(modifier) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SwitchRow(
    icon: Int,
    title: String,
    subtitle: String,
    on: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth()
            .clip(CardShape)
            .toggleable(on, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = 64.dp)
            .padding(vertical = 10.dp),
        Arrangement.spacedBy(16.dp),
        Alignment.CenterVertically,
    ) {
        Symbol(icon)
        RowText(title, subtitle, Modifier.weight(1f))
        Switch(on, null)
    }
}

@Composable
private fun LinkRow(icon: Int, title: String, subtitle: String, end: Int, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .clip(CardShape)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 64.dp)
            .padding(vertical = 10.dp),
        Arrangement.spacedBy(16.dp),
        Alignment.CenterVertically,
    ) {
        Symbol(icon)
        RowText(title, subtitle, Modifier.weight(1f))
        Symbol(end)
    }
}

@Composable
internal fun SettingsScreen(
    settings: ShowSettings,
    onChange: ((ShowSettings) -> ShowSettings) -> Unit,
    sendErrorReports: Boolean,
    onSendErrorReports: (Boolean) -> Unit,
    onBack: () -> Unit,
    onAbout: () -> Unit,
) {
    var warning by rememberSaveable { mutableStateOf(false) }
    TitledScreen("Settings", onBack) {
        SectionTitle("While a sign is shown")
        SwitchRow(
            R.drawable.ic_display,
            "Keep screen awake",
            "The screen does not turn off",
            settings.keepScreenAwake,
        ) { on ->
            onChange { it.copy(keepScreenAwake = on) }
        }
        SwitchRow(
            R.drawable.ic_flash,
            "Max brightness",
            "As bright as the screen goes",
            settings.maxBrightness,
        ) { on ->
            onChange { it.copy(maxBrightness = on) }
        }
        SwitchRow(
            R.drawable.ic_pages,
            "Loop pages",
            "After the last page comes the first, and back again",
            settings.loopPages,
        ) { on ->
            onChange { it.copy(loopPages = on) }
        }
        SectionTitle("Danger zone")
        SwitchRow(
            R.drawable.ic_strobe,
            "High-intensity mode",
            "Unlock faster motion and strobe",
            settings.highIntensity,
        ) { on ->
            if (on) warning = true else onChange { it.copy(highIntensity = false) }
        }
        SectionTitle("Privacy")
        SwitchRow(
            R.drawable.ic_shield,
            "Send crash reports",
            "Share redacted crash details to help fix problems",
            sendErrorReports,
            onSendErrorReports,
        )
        SectionTitle("App")
        LinkRow(
            R.drawable.ic_info,
            "About",
            "Version and project links",
            R.drawable.ic_chevron,
            onAbout,
        )
    }
    if (warning) {
        AlertDialog(
            { warning = false },
            icon = { Symbol(R.drawable.ic_warning) },
            title = { Text("High-intensity mode") },
            text = {
                Text(
                    "This unlocks animation speeds up to 400% and the Strobe effect. Rapid " +
                        "flashing or high-contrast imagery can cause discomfort or trigger " +
                        "seizures, especially for people with photosensitive epilepsy. Use only " +
                        "if you understand the risk.",
                    Modifier.verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = {
                TextButton({
                    warning = false
                    onChange { it.copy(highIntensity = true) }
                }) {
                    Symbol(R.drawable.ic_check, Modifier.padding(end = 6.dp))
                    Text("Enable anyway")
                }
            },
            dismissButton = {
                TextButton({ warning = false }) {
                    Symbol(R.drawable.ic_close, Modifier.padding(end = 6.dp))
                    Text("Cancel")
                }
            },
        )
    }
}

private const val REPOSITORY = "https://github.com/pschmitt/augh"

@Composable
internal fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    fun open(url: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: ActivityNotFoundException) {
            // Nothing on this phone opens web pages
        }
    }
    TitledScreen("About", onBack) {
        Row(
            Modifier.padding(vertical = 12.dp),
            Arrangement.spacedBy(16.dp),
            Alignment.CenterVertically,
        ) {
            Image(
                painterResource(R.drawable.augh_icon),
                "AUGH! app logo",
                Modifier.size(88.dp).clip(RoundedCornerShape(24.dp)),
            )
            Column {
                Text(
                    "AUGH!",
                    fontFamily = WideFont,
                    fontWeight = FontWeight.Black,
                    fontSize = 30.sp,
                    lineHeight = 34.sp,
                )
                Text("make it bold!", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Version ${BuildConfig.VERSION_NAME} · GPL-3.0-or-later",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        LinkRow(
            R.drawable.ic_info,
            "Build ${BuildConfig.BUILD_COMMIT.take(7)}",
            "Built ${BuildConfig.BUILD_DATE}",
            R.drawable.ic_open,
        ) {
            open("$REPOSITORY/commit/${BuildConfig.BUILD_COMMIT}")
        }
        LinkRow(
            R.drawable.ic_code,
            "GitHub repository",
            "View the source code and report issues",
            R.drawable.ic_open,
        ) {
            open(REPOSITORY)
        }
        LinkRow(
            R.drawable.ic_heart,
            "Sponsor the project",
            "Support development on GitHub Sponsors",
            R.drawable.ic_open,
        ) {
            open("https://github.com/sponsors/pschmitt")
        }
        LinkRow(
            R.drawable.ic_shield,
            "Privacy policy",
            "How AUGH! handles your information",
            R.drawable.ic_open,
        ) {
            open("$REPOSITORY/blob/main/PRIVACY.md")
        }
        LinkRow(
            R.drawable.ic_letters,
            "Archivo typeface",
            "By The Archivo Project Authors, SIL Open Font License 1.1",
            R.drawable.ic_open,
        ) {
            open("$REPOSITORY/blob/main/app/src/main/assets/licenses/Archivo-OFL.txt")
        }
    }
}
