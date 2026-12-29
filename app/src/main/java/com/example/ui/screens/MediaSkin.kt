package com.example.ui.screens

import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Dedicated high-contrast skin palette for the RunFlow Media Player Hub (KinoLAN + Online Radio).
 * Dark skin is the default for comfortable viewing next to a bright running room or during evening runs.
 */
data class MediaSkinPalette(
    val isDark: Boolean,
    val background: Color,
    val topBar: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val onAccent: Color,
    val accentContainer: Color,
    val emerald: Color,
    val amber: Color,
    val coral: Color,
    val iconMuted: Color,
    val folderBg: Color,
    val placeholderVideoBg: Color,
    val dialogContainer: Color,
) {
    companion object {
        val Dark = MediaSkinPalette(
            isDark = true,
            background = Color(0xFF0A0E17),
            topBar = Color(0xFF101624),
            surface = Color(0xFF151D2E),
            surfaceElevated = Color(0xFF1E2940),
            border = Color(0xFF2D3A56),
            textPrimary = Color(0xFFF3F6FC),
            textSecondary = Color(0xFF9EB0CE),
            accent = Color(0xFF5B9BFF),
            onAccent = Color(0xFF071124),
            accentContainer = Color(0xFF1D3560),
            emerald = Color(0xFF34D399),
            amber = Color(0xFFFBBF24),
            coral = Color(0xFFFF7A66),
            iconMuted = Color(0xFF8FA2C2),
            folderBg = Color(0xFF2A2416),
            placeholderVideoBg = Color(0xFF0E1422),
            dialogContainer = Color(0xFF151D2E),
        )

        val Light = MediaSkinPalette(
            isDark = false,
            background = Color(0xFFF4F6FB),
            topBar = Color(0xFFFFFFFF),
            surface = Color(0xFFFFFFFF),
            surfaceElevated = Color(0xFFEBF0F8),
            border = Color(0xFFD5DDEA),
            textPrimary = Color(0xFF0F172A),
            textSecondary = Color(0xFF475569),
            accent = Color(0xFF2563EB),
            onAccent = Color(0xFFFFFFFF),
            accentContainer = Color(0xFFDBEAFE),
            emerald = Color(0xFF059669),
            amber = Color(0xFFD97706),
            coral = Color(0xFFEA580C),
            iconMuted = Color(0xFF64748B),
            folderBg = Color(0xFFFFF4DC),
            placeholderVideoBg = Color(0xFF1E293B),
            dialogContainer = Color(0xFFFFFFFF),
        )

        fun of(isDark: Boolean): MediaSkinPalette = if (isDark) Dark else Light
    }
}

@Composable
fun mediaFilterChipColors(skin: MediaSkinPalette) = FilterChipDefaults.filterChipColors(
    containerColor = skin.surfaceElevated,
    labelColor = skin.textPrimary,
    iconColor = skin.iconMuted,
    selectedContainerColor = skin.accent,
    selectedLabelColor = skin.onAccent,
    selectedLeadingIconColor = skin.onAccent,
)

@Composable
fun mediaFilterChipBorder(skin: MediaSkinPalette, selected: Boolean) = FilterChipDefaults.filterChipBorder(
    enabled = true,
    selected = selected,
    borderColor = skin.border,
    selectedBorderColor = skin.accent,
)

@Composable
fun mediaTextFieldColors(skin: MediaSkinPalette) = OutlinedTextFieldDefaults.colors(
    focusedTextColor = skin.textPrimary,
    unfocusedTextColor = skin.textPrimary,
    focusedContainerColor = skin.surfaceElevated,
    unfocusedContainerColor = skin.surface,
    focusedBorderColor = skin.accent,
    unfocusedBorderColor = skin.border,
    focusedLabelColor = skin.accent,
    unfocusedLabelColor = skin.textSecondary,
    focusedPlaceholderColor = skin.textSecondary,
    unfocusedPlaceholderColor = skin.textSecondary,
    cursorColor = skin.accent,
    focusedLeadingIconColor = skin.accent,
    unfocusedLeadingIconColor = skin.iconMuted,
    focusedTrailingIconColor = skin.textPrimary,
    unfocusedTrailingIconColor = skin.iconMuted,
)

@Composable
fun mediaSliderColors(skin: MediaSkinPalette) = SliderDefaults.colors(
    thumbColor = skin.accent,
    activeTrackColor = skin.accent,
    inactiveTrackColor = skin.border,
)

@Composable
fun mediaCheckboxColors(skin: MediaSkinPalette) = CheckboxDefaults.colors(
    checkedColor = skin.accent,
    uncheckedColor = skin.textSecondary,
    checkmarkColor = skin.onAccent,
)
