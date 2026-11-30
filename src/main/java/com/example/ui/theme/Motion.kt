package com.example.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext

val LocalMotionEnabled = staticCompositionLocalOf { true }

fun isSystemAnimatorEnabled(context: Context): Boolean {
    return try {
        val scale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
        scale > 0f
    } catch (_: Exception) {
        true
    }
}

@Composable
fun ProvideGatherDeskMotion(
    userPrefEnabled: Boolean,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val effectiveMotion = remember(userPrefEnabled) {
        userPrefEnabled && isSystemAnimatorEnabled(context)
    }
    CompositionLocalProvider(LocalMotionEnabled provides effectiveMotion, content = content)
}

@Composable
fun rememberPressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.985f
): Float {
    val motionEnabled = LocalMotionEnabled.current
    val isPressed by interactionSource.collectIsPressedAsState()
    if (!motionEnabled) return 1f
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing),
        label = "press_scale"
    )
    return scale
}

fun Modifier.sovereignPressScale(scale: Float): Modifier {
    return if (scale == 1f) this else this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun rememberAnimatedMetricInt(target: Int, label: String = "metric"): Int {
    val motionEnabled = LocalMotionEnabled.current
    if (!motionEnabled) return target
    val animated by animateIntAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = label
    )
    return animated
}

@Composable
fun SovereignAnimatedDigit(
    valueText: String,
    content: @Composable (String) -> Unit
) {
    val motionEnabled = LocalMotionEnabled.current
    if (!motionEnabled) {
        content(valueText)
        return
    }
    AnimatedContent(
        targetState = valueText,
        transitionSpec = {
            (slideInVertically(
                animationSpec = tween(180, easing = FastOutSlowInEasing),
                initialOffsetY = { it / 3 }
            ) + fadeIn(tween(160))) togetherWith
                (slideOutVertically(
                    animationSpec = tween(160, easing = FastOutSlowInEasing),
                    targetOffsetY = { -it / 3 }
                ) + fadeOut(tween(120)))
        },
        label = "countdown_digit"
    ) { target ->
        content(target)
    }
}

@Composable
fun SovereignExpandableContent(
    visible: Boolean,
    content: @Composable () -> Unit
) {
    val motionEnabled = LocalMotionEnabled.current
    if (!motionEnabled) {
        if (visible) content()
        return
    }
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(tween(220, easing = FastOutSlowInEasing)) + fadeIn(tween(180)),
        exit = shrinkVertically(tween(200, easing = FastOutSlowInEasing)) + fadeOut(tween(140))
    ) {
        content()
    }
}

object SovereignTransitions {
    fun enterTransition(motionEnabled: Boolean): EnterTransition {
        return if (motionEnabled) {
            fadeIn(tween(180, easing = FastOutSlowInEasing)) +
                androidx.compose.animation.slideInHorizontally(
                    animationSpec = tween(220, easing = FastOutSlowInEasing),
                    initialOffsetX = { (it * 0.08f).toInt() }
                )
        } else {
            EnterTransition.None
        }
    }

    fun exitTransition(motionEnabled: Boolean): ExitTransition {
        return if (motionEnabled) {
            fadeOut(tween(140, easing = FastOutSlowInEasing))
        } else {
            ExitTransition.None
        }
    }
}
