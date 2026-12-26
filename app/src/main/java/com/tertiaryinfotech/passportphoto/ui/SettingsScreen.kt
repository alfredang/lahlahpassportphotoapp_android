package com.tertiaryinfotech.passportphoto.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tertiaryinfotech.passportphoto.AppModel
import com.tertiaryinfotech.passportphoto.Appearance
import com.tertiaryinfotech.passportphoto.BuildConfig
import com.tertiaryinfotech.passportphoto.PhotoSpec

private const val DEVELOPER_URL = "https://www.tertiaryinfotech.com"
private const val PRIVACY_URL = "https://www.tertiaryinfotech.com/privacy"
private const val TERMS_URL = "https://www.tertiaryinfotech.com/terms"

/** Settings: theme, photo defaults, kept photos, and about the app. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(model: AppModel) {
    val uri = LocalUriHandler.current
    val settings = model.settings
    val photos = model.library.photos.size
    val count = if (photos == 1) "1 photo" else "$photos photos"
    var confirmDelete by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Section("Appearance") {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                    Appearance.entries.forEachIndexed { i, option ->
                        SegmentedButton(
                            selected = settings.appearance == option,
                            onClick = { settings.appearance = option },
                            shape = SegmentedButtonDefaults.itemShape(index = i, count = Appearance.entries.size),
                            icon = {},
                        ) { Text(option.title) }
                    }
                }
            }

            Section(
                "Photos",
                "$count kept on this device only. They are not included in backups and are removed if you " +
                    "uninstall the app.",
            ) {
                CountryRow(settings.defaultCountry, onSelect = model::setDefaultCountry)
                HorizontalDivider(color = Brand.Hairline)
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 54.dp)
                        .toggleable(settings.keepPhotos, role = Role.Switch) { settings.keepPhotos = it },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Keep photos in the Photo tab", Modifier.weight(1f))
                    Switch(
                        checked = settings.keepPhotos, onCheckedChange = null,
                        colors = SwitchDefaults.colors(checkedTrackColor = Brand.Accent, checkedThumbColor = Color.White),
                    )
                }
                HorizontalDivider(color = Brand.Hairline)
                SettingRow(
                    "Delete All Photos",
                    color = if (photos > 0) Brand.Fail else MaterialTheme.colorScheme.outline,
                    onClick = { confirmDelete = true }.takeIf { photos > 0 },
                )
            }

            Section(
                "Privacy",
                "Your photos never leave your device. There are no accounts and no data is collected: capture, " +
                    "checks, background removal and editing all happen on this device.",
            ) {
                SettingRow("Privacy Policy", color = Brand.Accent, onClick = { uri.openUri(PRIVACY_URL) })
                HorizontalDivider(color = Brand.Hairline)
                SettingRow("Terms of Use", color = Brand.Accent, onClick = { uri.openUri(TERMS_URL) })
            }

            Section(
                "About",
                "Turn a selfie into a passport photo, cropped to the official size for your country and checked " +
                    "against its rules.",
            ) {
                SettingRow("App", "LahLah Passport Photo")
                HorizontalDivider(color = Brand.Hairline)
                SettingRow("Version", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                HorizontalDivider(color = Brand.Hairline)
                SettingRow("Developer", "Tertiary Infotech Academy Pte. Ltd.")
                HorizontalDivider(color = Brand.Hairline)
                SettingRow("tertiaryinfotech.com", color = Brand.Accent, onClick = { uri.openUri(DEVELOPER_URL) })
            }
        }
    }

    if (confirmDelete) {
        ConfirmDelete("Delete $count?", onConfirm = model::deleteAll, onDismiss = { confirmDelete = false })
    }
}

@Composable
private fun Section(title: String, footer: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = muted, modifier = Modifier.padding(start = 4.dp))
        Card(shape = Brand.CardShape, colors = CardDefaults.cardColors(containerColor = Brand.Surface)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), content = content)
        }
        footer?.let { Text(it, fontSize = 12.sp, lineHeight = 16.sp, color = muted, modifier = Modifier.padding(horizontal = 4.dp)) }
    }
}

@Composable
private fun SettingRow(
    label: String,
    value: String = "",
    color: Color = MaterialTheme.colorScheme.onSurface,
    onClick: (() -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = 54.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(label, color = color)
        Text(
            value, Modifier.weight(1f), fontSize = 15.sp, textAlign = TextAlign.End,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CountryRow(spec: PhotoSpec, onSelect: (PhotoSpec) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        SettingRow("Default country", "${spec.flag}  ${spec.country}", onClick = { expanded = true })
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            PhotoSpec.ALL.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.displayName) },
                    onClick = { expanded = false; onSelect(option) },
                )
            }
        }
    }
}
