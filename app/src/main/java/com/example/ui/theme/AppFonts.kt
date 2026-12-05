package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.example.R

/** Tipos de letra de la app (incluidos en el APK; no dependen de internet ni de Google Play). */
enum class AppFont(val id: Int, val label: String, val family: FontFamily?) {
    DEFAULT(0, "Predeterminada", null),
    POPPINS(1, "Poppins", family(R.font.poppins_regular, R.font.poppins_medium, R.font.poppins_semibold, R.font.poppins_bold)),
    NUNITO(2, "Nunito", family(R.font.nunito_regular, R.font.nunito_medium, R.font.nunito_semibold, R.font.nunito_bold)),
    OUTFIT(3, "Outfit", family(R.font.outfit_regular, R.font.outfit_medium, R.font.outfit_semibold, R.font.outfit_bold)),
    LORA(4, "Lora", family(R.font.lora_regular, R.font.lora_medium, R.font.lora_semibold, R.font.lora_bold));

    companion object {
        fun fromId(id: Int): AppFont = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

private fun family(regular: Int, medium: Int, semibold: Int, bold: Int) = FontFamily(
    Font(regular, FontWeight.Normal),
    Font(medium, FontWeight.Medium),
    Font(semibold, FontWeight.SemiBold),
    Font(bold, FontWeight.Bold)
)

/** La tipografía base con la familia elegida aplicada a todos los estilos. */
fun typographyFor(font: AppFont): Typography {
    val f = font.family ?: return Typography
    fun TextStyle.w() = copy(fontFamily = f)
    return Typography.copy(
        displayLarge = Typography.displayLarge.w(), displayMedium = Typography.displayMedium.w(), displaySmall = Typography.displaySmall.w(),
        headlineLarge = Typography.headlineLarge.w(), headlineMedium = Typography.headlineMedium.w(), headlineSmall = Typography.headlineSmall.w(),
        titleLarge = Typography.titleLarge.w(), titleMedium = Typography.titleMedium.w(), titleSmall = Typography.titleSmall.w(),
        bodyLarge = Typography.bodyLarge.w(), bodyMedium = Typography.bodyMedium.w(), bodySmall = Typography.bodySmall.w(),
        labelLarge = Typography.labelLarge.w(), labelMedium = Typography.labelMedium.w(), labelSmall = Typography.labelSmall.w()
    )
}
