package com.example.drawingapp.presentation.editor

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.colorResource
import com.example.drawingapp.R

/**
 * Uses the editor's existing day/night resource palette in Compose, retaining system font scaling.
 *
 * @author Stefan Bayne
 * @since 2026-12-14
 */
@Composable
internal fun EditorTheme(content: @Composable () -> Unit) {
    val colors = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()
    MaterialTheme(colorScheme = colors.copy(
        primary = colorResource(R.color.brand), onPrimary = colorResource(R.color.on_brand),
        secondary = colorResource(R.color.accent), onSecondary = colorResource(R.color.on_accent),
        background = colorResource(R.color.canvas_surround), surface = colorResource(R.color.dock_surface),
        onBackground = colorResource(R.color.ink), onSurface = colorResource(R.color.ink),
        outline = colorResource(R.color.outline), error = colorResource(R.color.destructive),
    ), content = content)
}
