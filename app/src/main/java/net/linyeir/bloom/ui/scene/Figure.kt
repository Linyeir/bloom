package net.linyeir.bloom.ui.scene

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import net.linyeir.bloom.ui.theme.BloomPalette

/**
 * The figure in style I (PLAN.md section 6), drawn from the two reference drawings in design/figure/.
 * Until the jointed puppet exists these are the only two poses, every other exercise shows the sun alone.
 */
enum class Pose {
    StretchingPalms, HighLunge;

    companion object {
        /** The drawing for a pose id from the content, or null while there is none. */
        fun of(id: String?): Pose? = when (id) {
            "stretching_palms" -> StretchingPalms
            "lunge" -> HighLunge
            else -> null
        }
    }
}

private enum class Tone { Outfit, OutfitFar, Skin, SkinFar, Hair, Seam, Lid, Mouth, Shade, Finger }

/** One shape in the 400 × 400 units of the drawings. [arm] parts are turned a little around the shoulder. */
private class Part(data: String, val tone: Tone, val stroke: Float? = null, val alpha: Float = 1f, val arm: Boolean = false) {
    val path: Path by lazy { PathParser().parsePathString(data).toPath() }
}

/** The arm behind the head, shared by both poses. */
private val farArm = listOf(
    Part("M216 140 C220 120 218 102 214 86 C211 72 208 58 206 46 L199 46 C201 60 203 74 205 90 C208 106 208 122 206 140 Z", Tone.SkinFar, arm = true),
)

/** Standing on both feet. */
private val standingLegs = listOf(
    Part("M222 214 C230 238 226 262 220 290 C224 312 220 332 216 350 L206 351 C206 330 204 312 202 292 C198 264 200 238 204 218 Z", Tone.OutfitFar),
    Part("M206 349 C202 355 198 358 194 360 L218 361 C219 356 218 351 216 349 Z", Tone.SkinFar),
    Part("M190 188 C186 198 185 210 186 222 C186 242 188 262 194 290 C196 304 197 326 200 348 L211 349 C214 330 220 314 220 298 C220 292 216 288 215 284 C220 268 225 252 227 238 C232 226 233 212 227 200 C224 194 221 190 219 188 Z", Tone.Outfit),
    Part("M199 290 Q206 288 213 288", Tone.Seam, stroke = 1.2f, alpha = 0.5f),
    Part("M200 347 C194 352 184 355 175 357 C171 358 171 362 175 362 L214 362 C215 357 213 351 211 347 Z", Tone.Skin),
)

/** High lunge: long step back, front knee bent. */
private val lungeLegs = listOf(
    Part("M222 262 C252 282 292 316 324 344 L316 357 C286 336 248 314 210 300 Z", Tone.OutfitFar),
    Part("M314 352 C317 346 325 345 330 351 C334 356 338 359 343 361 C345 363 343 364 339 364 L321 364 C317 361 314 357 314 352 Z", Tone.SkinFar),
    Part("M137 300 C135 318 137 336 140 351 L154 351 C156 338 161 326 161 314 C161 306 159 302 156 299 Z", Tone.Outfit),
    Part("M140 349 C134 354 124 357 116 359 C112 360 112 364 116 364 L157 364 C158 358 156 353 154 349 Z", Tone.Skin),
    Part("M199 260 C197 270 192 278 184 281 C170 284 158 284 148 285 C138 287 132 297 138 306 C148 311 166 307 184 307 C204 307 222 305 234 297 C243 289 243 272 233 259 Z", Tone.Outfit),
    Part("M146 292 Q144 299 146 305", Tone.Seam, stroke = 1.2f, alpha = 0.5f),
)

