package com.devrayan.pengu.ui.component

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.devrayan.pengu.ui.common.LocalDarkTheme
import com.devrayan.pengu.ui.common.intState
import com.devrayan.pengu.util.PENGU_GLASS_STYLE
import com.devrayan.pengu.util.PENGU_GLASS_TRANSPARENCY

/**
 * Holds the live [GraphicsLayer] and its root-window origin for real-time backdrop refraction.
 */
class BackdropCaptureState(val layer: GraphicsLayer) {
    var originInRoot: Offset = Offset.Zero
}

/**
 * Provides the captured [BackdropCaptureState] of the underlying screen content so floating
 * Liquid Glass surfaces (like [PenguBottomBar]) can sample, blur, and refract the live backdrop.
 */
val LocalBackdropCapture = staticCompositionLocalOf<BackdropCaptureState?> { null }

/**
 * AGSL Liquid Glass lens & refraction shader (Android 13+ / API 33+), modeled after the
 * iOS 26 / InstaZen Liquid Glass pipeline:
 * - Capsule & active-pill signed-distance fields (SDF)
 * - Curved edge & convex pill optical refraction
 * - Prism chromatic dispersion (RGB channel split) along refracted bevels
 * - Directional Fresnel specular rim highlights
 */
private const val LIQUID_GLASS_AGSL = """
uniform shader content;
uniform float2 resolution;
uniform float4 lensRect;
uniform float cornerRadius;
uniform float refraction;
uniform float chroma;
uniform float isDark;
uniform float sheenStrength;

float sdRoundRect(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + float2(r);
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

float2 bodyNormal(float2 p, float2 b, float r) {
    float e = 1.25;
    float dx = sdRoundRect(p + float2(e, 0.0), b, r) - sdRoundRect(p - float2(e, 0.0), b, r);
    float dy = sdRoundRect(p + float2(0.0, e), b, r) - sdRoundRect(p - float2(0.0, e), b, r);
    float2 g = float2(dx, dy);
    float len = length(g);
    return len > 0.0001 ? g / len : float2(0.0, -1.0);
}

half4 main(float2 fragCoord) {
    float2 center = resolution * 0.5;
    float2 halfSize = max(resolution * 0.5, float2(1.0));
    float bodyR = min(cornerRadius, min(halfSize.x, halfSize.y));

    float2 relBody = fragCoord - center;
    float dBody = sdRoundRect(relBody, halfSize, bodyR);
    float2 nBody = bodyNormal(relBody, halfSize, bodyR);

    // Outer capsule bevel refraction + subtle curved glass edge bend
    float bodyRimZone = smoothstep(-bodyR * 0.72, 0.0, dBody);
    float2 bodyOffset = -nBody * (bodyRimZone * bodyRimZone) * refraction;

    // Active pill convex lens refraction (only when lensRect has positive half-size)
    float hasLens = step(0.5, lensRect.z) * step(0.5, lensRect.w);
    float2 lensCenter = lensRect.xy;
    float2 lensHalf = max(lensRect.zw, float2(1.0));
    float lensR = min(lensHalf.x, lensHalf.y);
    float2 relLens = fragCoord - lensCenter;
    float dLens = sdRoundRect(relLens, lensHalf, lensR);
    float2 nLens = bodyNormal(relLens, lensHalf, lensR);

    float inLens = (1.0 - smoothstep(-1.5, 2.5, dLens)) * hasLens;
    float lensBevel = smoothstep(-lensR * 0.92, 0.0, dLens) * inLens;
    float domeScale = clamp(refraction / 20.0, 0.0, 1.8);
    float2 lensOffset = ((-nLens * lensBevel * (refraction * 1.25)) - (relLens * (0.06 * domeScale) * inLens)) * hasLens;

    float2 totalOffset = bodyOffset + lensOffset;
    float2 sampleCoord = clamp(fragCoord + totalOffset, float2(0.0), resolution - float2(1.0));

    // Chromatic dispersion along refracted bevels
    float dispStrength = (bodyRimZone * 0.65 + lensBevel * 1.15) * chroma * (refraction > 0.5 ? 1.0 : 0.0);
    float2 dispDir = normalize(totalOffset + float2(0.0001));
    float2 rCoord = clamp(sampleCoord + dispDir * dispStrength, float2(0.0), resolution - float2(1.0));
    float2 bCoord = clamp(sampleCoord - dispDir * dispStrength, float2(0.0), resolution - float2(1.0));

    half r = content.eval(rCoord).r;
    half4 gSample = content.eval(sampleCoord);
    half b = content.eval(bCoord).b;
    half3 refracted = half3(r, gSample.g, b);

    // Subtle saturation boost for optical glass vibrancy
    half luma = dot(refracted, half3(0.299, 0.587, 0.114));
    refracted = mix(half3(luma), refracted, 1.12);

    // Directional Fresnel specular highlights (top-left light source)
    float2 lightDir = normalize(float2(-0.42, -0.90));
    float bodySpec = pow(max(dot(nBody, -lightDir), 0.0), 2.0) * smoothstep(-3.5, 0.0, dBody);
    float lensSpec = pow(max(dot(nLens, -lightDir), 0.0), 1.8) * smoothstep(-4.0, 0.0, dLens) * inLens;

    // Subtle glass sheen scaled by user transparency (0 at 100% clear glass)
    float pillSheen = inLens * (isDark > 0.5 ? 0.07 : 0.14) * sheenStrength;
    float bodySheen = (isDark > 0.5 ? 0.025 : 0.055) * sheenStrength;

    half3 finalRgb = refracted + half3(bodySheen + pillSheen + bodySpec * 0.22 + lensSpec * 0.30);
    return half4(clamp(finalRgb, 0.0, 1.0), 1.0);
}
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
fun createLiquidGlassShader(): RuntimeShader = RuntimeShader(LIQUID_GLASS_AGSL)

@RequiresApi(Build.VERSION_CODES.S)
fun buildLiquidGlassRenderEffect(
    shader: RuntimeShader?,
    widthPx: Float,
    heightPx: Float,
    lensCenterX: Float,
    lensCenterY: Float,
    lensHalfW: Float,
    lensHalfH: Float,
    blurRadiusPx: Float,
    refractionPx: Float,
    chromaPx: Float,
    isDark: Boolean,
    isLiquid: Boolean,
    sheenStrength: Float = 1f,
): RenderEffect? {
    if (widthPx <= 1f || heightPx <= 1f) return null
    val hasBlur = blurRadiusPx > 0.5f

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null && isLiquid) {
        shader.setFloatUniform("resolution", widthPx, heightPx)
        shader.setFloatUniform("lensRect", lensCenterX, lensCenterY, lensHalfW, lensHalfH)
        shader.setFloatUniform("cornerRadius", heightPx * 0.5f)
        shader.setFloatUniform("refraction", refractionPx)
        shader.setFloatUniform("chroma", chromaPx)
        shader.setFloatUniform("isDark", if (isDark) 1f else 0f)
        shader.setFloatUniform("sheenStrength", sheenStrength.coerceIn(0f, 1f))
        val shaderEffect = AndroidRenderEffect.createRuntimeShaderEffect(shader, "content")
        return if (hasBlur) {
            val blurEffect =
                AndroidRenderEffect.createBlurEffect(blurRadiusPx, blurRadiusPx, Shader.TileMode.CLAMP)
            AndroidRenderEffect.createChainEffect(shaderEffect, blurEffect).asComposeRenderEffect()
        } else {
            shaderEffect.asComposeRenderEffect()
        }
    }

    return if (hasBlur) {
        AndroidRenderEffect.createBlurEffect(blurRadiusPx, blurRadiusPx, Shader.TileMode.CLAMP)
            .asComposeRenderEffect()
    } else {
        null
    }
}

/**
 * Applies either Liquid Glass (0: translucent optical depth + diagonal specular rim + spring bounce)
 * or Frosted Glass (1: matte frosted surface + soft uniform border) based on user's Look & Feel setting.
 */
fun Modifier.liquidGlass(
    shape: Shape = CircleShape,
    tint: Color = Color.Unspecified,
    elevation: Dp = 16.dp,
    interactive: Boolean = false,
    interactionSource: InteractionSource? = null,
): Modifier = composed {
    val isDark = LocalDarkTheme.current.isDarkTheme()
    val glassStyle by PENGU_GLASS_STYLE.intState
    val glassTransparency by PENGU_GLASS_TRANSPARENCY.intState
    val isLiquid = glassStyle == 0
    val opacityScale = ((100 - glassTransparency) / 100f).coerceIn(0.0f, 1.0f)

    val isPressed =
        if (interactive && interactionSource != null) {
            interactionSource.collectIsPressedAsState().value
        } else false

    val pressScale by
        animateFloatAsState(
            targetValue = if (isPressed) (if (isLiquid) 0.97f else 0.99f) else 1f,
            animationSpec =
                spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
            label = "liquidGlassScale",
        )

    val baseBrush =
        if (isLiquid) {
            if (isDark) {
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF232634).copy(alpha = (0.85f * opacityScale).coerceIn(0.02f, 0.88f)),
                        Color(0xFF151722).copy(alpha = (0.90f * opacityScale).coerceIn(0.02f, 0.92f)),
                    )
                )
            } else {
                Brush.verticalGradient(
                    listOf(
                        Color(0xFFFFFFFF).copy(alpha = (0.92f * opacityScale).coerceIn(0.02f, 0.94f)),
                        Color(0xFFF3F6FC).copy(alpha = (0.85f * opacityScale).coerceIn(0.02f, 0.88f)),
                    )
                )
            }
        } else {
            val matteColor =
                if (isDark) Color(0xFF1A1B24).copy(alpha = (0.95f * opacityScale).coerceIn(0.04f, 0.96f))
                else Color(0xFFF8FAFC).copy(alpha = (0.96f * opacityScale).coerceIn(0.04f, 0.96f))
            Brush.verticalGradient(listOf(matteColor, matteColor))
        }

    val rimBrush =
        if (isLiquid) {
            if (isDark) {
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = if (isPressed) 0.44f else 0.32f),
                        Color.White.copy(alpha = 0.06f),
                        Color.White.copy(alpha = 0.16f),
                    )
                )
            } else {
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.96f),
                        Color.Black.copy(alpha = 0.07f),
                        Color.White.copy(alpha = 0.72f),
                    )
                )
            }
        } else {
            val softBorder =
                if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.07f)
            Brush.linearGradient(listOf(softBorder, softBorder))
        }

    this.scale(pressScale)
        .shadow(
            elevation = if (isLiquid) elevation else (elevation * 0.65f),
            shape = shape,
            spotColor = Color.Black.copy(alpha = if (isDark) 0.45f else 0.18f),
            ambientColor = Color.Black.copy(alpha = if (isDark) 0.30f else 0.10f),
        )
        .clip(shape)
        .background(baseBrush)
        .then(
            if (tint != Color.Unspecified) {
                Modifier.background(tint.copy(alpha = if (isDark) 0.16f else 0.10f))
            } else Modifier
        )
        .border(width = if (isLiquid) 1.dp else 0.8.dp, brush = rimBrush, shape = shape)
}
