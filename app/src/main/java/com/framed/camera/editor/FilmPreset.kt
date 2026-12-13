package com.framed.camera.editor

/**
 * Calibrated 4x5 Android ColorMatrix presets inspired by classic film stocks.
 */
enum class FilmPreset(
    val displayName: String,
    val colorMatrix: FloatArray
) {
    NATURAL(
        displayName = "Natural",
        colorMatrix = floatArrayOf(
            1f, 0f, 0f, 0f, 0f,
            0f, 1f, 0f, 0f, 0f,
            0f, 0f, 1f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
    ),
    PORTRA_400(
        displayName = "Portra 400",
        colorMatrix = floatArrayOf(
            1.08f, 0.04f, -0.02f, 0f, 6f,
            0.01f, 1.03f, 0.01f, 0f, 4f,
            -0.03f, 0.02f, 0.94f, 0f, 2f,
            0f, 0f, 0f, 1f, 0f
        )
    ),
    CINESTILL_800T(
        displayName = "800T",
        colorMatrix = floatArrayOf(
            0.96f, 0.00f, 0.06f, 0f, -4f,
            0.02f, 1.02f, 0.04f, 0f, 0f,
            0.05f, 0.04f, 1.12f, 0f, 8f,
            0f, 0f, 0f, 1f, 0f
        )
    ),
    ILFORD_HP5(
        displayName = "HP5 B&W",
        colorMatrix = floatArrayOf(
            0.33f, 0.59f, 0.08f, 0f, 2f,
            0.33f, 0.59f, 0.08f, 0f, 2f,
            0.33f, 0.59f, 0.08f, 0f, 2f,
            0f, 0f, 0f, 1f, 0f
        )
    ),
    FUJI_PRO_400H(
        displayName = "Pro 400H",
        colorMatrix = floatArrayOf(
            0.98f, 0.02f, 0.02f, 0f, 2f,
            0.02f, 1.06f, 0.02f, 0f, 5f,
            0.00f, 0.05f, 1.04f, 0f, 4f,
            0f, 0f, 0f, 1f, 0f
        )
    ),
    KODACHROME_64(
        displayName = "K-64",
        colorMatrix = floatArrayOf(
            1.14f, -0.04f, -0.02f, 0f, -6f,
            0.00f, 1.04f, -0.02f, 0f, -4f,
            -0.04f, -0.02f, 0.96f, 0f, -4f,
            0f, 0f, 0f, 1f, 0f
        )
    )
}
