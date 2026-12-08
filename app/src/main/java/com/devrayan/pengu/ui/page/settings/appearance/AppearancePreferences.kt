package com.devrayan.pengu.ui.page.settings.appearance

import android.graphics.Typeface
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Colorize
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.FontDownload
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.PhoneIphone
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Swipe
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.google.accompanist.pager.HorizontalPagerIndicator
import com.google.android.material.color.DynamicColors
import com.devrayan.pengu.R
import com.devrayan.pengu.download.Task
import com.devrayan.pengu.ui.common.LocalDarkTheme
import com.devrayan.pengu.ui.common.LocalDynamicColorSwitch
import com.devrayan.pengu.ui.common.LocalPaletteStyleIndex
import com.devrayan.pengu.ui.common.LocalSeedColor
import com.devrayan.pengu.ui.common.Route
import com.devrayan.pengu.ui.common.booleanState
import com.devrayan.pengu.ui.common.intState
import com.devrayan.pengu.ui.common.stringState
import com.devrayan.pengu.ui.component.BackButton
import com.devrayan.pengu.ui.component.PreferenceItem
import com.devrayan.pengu.ui.component.PreferenceSubtitle
import com.devrayan.pengu.ui.component.PreferenceSwitch
import com.devrayan.pengu.ui.component.PreferenceSwitchWithDivider
import com.devrayan.pengu.util.DarkThemePreference.Companion.OFF
import com.devrayan.pengu.util.DarkThemePreference.Companion.ON
import com.devrayan.pengu.util.PENGU_APP_FONT
import com.devrayan.pengu.util.PENGU_CUSTOM_FONT_NAME
import com.devrayan.pengu.util.PENGU_CUSTOM_FONT_PATH
import com.devrayan.pengu.util.PENGU_GLASS_BLUR
import com.devrayan.pengu.util.PENGU_GLASS_REFRACTION
import com.devrayan.pengu.util.PENGU_GLASS_STYLE
import com.devrayan.pengu.util.PENGU_GLASS_TRANSPARENCY
import com.devrayan.pengu.util.PENGU_HIGH_REFRESH_RATE
import com.devrayan.pengu.util.PENGU_LIQUID_GLASS_ENABLED
import com.devrayan.pengu.util.PENGU_SWIFT_ANIMATIONS
import com.devrayan.pengu.util.PENGU_SWIPE_TO_CHANGE_SONG
import com.devrayan.pengu.util.PENGU_UI_STYLE
import com.devrayan.pengu.util.PENGU_WAVY_PLAY_PAUSE
import com.devrayan.pengu.util.PreferenceUtil
import com.devrayan.pengu.util.PreferenceUtil.updateBoolean
import com.devrayan.pengu.util.PreferenceUtil.updateInt
import com.devrayan.pengu.util.PreferenceUtil.updateString
import com.devrayan.pengu.util.STYLE_MONOCHROME
import com.devrayan.pengu.util.STYLE_TONAL_SPOT
import com.devrayan.pengu.util.paletteStyles
import com.devrayan.pengu.util.toDisplayName
import com.kyant.monet.LocalTonalPalettes
import com.kyant.monet.PaletteStyle
import com.kyant.monet.TonalPalettes
import com.kyant.monet.TonalPalettes.Companion.toTonalPalettes
import com.kyant.monet.a1
import com.kyant.monet.a2
import com.kyant.monet.a3
import io.material.hct.Hct
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Job

private val ColorList =
    listOf(
        Color(0xFF007AFF), // Apple Blue
        Color(0xFF5856D6), // Apple Indigo
        Color(0xFF34C759), // Apple Green
        Color(0xFFFF9500), // Apple Orange
        Color(0xFFFF3B30), // Apple Red
        Color(0xFFAF52DE), // Apple Purple
        Color(0xFF5AC8FA), // Apple Teal
    ) + ((4..10) + (1..3)).map { it * 35.0 }.map { Color(Hct.from(it, 40.0, 40.0).toInt()) }

