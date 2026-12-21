package com.calculator.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.calculator.app.ui.theme.LocalCalculatorColors

/**
 * Standardized sleek, narrow top header bar used across all tool and converter screens.
 *
 * Designed to maximize vertical screen real estate (especially in landscape orientation)
 * while dynamically detecting display cutouts (camera notches / punch holes) on either
 * rotation side (left or right) and navigation bars via [WindowInsets.safeDrawing].
 */
@Composable
fun ToolTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    isLandscape: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val colors = LocalCalculatorColors.current
    val barHeight = if (isLandscape) 40.dp else 48.dp
    val iconBtnSize = if (isLandscape) 36.dp else 42.dp
    val iconSize = if (isLandscape) 20.dp else 24.dp
    val titleFontSize = if (isLandscape) 16.sp else 18.sp

    Surface(
        color = colors.background,
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars.only(WindowInsetsSides.Top))
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(barHeight)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(iconBtnSize)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(iconSize)
                    )
                }

                Spacer(modifier = Modifier.width(if (isLandscape) 4.dp else 8.dp))

                Text(
                    text = title,
                    fontSize = titleFontSize,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                actions()
            }
        }
    }
}
