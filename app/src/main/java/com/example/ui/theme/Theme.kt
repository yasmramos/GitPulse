package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val GitPulseDarkColorScheme = darkColorScheme(
  primary = GithubBlue,
  onPrimary = GithubDarkBg,
  primaryContainer = Color(0xFF13233A),
  onPrimaryContainer = Color(0xFFB3D7FF),
  secondary = GithubGreenLight,
  onSecondary = GithubDarkBg,
  secondaryContainer = Color(0xFF132E1C),
  onSecondaryContainer = Color(0xFF7EE787),
  tertiary = GithubPurple,
  onTertiary = GithubDarkBg,
  background = GithubDarkBg,
  onBackground = GithubTextPrimary,
  surface = GithubDarkSurface,
  onSurface = GithubTextPrimary,
  surfaceVariant = GithubDarkSurfaceVariant,
  onSurfaceVariant = GithubTextSecondary,
  outline = GithubBorder,
  outlineVariant = Color(0xFF21262D),
  error = GithubRed,
  onError = GithubDarkBg
)

private val GitPulseLightColorScheme = lightColorScheme(
  primary = GithubLightBlue,
  onPrimary = Color.White,
  primaryContainer = Color(0xFFDDF4FF),
  onPrimaryContainer = Color(0xFF0550AE),
  secondary = GithubLightGreen,
  onSecondary = Color.White,
  secondaryContainer = Color(0xFFDAFBE1),
  onSecondaryContainer = Color(0xFF116329),
  tertiary = Color(0xFF8250DF),
  onTertiary = Color.White,
  background = GithubLightBg,
  onBackground = GithubLightTextPrimary,
  surface = GithubLightSurface,
  onSurface = GithubLightTextPrimary,
  surfaceVariant = GithubLightSurfaceVariant,
  onSurfaceVariant = GithubLightTextSecondary,
  outline = GithubLightBorder,
  outlineVariant = Color(0xFFE1E6EB),
  error = Color(0xFFCF222E),
  onError = Color.White
)

private val GitPulseShapes = Shapes(
  small = RoundedCornerShape(8.dp),
  medium = RoundedCornerShape(14.dp),
  large = RoundedCornerShape(20.dp)
)

@Composable
fun GitPulseTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) GitPulseDarkColorScheme else GitPulseLightColorScheme

  MaterialTheme(
    colorScheme = colorScheme,
    typography = Typography,
    shapes = GitPulseShapes,
    content = content
  )
}
