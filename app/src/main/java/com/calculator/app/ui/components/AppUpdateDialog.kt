package com.calculator.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.calculator.app.data.repository.AppUpdateInfo
import com.calculator.app.ui.theme.LocalCalculatorColors

@Composable
fun AppUpdateDialog(
    updateInfo: AppUpdateInfo,
    onDownload: () -> Unit,
    onSkipVersion: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalCalculatorColors.current
    val formattedNotes = remember(updateInfo.releaseNotes, colors.textPrimary, colors.textSecondary) {
        formatReleaseNotes(
            raw = updateInfo.releaseNotes,
            headingColor = colors.textPrimary,
            bodyColor = colors.textSecondary
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = colors.surface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, colors.textSecondary.copy(alpha = 0.14f)),
            shadowElevation = 18.dp,
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .widthIn(max = 360.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Minimalist Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(colors.operatorKeyBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.SystemUpdate,
                            contentDescription = null,
                            tint = colors.operatorKeyText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Update Available",
                            fontSize = 16.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "v${updateInfo.currentVersion} → v${updateInfo.latestVersion}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.operatorKeyText
                            )
                            if (updateInfo.publishedDate.isNotEmpty()) {
                                Text(
                                    text = "• ${updateInfo.publishedDate}",
                                    fontSize = 11.5.sp,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Release Notes Container
                Surface(
                    color = colors.background.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.textSecondary.copy(alpha = 0.12f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 240.dp)
                            .verticalScrollWithBoundaryHaptics()
                            .padding(horizontal = 13.dp, vertical = 11.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "What's New",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary
                        )
                        Text(
                            text = formattedNotes,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp
                        )
                    }
                }

                // Balanced Minimalist Actions
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onDownload,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.equalsKeyBg,
                            contentColor = colors.equalsKeyText
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    ) {
                        Text(
                            text = "Download",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TextButton(
                            onClick = onSkipVersion,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.textButtonColors(
                                containerColor = colors.functionKeyBg.copy(alpha = 0.65f),
                                contentColor = colors.textSecondary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                        ) {
                            Text(
                                text = "Skip",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        TextButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.textButtonColors(
                                containerColor = colors.operatorKeyBg.copy(alpha = 0.65f),
                                contentColor = colors.operatorKeyText
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                        ) {
                            Text(
                                text = "Later",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatReleaseNotes(
    raw: String,
    headingColor: Color,
    bodyColor: Color
): AnnotatedString = buildAnnotatedString {
    val lines = raw.replace("\r\n", "\n").lines()
    lines.forEachIndexed { index, rawLine ->
        val trimmed = rawLine.trim()
        when {
            trimmed.startsWith("#") -> {
                val heading = trimmed.trimStart('#').trim()
                withStyle(SpanStyle(color = headingColor, fontWeight = FontWeight.SemiBold)) {
                    append(heading)
                }
            }
            trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                withStyle(SpanStyle(color = bodyColor)) {
                    append("• ")
                }
                appendInlineBold(trimmed.drop(2), headingColor, bodyColor)
            }
            else -> {
                appendInlineBold(rawLine, headingColor, bodyColor)
            }
        }
        if (index < lines.lastIndex) {
            append('\n')
        }
    }
}

private fun AnnotatedString.Builder.appendInlineBold(
    text: String,
    boldColor: Color,
    normalColor: Color
) {
    var cursor = 0
    while (cursor < text.length) {
        val start = text.indexOf("**", cursor)
        if (start == -1) {
            withStyle(SpanStyle(color = normalColor)) {
                append(text.substring(cursor))
            }
            break
        }
        val end = text.indexOf("**", start + 2)
        if (end == -1) {
            withStyle(SpanStyle(color = normalColor)) {
                append(text.substring(cursor))
            }
            break
        }
        if (start > cursor) {
            withStyle(SpanStyle(color = normalColor)) {
                append(text.substring(cursor, start))
            }
        }
        withStyle(SpanStyle(color = boldColor, fontWeight = FontWeight.SemiBold)) {
            append(text.substring(start + 2, end))
        }
        cursor = end + 2
    }
}
