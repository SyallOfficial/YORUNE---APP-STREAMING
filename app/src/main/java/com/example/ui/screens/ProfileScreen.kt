package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.StreamingQuality
import com.example.ui.components.Header
import com.example.ui.theme.SoreviaAccent
import com.example.ui.theme.SoreviaAccentTint
import com.example.ui.theme.SoreviaBlack
import com.example.ui.theme.SoreviaGlassBorder
import com.example.ui.theme.SoreviaGlassStrong
import com.example.ui.theme.SoreviaTextMuted
import com.example.ui.theme.SoreviaTextPrimary
import com.example.ui.theme.SoreviaTextSecondary
import com.example.ui.theme.glassClickable
import com.example.ui.theme.liquidGlass
import com.example.ui.viewmodel.SoreviaUiState

@Composable
fun ProfileScreen(
    uiState: SoreviaUiState,
    onEditProfileName: () -> Unit,
    onSelectQuality: (StreamingQuality) -> Unit,
    onToggleAutoPlayNext: (Boolean) -> Unit,
    onToggleHighContrastGlass: (Boolean) -> Unit,
    onToggleCompactLayout: (Boolean) -> Unit,
    onOpenAuthScreen: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val session = uiState.session
    val hc = uiState.highContrastGlass

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 14.dp, bottom = 164.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Header(
                title = "Profile",
                subtitle = "AKUN & PENGATURAN SOREVIA",
                showBrandMark = false
            )
        }

        // User Profile Glass Card
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .liquidGlass(cornerRadius = 22.dp, strong = true, highContrast = hc)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .liquidGlass(cornerRadius = 31.dp, strong = true, highContrast = hc),
                    contentAlignment = Alignment.Center
                ) {
                    if (!session.avatarUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = session.avatarUrl,
                            contentDescription = "Avatar profil",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(Icons.Rounded.Person, null, tint = SoreviaAccent, modifier = Modifier.size(32.dp))
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = session.fullName,
                        style = MaterialTheme.typography.titleLarge,
                        color = SoreviaTextPrimary
                    )
                    Text(
                        text = if (session.isSignedIn) session.email else "Mode Lokal • Belum masuk akun",
                        style = MaterialTheme.typography.bodySmall,
                        color = SoreviaTextSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudDone,
                            contentDescription = null,
                            tint = if (session.isSignedIn) SoreviaAccent else SoreviaTextMuted,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = when {
                                session.isSignedIn -> "Terhubung ke Supabase"
                                uiState.isSupabaseConfigured -> "Supabase Siap"
                                else -> "Mode Lokal & Offline"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (session.isSignedIn) SoreviaTextPrimary else SoreviaTextMuted
                        )
                    }
                }
                IconButton(
                    onClick = onEditProfileName,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("profile_edit_name_btn")
                ) {
                    Icon(Icons.Rounded.Edit, "Ubah nama", tint = SoreviaTextPrimary, modifier = Modifier.size(18.dp))
                }
            }
        }

        // Stats Row: Playlist Count & Favorites Count
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatGlassBox(
                    value = uiState.userPlaylists.size.toString(),
                    label = "Playlist Saya",
                    highContrast = hc,
                    modifier = Modifier.weight(1f)
                )
                StatGlassBox(
                    value = uiState.favoriteSongs.size.toString(),
                    label = "Lagu Favorit",
                    highContrast = hc,
                    modifier = Modifier.weight(1f)
                )
                StatGlassBox(
                    value = uiState.localSongs.size.toString(),
                    label = "Musik Lokal",
                    highContrast = hc,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Pengaturan Tampilan (Display Settings)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .liquidGlass(cornerRadius = 22.dp, highContrast = hc)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Palette, null, tint = SoreviaAccent, modifier = Modifier.size(20.dp))
                    Text("Pengaturan Tampilan", style = MaterialTheme.typography.titleMedium, color = SoreviaTextPrimary)
                }

                SettingsToggleRow(
                    title = "Kontras Liquid Glass Tinggi",
                    subtitle = "Perkuat garis tepi kaca & pantulan cahaya putih",
                    checked = uiState.highContrastGlass,
                    onCheckedChange = onToggleHighContrastGlass,
                    tag = "toggle_high_contrast_glass"
                )

                SettingsToggleRow(
                    title = "Daftar Lagu Ringkas",
                    subtitle = "Tampilkan lebih banyak lagu dalam satu layar",
                    checked = uiState.compactLayout,
                    onCheckedChange = onToggleCompactLayout,
                    tag = "toggle_compact_layout"
                )
            }
        }

        // Pengaturan Pemutaran Musik (Playback Settings)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .liquidGlass(cornerRadius = 22.dp, highContrast = hc)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.GraphicEq, null, tint = SoreviaAccent, modifier = Modifier.size(20.dp))
                    Text("Pengaturan Pemutaran Musik", style = MaterialTheme.typography.titleMedium, color = SoreviaTextPrimary)
                }

                StreamingQuality.entries.forEach { quality ->
                    val selected = uiState.streamingQuality == quality
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(cornerRadius = 14.dp, strong = selected, highContrast = hc)
                            .glassClickable { onSelectQuality(quality) }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("quality_option_${quality.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (selected) SoreviaAccent else SoreviaTextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(quality.label, style = MaterialTheme.typography.titleSmall, color = SoreviaTextPrimary)
                            Text(quality.description, style = MaterialTheme.typography.bodySmall, color = SoreviaTextSecondary)
                        }
                    }
                }

                SettingsToggleRow(
                    title = "Putar Lagu Berikutnya Otomatis",
                    subtitle = "Lanjutkan antrean musik secara berurutan",
                    checked = uiState.autoPlayNext,
                    onCheckedChange = onToggleAutoPlayNext,
                    tag = "autoplay_switch"
                )
            }
        }

        // Pengaturan Akun & Logout
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .liquidGlass(cornerRadius = 22.dp, highContrast = hc)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Pengaturan Akun", style = MaterialTheme.typography.titleMedium, color = SoreviaTextPrimary)
                Text(
                    text = "SOREVIA • Your Music, Your Space. • id.sorevia.music",
                    style = MaterialTheme.typography.bodySmall,
                    color = SoreviaTextSecondary
                )

                if (session.isSignedIn) {
                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, SoreviaGlassBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("profile_logout_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, null, tint = SoreviaTextPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Keluar dari Akun", color = SoreviaTextPrimary)
                    }
                } else {
                    Button(
                        onClick = onOpenAuthScreen,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SoreviaAccent,
                            contentColor = SoreviaBlack
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("profile_login_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Login, null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Masuk atau Daftar Akun Supabase")
                    }
                }
            }
        }
    }
}

@Composable
private fun StatGlassBox(
    value: String,
    label: String,
    highContrast: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .liquidGlass(cornerRadius = 18.dp, highContrast = highContrast)
            .padding(vertical = 14.dp, horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = value, style = MaterialTheme.typography.headlineMedium, color = SoreviaTextPrimary)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = SoreviaTextSecondary)
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = SoreviaTextPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = SoreviaTextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = SoreviaBlack,
                checkedTrackColor = SoreviaAccent,
                uncheckedThumbColor = SoreviaTextSecondary,
                uncheckedTrackColor = SoreviaGlassStrong
            ),
            modifier = Modifier.testTag(tag)
        )
    }
}
