package com.rosan.installer.ui.family.md3.installer.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.rosan.installer.ui.util.WindowBlurEffect

// The Material 3 dialog transition. Compose does not provide it, so the values follow the default
// open and close animations of Material Web (dialog/internal/animations.ts).
private const val ENTER_MILLIS = 500
private const val EXIT_MILLIS = 150
private const val MIN_HEIGHT_FRACTION = 0.35f
private val SlideDistance = 50.dp
private val EmphasizedEasing = CubicBezierEasing(0.3f, 0f, 0f, 1f)
private val EmphasizedAccelerateEasing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

/** Progress of the dialog transition. Both parts run on a linear clock in milliseconds. */
@Stable
private class DialogTransition {
    val enter = Animatable(0f)
    val exit = Animatable(0f)

    val isRunning: Boolean get() = enter.value < ENTER_MILLIS || exit.value > 0f

    /** How far the container is open, from 0 to 1. */
    val openFraction: Float
        get() = EmphasizedEasing.transform(phase(enter.value, 0, ENTER_MILLIS)) *
            (1f - EmphasizedAccelerateEasing.transform(phase(exit.value, 0, EXIT_MILLIS)))
    val containerAlpha: Float get() = phase(enter.value, 0, 50) * (1f - phase(exit.value, 100, EXIT_MILLIS))
    val contentAlpha: Float get() = phase(enter.value, 50, 250) * (1f - phase(exit.value, 0, 100))
    val buttonsAlpha: Float get() = phase(enter.value, 150, 300) * (1f - phase(exit.value, 0, 100))
    val scrimAlpha: Float get() = phase(enter.value, 0, ENTER_MILLIS) * (1f - phase(exit.value, 0, EXIT_MILLIS))

    private fun phase(millis: Float, start: Int, end: Int): Float = ((millis - start) / (end - start)).coerceIn(0f, 1f)
}

/** The top part of [shape]. Clipping to it opens the dialog without laying out its content on every frame. */
private class PartialHeightShape(private val shape: Shape, private val fraction: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = shape.createOutline(size.copy(height = size.height * fraction), layoutDirection, density)
}

/**
 * @param visible Set to false to play the exit transition. The dialog stays in the tree, so remove it
 *   or end its screen in [onExitFinished].
 */
