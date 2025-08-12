package com.example.music001.ui.theme

import android.os.Build
import androidx.compose.foundation.Indication
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
// androidx.compose.runtime.remember is not needed for this Indication pattern
import androidx.compose.ui.Modifier // Ensure this is present for Modifier.Node
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement // Not directly used by NoIndication object, but related to Modifier.Node system
import androidx.compose.ui.platform.LocalContext
// Removed: import androidx.compose.foundation.IndicationInstance

// ... (ColorSchemes remain the same) ...

private val DarkColorScheme = darkColorScheme(
    primary = OceanBlue80,
    secondary = DeepTeal80,
    tertiary = SkyBlue80,
    background = Color.Black,
    surfaceVariant = Color.Black
)

private val LightColorScheme = lightColorScheme(
    primary = OceanBlue40,
    secondary = DeepTeal40,
    tertiary = SkyBlue40,
    background = Color.White
)


// Define NoIndication using IndicationNodeFactory and Modifier.Node
private object NoIndication : Indication { // Indication itself extends IndicationNodeFactory

    private class NoIndicationNode : Modifier.Node(), DrawModifierNode {
        override fun ContentDrawScope.draw() {
            // Simply draw the content without any additional indication
            drawContent()
        }
    }

    fun create(interactionSource: InteractionSource): Modifier.Node {
        return NoIndicationNode()
    }

    // For an object singleton, equals and hashCode are implicitly correct.
    // If NoIndication were a class, we might need to override them.
    // override fun hashCode(): Int = -1 // Example, if it were a class
    // override fun equals(other: Any?): Boolean = other === this // Example, if it were a class
}

@Composable
fun Music001Theme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    CompositionLocalProvider(LocalIndication provides NoIndication) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
