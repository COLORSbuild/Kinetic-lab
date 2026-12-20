package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.PinVault
import com.example.ui.theme.DangerRose
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StudioHairline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.LockMode
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun PinLockScreen(
    mode: LockMode,
    error: String?,
    shakeNonce: Int,
    onSubmitPin: (String) -> Unit,
    onCancelChange: () -> Unit
) {
    var digits by remember(mode) { mutableStateOf("") }
    val shakeX = remember { Animatable(0f) }
    val haptic = LocalHapticFeedback.current
    val isChangeMode = mode == LockMode.CHANGE_OLD || mode == LockMode.CHANGE_NEW || mode == LockMode.CHANGE_CONFIRM
    BackHandler(enabled = isChangeMode) { onCancelChange() }

    LaunchedEffect(shakeNonce) {
        if (shakeNonce > 0) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            val offsets = listOf(-26f, 26f, -18f, 18f, -10f, 10f, 0f)
            for (o in offsets) {
                shakeX.animateTo(o, animationSpec = tween(42))
            }
            digits = ""
        }
    }

    LaunchedEffect(digits) {
        if (digits.length == PinVault.PIN_LENGTH) {
            delay(110)
            onSubmitPin(digits)
            if (mode == LockMode.CREATE || mode == LockMode.CHANGE_NEW || mode == LockMode.CHANGE_OLD) {
                digits = ""
            }
        }
    }

    val title = when (mode) {
        LockMode.CREATE -> stringResource(R.string.pin_create_title)
        LockMode.CONFIRM -> stringResource(R.string.pin_confirm_title)
        LockMode.UNLOCK -> stringResource(R.string.pin_unlock_title)
        LockMode.CHANGE_OLD -> "Enter Current PIN"
        LockMode.CHANGE_NEW -> "Enter New PIN"
        LockMode.CHANGE_CONFIRM -> "Confirm New PIN"
    }
    val subtitle = when (mode) {
        LockMode.CREATE -> "Set a 4-digit private key for your studio"
        LockMode.CONFIRM -> "Re-enter your 4-digit PIN to seal vault"
        else -> stringResource(R.string.pin_subtitle_offline)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF0E2418), ObsidianVoid),
                    radius = 1200f
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 380.dp)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // App Emblem
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .border(1.5.dp, NeonGreen.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
                    .background(ObsidianVoid),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(R.drawable.kineticlab_icon),
                    contentDescription = stringResource(R.string.app_name),
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "KINETICLAB",
                style = MaterialTheme.typography.labelMedium,
                color = NeonGreen,
                letterSpacing = 3.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            Spacer(modifier = Modifier.height(26.dp))

            // Animated PIN Dots
            Row(
                modifier = Modifier.offset { IntOffset(shakeX.value.roundToInt(), 0) },
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(PinVault.PIN_LENGTH) { idx ->
                    val filled = idx < digits.length
                    val dotScale by animateFloatAsState(
                        targetValue = if (filled) 1.18f else 1f,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "dotScale"
                    )
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .scale(dotScale)
                            .clip(CircleShape)
                            .background(if (filled) NeonGreen else StudioSurface)
                            .border(
                                width = 1.5.dp,
                                color = when {
                                    error != null -> DangerRose
                                    filled -> NeonGreen
                                    else -> StudioHairline
                                },
                                shape = CircleShape
                            )
                    )
                }
            }

            Box(modifier = Modifier.height(34.dp), contentAlignment = Alignment.Center) {
                if (error != null) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = DangerRose
                    )
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Shield, contentDescription = null, tint = TextMuted, modifier = Modifier.size(14.dp))
                        Text("Zero backend • Device-only storage", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Tactile Numeric Keypad
            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("C", "0", "DEL")
            )
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                rows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        row.forEach { key ->
                            KeypadButton(
                                label = key,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    when (key) {
                                        "C" -> digits = ""
                                        "DEL" -> if (digits.isNotEmpty()) digits = digits.dropLast(1)
                                        else -> if (digits.length < PinVault.PIN_LENGTH) digits += key
                                    }
                                }
                            )
                        }
                    }
                }
            }

            if (mode == LockMode.CHANGE_OLD || mode == LockMode.CHANGE_NEW || mode == LockMode.CHANGE_CONFIRM) {
                Spacer(modifier = Modifier.height(14.dp))
                TextButton(
                    onClick = onCancelChange,
                    modifier = Modifier.testTag("pin_cancel_button")
                ) {
                    Text("Cancel", color = TextSecondary)
                }
            } else {
                Spacer(modifier = Modifier.height(18.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = NeonGreen.copy(alpha = 0.7f), modifier = Modifier.size(13.dp))
                    Text("Private Studio Vault", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                }
            }
        }
    }
}

@Composable
private fun KeypadButton(label: String, onClick: () -> Unit) {
    val isSpecial = label == "C" || label == "DEL"
    Surface(
        modifier = Modifier
            .size(72.dp)
            .clip(CircleShape)
            .border(1.dp, if (isSpecial) Color.Transparent else StudioHairline.copy(alpha = 0.9f), CircleShape)
            .clickable(onClick = onClick)
            .testTag("pin_key_$label"),
        color = if (isSpecial) Color.Transparent else StudioSurfaceElevated.copy(alpha = 0.92f),
        shape = CircleShape
    ) {
        Box(contentAlignment = Alignment.Center) {
            when (label) {
                "DEL" -> Icon(
                    imageVector = Icons.AutoMirrored.Filled.Backspace,
                    contentDescription = "Delete digit",
                    tint = TextSecondary,
                    modifier = Modifier.size(22.dp)
                )
                "C" -> Text(
                    text = "CLR",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 12.sp,
                    color = TextMuted,
                    fontWeight = FontWeight.Medium
                )
                else -> Text(
                    text = label,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 24.sp,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