@Composable
fun PositionDialog(
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    onExitFinished: () -> Unit = {},
    properties: DialogProperties = DialogProperties(),
    useBlur: Boolean = false,
    onDismissRequest: () -> Unit,
    shape: Shape = AlertDialogDefaults.shape,
    containerColor: Color = AlertDialogDefaults.containerColor,
    iconContentColor: Color = AlertDialogDefaults.iconContentColor,
    titleContentColor: Color = AlertDialogDefaults.titleContentColor,
    textContentColor: Color = AlertDialogDefaults.textContentColor,
    tonalElevation: Dp = AlertDialogDefaults.TonalElevation,
    leftIcon: @Composable (() -> Unit)? = null,
    centerIcon: @Composable (() -> Unit)? = null,
    rightIcon: @Composable (() -> Unit)? = null,
    leftTitle: @Composable (() -> Unit)? = null,
    centerTitle: @Composable (() -> Unit)? = null,
    rightTitle: @Composable (() -> Unit)? = null,
    leftSubtitle: @Composable (() -> Unit)? = null,
    centerSubtitle: @Composable (() -> Unit)? = null,
    rightSubtitle: @Composable (() -> Unit)? = null,
    leftText: @Composable (() -> Unit)? = null,
    centerText: @Composable (() -> Unit)? = null,
    rightText: @Composable (() -> Unit)? = null,
    leftContent: @Composable (() -> Unit)? = null,
    centerContent: @Composable (() -> Unit)? = null,
    rightContent: @Composable (() -> Unit)? = null,
    leftButton: @Composable (() -> Unit)? = null,
    centerButton: @Composable (() -> Unit)? = null,
    rightButton: @Composable (() -> Unit)? = null,
) {
    Dialog(onDismissRequest = onDismissRequest, properties = properties) {
        WindowBlurEffect(useBlur = useBlur && visible, exitMillis = EXIT_MILLIS)

        val transition = remember { DialogTransition() }
        val currentOnExitFinished by rememberUpdatedState(onExitFinished)
        LaunchedEffect(Unit) {
            transition.enter.animateTo(ENTER_MILLIS.toFloat(), tween(ENTER_MILLIS, easing = LinearEasing))
        }
        LaunchedEffect(visible) {
            if (visible) {
                transition.exit.snapTo(0f)
            } else {
                transition.exit.animateTo(EXIT_MILLIS.toFloat(), tween(EXIT_MILLIS, easing = LinearEasing))
                currentOnExitFinished()
            }
        }

        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        DisposableEffect(window) {
            // The transition replaces the window animation of the system.
            window?.setWindowAnimations(0)
            onDispose {}
        }
        LaunchedEffect(window) {
            if (window == null) return@LaunchedEffect
            val dimAmount = window.attributes.dimAmount
            snapshotFlow { transition.scrimAlpha }.collect { window.setDimAmount(dimAmount * it) }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(visible) {
                    // Ignore taps on the buttons while the dialog fades out.
                    if (visible) return@pointerInput
                    awaitPointerEventScope {
                        while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                    }
                }
                .pointerInput(null) {
                    detectTapGestures(onTap = {
                        onDismissRequest()
                    })
                },
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .graphicsLayer {
                        if (transition.isRunning) {
                            val open = transition.openFraction
                            clip = true
                            this.shape = PartialHeightShape(shape, lerp(MIN_HEIGHT_FRACTION, 1f, open))
                            alpha = transition.containerAlpha
                            translationY = -SlideDistance.toPx() * (1f - open)
                        }
                    }
                    .pointerInput(null) {
                        detectTapGestures(onTap = {})
                    },
            ) {
                Surface(
                    modifier = modifier,
                    shape = shape,
                    color = containerColor,
                    tonalElevation = tonalElevation,
                ) {
                    Box(
                        modifier = Modifier
                            .sizeIn(minWidth = MinWidth, maxHeight = MaxHeight)
                            .padding(DialogPadding),
                    ) {
                        // set the button always in bottom
                        var buttonHeightPx by remember {
                            mutableIntStateOf(0)
                        }
                        val buttonHeight = (buttonHeightPx / LocalDensity.current.density).dp
                        // Buttons of the first layout take their space at once, the transition reveals them.
                        var animateButtonHeight by remember { mutableStateOf(false) }
                        LaunchedEffect(Unit) {
                            repeat(2) { withFrameNanos {} }
                            animateButtonHeight = true
                        }
                        val animatedButtonHeight by animateDpAsState(
                            targetValue = buttonHeight,
                            animationSpec = if (animateButtonHeight) {
                                spring(
                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                    stiffness = Spring.StiffnessMediumLow,
                                )
                            } else {
                                snap()
                            },
                            label = "button_height",
                        )

                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .graphicsLayer { alpha = transition.buttonsAlpha }
                                .onSizeChanged {
                                    buttonHeightPx = it.height
                                },
                        ) {
                            PositionChildWidget(
                                leftButton,
                                centerButton,
                                rightButton,
                            ) { button ->
                                CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.primary) {
                                    val textStyle = MaterialTheme.typography.labelLarge
                                    ProvideTextStyle(value = textStyle) {
                                        Box(
                                            modifier = Modifier.padding(ButtonPadding),
                                        ) {
                                            button?.invoke()
                                        }
                                    }
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer { alpha = transition.contentAlpha }
                                .padding(bottom = animatedButtonHeight.coerceAtLeast(0.dp))
                                .animateContentSize(
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessLow,
                                    ),
                                ),
                        ) {
                            PositionChildWidget(
                                leftIcon,
                                centerIcon,
                                rightIcon,
                            ) { icon ->
                                CompositionLocalProvider(LocalContentColor provides iconContentColor) {
                                    Box(
                                        modifier = Modifier
                                            .padding(IconPadding)
                                            .align(Alignment.CenterHorizontally),
                                    ) {
                                        icon?.invoke()
                                    }
                                }
                            }
                            PositionChildWidget(
                                leftTitle,
                                centerTitle,
                                rightTitle,
                            ) { title ->
                                CompositionLocalProvider(LocalContentColor provides titleContentColor) {
                                    ProvideTextStyle(MaterialTheme.typography.headlineSmall) {
                                        Box(
                                            modifier = Modifier
                                                .padding(TitlePadding)
                                                .align(Alignment.CenterHorizontally),
                                        ) {
                                            title?.invoke()
                                        }
                                    }
                                }
                            }
                            PositionChildWidget(
                                leftSubtitle,
                                centerSubtitle,
                                rightSubtitle,
                            ) { subtitle ->
                                CompositionLocalProvider(LocalContentColor provides titleContentColor) {
                                    val textStyle = MaterialTheme.typography.bodyMedium
                                    ProvideTextStyle(textStyle) {
                                        Box(
                                            modifier = Modifier
                                                .padding(SubtitlePadding)
                                                .align(Alignment.CenterHorizontally),
                                        ) {
                                            subtitle?.invoke()
                                        }
                                    }
                                }
                            }
                            val contentMode =
                                leftContent != null || centerContent != null || rightContent != null
                            PositionChildWidget(
                                if (contentMode) leftContent else leftText,
                                if (contentMode) centerContent else centerText,
                                if (contentMode) rightContent else rightText,
                            ) { text ->
                                CompositionLocalProvider(LocalContentColor provides textContentColor) {
                                    val textStyle = MaterialTheme.typography.bodyMedium
                                    ProvideTextStyle(textStyle) {
                                        Box(
                                            modifier = Modifier
                                                .weight(weight = 1f, fill = false)
                                                .padding(if (contentMode) ContentPadding else TextPadding),
                                        ) {
                                            text?.invoke()
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PositionChildWidget(
    left: @Composable (() -> Unit)? = null,
    center: @Composable (() -> Unit)? = null,
    right: @Composable (() -> Unit)? = null,
    parent: @Composable ((child: @Composable (() -> Unit)?) -> Unit),
) {
    if (left == null && center == null && right == null) return
    Box(modifier = Modifier.fillMaxWidth()) {
        Box(modifier = Modifier.align(Alignment.TopStart)) {
            parent.invoke(left)
        }
        Box(modifier = Modifier.align(Alignment.TopCenter)) {
            parent.invoke(center)
        }
        Box(modifier = Modifier.align(Alignment.TopEnd)) {
            parent.invoke(right)
        }
    }
}

private val ButtonsMainAxisSpacing = 8.dp
private val ButtonsCrossAxisSpacing = 12.dp

private val DialogSinglePadding = 16.dp

private val DialogPadding = PaddingValues(top = DialogSinglePadding, bottom = DialogSinglePadding)
private val IconPadding =
    PaddingValues.Absolute(left = DialogSinglePadding, right = DialogSinglePadding, bottom = 12.dp)
private val TitlePadding =
    PaddingValues.Absolute(left = DialogSinglePadding, right = DialogSinglePadding, bottom = 12.dp)
private val SubtitlePadding =
    PaddingValues.Absolute(left = DialogSinglePadding, right = DialogSinglePadding, bottom = 12.dp)
private val TextPadding =
    PaddingValues.Absolute(left = DialogSinglePadding, right = DialogSinglePadding, bottom = 12.dp)
private val ContentPadding = PaddingValues.Absolute(bottom = 8.dp)
private val ButtonPadding = PaddingValues(start = DialogSinglePadding, end = DialogSinglePadding, bottom = 0.dp)

private val MinWidth = 280.dp
private val MaxHeight = 650.dp
