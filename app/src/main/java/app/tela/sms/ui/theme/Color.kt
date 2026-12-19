package app.tela.sms.ui.theme

import androidx.compose.ui.graphics.Color
import app.tela.sms.data.TelaCategory

// Core brand palette — mirrors branding/generate_brand_assets.py
val TelaNavy = Color(0xFF090F2E)
val TelaNavySoft = Color(0xFF101A4E)
val TelaIndigo = Color(0xFF292EA6)
val TelaViolet = Color(0xFF4A36B8)
val TelaTeal = Color(0xFF10948E)
val TelaSignal = Color(0xFF2FE3C8)
val TelaSaffron = Color(0xFFFF9A3D)
val TelaPaper = Color(0xFFF4F6FC)
val TelaInk = Color(0xFF101632)
val TelaLetter = Color(0xFF0F1646)

/** Extra Material 3 tonal roles not given a dedicated name above. */
object ColorTokens {
    val LightHighest = Color(0xFFDDE1F0)
    val DarkHighest = Color(0xFF222C56)
    val DarkLowest = Color(0xFF070B1D)
    val InverseSurface = Color(0xFFE3E5F7)
    val InverseOnSurface = Color(0xFF1B2040)
    val Scrim = Color(0xFF000000)
}

// Light scheme
val LightPrimary = Color(0xFF242A9C)
val LightOnPrimary = Color(0xFFFFFFFF)
val LightPrimaryContainer = Color(0xFFDEE0FF)
val LightOnPrimaryContainer = Color(0xFF11164F)
val LightSecondary = Color(0xFF0B7A76)
val LightOnSecondary = Color(0xFFFFFFFF)
val LightSecondaryContainer = Color(0xFFC6F4EE)
val LightOnSecondaryContainer = Color(0xFF00201E)
val LightTertiary = Color(0xFFA6530A)
val LightOnTertiary = Color(0xFFFFFFFF)
val LightTertiaryContainer = Color(0xFFFFDCC2)
val LightOnTertiaryContainer = Color(0xFF351000)
val LightBackground = Color(0xFFF7F8FD)
val LightOnBackground = TelaInk
val LightSurface = Color(0xFFFFFFFF)
val LightOnSurface = TelaInk
val LightSurfaceVariant = Color(0xFFEDF0F9)
val LightOnSurfaceVariant = Color(0xFF4B5375)
val LightOutline = Color(0xFF858CAB)
val LightOutlineVariant = Color(0xFFD9DDEB)
val LightError = Color(0xFFB3261E)
val LightOnError = Color(0xFFFFFFFF)
val LightErrorContainer = Color(0xFFFFDAD6)
val LightOnErrorContainer = Color(0xFF410002)
val LightSurfaceContainerLow = Color(0xFFF1F3FA)
val LightSurfaceContainer = Color(0xFFEAEDF7)
val LightSurfaceContainerHigh = Color(0xFFE3E7F3)

// Dark scheme
val DarkPrimary = Color(0xFFB4BAFF)
val DarkOnPrimary = Color(0xFF11165A)
val DarkPrimaryContainer = Color(0xFF2B3194)
val DarkOnPrimaryContainer = Color(0xFFE0E2FF)
val DarkSecondary = Color(0xFF6FE6D8)
val DarkOnSecondary = Color(0xFF003733)
val DarkSecondaryContainer = Color(0xFF08524F)
val DarkOnSecondaryContainer = Color(0xFFA7F5EB)
val DarkTertiary = Color(0xFFFFB679)
val DarkOnTertiary = Color(0xFF552800)
val DarkTertiaryContainer = Color(0xFF7A3D00)
val DarkOnTertiaryContainer = Color(0xFFFFDCC2)
val DarkBackground = Color(0xFF080D24)
val DarkOnBackground = Color(0xFFECEEFF)
val DarkSurface = Color(0xFF0E1533)
val DarkOnSurface = Color(0xFFECEEFF)
val DarkSurfaceVariant = Color(0xFF1B2448)
val DarkOnSurfaceVariant = Color(0xFFB9C0E4)
val DarkOutline = Color(0xFF8189B0)
val DarkOutlineVariant = Color(0xFF343D65)
val DarkError = Color(0xFFFFB4AB)
val DarkOnError = Color(0xFF690005)
val DarkErrorContainer = Color(0xFF93000A)
val DarkOnErrorContainer = Color(0xFFFFDAD6)
val DarkSurfaceContainerLow = Color(0xFF111938)
val DarkSurfaceContainer = Color(0xFF151E41)
val DarkSurfaceContainerHigh = Color(0xFF1B254C)

/** Avatar colours used in the inbox. White initials remain legible on all of them. */
val AvatarPalette = listOf(
    Color(0xFF3D4FD6),
    Color(0xFF0E8F8A),
    Color(0xFFC96A12),
    Color(0xFF7A4DD6),
    Color(0xFFC2416E),
    Color(0xFF1B78C9),
)

data class CategoryTone(val content: Color, val container: Color)

/** Accessible category pill / banner colours for light and dark surfaces. */
fun categoryTone(category: TelaCategory, dark: Boolean): CategoryTone {
    return when (category) {
        TelaCategory.PERSONAL -> if (dark) CategoryTone(Color(0xFFB7C0FF), Color(0xFF283172))
        else CategoryTone(Color(0xFF3444C9), Color(0xFFE3E7FF))

        TelaCategory.OTP -> if (dark) CategoryTone(Color(0xFF72E8DA), Color(0xFF0A4A47))
        else CategoryTone(Color(0xFF0A6E69), Color(0xFFCDF4EF))

        TelaCategory.TRANSACTIONS -> if (dark) CategoryTone(Color(0xFF9CC6FF), Color(0xFF173B68))
        else CategoryTone(Color(0xFF155FAE), Color(0xFFD9EBFF))

        TelaCategory.PROMOTIONS -> if (dark) CategoryTone(Color(0xFFFFCE85), Color(0xFF5A3B00))
        else CategoryTone(Color(0xFF8A5200), Color(0xFFFFEBC9))

        TelaCategory.SPAM -> if (dark) CategoryTone(Color(0xFFFFB38F), Color(0xFF5E2A12))
        else CategoryTone(Color(0xFF9C4410), Color(0xFFFFE2D0))

        TelaCategory.FRAUD -> if (dark) CategoryTone(Color(0xFFFFB4AB), Color(0xFF6B1A1A))
        else CategoryTone(Color(0xFFB3261E), Color(0xFFFFDAD6))
    }
}