private val DrawableList =
    listOf(R.drawable.sample, R.drawable.sample1, R.drawable.sample2, R.drawable.sample3)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearancePreferences(onNavigateBack: () -> Unit, onNavigateTo: (String) -> Unit) {
    val context = LocalContext.current
    val scrollBehavior =
        TopAppBarDefaults.exitUntilCollapsedScrollBehavior(
            rememberTopAppBarState(),
            canScroll = { true },
        )

    val index by remember { mutableIntStateOf(DrawableList.indices.random()) }

    val image by remember(index) { mutableIntStateOf(DrawableList[index]) }

    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = {
                    Text(modifier = Modifier, text = stringResource(id = R.string.look_and_feel))
                },
                navigationIcon = { BackButton(onNavigateBack) },
                scrollBehavior = scrollBehavior,
            )
        },
        content = {
            var uiStyle by PENGU_UI_STYLE.intState
            var glassEnabled by PENGU_LIQUID_GLASS_ENABLED.booleanState
            var glassStyle by PENGU_GLASS_STYLE.intState
            var glassTransparency by PENGU_GLASS_TRANSPARENCY.intState
            var glassBlur by PENGU_GLASS_BLUR.intState
            var glassRefraction by PENGU_GLASS_REFRACTION.intState
            var wavyButton by PENGU_WAVY_PLAY_PAUSE.booleanState
            var swipeToChange by PENGU_SWIPE_TO_CHANGE_SONG.booleanState
            var appFontIdx by PENGU_APP_FONT.intState
            var customFontPath by PENGU_CUSTOM_FONT_PATH.stringState
            var customFontName by PENGU_CUSTOM_FONT_NAME.stringState
            var highRefreshRate by PENGU_HIGH_REFRESH_RATE.booleanState
            var swiftAnimations by PENGU_SWIFT_ANIMATIONS.booleanState
            var showGlassDialog by remember { mutableStateOf(false) }
            var showFontDialog by remember { mutableStateOf(false) }

            val fontPickerLauncher =
                rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                    if (uri == null) return@rememberLauncherForActivityResult
                    val result = runCatching {
                        val cr = context.contentResolver
                        var pickedName = "custom_font.ttf"
                        cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                            if (cursor.moveToFirst()) {
                                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                                if (idx >= 0) {
                                    pickedName = cursor.getString(idx) ?: pickedName
                                }
                            }
                        }
                        val lower = pickedName.lowercase(Locale.ROOT)
                        val ext = if (lower.endsWith(".otf")) ".otf" else ".ttf"
                        val fontsDir = File(context.filesDir, "fonts").apply { mkdirs() }
                        val destFile = File(fontsDir, "custom_app_font$ext")
                        cr.openInputStream(uri)?.use { input ->
                            destFile.outputStream().use { output -> input.copyTo(output) }
                        } ?: error("Unable to read selected font file")
                        // Validate font file with Android Typeface before saving
                        Typeface.createFromFile(destFile)
                        destFile.absolutePath to pickedName
                    }
                    result.onSuccess { (path, displayName) ->
                        customFontPath = path
                        customFontName = displayName
                        appFontIdx = 4
                        PENGU_CUSTOM_FONT_PATH.updateString(path)
                        PENGU_CUSTOM_FONT_NAME.updateString(displayName)
                        PENGU_APP_FONT.updateInt(4)
                        Toast.makeText(context, "Font applied: $displayName", Toast.LENGTH_SHORT).show()
                    }.onFailure { err ->
                        Toast.makeText(
                            context,
                            "Invalid font file (.ttf / .otf required): ${err.message ?: "error"}",
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                }

            Column(Modifier.verticalScroll(rememberScrollState()).padding(it)) {
                AppearanceLivePreviewCard(
                    uiStyle = uiStyle,
                    glassEnabled = glassEnabled,
                    glassTransparency = glassTransparency,
                    sliderStyle = 1,
                    wavyButton = wavyButton,
                    recolorEnabled = false,
                    cropArt = true,
                    canvasEnabled = false,
                    fontIndex = appFontIdx,
                    customFontPath = customFontPath,
                    highRefreshRate = highRefreshRate,
                )

                // 3: Liquid Glass & Style (reordered: 3, 1, 4, 2, 5)
                PreferenceSubtitle(text = "Liquid Glass & Style")
                PreferenceItem(
                    title = "UI Design Style",
                    description = if (uiStyle == 0) "Apple Style (Liquid Glass & Swift)" else "Android Style (Material You)",
                    icon = Icons.Outlined.PhoneIphone,
                ) {
                    val next = if (uiStyle == 0) 1 else 0
                    uiStyle = next
                    PENGU_UI_STYLE.updateInt(next)
                }
                PreferenceSwitch(
                    title = "Liquid Glass (Beta)",
                    description = "Translucent frosted glass pills & cards",
                    icon = Icons.Outlined.WaterDrop,
                    isChecked = glassEnabled,
                    onClick = {
                        val next = !glassEnabled
                        glassEnabled = next
                        PENGU_LIQUID_GLASS_ENABLED.updateBoolean(next)
                    },
                )
                PreferenceItem(
                    title = "Customize Liquid Glass",
                    description = "Transparency: $glassTransparency% • Blur: ${glassBlur}dp • Bend: ${glassRefraction}dp",
                    icon = Icons.Outlined.Tune,
                ) {
                    showGlassDialog = true
                }

                // 1: Player & Controls
                PreferenceSubtitle(text = "Player & Controls")
                PreferenceSwitch(
                    title = "Wavy Play/Pause Button",
                    description = "Use a wavy animation for the play/pause button instead of a circle",
                    icon = Icons.Outlined.GraphicEq,
                    isChecked = wavyButton,
                    onClick = {
                        val next = !wavyButton
                        wavyButton = next
                        PENGU_WAVY_PLAY_PAUSE.updateBoolean(next)
                    },
                )
                PreferenceSwitch(
                    title = "Swipe to change song",
                    description = "Enable or disable swipe to change song",
                    icon = Icons.Outlined.Swipe,
                    isChecked = swipeToChange,
                    onClick = {
                        val next = !swipeToChange
                        swipeToChange = next
                        PENGU_SWIPE_TO_CHANGE_SONG.updateBoolean(next)
                    },
                )

                // 4: Theme
                PreferenceSubtitle(text = "Theme")
                com.devrayan.pengu.ui.component.PenguThemePresetsCard()
                val pageCount = ColorList.size + 1

                val pagerState =
                    rememberPagerState(
                        initialPage =
                            if (LocalPaletteStyleIndex.current == STYLE_MONOCHROME) pageCount
                            else
                                ColorList.indexOf(Color(LocalSeedColor.current)).run {
                                    if (this == -1) 0 else this
                                }
                    ) {
                        pageCount
                    }

                HorizontalPager(
                    modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
                    state = pagerState,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                ) { page ->
                    if (page < pageCount - 1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            ColorButtons(ColorList[page])
                        }
                    } else {
                        // ColorButton for Monochrome theme
                        val isSelected =
                            LocalPaletteStyleIndex.current == STYLE_MONOCHROME &&
                                !LocalDynamicColorSwitch.current
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            ColorButtonImpl(
                                modifier = Modifier,
                                isSelected = { isSelected },
                                tonalPalettes =
                                    Color.Black.toTonalPalettes(PaletteStyle.Monochrome),
                                onClick = {
                                    PreferenceUtil.switchDynamicColor(enabled = false)
                                    PreferenceUtil.modifyThemeSeedColor(
                                        Color.Black.toArgb(),
                                        STYLE_MONOCHROME,
                                    )
                                },
                            )
                        }
                    }
                }

                HorizontalPagerIndicator(
                    pagerState = pagerState,
                    pageCount = pageCount,
                    modifier =
                        Modifier.clearAndSetSemantics {}
                            .align(Alignment.CenterHorizontally)
                            .padding(vertical = 12.dp),
                    activeColor = MaterialTheme.colorScheme.primary,
                    inactiveColor = MaterialTheme.colorScheme.outlineVariant,
                    indicatorHeight = 6.dp,
                    indicatorWidth = 6.dp,
                )
                if (DynamicColors.isDynamicColorAvailable()) {
                    PreferenceSwitch(
                        title = stringResource(id = R.string.dynamic_color),
                        description = stringResource(id = R.string.dynamic_color_desc),
                        icon = Icons.Outlined.Colorize,
                        isChecked = LocalDynamicColorSwitch.current,
                        onClick = { PreferenceUtil.switchDynamicColor() },
                    )
                }
                val isDarkTheme = LocalDarkTheme.current.isDarkTheme()
                PreferenceSwitchWithDivider(
                    title = stringResource(id = R.string.dark_theme),
                    icon = if (isDarkTheme) Icons.Outlined.DarkMode else Icons.Outlined.LightMode,
                    isChecked = isDarkTheme,
                    description = LocalDarkTheme.current.getDarkThemeDesc(),
                    onChecked = {
                        PreferenceUtil.modifyDarkThemePreference(if (isDarkTheme) OFF else ON)
                    },
                    onClick = { onNavigateTo(Route.DARK_THEME) },
                )
                // 2: Typography & Display
                PreferenceSubtitle(text = "Typography & Display")
                val hasCustomFont = customFontPath.isNotBlank() && File(customFontPath).exists()
                val activeFontDesc =
                    if (appFontIdx == 4 && hasCustomFont) {
                        "Custom: ${customFontName.ifBlank { "Uploaded Font" }}"
                    } else {
                        AppFontLabels.getOrElse(appFontIdx) { "System Default" }
                    }
                PreferenceItem(
                    title = "App Font",
                    description = activeFontDesc,
                    icon = Icons.Outlined.FontDownload,
                ) {
                    showFontDialog = true
                }
                PreferenceSwitch(
                    title = "Enable high refresh rate",
                    description = "Force the display to run at the highest supported refresh rate (120Hz)",
                    icon = Icons.Outlined.Speed,
                    isChecked = highRefreshRate,
                    onClick = {
                        val next = !highRefreshRate
                        highRefreshRate = next
                        PENGU_HIGH_REFRESH_RATE.updateBoolean(next)
                    },
                )
                PreferenceItem(
                    title = stringResource(R.string.language),
                    icon = Icons.Outlined.Language,
                    description = Locale.getDefault().toDisplayName(),
                ) {
                    onNavigateTo(Route.LANGUAGES)
                }

                // 5: Motion
                PreferenceSubtitle(text = "Motion")
                PreferenceSwitch(
                    title = "Swift Spring Animations",
                    description = "iOS push/pop transitions & interactive left-edge swipe-back",
                    icon = Icons.Outlined.Animation,
                    isChecked = swiftAnimations,
                    onClick = {
                        val next = !swiftAnimations
                        swiftAnimations = next
                        PENGU_SWIFT_ANIMATIONS.updateBoolean(next)
                    },
                )
            }

            if (showGlassDialog) {
                LiquidGlassCustomizeDialog(
                    glassStyle = glassStyle,
                    glassTransparency = glassTransparency,
                    glassBlur = glassBlur,
                    glassRefraction = glassRefraction,
                    onGlassStyleChange = { next ->
                        glassStyle = next
                        PENGU_GLASS_STYLE.updateInt(next)
                    },
                    onTransparencyChange = { iv ->
                        glassTransparency = iv
                        PENGU_GLASS_TRANSPARENCY.updateInt(iv)
                    },
                    onBlurChange = { iv ->
                        glassBlur = iv
                        PENGU_GLASS_BLUR.updateInt(iv)
                    },
                    onRefractionChange = { iv ->
                        glassRefraction = iv
                        PENGU_GLASS_REFRACTION.updateInt(iv)
                    },
                    onReset = {
                        glassStyle = 0
                        glassTransparency = 72
                        glassBlur = 4
                        glassRefraction = 20
                        PENGU_GLASS_STYLE.updateInt(0)
                        PENGU_GLASS_TRANSPARENCY.updateInt(72)
                        PENGU_GLASS_BLUR.updateInt(4)
                        PENGU_GLASS_REFRACTION.updateInt(20)
                    },
                    onDismiss = { showGlassDialog = false },
                )
            }

            if (showFontDialog) {
                val hasCustomFont = customFontPath.isNotBlank() && File(customFontPath).exists()
                AppFontPickerDialog(
                    selectedIndex = appFontIdx,
                    customFontPath = customFontPath,
                    customFontName = customFontName,
                    hasCustomFont = hasCustomFont,
                    onSelect = { idx ->
                        appFontIdx = idx
                        PENGU_APP_FONT.updateInt(idx)
                    },
                    onUploadCustomFont = {
                        fontPickerLauncher.launch(
                            arrayOf(
                                "font/ttf",
                                "font/otf",
                                "application/x-font-ttf",
                                "application/x-font-opentype",
                                "application/octet-stream",
                                "*/*",
                            )
                        )
                    },
                    onDismiss = { showFontDialog = false },
                )
            }
        },
    )
}

