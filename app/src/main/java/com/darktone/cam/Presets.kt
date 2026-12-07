package com.darktone.cam

/** Un preset: los mismos valores que la version web, campo por campo. */
data class Preset(
    val nombre: String,
    val grupo: Boolean = false,
    val exposure: Float = 0f,
    val contrast: Float = 0f,
    val highlights: Float = 0f,
    val shadows: Float = 0f,
    val whites: Float = 0f,
    val blacks: Float = 0f,
    val temp: Float = 0f,
    val tint: Float = 0f,
    val sat: Float = 0f,
    val vib: Float = 0f,
    val fade: Float = 0f,
    val vignette: Float = 0f,
    val grain: Float = 0f,
    val sharp: Float = 0.35f,
    val clarity: Float = 0f,
    val denoise: Float = 0f,
    val hdr: Float = 0f,
    val roll: Float = 0f,
    val gamut: Float = 0f,
    val bloom: Float = 0f,
    val mist: Float = 0f,
    val ca: Float = 0f,
    val dof: Float = 0f,
    val shR: Float = 0f, val shG: Float = 0f, val shB: Float = 0f,
    val hlR: Float = 0f, val hlG: Float = 0f, val hlB: Float = 0f
)

object Presets {

    class Categoria(val nombre: String, val presets: List<Preset>)

    /** Las categorias salen de los propios separadores de la lista. */
    val categorias: List<Categoria> by lazy {
        val fuera = ArrayList<Categoria>()
        var titulo = "ESENCIALES"
        var actual = ArrayList<Preset>()
        for (p in lista) {
            if (p.grupo) {
                if (actual.isNotEmpty()) fuera.add(Categoria(titulo, actual))
                titulo = p.nombre.replace("─", "").trim()
                actual = ArrayList()
            } else actual.add(p)
        }
        if (actual.isNotEmpty()) fuera.add(Categoria(titulo, actual))
        fuera
    }

