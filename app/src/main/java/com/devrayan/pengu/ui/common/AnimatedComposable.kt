package com.devrayan.pengu.ui.common

import android.os.Build
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.IntOffset
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDeepLink
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.devrayan.pengu.ui.component.SwiftMotion

const val DURATION_ENTER = 400
const val DURATION_EXIT = 200
const val initialOffset = 0.10f

fun NavGraphBuilder.animatedComposable(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    deepLinks: List<NavDeepLink> = emptyList(),
    usePredictiveBack: Boolean = Build.VERSION.SDK_INT >= 34,
    content: @Composable AnimatedVisibilityScope.(NavBackStackEntry) -> Unit,
) {
    if (usePredictiveBack) {
        animatedComposablePredictiveBack(route, arguments, deepLinks, content)
    } else {
        animatedComposableLegacy(route, arguments, deepLinks, content)
    }
}

fun NavGraphBuilder.animatedComposablePredictiveBack(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    deepLinks: List<NavDeepLink> = emptyList(),
    content: @Composable AnimatedVisibilityScope.(NavBackStackEntry) -> Unit,
) =
    composable(
        route = route,
        arguments = arguments,
        deepLinks = deepLinks,
        enterTransition = {
            slideInHorizontally(
                initialOffsetX = { it },
                animationSpec = SwiftMotion.PushIntSpring,
            ) + fadeIn(animationSpec = SwiftMotion.TabFadeSpring, initialAlpha = 0.92f)
        },
        exitTransition = {
            slideOutHorizontally(
                targetOffsetX = { -(it * 0.28f).toInt() },
                animationSpec = SwiftMotion.PushIntSpring,
            ) + fadeOut(animationSpec = SwiftMotion.TabFadeSpring, targetAlpha = 0.88f)
        },
        popEnterTransition = {
            slideInHorizontally(
                initialOffsetX = { -(it * 0.28f).toInt() },
                animationSpec = SwiftMotion.PushIntSpring,
            ) + fadeIn(animationSpec = SwiftMotion.TabFadeSpring, initialAlpha = 0.88f)
        },
        popExitTransition = {
            slideOutHorizontally(
                targetOffsetX = { it },
                animationSpec = SwiftMotion.PushIntSpring,
            ) + fadeOut(animationSpec = SwiftMotion.TabFadeSpring, targetAlpha = 0.92f)
        },
        content = content,
    )

fun NavGraphBuilder.animatedComposableLegacy(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    deepLinks: List<NavDeepLink> = emptyList(),
    content: @Composable AnimatedVisibilityScope.(NavBackStackEntry) -> Unit,
) = animatedComposablePredictiveBack(route, arguments, deepLinks, content)

fun NavGraphBuilder.swiftTabComposable(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    deepLinks: List<NavDeepLink> = emptyList(),
    content: @Composable AnimatedVisibilityScope.(NavBackStackEntry) -> Unit,
) =
    composable(
        route = route,
        arguments = arguments,
        deepLinks = deepLinks,
        enterTransition = {
            fadeIn(animationSpec = SwiftMotion.TabFadeSpring) +
                scaleIn(
                    initialScale = 0.985f,
                    animationSpec = SwiftMotion.TabFadeSpring,
                )
        },
        exitTransition = {
            fadeOut(animationSpec = SwiftMotion.TabFadeSpring) +
                scaleOut(
                    targetScale = 0.985f,
                    animationSpec = SwiftMotion.TabFadeSpring,
                )
        },
        popEnterTransition = {
            fadeIn(animationSpec = SwiftMotion.TabFadeSpring) +
                scaleIn(
                    initialScale = 0.985f,
                    animationSpec = SwiftMotion.TabFadeSpring,
                )
        },
        popExitTransition = {
            fadeOut(animationSpec = SwiftMotion.TabFadeSpring) +
                scaleOut(
                    targetScale = 0.985f,
                    animationSpec = SwiftMotion.TabFadeSpring,
                )
        },
        content = content,
    )

fun NavGraphBuilder.animatedComposableVariant(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    deepLinks: List<NavDeepLink> = emptyList(),
    content: @Composable AnimatedVisibilityScope.(NavBackStackEntry) -> Unit,
) =
    composable(
        route = route,
        arguments = arguments,
        deepLinks = deepLinks,
        enterTransition = {
            slideInHorizontally(
                animationSpec = SwiftMotion.PushIntSpring,
                initialOffsetX = { (it * 0.22f).toInt() },
            ) + fadeIn(SwiftMotion.TabFadeSpring)
        },
        exitTransition = { fadeOut(SwiftMotion.TabFadeSpring) },
        popEnterTransition = { fadeIn(SwiftMotion.TabFadeSpring) },
        popExitTransition = {
            slideOutHorizontally(
                animationSpec = SwiftMotion.PushIntSpring,
                targetOffsetX = { (it * 0.22f).toInt() },
            ) + fadeOut(SwiftMotion.TabFadeSpring)
        },
        content = content,
    )

val springSpec =
    spring(stiffness = Spring.StiffnessMedium, visibilityThreshold = IntOffset.VisibilityThreshold)

@OptIn(ExperimentalAnimationApi::class)
fun NavGraphBuilder.slideInVerticallyComposable(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    deepLinks: List<NavDeepLink> = emptyList(),
    content: @Composable AnimatedVisibilityScope.(NavBackStackEntry) -> Unit,
) =
    composable(
        route = route,
        arguments = arguments,
        deepLinks = deepLinks,
        enterTransition = {
            slideInVertically(
                initialOffsetY = { it },
                animationSpec = SwiftMotion.SheetIntSpring,
            ) + fadeIn(SwiftMotion.TabFadeSpring)
        },
        exitTransition = {
            fadeOut(SwiftMotion.TabFadeSpring)
        },
        popEnterTransition = {
            fadeIn(SwiftMotion.TabFadeSpring)
        },
        popExitTransition = {
            slideOutVertically(
                targetOffsetY = { it },
                animationSpec = SwiftMotion.SheetIntSpring,
            ) + fadeOut(SwiftMotion.TabFadeSpring)
        },
        content = content,
    )
