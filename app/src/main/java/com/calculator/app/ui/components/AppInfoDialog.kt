package com.calculator.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.calculator.app.R
import com.calculator.app.ui.theme.LocalCalculatorColors

@Composable
fun AppInfoDialog(
    versionName: String = "1.5.3",
    onCheckForUpdates: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val colors = LocalCalculatorColors.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.app_icon),
                    contentDescription = "App Icon",
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
                Column {
                    Text(
                        text = "Calculator",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Version $versionName • All-in-One Suite",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.operatorKeyText
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScrollWithBoundaryHaptics(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "A modern scientific calculator with floating overlay mode, unit converters, and financial & date tools built for precision and speed.",
                    fontSize = 13.5.sp,
                    color = colors.textSecondary,
                    lineHeight = 19.sp
                )

                HorizontalDivider(
                    color = colors.textSecondary.copy(alpha = 0.15f),
                    thickness = 1.dp
                )

                // Feature Group 1: Core Calculator
                InfoSectionHeader(
                    icon = Icons.Default.Calculate,
                    title = "Standard & Scientific Calculator",
                    tint = colors.operatorKeyText
                )
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    FeatureBullet(text = "Smooth Standard (4×5) & Scientific (5×7 / 7×5) keypad morphing animation")
                    FeatureBullet(text = "Draggable DEG / RAD toggle and 2×4 Trigonometry menu (sin, cos, tan, csc, sec, cot + 2nd & hyp)")
                    FeatureBullet(text = "Powers & roots (xʸ, ˣ√y, ³√, eˣ, 2ˣ, 10ˣ), logarithms (log, ln, logₓy), |x|, n! & Ans memory")
                    FeatureBullet(text = "12-significant-digit precision rounding, auto bracket balancing & clean Error handling")
                    FeatureBullet(text = "Persistent calculation history with larger readable text & quick controls")
                }

                // Feature Group 2: Floating Calculator
                InfoSectionHeader(
                    icon = Icons.Default.PictureInPictureAlt,
                    title = "Floating Window Mode",
                    tint = Color(0xFF38BDF8)
                )
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    FeatureBullet(text = "Matches the main calculator look with full Standard & Scientific morphing keypads")
                    FeatureBullet(text = "Resizeable floating window (corner drag handle) & smooth screen-edge dragging")
                    FeatureBullet(text = "Includes all scientific & 2×4 trigonometry keys, inline history, minimize bubble & full-screen restore")
                }

                // Feature Group 3: Draggable Cursor
                InfoSectionHeader(
                    icon = Icons.Default.TouchApp,
                    title = "Interactive Cursor & Clipboard",
                    tint = Color(0xFF0EA5E9)
                )
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    FeatureBullet(text = "Native Android cursor with double-tap full expression selection & copy")
                    FeatureBullet(text = "Smart cursor snapping & single-tap backspace for operators and multi-char tokens")
                    FeatureBullet(text = "Universal Cut, Copy, and safe Clipboard Paste sanitizer")
                }

                // Feature Group 4: Number Formatting
                InfoSectionHeader(
                    icon = Icons.Default.Language,
                    title = "Flexible Number Systems",
                    tint = Color(0xFF10B981)
                )
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    FeatureBullet(text = "Indian numbering format (Lakhs & Crores, e.g. 12,34,567)")
                    FeatureBullet(text = "International numbering format (Millions, e.g. 1,234,567)")
                    FeatureBullet(text = "Synced across Calculator, Floating Window, History, and Tools")
                }

                // Feature Group 5: Converters & Tools
                InfoSectionHeader(
                    icon = Icons.Default.Widgets,
                    title = "Converters & Tools Hub",
                    tint = Color(0xFF8B5CF6)
                )
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    FeatureBullet(text = "11 Unit Converters with 72 world currencies, live exchange rates & approximate local currency auto-pick")
                    FeatureBullet(text = "Alphabetically sorted Metric & Imperial unit groups with A–Z jump scrollbar & aligned symbol columns")
                    FeatureBullet(text = "Searchable unit picker sheets (portrait bottom sheet & landscape right-pane overlay) with custom numpad")
                    FeatureBullet(text = "Tactile top/bottom scroll boundary haptics & accidental sheet-dismissal protection")
                    FeatureBullet(text = "Financial Calculators: Loan EMI, Investment (SIP), GST & Discount")
                    FeatureBullet(text = "Date & Time differences, add/subtract & Age calculator")
                    FeatureBullet(text = "BMI Calculator & Multi-Base Programmer Converter (HEX, DEC, OCT, BIN)")
                }

                // Feature Group 6: Themes & Adaptive UI
                InfoSectionHeader(
                    icon = Icons.Default.Palette,
                    title = "Themes, Animations & Updates",
                    tint = Color(0xFFF59E0B)
                )
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    FeatureBullet(text = "Light Mode, AMOLED Pitch Black Dark Mode, and System default")
                    FeatureBullet(text = "Adaptive capsule or rounded key shapes matching your phone's app icons & updated launcher icons")
                    FeatureBullet(text = "Zero-recomposition GPU animations and cutout-aware landscape split layouts")
                    FeatureBullet(text = "Automatic GitHub Releases update alerts with formatted What's New notes & one-tap APK download")
                }
            }
        },
        dismissButton = {
            if (onCheckForUpdates != null) {
                TextButton(
                    onClick = {
                        onDismiss()
                        onCheckForUpdates()
                    }
                ) {
                    Text(
                        text = "Check for Updates",
                        color = colors.textSecondary,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Close",
                    color = colors.operatorKeyText,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp
                )
            }
        },
        containerColor = colors.surface,
        shape = RoundedCornerShape(20.dp)
    )
}

@Composable
private fun InfoSectionHeader(icon: ImageVector, title: String, tint: Color) {
    val colors = LocalCalculatorColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(top = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(tint.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(15.dp)
            )
        }
        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary
        )
    }
}

@Composable
private fun FeatureBullet(text: String) {
    val colors = LocalCalculatorColors.current
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(start = 4.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Check,
            contentDescription = null,
            tint = colors.operatorKeyText,
            modifier = Modifier
                .size(15.dp)
                .padding(top = 2.dp)
        )
        Text(
            text = text,
            fontSize = 12.5.sp,
            color = colors.textSecondary,
            lineHeight = 17.sp
        )
    }
}
