package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.AuthUiState
import com.example.ui.components.SoreviaLogoMark
import com.example.ui.theme.LiquidGlassAmbientBackdrop
import com.example.ui.theme.SoreviaAccent
import com.example.ui.theme.SoreviaAccentTint
import com.example.ui.theme.SoreviaBlack
import com.example.ui.theme.SoreviaGlassBorder
import com.example.ui.theme.SoreviaTextPrimary
import com.example.ui.theme.SoreviaTextSecondary
import com.example.ui.theme.liquidGlass

@Composable
fun AuthScreen(
    authUiState: AuthUiState,
    isSupabaseConfigured: Boolean,
    canDismiss: Boolean,
    onDismiss: () -> Unit,
    onSignIn: (String, String) -> Unit,
    onSignUp: (String, String, String) -> Unit,
    onGoogleSignIn: () -> Unit,
    onContinueLocalMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isRegisterMode by remember { mutableStateOf(false) }
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        LiquidGlassAmbientBackdrop()

        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .align(Alignment.TopCenter)
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SoreviaLogoMark(size = 38.dp)
                    Column {
                        Text(
                            text = "SOREVIA",
                            style = MaterialTheme.typography.headlineMedium,
                            color = SoreviaTextPrimary
                        )
                        Text(
                            text = "Ruang dengar monokrom pribadi",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoreviaTextSecondary
                        )
                    }
                }
                if (canDismiss) {
                    TextButton(onClick = onDismiss) {
                        Text("Tutup", color = SoreviaTextSecondary)
                    }
                }
            }

            if (!isSupabaseConfigured) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(cornerRadius = 16.dp)
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = SoreviaAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Konfigurasi SUPABASE_URL dan SUPABASE_ANON_KEY belum diisi di panel Secrets. Anda tetap dapat memakai Mode Lokal untuk memutar berkas audio perangkat.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SoreviaTextSecondary
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(cornerRadius = 16.dp)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AuthModeTab(
                    label = "Masuk",
                    selected = !isRegisterMode,
                    onClick = { isRegisterMode = false },
                    modifier = Modifier.weight(1f).testTag("auth_tab_login")
                )
                AuthModeTab(
                    label = "Daftar",
                    selected = isRegisterMode,
                    onClick = { isRegisterMode = true },
                    modifier = Modifier.weight(1f).testTag("auth_tab_register")
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(cornerRadius = 24.dp, strong = true)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (isRegisterMode) "Buat Akun Baru" else "Masuk ke Akun",
                    style = MaterialTheme.typography.titleLarge,
                    color = SoreviaTextPrimary
                )

                if (isRegisterMode) {
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text("Nama lengkap") },
                        leadingIcon = { Icon(Icons.Rounded.Person, null, tint = SoreviaTextSecondary) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        colors = authFieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("auth_fullname_input")
                    )
                }

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email") },
                    leadingIcon = { Icon(Icons.Rounded.Email, null, tint = SoreviaTextSecondary) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next
                    ),
                    colors = authFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("auth_email_input")
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Kata sandi (min. 6 karakter)") },
                    leadingIcon = { Icon(Icons.Rounded.Lock, null, tint = SoreviaTextSecondary) },
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Tampilkan sandi",
                                tint = SoreviaTextSecondary
                            )
                        }
                    },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    colors = authFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("auth_password_input")
                )

                if (!authUiState.errorMessage.isNullOrBlank()) {
                    Text(
                        text = authUiState.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = SoreviaTextPrimary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.14f))
                            .padding(10.dp)
                    )
                }

                if (!authUiState.infoMessage.isNullOrBlank()) {
                    Text(
                        text = authUiState.infoMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = SoreviaTextPrimary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(SoreviaAccentTint)
                            .padding(10.dp)
                    )
                }

                Button(
                    onClick = {
                        if (isRegisterMode) {
                            onSignUp(fullName, email, password)
                        } else {
                            onSignIn(email, password)
                        }
                    },
                    enabled = !authUiState.isLoading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SoreviaAccent,
                        contentColor = SoreviaBlack
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("auth_submit_button")
                ) {
                    if (authUiState.isLoading) {
                        CircularProgressIndicator(
                            color = SoreviaBlack,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(22.dp)
                        )
                    } else {
                        Text(
                            text = if (isRegisterMode) "Daftar Sekarang" else "Masuk",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f), color = SoreviaGlassBorder)
                    Text("atau", style = MaterialTheme.typography.labelSmall, color = SoreviaTextSecondary)
                    HorizontalDivider(modifier = Modifier.weight(1f), color = SoreviaGlassBorder)
                }

                OutlinedButton(
                    onClick = onGoogleSignIn,
                    enabled = !authUiState.isLoading,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, SoreviaGlassBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("auth_google_button")
                ) {
                    Icon(Icons.Rounded.AccountCircle, null, tint = SoreviaTextPrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Lanjutkan dengan Google", color = SoreviaTextPrimary)
                }
            }

            OutlinedButton(
                onClick = onContinueLocalMode,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, SoreviaGlassBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("auth_local_mode_button")
            ) {
                Icon(Icons.Rounded.Headphones, null, tint = SoreviaAccent)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Lanjutkan Mode Lokal (Tanpa Akun)", color = SoreviaTextPrimary)
            }
        }
    }
}

@Composable
private fun AuthModeTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) SoreviaAccent else Color.Transparent,
            contentColor = if (selected) SoreviaBlack else SoreviaTextSecondary
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.height(42.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun authFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = SoreviaAccent,
    unfocusedBorderColor = SoreviaGlassBorder,
    focusedLabelColor = SoreviaTextPrimary,
    unfocusedLabelColor = SoreviaTextSecondary,
    focusedTextColor = SoreviaTextPrimary,
    unfocusedTextColor = SoreviaTextPrimary,
    cursorColor = SoreviaAccent,
    focusedContainerColor = Color.White.copy(alpha = 0.04f),
    unfocusedContainerColor = Color.White.copy(alpha = 0.02f)
)