@Composable
fun RowScope.ColorButtons(color: Color) {
    paletteStyles.subList(STYLE_TONAL_SPOT, STYLE_MONOCHROME).forEachIndexed { index, style ->
        ColorButton(color = color, index = index, tonalStyle = style)
    }
}

@Composable
fun RowScope.ColorButton(
    modifier: Modifier = Modifier,
    color: Color = Color.Green,
    index: Int = 0,
    tonalStyle: PaletteStyle = PaletteStyle.TonalSpot,
) {
    val tonalPalettes by remember { mutableStateOf(color.toTonalPalettes(tonalStyle)) }
    val isSelect =
        !LocalDynamicColorSwitch.current &&
            LocalSeedColor.current == color.toArgb() &&
            LocalPaletteStyleIndex.current == index
    ColorButtonImpl(modifier = modifier, tonalPalettes = tonalPalettes, isSelected = { isSelect }) {
        PreferenceUtil.switchDynamicColor(enabled = false)
        PreferenceUtil.modifyThemeSeedColor(color.toArgb(), index)
    }
}

@Composable
fun RowScope.ColorButtonImpl(
    modifier: Modifier = Modifier,
    isSelected: () -> Boolean = { false },
    tonalPalettes: TonalPalettes,
    cardColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    onClick: () -> Unit = {},
) {

    val containerSize by animateDpAsState(targetValue = if (isSelected.invoke()) 28.dp else 0.dp)
    val iconSize by animateDpAsState(targetValue = if (isSelected.invoke()) 16.dp else 0.dp)

    Surface(
        modifier =
            modifier
                .padding(4.dp)
                .sizeIn(maxHeight = 80.dp, maxWidth = 80.dp, minHeight = 64.dp, minWidth = 64.dp)
                .weight(1f, false)
                .aspectRatio(1f),
        shape = RoundedCornerShape(16.dp),
        color = cardColor,
        onClick = onClick,
    ) {
        CompositionLocalProvider(LocalTonalPalettes provides tonalPalettes) {
            val color1 = 80.a1
            val color2 = 90.a2
            val color3 = 60.a3
            Box(Modifier.fillMaxSize()) {
                Box(
                    modifier =
                        modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .drawBehind { drawCircle(color1) }
                            .align(Alignment.Center)
                ) {
                    Surface(
                        color = color2,
                        modifier = Modifier.align(Alignment.BottomStart).size(24.dp),
                    ) {}
                    Surface(
                        color = color3,
                        modifier = Modifier.align(Alignment.BottomEnd).size(24.dp),
                    ) {}
                    Box(
                        modifier =
                            Modifier.align(Alignment.Center)
                                .clip(CircleShape)
                                .size(containerSize)
                                .drawBehind { drawCircle(containerColor) }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = null,
                            modifier = Modifier.size(iconSize).align(Alignment.Center),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }
        }
    }
}