/** Neck, head, near arm and top, shared by both poses. */
private val upperBody = listOf(
    Part("M189 189 L219 187 L220 194 L188 196 Z", Tone.Seam, alpha = 0.35f),
    Part("M192 162 C189 170 188 180 189 190 L219 188 C218 178 216 170 214 162 Z", Tone.Skin),
    Part("M196 104 C197 110 197 116 195 122 C192 126 190 130 189 136 L214 136 C213 128 210 122 208 118 C207 112 207 108 207 104 Z", Tone.Skin),
    Part("M206 80 C196 76 186 80 184 90 C183 94 181 96 179 99 C178 101 180 102 182 102 C182 104 182 106 184 107 C183 109 184 111 186 111 C190 114 196 113 200 110 C205 106 212 100 212 92 C212 86 210 82 206 80 Z", Tone.Skin),
    Part("M186 92 Q189 94 192 92", Tone.Lid, stroke = 1.3f),
    Part("M182 105 Q184 106 186 105", Tone.Mouth, stroke = 1.4f),
    Part("M184 88 C184 78 194 72 204 74 C214 76 220 86 216 98 C214 104 210 108 206 110 C206 102 204 96 200 92 C196 88 190 87 184 88 Z", Tone.Hair),
    Part("M206.5 74 a8.5 8.5 0 1 0 17 0 a8.5 8.5 0 1 0 -17 0 Z", Tone.Hair),
    Part("M198 97 a3 4.2 0 1 0 6 0 a3 4.2 0 1 0 -6 0 Z", Tone.Shade),
    Part("M215 140 C219 128 219 114 216 102 C213 86 210 70 208 58 C207 54 207 50 207 46 L197 46 C197 52 198 60 199 70 C201 86 203 100 203 112 C203 122 200 130 198 138 C202 146 212 148 215 140 Z", Tone.Skin, arm = true),
    Part("M205 104 C207 92 207 80 205 70", Tone.Shade, stroke = 1.2f, alpha = 0.45f, arm = true),
    Part("M197.5 48 C196 40 196 32 198 26 C199 21 201.5 19.5 203 21 C205.5 25 207 36 206.5 48 Z", Tone.Skin, arm = true),
    Part("M201.5 23 C201 30 201 38 202 46", Tone.Finger, stroke = 0.9f, alpha = 0.7f, arm = true),
    Part("M190 132 C186 140 182 146 180 154 C179 164 184 170 191 171 L216 171 C219 158 220 146 217 136 C211 131 200 130 190 132 Z", Tone.Outfit),
    Part("M190 167 L216 167 L216 172 L190 172 Z", Tone.Seam, alpha = 0.4f),
)

private const val FLOOR = 361f

/** Draws [pose] standing on [floor] with its middle at [x]. [scale] is pixels per unit of the drawings. */
fun DrawScope.figure(pose: Pose, palette: BloomPalette, x: Float, floor: Float, scale: Float) {
    val (middle, matX, matWidth) = when (pose) {
        Pose.StretchingPalms -> Triple(203f, 106f, 208f)
        Pose.HighLunge -> Triple(220f, 92f, 256f)
    }
    withTransform({
        translate(x - middle * scale, floor + 2 * scale - FLOOR * scale)
        scale(scale, scale, Offset.Zero)
    }) {
        drawRoundRect(palette.light, Offset(matX, 358f), Size(matWidth, 7f), CornerRadius(3.5f))
        when (pose) {
            Pose.StretchingPalms -> {
                parts(farArm, palette)
                parts(standingLegs, palette)
                parts(upperBody, palette)
            }
            Pose.HighLunge -> {
                parts(lungeLegs, palette)
                withTransform({ translate(10f, 72f) }) {
                    parts(farArm, palette)
                    parts(upperBody, palette)
                }
            }
        }
    }
}

private fun DrawScope.parts(parts: List<Part>, palette: BloomPalette) = parts.forEach { part ->
    if (part.arm) withTransform({ rotate(-6f, Offset(208f, 140f)) }) { shape(part, palette) } else shape(part, palette)
}

private fun DrawScope.shape(part: Part, palette: BloomPalette) {
    val brush = brush(part, palette)
    val style = part.stroke
    if (style == null) drawPath(part.path, brush, part.alpha)
    else drawPath(part.path, brush, part.alpha, Stroke(style, cap = StrokeCap.Round))
}

private fun brush(part: Part, palette: BloomPalette): Brush {
    val (light, mid, dark) = palette.outfit
    fun diagonal(vararg stops: Pair<Float, Color>): Brush {
        val b = part.path.getBounds()
        return Brush.linearGradient(*stops, start = b.topLeft, end = b.bottomRight)
    }
    return when (part.tone) {
        Tone.Outfit -> diagonal(0f to light, 0.55f to mid, 1f to dark)
        Tone.OutfitFar -> diagonal(0f to mid, 1f to dark)
        Tone.Skin -> diagonal(0f to Color(0xFFFAD9C6), 1f to Color(0xFFE9A891))
        Tone.SkinFar -> diagonal(0f to Color(0xFFEDB59E), 1f to Color(0xFFD88F78))
        Tone.Hair -> SolidColor(Color(0xFF3A2D5C))
        Tone.Seam -> SolidColor(dark)
        Tone.Lid -> SolidColor(Color(0xFFB87A68))
        Tone.Mouth -> SolidColor(Color(0xFFC97C6E))
        Tone.Shade -> SolidColor(Color(0xFFE9A891))
        Tone.Finger -> SolidColor(Color(0xFFD88F78))
    }
}
