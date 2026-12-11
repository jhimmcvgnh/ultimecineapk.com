package com.nuvio.app.features.auth

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
internal actual fun GlassRibbonsShaderSurface(
    time: Float,
    columns: Float,
    palette: GlassRibbonsPalette,
    modifier: Modifier,
) {
    GlassRibbonsFallbackCanvas(
        time = time,
        columns = columns,
        palette = palette,
        modifier = modifier,
    )
}
