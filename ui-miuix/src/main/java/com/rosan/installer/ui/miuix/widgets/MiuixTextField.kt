package com.rosan.installer.ui.miuix.widgets

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * A single-line Miuix text field with [labelText] on the start side and the text aligned to the end.
 *
 * @param inputTransformation Filters edits before they reach [state], for example to limit the length.
 */
@Composable
fun MiuixHintTextField(
    state: TextFieldState,
    labelText: String,
    modifier: Modifier = Modifier,
    inputTransformation: InputTransformation? = null,
) {
    // Setup InteractionSource to detect focus changes.
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    // Define colors and calculate animated border properties based on focus state.
    val cornerRadius = 16.dp
    val backgroundColor = MiuixTheme.colorScheme.surfaceContainer // Color when not focused
    val focusedBorderColor = MiuixTheme.colorScheme.primary // Color when focused

    // Animate border width: 2dp when focused, 0dp when not focused.
    val borderWidth by animateDpAsState(targetValue = if (isFocused) 2.dp else 0.dp)

    // Animate border color: primary when focused, transparent when not (to match 0 width).
    val animatedBorderColor by animateColorAsState(
        targetValue = if (isFocused) focusedBorderColor else Color.Transparent,
    )

    BasicTextField(
        state = state,
        modifier = modifier
            .fillMaxWidth()
            .background(
                color = backgroundColor,
                shape = RoundedCornerShape(cornerRadius),
            )
            .border(
                width = borderWidth,
                color = animatedBorderColor,
                shape = RoundedCornerShape(cornerRadius),
            ),
        interactionSource = interactionSource,
        textStyle = TextStyle.Default.copy(
            textAlign = TextAlign.End, // Text inside innerTextField aligns right
            color = MiuixTheme.colorScheme.onBackground,
        ),
        cursorBrush = SolidColor(MiuixTheme.colorScheme.primary),
        inputTransformation = inputTransformation,
        lineLimits = TextFieldLineLimits.SingleLine,
        decorator = { innerTextField ->
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = labelText,
                    color = MiuixTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(end = 8.dp),
                )

                // Add contentAlignment = Alignment.CenterEnd to the Box wrapper.
                // This forces innerTextField to be placed at the end of the available space.
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterEnd, // Force alignment to the right edge
                ) {
                    innerTextField()
                }
            }
        },
    )
}