    val lista: List<Preset> = listOf(
    Preset("Original", sharp = 0.25f),
    Preset("iPhone Natural", exposure = 0.04f, contrast = 0.07f, highlights = -0.12f, shadows = 0.06f, whites = 0.05f, temp = 0.02f, vib = 0.1f, sharp = 0.55f, clarity = 0.18f, denoise = 0.25f, hdr = 0.38f, roll = 0.22f, gamut = 0.2f),
    Preset("iPhone Vivid", exposure = 0.03f, contrast = 0.15f, highlights = -0.16f, shadows = 0.04f, whites = 0.06f, blacks = -0.06f, temp = 0.015f, sat = 0.04f, vib = 0.2f, sharp = 0.68f, clarity = 0.26f, denoise = 0.25f, hdr = 0.44f, roll = 0.2f, gamut = 0.42f),
    Preset("iPhone Warm", exposure = 0.02f, contrast = 0.1f, highlights = -0.14f, shadows = 0.05f, temp = 0.1f, tint = 0.03f, vib = 0.14f, sharp = 0.58f, clarity = 0.2f, denoise = 0.25f, hdr = 0.36f, roll = 0.24f, gamut = 0.26f, hlR = 0.014f, hlG = 0.006f, hlB = -0.012f),
    Preset("Story Clean", exposure = 0.05f, contrast = 0.1f, highlights = -0.08f, shadows = 0.05f, whites = 0.09f, blacks = -0.06f, temp = 0.02f, vib = 0.16f, sharp = 0.55f, clarity = 0.16f, denoise = 0.22f, hdr = 0.3f, roll = 0.16f, gamut = 0.18f),
    Preset("iPhone Dark", exposure = -0.4f, contrast = 0.2f, highlights = -0.34f, shadows = -0.18f, blacks = -0.14f, temp = -0.04f, sat = -0.1f, vib = 0.16f, fade = 0.04f, vignette = 0.28f, grain = 0.04f, sharp = 0.62f, clarity = 0.22f, denoise = 0.35f, hdr = 0.3f, roll = 0.3f, gamut = 0.24f, shR = -0.028f, shG = 0.004f, shB = 0.02f),
    Preset("Dark Tone", exposure = -0.42f, contrast = 0.22f, highlights = -0.38f, shadows = -0.26f, blacks = -0.16f, temp = -0.05f, sat = -0.14f, vib = 0.1f, fade = 0.05f, vignette = 0.3f, grain = 0.045f, sharp = 0.58f, clarity = 0.2f, denoise = 0.35f, shR = -0.03f, shG = 0.004f, shB = 0.02f),
    Preset("Low Exposure", exposure = -0.85f, contrast = 0.16f, highlights = -0.25f, shadows = -0.3f, blacks = -0.12f, temp = -0.03f, sat = -0.08f, fade = 0.03f, vignette = 0.34f, grain = 0.05f, sharp = 0.52f, clarity = 0.16f, denoise = 0.45f),
    Preset("Warm Dark", exposure = -0.55f, contrast = 0.19f, highlights = -0.08f, shadows = -0.16f, whites = -0.25f, blacks = 0.12f, temp = 0.12f, sat = -0.22f, vib = 0.14f, fade = 0.02f, vignette = 0.22f, grain = 0.04f, sharp = 0.55f, clarity = 0.16f, denoise = 0.4f, roll = 0.75f, gamut = 0.1f, shR = 0.01f, shG = 0.004f, shB = -0.014f, hlR = 0.026f, hlG = 0.004f, hlB = -0.03f),
    Preset("Matcha", exposure = -0.3f, contrast = 0.18f, highlights = -0.3f, shadows = -0.18f, temp = -0.12f, tint = -0.1f, sat = -0.1f, vib = 0.18f, fade = 0.06f, vignette = 0.26f, grain = 0.04f, sharp = 0.55f, clarity = 0.2f, denoise = 0.3f, shR = -0.034f, shG = 0.016f, shB = -0.006f),
    Preset("Brown Sugar", exposure = -0.28f, contrast = 0.2f, highlights = -0.32f, shadows = -0.2f, blacks = -0.1f, temp = 0.14f, tint = 0.03f, sat = -0.12f, vib = 0.12f, fade = 0.07f, vignette = 0.28f, grain = 0.05f, sharp = 0.55f, clarity = 0.18f, denoise = 0.3f, shR = 0.012f, shG = -0.004f, shB = -0.026f, hlR = 0.02f, hlG = 0.008f, hlB = -0.014f),
    Preset("Cinema", exposure = -0.35f, contrast = 0.26f, highlights = -0.4f, shadows = -0.22f, blacks = -0.14f, sat = -0.06f, vib = 0.16f, fade = 0.08f, vignette = 0.32f, grain = 0.055f, sharp = 0.58f, clarity = 0.24f, denoise = 0.3f, roll = 0.35f, bloom = 0.18f, mist = 0.2f, ca = 0.08f, shR = -0.034f, shB = 0.03f, hlR = 0.026f, hlG = 0.01f, hlB = -0.02f),
    Preset("Nítido 4K", exposure = -0.12f, contrast = 0.16f, highlights = -0.18f, shadows = -0.08f, whites = 0.06f, blacks = -0.08f, sat = -0.04f, vib = 0.14f, vignette = 0.12f, sharp = 1.05f, clarity = 0.34f, denoise = 0.2f, hdr = 0.22f, roll = 0.32f, gamut = 0.14f),
    Preset("Clean Dark", exposure = -0.38f, contrast = 0.12f, highlights = -0.22f, shadows = -0.16f, blacks = -0.1f, temp = -0.04f, sat = -0.06f, vib = 0.08f, vignette = 0.18f, grain = 0.02f, sharp = 0.62f, clarity = 0.18f, denoise = 0.3f),
    Preset("Night Out", exposure = -0.55f, contrast = 0.3f, highlights = -0.45f, shadows = -0.28f, blacks = -0.2f, temp = -0.08f, sat = -0.05f, vib = 0.22f, fade = 0.04f, vignette = 0.4f, grain = 0.075f, sharp = 0.5f, clarity = 0.14f, denoise = 0.6f, hdr = 0.25f, roll = 0.38f, shR = -0.03f, shG = -0.006f, shB = 0.034f),
    Preset("── ORGÁNICO ──", grupo = true),
    Preset("Orgánico", exposure = -0.10f, contrast = 0.18f, highlights = -0.05f, shadows = -0.14f,
        whites = 0.04f, blacks = -0.14f, temp = 0.07f, sat = -0.30f, vib = 0.20f,
        vignette = 0.08f, grain = 0.025f, roll = 0.15f, hdr = 0.26f, clarity = 0.14f,
        denoise = 0.25f, gamut = 0.09f, sharp = 0.55f,
        shR = 0.006f, shG = 0.001f, shB = -0.006f, hlR = 0.065f, hlG = -0.006f, hlB = -0.058f),
    Preset("Luz Cálida", exposure = -0.04f, contrast = 0.16f, highlights = 0.0f, shadows = -0.12f,
        whites = 0.08f, blacks = -0.16f, temp = 0.10f, sat = -0.24f, vib = 0.22f,
        vignette = 0.06f, grain = 0.02f, roll = 0.12f, hdr = 0.24f, clarity = 0.12f,
        denoise = 0.22f, gamut = 0.12f, sharp = 0.52f, bloom = 0.18f,
        shR = 0.004f, shB = -0.004f, hlR = 0.072f, hlG = -0.004f, hlB = -0.064f),
    Preset("Terracota", exposure = -0.12f, contrast = 0.14f, highlights = -0.10f, shadows = -0.10f,
        blacks = -0.12f, temp = 0.12f, tint = 0.02f, sat = -0.14f, vib = 0.20f,
        vignette = 0.10f, grain = 0.03f, roll = 0.25f, hdr = 0.22f, clarity = 0.16f,
        denoise = 0.26f, gamut = 0.18f, sharp = 0.55f,
        shR = 0.012f, shG = -0.002f, shB = -0.010f, hlR = 0.058f, hlG = -0.004f, hlB = -0.054f),
    Preset("Sombra Suave", exposure = -0.08f, contrast = 0.20f, highlights = -0.04f, shadows = -0.16f,
        whites = 0.05f, blacks = -0.18f, temp = 0.04f, sat = -0.32f, vib = 0.16f,
        vignette = 0.06f, grain = 0.02f, roll = 0.14f, hdr = 0.30f, clarity = 0.18f,
        denoise = 0.28f, gamut = 0.08f, sharp = 0.58f,
        shR = 0.004f, shB = -0.004f, hlR = 0.040f, hlG = -0.003f, hlB = -0.036f),
    Preset("── ESTILOS iPHONE 17 ──", grupo = true),
    Preset("Vibrant", contrast = 0.14f, highlights = -0.14f, whites = 0.05f, vib = 0.25f, sharp = 0.6f, clarity = 0.2f, denoise = 0.22f, hdr = 0.35f, roll = 0.2f, gamut = 0.45f),
    Preset("Luminous", exposure = 0.15f, contrast = 0.04f, highlights = -0.1f, shadows = 0.15f, temp = 0.03f, tint = -0.05f, vib = 0.14f, fade = 0.06f, sharp = 0.5f, clarity = 0.12f, denoise = 0.25f, hdr = 0.34f, roll = 0.2f, gamut = 0.22f, shR = 0.01f, shG = -0.006f, shB = 0.006f, hlR = 0.02f, hlG = -0.004f, hlB = 0.012f),
    Preset("Dramatic", exposure = -0.15f, contrast = 0.34f, highlights = -0.2f, shadows = -0.24f, blacks = -0.26f, sat = -0.05f, vib = 0.18f, vignette = 0.2f, sharp = 0.62f, clarity = 0.3f, denoise = 0.28f, hdr = 0.22f, roll = 0.26f, gamut = 0.18f, shR = -0.016f, shG = 0.002f, shB = 0.016f),
    Preset("Quiet", contrast = 0.02f, highlights = -0.15f, shadows = 0.08f, temp = 0.08f, sat = -0.28f, vib = 0.05f, fade = 0.1f, sharp = 0.48f, clarity = 0.1f, denoise = 0.3f, hdr = 0.26f, roll = 0.3f, hlR = 0.022f, hlG = 0.006f, hlB = -0.026f),
    Preset("Cozy", contrast = 0.12f, highlights = -0.16f, shadows = -0.05f, temp = 0.18f, tint = 0.02f, vib = 0.2f, sharp = 0.55f, clarity = 0.18f, denoise = 0.25f, hdr = 0.28f, roll = 0.26f, gamut = 0.28f, shR = 0.02f, shB = -0.02f, hlR = 0.045f, hlG = 0.008f, hlB = -0.05f),
    Preset("Ethereal", exposure = 0.1f, highlights = -0.18f, shadows = 0.12f, temp = -0.12f, tint = -0.04f, sat = -0.15f, vib = 0.08f, fade = 0.12f, sharp = 0.46f, clarity = 0.08f, denoise = 0.32f, hdr = 0.3f, roll = 0.28f, shR = -0.012f, shG = 0.004f, shB = 0.022f, hlR = -0.01f, hlG = 0.002f, hlB = 0.018f),
    Preset("Bright", exposure = 0.12f, contrast = 0.16f, highlights = -0.22f, shadows = 0.12f, whites = 0.04f, vib = 0.2f, sharp = 0.58f, clarity = 0.18f, denoise = 0.22f, hdr = 0.42f, roll = 0.3f, gamut = 0.26f),
    Preset("Muted B&W", contrast = 0.05f, highlights = -0.15f, shadows = 0.1f, sat = -1.0f, fade = 0.14f, grain = 0.05f, sharp = 0.5f, clarity = 0.12f, denoise = 0.3f, roll = 0.3f),
    Preset("Stark B&W", contrast = 0.42f, highlights = -0.25f, shadows = -0.2f, blacks = -0.28f, sat = -1.0f, vignette = 0.18f, grain = 0.04f, sharp = 0.65f, clarity = 0.3f, denoise = 0.25f),
    Preset("── CINE ──", grupo = true),
    Preset("Teal Night", exposure = -0.65f, contrast = 0.3f, highlights = -0.35f, shadows = -0.3f, blacks = -0.22f, temp = -0.1f, tint = 0.02f, sat = -0.18f, vib = 0.2f, fade = 0.02f, vignette = 0.38f, grain = 0.05f, sharp = 0.55f, clarity = 0.18f, denoise = 0.5f, hdr = 0.2f, roll = 0.4f, gamut = 0.15f, bloom = 0.2f, mist = 0.24f, shR = -0.03f, shG = 0.008f, shB = 0.028f, hlR = -0.022f, hlG = 0.004f, hlB = 0.02f),
    Preset("Golden Hour", exposure = -0.1f, contrast = 0.26f, highlights = -0.22f, shadows = -0.1f, whites = 0.04f, blacks = -0.16f, temp = 0.12f, sat = -0.02f, vib = 0.22f, vignette = 0.22f, grain = 0.03f, sharp = 0.58f, clarity = 0.22f, denoise = 0.25f, hdr = 0.25f, roll = 0.45f, gamut = 0.22f, shR = -0.004f, shB = 0.006f, hlR = 0.04f, hlG = 0.002f, hlB = -0.048f),
    Preset("Pro Mist", exposure = -0.18f, contrast = 0.16f, highlights = -0.26f, shadows = -0.1f, blacks = -0.08f, temp = -0.03f, sat = -0.08f, vib = 0.16f, fade = 0.04f, vignette = 0.24f, grain = 0.04f, sharp = 0.52f, clarity = 0.1f, denoise = 0.3f, roll = 0.35f, gamut = 0.14f, bloom = 0.22f, mist = 0.48f, ca = 0.1f, shR = -0.018f, shG = 0.002f, shB = 0.016f),
    Preset("Halación 35mm", exposure = -0.22f, contrast = 0.2f, highlights = -0.3f, shadows = -0.12f, blacks = -0.1f, temp = 0.1f, sat = -0.06f, vib = 0.18f, fade = 0.06f, vignette = 0.3f, grain = 0.08f, sharp = 0.5f, clarity = 0.12f, denoise = 0.32f, roll = 0.32f, gamut = 0.16f, bloom = 0.58f, mist = 0.18f, ca = 0.16f, shR = 0.012f, shG = -0.002f, shB = -0.014f, hlR = 0.03f, hlG = 0.006f, hlB = -0.034f),
    Preset("Retrato f/1.4", exposure = -0.08f, contrast = 0.14f, highlights = -0.2f, shadows = -0.06f, blacks = -0.1f, temp = 0.06f, vib = 0.18f, vignette = 0.26f, grain = 0.03f, sharp = 0.62f, clarity = 0.18f, denoise = 0.26f, hdr = 0.24f, roll = 0.3f, gamut = 0.18f, mist = 0.16f, ca = 0.14f, dof = 0.62f, hlR = 0.018f, hlG = 0.004f, hlB = -0.02f),
    Preset("Film Neutral", exposure = -0.05f, contrast = 0.06f, highlights = -0.18f, shadows = 0.1f, blacks = -0.04f, temp = 0.03f, sat = -0.4f, vib = 0.1f, fade = 0.14f, vignette = 0.16f, grain = 0.06f, sharp = 0.5f, clarity = 0.12f, denoise = 0.35f, roll = 0.5f, shR = 0.012f, shG = -0.006f, shB = -0.004f),
    Preset("── RETRO ──", grupo = true),
    Preset("Ámbar Noche", exposure = -0.3f, contrast = 0.24f, highlights = -0.25f, shadows = -0.12f, blacks = -0.1f, temp = 0.22f, tint = 0.04f, sat = -0.05f, vib = 0.25f, fade = 0.05f, vignette = 0.32f, grain = 0.07f, sharp = 0.55f, clarity = 0.2f, denoise = 0.4f, roll = 0.4f, shR = 0.026f, shB = -0.028f, hlR = 0.06f, hlG = 0.016f, hlB = -0.085f),
    Preset("Warm Faded", exposure = 0.02f, contrast = 0.11f, highlights = -0.16f, shadows = -0.04f, whites = -0.26f, blacks = 0.02f, temp = 0.06f, vib = 0.2f, fade = 0.17f, vignette = 0.1f, grain = 0.05f, sharp = 0.5f, clarity = 0.12f, denoise = 0.28f, roll = 0.04f, gamut = 0.16f, shR = 0.016f, shG = -0.003f, shB = -0.014f, hlR = 0.034f, hlG = 0.008f, hlB = -0.042f),
    Preset("Retro 90s", contrast = 0.08f, highlights = -0.2f, shadows = 0.08f, temp = 0.1f, tint = -0.04f, sat = -0.12f, vib = 0.08f, fade = 0.2f, vignette = 0.26f, grain = 0.11f, sharp = 0.42f, clarity = 0.08f, denoise = 0.3f, roll = 0.45f, shR = -0.01f, shG = 0.018f, shB = -0.004f, hlR = 0.03f, hlG = 0.014f, hlB = -0.02f),
    Preset("── B&N ──", grupo = true),
    Preset("B&N Dark", exposure = -0.35f, contrast = 0.32f, highlights = -0.35f, shadows = -0.25f, blacks = -0.18f, sat = -1.0f, fade = 0.06f, vignette = 0.34f, grain = 0.08f, sharp = 0.75f, clarity = 0.28f, denoise = 0.3f),
    )
}
