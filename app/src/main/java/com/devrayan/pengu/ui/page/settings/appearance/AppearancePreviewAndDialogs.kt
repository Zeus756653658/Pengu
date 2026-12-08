package com.devrayan.pengu.ui.page.settings.appearance

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devrayan.pengu.ui.component.buildLiquidGlassRenderEffect
import com.devrayan.pengu.ui.component.createLiquidGlassShader
import com.devrayan.pengu.ui.theme.resolveAppFontFamily
import androidx.compose.ui.unit.sp
import kotlin.math.sin

val SliderStyleLabels = listOf("Bar", "Wavy", "Slim", "Squiggly")
val AppFontLabels = listOf("System Default", "Sans Serif", "Serif", "Monospace", "Custom Font")

@Composable
fun AppearanceLivePreviewCard(
    uiStyle: Int,
    glassEnabled: Boolean,
    glassTransparency: Int,
    sliderStyle: Int,
    wavyButton: Boolean,
    recolorEnabled: Boolean,
    cropArt: Boolean,
    canvasEnabled: Boolean,
    fontIndex: Int,
    customFontPath: String = "",
    highRefreshRate: Boolean,
) {
    var previewTrackIdx by remember { mutableIntStateOf(0) }
    val trackTitles =
        listOf(
            "Gehra Hua (Live Preview)",
            "KALYANI (Remix)",
            "aao naa — Vanshh",
        )
    val fontFamily = remember(fontIndex, customFontPath) {
        com.devrayan.pengu.ui.theme.resolveAppFontFamily(fontIndex, customFontPath)
    }

    val stageBrush =
        if (recolorEnabled) {
            Brush.linearGradient(listOf(Color(0xFF3A1C3D), Color(0xFF1A1C33)))
        } else {
            Brush.linearGradient(listOf(Color(0xFF191B26), Color(0xFF101218)))
        }

    val cardRadius = if (uiStyle == 0) 22.dp else 12.dp
    val cardAlpha = if (glassEnabled) ((100 - glassTransparency) * 0.0045f).coerceIn(0.0f, 0.45f) else 0.92f
    val cardColor = if (glassEnabled) Color.White.copy(alpha = cardAlpha) else Color(0xFF1C1F29)

    Box(
        modifier =
            Modifier.fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(stageBrush)
                .padding(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "${if (uiStyle == 0) "Apple Style" else "Android Style"} • ${if (glassEnabled) "$glassTransparency% Glass" else "Solid"}",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.72f),
                )
                Text(
                    text = "${SliderStyleLabels.getOrElse(sliderStyle) { "Wavy" }} • ${if (highRefreshRate) "120Hz" else "60Hz"}",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.72f),
                )
            }

            Surface(
                shape = RoundedCornerShape(cardRadius),
                color = cardColor,
                border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.22f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier =
                                Modifier.width(if (cropArt) 46.dp else 62.dp)
                                    .height(46.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        Brush.linearGradient(
                                            if (canvasEnabled) {
                                                listOf(Color(0xFFF43F5E), Color(0xFFEC4899), Color(0xFF7B72FF))
                                            } else {
                                                listOf(Color(0xFF6366F1), Color(0xFF7B72FF))
                                            }
                                        )
                                    ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color.White)
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = trackTitles[previewTrackIdx],
                                fontFamily = fontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = AppFontLabels.getOrElse(fontIndex) { "System Default" },
                                fontFamily = fontFamily,
                                fontSize = 11.5.sp,
                                color = Color.White.copy(alpha = 0.72f),
                            )
                        }

                        Box(
                            modifier =
                                Modifier.size(38.dp)
                                    .clip(if (wavyButton) RoundedCornerShape(12.dp) else CircleShape)
                                    .background(Color(0xFFC5CDFA))
                                    .clickable { previewTrackIdx = (previewTrackIdx + 1) % trackTitles.size },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Preview",
                                tint = Color(0xFF161B33),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    SliderStylePreviewGraphic(
                        style = sliderStyle,
                        accent = Color(0xFFC5CDFA),
                        modifier = Modifier.fillMaxWidth().height(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun SliderStylePreviewGraphic(
    style: Int,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val midY = size.height / 2f
        val activeX = size.width * 0.54f
        val trackInactive = Color(0xFF464B5E)

        when (style) {
            0 -> { // Bar
                drawLine(accent, Offset(4f, midY), Offset(activeX - 10f, midY), strokeWidth = 10f, cap = StrokeCap.Round)
                drawLine(accent, Offset(activeX, 2f), Offset(activeX, size.height - 2f), strokeWidth = 5f, cap = StrokeCap.Round)
                drawLine(trackInactive, Offset(activeX + 10f, midY), Offset(size.width - 4f, midY), strokeWidth = 10f, cap = StrokeCap.Round)
            }
            1 -> { // Wavy
                val path = Path().apply {
                    moveTo(4f, midY)
                    val steps = 28
                    for (i in 0..steps) {
                        val t = i / steps.toFloat()
                        val x = 4f + (activeX - 10f) * t
                        val y = midY + sin(t * 2.5f * Math.PI.toFloat()) * (size.height * 0.25f)
                        lineTo(x, y)
                    }
                }
                drawPath(path, accent, style = Stroke(width = 4.5f, cap = StrokeCap.Round))
                drawCircle(accent, radius = 7f, center = Offset(activeX, midY))
                drawLine(trackInactive, Offset(activeX + 10f, midY), Offset(size.width - 4f, midY), strokeWidth = 4.5f, cap = StrokeCap.Round)
            }
            2 -> { // Slim
                drawLine(accent, Offset(4f, midY), Offset(activeX, midY), strokeWidth = 6f, cap = StrokeCap.Round)
                drawLine(trackInactive, Offset(activeX, midY), Offset(size.width - 4f, midY), strokeWidth = 6f, cap = StrokeCap.Round)
            }
            else -> { // Squiggly
                val path = Path().apply {
                    moveTo(4f, midY)
                    val steps = 40
                    for (i in 0..steps) {
                        val t = i / steps.toFloat()
                        val x = 4f + (activeX - 8f) * t
                        val y = midY + sin(t * 5.5f * Math.PI.toFloat()) * (size.height * 0.26f)
                        lineTo(x, y)
                    }
                }
                drawPath(path, accent, style = Stroke(width = 4f, cap = StrokeCap.Round))
                drawLine(accent, Offset(activeX, 4f), Offset(activeX, size.height - 4f), strokeWidth = 4.5f, cap = StrokeCap.Round)
                drawLine(trackInactive, Offset(activeX + 8f, midY), Offset(size.width - 4f, midY), strokeWidth = 4f, cap = StrokeCap.Round)
            }
        }
    }
}

@Composable
fun AppFontPickerDialog(
    selectedIndex: Int,
    customFontPath: String,
    customFontName: String,
    hasCustomFont: Boolean,
    onSelect: (Int) -> Unit,
    onUploadCustomFont: () -> Unit,
    onDismiss: () -> Unit,
) {
    val maxBuiltIn = AppFontLabels.size - 1
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("App Font", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Text(
                    "Select a built-in font or upload your own (.ttf / .otf)",
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppFontLabels.forEachIndexed { idx, label ->
                    if (idx == maxBuiltIn && !hasCustomFont) return@forEachIndexed
                    val isSelected = selectedIndex == idx
                    val previewFamily =
                        remember(idx, customFontPath) {
                            resolveAppFontFamily(idx, customFontPath)
                        }
                    val displayLabel =
                        if (idx == maxBuiltIn) {
                            "Custom: ${customFontName.ifBlank { "Uploaded Font" }}"
                        } else {
                            label
                        }
                    Surface(
                        onClick = {
                            onSelect(idx)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(14.dp),
                        color =
                            if (isSelected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        border =
                            if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                            else null,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = displayLabel,
                                    fontFamily = previewFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp,
                                    color =
                                        if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "AaBbCc 123 — The quick brown fox",
                                    fontFamily = previewFamily,
                                    fontSize = 12.sp,
                                    color =
                                        if (isSelected)
                                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (isSelected) {
                                Spacer(Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                FilledTonalButton(
                    onClick = onUploadCustomFont,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.UploadFile,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (hasCustomFont) "Replace Custom Font (.ttf / .otf)"
                        else "Upload Custom Font (.ttf / .otf)",
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
    )
}

@Composable
fun LiquidGlassCustomizeDialog(
    glassStyle: Int,
    glassTransparency: Int,
    glassBlur: Int,
    glassRefraction: Int,
    onGlassStyleChange: (Int) -> Unit,
    onTransparencyChange: (Int) -> Unit,
    onBlurChange: (Int) -> Unit,
    onRefractionChange: (Int) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    val density = LocalDensity.current
    val isLiquid = glassStyle == 0
    val opacityScale = ((100 - glassTransparency) / 100f).coerceIn(0f, 1f)
    val liquidShader =
        remember(isLiquid) {
            if (isLiquid && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                createLiquidGlassShader()
            } else null
        }
    val backdropLayer = rememberGraphicsLayer()
    var pillSize by remember { mutableStateOf(IntSize.Zero) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Customize Liquid Glass", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Text(
                    "Real-time preview of transparency, blur & optical bend",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Real-time interactive glass preview stage
                Box(
                    modifier =
                        Modifier.fillMaxWidth()
                            .height(110.dp)
                            .clip(RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    // Underlying rich textured content so see-through + bend are unmistakably visible
                    Box(
                        modifier =
                            Modifier.fillMaxSize().drawWithContent {
                                backdropLayer.record { this@drawWithContent.drawContent() }
                                drawLayer(backdropLayer)
                            }
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawRect(
                                brush =
                                    Brush.linearGradient(
                                        listOf(
                                            Color(0xFF0A84FF),
                                            Color(0xFFAF52DE),
                                            Color(0xFFFF375F),
                                            Color(0xFFFF9F0A),
                                        )
                                    )
                            )
                            val stripeCount = 10
                            val step = size.width / stripeCount
                            for (i in 0 until stripeCount) {
                                drawRect(
                                    color = if (i % 2 == 0) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.16f),
                                    topLeft = Offset(i * step, 0f),
                                    size = androidx.compose.ui.geometry.Size(step * 0.45f, size.height),
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                "PENGU OPTICAL GLASS PREVIEW",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                            )
                            Text(
                                "See-through clarity & edge refraction",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White.copy(alpha = 0.95f),
                            )
                            Text(
                                "100% Clear • 0 dp Blur • Real Bend",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White.copy(alpha = 0.9f),
                            )
                        }
                    }

                    // Floating glass pill sampling & refracting the live preview backdrop
                    val pillHeightPx = with(density) { 54.dp.toPx() }
                    Box(
                        modifier =
                            Modifier.fillMaxWidth(0.86f)
                                .height(54.dp)
                                .clip(CircleShape)
                                .onSizeChanged { pillSize = it }
                                .border(
                                    width = 1.15.dp,
                                    brush =
                                        Brush.linearGradient(
                                            listOf(
                                                Color.White.copy(alpha = 0.9f),
                                                Color.White.copy(alpha = 0.2f),
                                                Color.White.copy(alpha = 0.7f),
                                            )
                                        ),
                                    shape = CircleShape,
                                ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && pillSize.width > 1 && pillSize.height > 1) {
                            val blurPx = with(density) { (if (isLiquid) glassBlur.dp else glassBlur.coerceAtLeast(4).dp).toPx() }
                            val refractionPx = with(density) { glassRefraction.dp.toPx() }
                            val chromaPx = with(density) { (glassRefraction * 0.14f).dp.toPx() }
                            val effect =
                                remember(
                                    pillSize,
                                    blurPx,
                                    refractionPx,
                                    chromaPx,
                                    isLiquid,
                                    opacityScale,
                                ) {
                                    buildLiquidGlassRenderEffect(
                                        shader = liquidShader,
                                        widthPx = pillSize.width.toFloat(),
                                        heightPx = pillSize.height.toFloat(),
                                        lensCenterX = pillSize.width * 0.5f,
                                        lensCenterY = pillSize.height * 0.5f,
                                        lensHalfW = pillSize.width * 0.26f,
                                        lensHalfH = pillHeightPx * 0.40f,
                                        blurRadiusPx = blurPx,
                                        refractionPx = refractionPx,
                                        chromaPx = chromaPx,
                                        isDark = false,
                                        isLiquid = isLiquid,
                                        sheenStrength = opacityScale,
                                    )
                                }
                            Canvas(
                                modifier =
                                    Modifier.fillMaxSize().graphicsLayer {
                                        clip = true
                                        shape = CircleShape
                                        renderEffect = effect
                                    }
                            ) {
                                // Center the preview pill over the parent stage backdrop
                                val offsetX = (size.width / 0.86f - size.width) * 0.5f
                                val offsetY = (with(density) { 110.dp.toPx() } - size.height) * 0.5f
                                drawContext.transform.translate(-offsetX, -offsetY)
                                drawLayer(backdropLayer)
                            }
                        } else {
                            Box(
                                modifier =
                                    Modifier.fillMaxSize()
                                        .background(Color.White.copy(alpha = (0.35f * opacityScale).coerceIn(0.05f, 0.45f)))
                            )
                        }
                        Text(
                            text = if (isLiquid) "Liquid Glass" else "Frosted Glass",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                        )
                    }
                }

                // Style toggle chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = glassStyle == 0,
                        onClick = { onGlassStyleChange(0) },
                        label = { Text("Liquid Glass") },
                        modifier = Modifier.weight(1f),
                    )
                    FilterChip(
                        selected = glassStyle == 1,
                        onClick = { onGlassStyleChange(1) },
                        label = { Text("Frosted Glass") },
                        modifier = Modifier.weight(1f),
                    )
                }

                // Transparency slider (0% - 100%)
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Transparency", style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (glassTransparency >= 100) "100% (Crystal Clear)" else "$glassTransparency%",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Slider(
                        value = glassTransparency.toFloat(),
                        onValueChange = { onTransparencyChange(it.toInt().coerceIn(0, 100)) },
                        valueRange = 0f..100f,
                    )
                }

                // Blur slider (0 - 28 dp)
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Glass Blur", style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (glassBlur == 0) "0 dp (100% See-Through)" else "$glassBlur dp",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Slider(
                        value = glassBlur.toFloat(),
                        onValueChange = { onBlurChange(it.toInt().coerceIn(0, 28)) },
                        valueRange = 0f..28f,
                    )
                }

                // Glass Bend / Refraction slider (0 - 36 dp)
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Glass Bend (Refraction)", style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (glassRefraction == 0) "Off" else "$glassRefraction dp",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Slider(
                        value = glassRefraction.toFloat(),
                        onValueChange = { onRefractionChange(it.toInt().coerceIn(0, 36)) },
                        valueRange = 0f..36f,
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onReset) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text("Reset")
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        },
    )
}
