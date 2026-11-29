package com.iptvmaster.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.Glow
import com.iptvmaster.app.core.common.LocalIsTv
import com.iptvmaster.app.ui.theme.IptvFocusBorder
import com.iptvmaster.app.ui.theme.IptvFocusGlow
import com.iptvmaster.app.ui.theme.IptvOutline
import com.iptvmaster.app.ui.theme.IptvSurfaceElevated
import com.iptvmaster.app.ui.theme.IptvSurfaceVariant

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FocusableCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    shape: Shape = RoundedCornerShape(12.dp),
    contentDescription: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val isTv = LocalIsTv.current
    var longPressConsumed by remember { mutableStateOf(false) }

    val longPressKeyModifier = if (onLongClick != null) {
        Modifier
            .onFocusChanged { if (!it.isFocused) longPressConsumed = false }
            .onPreviewKeyEvent { event ->
                val isSelectKey = event.key == Key.DirectionCenter ||
                    event.key == Key.Enter ||
                    event.key == Key.NumPadEnter
                if (!isSelectKey) return@onPreviewKeyEvent false

                when (event.type) {
                    KeyEventType.KeyDown -> {
                        val native = event.nativeKeyEvent
                        if (native.repeatCount == 0 && !native.isLongPress) {
                            longPressConsumed = false
                            false
                        } else {
                            if (!longPressConsumed) {
                                longPressConsumed = true
                                onLongClick()
                            }
                            true
                        }
                    }

                    KeyEventType.KeyUp -> {
                        if (longPressConsumed) {
                            longPressConsumed = false
                            true
                        } else {
                            false
                        }
                    }

                    else -> false
                }
            }
    } else {
        Modifier
    }

    val baseModifier = modifier.then(longPressKeyModifier)
    val semanticsModifier = if (contentDescription != null) {
        baseModifier.semantics { this.contentDescription = contentDescription }
    } else {
        baseModifier
    }

    if (isTv) {
        Card(
            onClick = onClick,
            onLongClick = onLongClick,
            modifier = semanticsModifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            shape = CardDefaults.shape(shape = shape),
            colors = CardDefaults.colors(
                containerColor = IptvSurfaceVariant,
                focusedContainerColor = IptvSurfaceElevated,
            ),
            scale = CardDefaults.scale(focusedScale = 1.05f),
            border = CardDefaults.border(
                border = Border(
                    border = BorderStroke(1.dp, IptvOutline.copy(alpha = 0.45f)),
                    shape = shape,
                ),
                focusedBorder = Border(
                    border = BorderStroke(2.5.dp, IptvFocusBorder),
                    shape = shape,
                ),
            ),
            glow = CardDefaults.glow(
                focusedGlow = Glow(
                    elevationColor = IptvFocusGlow.copy(alpha = 0.45f),
                    elevation = 12.dp,
                ),
            ),
            content = content,
        )
    } else {
        var isFocused by remember { mutableStateOf(false) }
        val scale by animateFloatAsState(
            targetValue = if (isFocused) 1.03f else 1f,
            label = "focusableCardScale",
        )
        Surface(
            modifier = semanticsModifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .onFocusChanged { isFocused = it.isFocused }
                .focusable()
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick,
                ),
            shape = shape,
            color = if (isFocused) IptvSurfaceElevated else IptvSurfaceVariant,
            border = BorderStroke(
                width = if (isFocused) 2.dp else 1.dp,
                color = if (isFocused) IptvFocusBorder else IptvOutline.copy(alpha = 0.35f),
            ),
        ) {
            Column(content = content)
        }
    }
}
