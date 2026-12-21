package app.unison.music

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

val Yellow = Color(0xFFFFDD00)
val Panel = Color(0xFF121212)
val Line = Color(0xFF2A2A2A)
val Muted = Color(0xFFA8A496)
val Err = Color(0xFFFF7A59)
val Danger = Color(0xFFFF4D3D)
val TextMain = Color(0xFFF5F2E8)

@Composable
fun UnisonTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Yellow,
            onPrimary = Color.Black,
            background = Color.Black,
            onBackground = TextMain,
            surface = Panel,
            onSurface = TextMain,
        ),
        content = content,
    )
}

@Composable
fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Yellow,
    unfocusedBorderColor = Line,
    cursorColor = Yellow,
    focusedLabelColor = Yellow,
    unfocusedLabelColor = Muted,
    focusedTextColor = TextMain,
    unfocusedTextColor = TextMain,
    focusedContainerColor = Color.Black,
    unfocusedContainerColor = Color.Black,
)

/** Кнопка слегка «вжимается» при нажатии. */
@Composable
private fun pressScale(src: MutableInteractionSource): Float {
    val pressed by src.collectIsPressedAsState()
    val sc by animateFloatAsState(if (pressed) 0.96f else 1f, tween(120), label = "press")
    return sc
}

@Composable
fun YButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val sc = pressScale(src)
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = src,
        modifier = modifier.height(50.dp).graphicsLayer { scaleX = sc; scaleY = sc },
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Yellow, contentColor = Color.Black,
            disabledContainerColor = Yellow.copy(alpha = 0.4f), disabledContentColor = Color.Black,
        ),
    ) { Text(text, fontWeight = FontWeight.Bold) }
}

@Composable
fun GButton(text: String, modifier: Modifier = Modifier, danger: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val sc = pressScale(src)
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = src,
        modifier = modifier.height(50.dp).graphicsLayer { scaleX = sc; scaleY = sc },
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, if (danger) Danger else Line),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = if (danger) Danger else TextMain),
    ) { Text(text, fontWeight = FontWeight.SemiBold) }
}

@Composable
fun PanelBox(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Panel)
            .border(1.dp, Line, shape)
            .padding(18.dp),
        content = content,
    )
}
