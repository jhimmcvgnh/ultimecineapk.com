package com.nuvio.app.features.auth

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ShaderBrush

private const val GLASS_RIBBONS_AGSL_SHADER = """
uniform float2 uRes;
uniform float uTime;
uniform float uCols;
uniform float3 uGlow;
uniform float3 uDeep;
uniform float3 uGround;

float light(float2 p) {
    float t = uTime;
    float v = 0.0;
    for (int i = 0; i < 3; i++) {
        float fi = float(i);
        float y = 0.5
            + 0.32 * sin(p.x * (0.9 + fi * 0.35) + t * (0.21 + fi * 0.07) + fi * 2.1)
            + 0.12 * sin(p.x * 2.7 - t * 0.3 + fi);
        float dy = (p.y - y) / 0.022;
        v += exp(-(dy * dy)) * (1.0 - fi * 0.18);
    }
    for (int i = 0; i < 3; i++) {
        float fi = float(i);
        float2 c = float2(
            0.5 * uRes.x / max(uRes.y, 1.0) + 0.6 * sin(t * 0.13 + fi * 2.4),
            0.5 + 0.35 * cos(t * 0.11 + fi * 1.7)
        );
        float2 d = p - c;
        v += exp(-dot(d, d) / 0.05) * 0.35;
    }
    return v;
}

half4 main(float2 fragCoord) {
    float2 res = max(uRes, float2(1.0, 1.0));
    float2 p = float2(fragCoord.x, res.y - fragCoord.y) / res.y;
    float aspect = res.x / res.y;
    float w = aspect / max(uCols, 1.0);
    float t = uTime;

    // Ribbons sway: their centre line bends with height and time
    float bendAt = 0.18 * sin(p.y * 2.1 + t * 0.35) + 0.06 * sin(p.y * 5.3 - t * 0.5);
    float u = (p.x + bendAt) / w;
    float id = floor(u);
    float s = fract(u) - 0.5;
    float gap = smoothstep(0.47, 0.5, abs(s));
    float2 centre = float2((id + 0.5) * w - bendAt, p.y);

    // Cylindrical lens: sample a mirrored, squeezed slice slightly wider than the ribbon
    float bend = pow(abs(s) * 2.0, 1.6);
    float2 look = float2(centre.x - s * w * 1.9, p.y + 0.04 * s * s);
    float L = light(look);
    float face = light(float2(centre.x + s * w * 0.4, p.y)) * 0.25;
    float sh = (abs(s) - 0.36) / 0.05;
    float shoulder = exp(-(sh * sh));

    float3 col = uGround
        + uDeep * (0.06 + face)
        + uGlow * (L * (0.3 + 2.2 * bend) + face * 0.5)
        + float3(1.0) * shoulder * 0.05;
    float hot = max(L * bend * 2.2 - 1.0, 0.0);
    col += float3(1.0) * (hot * hot) * 0.4;
    col *= 0.86 + 0.14 * cos(3.14159 * s);
    col = mix(col, uGround * 0.5, gap);

    return half4(half3(clamp(col, 0.0, 1.0)), 1.0);
}
"""

@Composable
internal actual fun GlassRibbonsShaderSurface(
    time: Float,
    columns: Float,
    palette: GlassRibbonsPalette,
    modifier: Modifier,
) {
    val runtimeShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                RuntimeShader(GLASS_RIBBONS_AGSL_SHADER).also { shader ->
                    shader.setFloatUniform("uRes", 128f, 128f)
                    shader.setFloatUniform("uTime", 12f)
                    shader.setFloatUniform("uCols", 4f)
                    shader.setFloatUniform("uGlow", palette.glow.red, palette.glow.green, palette.glow.blue)
                    shader.setFloatUniform("uDeep", palette.deep.red, palette.deep.green, palette.deep.blue)
                    shader.setFloatUniform("uGround", palette.ground.red, palette.ground.green, palette.ground.blue)
                }
            }.getOrNull()
        } else {
            null
        }
    }

    if (runtimeShader != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Canvas(modifier = modifier.fillMaxSize()) {
            val width = size.width.coerceAtLeast(1f)
            val height = size.height.coerceAtLeast(1f)
            runtimeShader.setFloatUniform("uRes", width, height)
            runtimeShader.setFloatUniform("uTime", time)
            runtimeShader.setFloatUniform("uCols", columns)
            runtimeShader.setFloatUniform("uGlow", palette.glow.red, palette.glow.green, palette.glow.blue)
            runtimeShader.setFloatUniform("uDeep", palette.deep.red, palette.deep.green, palette.deep.blue)
            runtimeShader.setFloatUniform("uGround", palette.ground.red, palette.ground.green, palette.ground.blue)
            drawRect(brush = ShaderBrush(runtimeShader))
        }
    } else {
        GlassRibbonsFallbackCanvas(
            time = time,
            columns = columns,
            palette = palette,
            modifier = modifier,
        )
    }
}
