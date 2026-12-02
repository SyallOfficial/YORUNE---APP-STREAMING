package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.RoomTabSection
import com.example.data.model.Song
import com.example.ui.components.Header
import com.example.ui.components.ListeningRoomView
import com.example.ui.theme.SoreviaAccent
import com.example.ui.theme.SoreviaBlack
import com.example.ui.theme.SoreviaGlassBorder
import com.example.ui.theme.SoreviaTextMuted
import com.example.ui.theme.SoreviaTextPrimary
import com.example.ui.theme.SoreviaTextSecondary
import com.example.ui.theme.glassClickable
import com.example.ui.theme.liquidGlass
import com.example.ui.viewmodel.SoreviaUiState

@Composable
fun ListenTogetherScreen(
    uiState: SoreviaUiState,
    onOpenAuthGate: () -> Unit,
    onOpenCreateRoom: () -> Unit,
    onOpenJoinRoom: () -> Unit,
    onSelectRoomTabSection: (RoomTabSection) -> Unit,
    onCopyRoomCode: (String) -> Unit,
    onLeaveOrCloseRoom: () -> Unit,
    onHostCloseRoom: () -> Unit,
    onExitAfterRoomEnded: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onListenerSeekBlocked: () -> Unit,
    onOpenAddSongModal: () -> Unit,
    onHostPlayTrack: (Song) -> Unit,
    onHostMoveQueueItem: (Int, Int) -> Unit,
    onHostRemoveQueueItem: (String) -> Unit,
    onHostKickMember: (String) -> Unit,
    onSendChatMessage: (String, () -> Unit) -> Unit,
    onLoadOlderChatMessages: () -> Unit,
    onRetryChatMessages: () -> Unit,
    onClearChatError: () -> Unit,
    onRetryLyrics: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hc = uiState.highContrastGlass
    val roomState = uiState.listenTogether

    if (roomState.isInRoom) {
        ListeningRoomView(
            roomState = roomState,
            playerState = uiState.playerState,
            lyricsState = uiState.lyricsState,
            currentUserId = uiState.session.userId,
            highContrast = hc,
            onSelectTabSection = onSelectRoomTabSection,
            onCopyRoomCode = onCopyRoomCode,
            onLeaveOrCloseRoom = onLeaveOrCloseRoom,
            onHostCloseRoom = onHostCloseRoom,
            onExitAfterRoomEnded = onExitAfterRoomEnded,
            onPlayPause = onPlayPause,
            onNext = onNext,
            onPrevious = onPrevious,
            onSeek = onSeek,
            onListenerSeekBlocked = onListenerSeekBlocked,
            onOpenAddSongModal = onOpenAddSongModal,
            onHostPlayTrack = onHostPlayTrack,
            onHostMoveQueueItem = onHostMoveQueueItem,
            onHostRemoveQueueItem = onHostRemoveQueueItem,
            onHostKickMember = onHostKickMember,
            onSendChatMessage = onSendChatMessage,
            onLoadOlderChatMessages = onLoadOlderChatMessages,
            onRetryChatMessages = onRetryChatMessages,
            onClearChatError = onClearChatError,
            onRetryLyrics = onRetryLyrics,
            modifier = modifier
        )
        return
    }

    // Landing Hub (Zero public room list — strictly private code access)
    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(top = 14.dp, bottom = 156.dp)
            .testTag("listen_together_screen"),
        verticalArrangement = Arrangement.Top
    ) {
        Header(
            title = "Dengar Bersama",
            subtitle = "SOREVIA SOCIAL LISTENING",
            showBrandMark = false
        )

        Spacer(modifier = Modifier.height(14.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero Monochrome Cassette Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(cornerRadius = 26.dp, strong = true, highContrast = hc)
                    .padding(22.dp)
                    .testTag("listen_together_hero_card"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CassetteEmblemVector(
                    modifier = Modifier.size(width = 112.dp, height = 68.dp)
                )

                Text(
                    text = "Satu Kaset, Satu Ruang Waktu",
                    style = MaterialTheme.typography.titleLarge,
                    color = SoreviaTextPrimary,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Buat room privat dan bagikan kode 6 karakter untuk memutar musik secara tersinkron, melihat lirik bersama, dan mengobrol live.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SoreviaTextSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(2.dp))

                Button(
                    onClick = onOpenCreateRoom,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SoreviaAccent,
                        contentColor = SoreviaBlack
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("listen_together_create_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Buat Room",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }

                OutlinedButton(
                    onClick = onOpenJoinRoom,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, SoreviaGlassBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("listen_together_join_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GroupAdd,
                        contentDescription = null,
                        tint = SoreviaTextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Gabung Room",
                        style = MaterialTheme.typography.titleSmall,
                        color = SoreviaTextPrimary
                    )
                }
            }

            // Auth Gate Hint for Local Mode Users
            if (!uiState.session.isSignedIn) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(cornerRadius = 18.dp, highContrast = hc)
                        .padding(14.dp)
                        .testTag("listen_together_auth_banner"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Akun Diperlukan",
                            style = MaterialTheme.typography.titleSmall,
                            color = SoreviaTextPrimary
                        )
                        Text(
                            text = "Masuk dengan akun SOREVIA untuk membuat atau bergabung ke room realtime.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoreviaTextSecondary
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(SoreviaAccent)
                            .glassClickable(onClick = onOpenAuthGate)
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                            .testTag("listen_together_auth_btn"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Login,
                            contentDescription = null,
                            tint = SoreviaBlack,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Masuk Akun",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = SoreviaBlack
                        )
                    }
                }
            }

            // Privacy Guarantee Notice Card (Zero Public Directory)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(cornerRadius = 18.dp, highContrast = hc)
                    .padding(14.dp)
                    .testTag("listen_together_privacy_card"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(0.8.dp, SoreviaGlassBorder, RoundedCornerShape(11.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = SoreviaAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Privat dengan Kode Akses",
                        style = MaterialTheme.typography.titleSmall,
                        color = SoreviaTextPrimary
                    )
                    Text(
                        text = "Tidak ada daftar room publik. Hanya anggota dengan kode room yang dapat melihat dan bergabung.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SoreviaTextMuted,
                        lineHeight = 17.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun CassetteEmblemVector(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawRoundRect(
            color = Color.White.copy(alpha = 0.08f),
            topLeft = Offset.Zero,
            size = Size(w, h),
            cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.45f),
            topLeft = Offset.Zero,
            size = Size(w, h),
            cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
            style = Stroke(width = 1.4.dp.toPx())
        )
        val innerW = w * 0.72f
        val innerH = h * 0.42f
        val innerLeft = (w - innerW) / 2f
        val innerTop = (h - innerH) / 2f
        drawRoundRect(
            color = Color.White.copy(alpha = 0.14f),
            topLeft = Offset(innerLeft, innerTop),
            size = Size(innerW, innerH),
            cornerRadius = CornerRadius(innerH / 2f, innerH / 2f),
            style = Stroke(width = 1.dp.toPx())
        )
        val r = innerH * 0.34f
        val cy = innerTop + innerH / 2f
        drawCircle(color = Color.White.copy(alpha = 0.85f), radius = r, center = Offset(innerLeft + innerH * 0.55f, cy), style = Stroke(width = 1.6.dp.toPx()))
        drawCircle(color = Color.White.copy(alpha = 0.85f), radius = r, center = Offset(innerLeft + innerW - innerH * 0.55f, cy), style = Stroke(width = 1.6.dp.toPx()))
        drawCircle(color = Color.White.copy(alpha = 0.90f), radius = r * 0.32f, center = Offset(innerLeft + innerH * 0.55f, cy))
        drawCircle(color = Color.White.copy(alpha = 0.90f), radius = r * 0.32f, center = Offset(innerLeft + innerW - innerH * 0.55f, cy))
    }
}
