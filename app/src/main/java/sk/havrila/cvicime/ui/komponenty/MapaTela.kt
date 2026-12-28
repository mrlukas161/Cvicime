package sk.havrila.cvicime.ui.komponenty

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import sk.havrila.cvicime.data.model.Partia

/**
 * Mapa svalov: postava spredu a zozadu, zaťažené partie sú vyfarbené podľa sýtosti 0..1.
 * Vlastná kresba (vektor v kóde), polovica tela sa zrkadlí. Plátno jednej postavy je 200 × 400.
 */
private object Telo {
    private fun cesta(d: String): Path = PathParser().parsePathString(d).toPath()

    val obrys = cesta(
        "M100,54 L107,54 C108,62 112,67 124,71 C140,74 152,82 157,98 C161,114 163,134 168,154 C175,176 180,200 182,220 " +
            "C186,232 186,244 181,251 C176,254 171,249 170,240 C168,232 169,226 168,220 C163,200 156,182 152,166 " +
            "C147,150 143,136 140,124 C139,144 133,158 133,172 C134,190 142,202 144,220 C148,246 143,276 136,298 " +
            "C142,318 139,342 130,370 C131,380 136,386 137,392 C130,396 116,396 112,391 C112,382 114,376 113,368 " +
            "C108,344 108,320 112,300 C109,274 104,250 101,226 L100,226 Z"
    )

    private const val RAMENO = "M126,75 C140,76 151,85 154,99 C156,107 156,112 155,115 C148,113 142,106 138,97 C135,89 131,81 126,75 Z"
    private const val PREDLAKTIE = "M154,160 C159,155 164,156 167,160 C173,180 177,200 179,217 L171,218 C166,198 159,180 154,160 Z"
    private const val PAZA = "M142,111 C147,116 152,118 157,118 C159,130 162,142 164,152 C160,154 156,154 153,157 C149,144 143,128 142,111 Z"

    val predok: List<Pair<Partia, Path>> = listOf(
        Partia.RAMENA to RAMENO,
        Partia.HRUDNIK to "M102,80 C110,74 119,74 125,78 C131,85 135,94 138,102 C138,110 134,116 127,118 C117,121 107,119 102,114 Z",
        Partia.BICEPS to PAZA,
        Partia.PREDLAKTIA to PREDLAKTIE,
        Partia.STRED to "M102,121 C107,123 111,123 115,122 L115,138 L102,138 Z",
        Partia.STRED to "M102,141 L115,141 L115,158 L102,158 Z",
        Partia.STRED to "M102,161 L115,161 L116,180 L102,180 Z",
        Partia.STRED to "M102,183 L116,183 C116,198 110,210 102,219 Z",
        Partia.STRED to "M118,122 C126,121 132,119 136,116 C136,136 130,152 129,170 C129,180 133,190 136,198 C130,201 124,204 119,208 Z",
        Partia.STEHNA to "M106,226 C114,214 128,206 138,205 C143,224 142,256 134,286 C130,294 118,294 115,286 C111,264 107,244 106,226 Z",
        Partia.LYTKA to "M126,304 C135,310 136,330 128,358 C122,362 118,356 117,346 C116,330 118,314 126,304 Z",
    ).map { it.first to cesta(it.second) }

    val zadok: List<Pair<Partia, Path>> = listOf(
        Partia.CHRBAT to "M102,58 L106,60 C108,69 116,74 123,76 C120,88 112,100 102,108 Z",
        Partia.CHRBAT to "M125,80 C132,90 136,104 138,118 C137,138 130,152 126,168 C118,160 108,150 102,146 L102,112 C113,104 121,94 125,80 Z",
        Partia.CHRBAT to "M102,151 C110,157 118,164 125,172 L122,190 L102,192 Z",
        Partia.RAMENA to RAMENO,
        Partia.TRICEPS to PAZA,
        Partia.PREDLAKTIA to PREDLAKTIE,
        Partia.ZADOK to "M102,197 C114,192 128,192 136,200 C143,212 142,228 134,234 C122,240 108,238 102,230 Z",
        Partia.HAMSTRINGY to "M106,241 C116,245 128,244 138,238 C141,258 138,276 133,290 C128,296 119,296 115,290 C111,272 107,256 106,241 Z",
        Partia.LYTKA to "M115,302 C121,297 129,297 134,303 C140,320 136,340 129,356 C124,361 118,360 115,353 C110,336 110,318 115,302 Z",
    ).map { it.first to cesta(it.second) }
}

/** Šírka : výška oboch postáv vedľa seba. */
private const val POMER = 0.98f

@Composable
fun MapaTela(
    /** partia -> sýtosť 0..1; chýbajúca = nezaťažená */
    intenzity: Map<Partia, Float>,
    modifier: Modifier = Modifier,
    farba: Color = MaterialTheme.colorScheme.primary,
    popis: String = "Mapa svalov",
) {
    var odhalene by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { odhalene = true }
    val nabeh by animateFloatAsState(if (odhalene) 1f else 0f, tween(700, easing = FastOutSlowInEasing), label = "mapaTela")
    val zaklad = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    val sval = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f).compositeOver(MaterialTheme.colorScheme.surfaceContainerLow)
    val nazvy = intenzity.entries.filter { it.value > 0f }.sortedByDescending { it.value }.joinToString(", ") { it.key.nazov }
    Canvas(
        modifier
            .aspectRatio(POMER)
            .semantics { contentDescription = if (nazvy.isEmpty()) "$popis: nič zaťažené" else "$popis: $nazvy" }
    ) {
        val m = size.height / 400f
        // Postava má kresbu od 14 do 186; medzi postavami ostáva malá medzera.
        postava(Telo.predok, m, -10f * m, intenzity, nabeh, farba, zaklad, sval)
        postava(Telo.zadok, m, size.width - 190f * m, intenzity, nabeh, farba, zaklad, sval)
    }
}

private fun DrawScope.postava(
    svaly: List<Pair<Partia, Path>>,
    mierka: Float,
    posunX: Float,
    intenzity: Map<Partia, Float>,
    nabeh: Float,
    farba: Color,
    zaklad: Color,
    sval: Color,
) = translate(left = posunX) {
    scale(mierka, mierka, pivot = Offset.Zero) {
        drawOval(zaklad, topLeft = Offset(83f, 8f), size = Size(34f, 43f))
        for (strana in listOf(1f, -1f)) scale(strana, 1f, pivot = Offset(100f, 0f)) {
            drawPath(Telo.obrys, zaklad)
            for ((partia, cesta) in svaly) {
                drawPath(cesta, lerp(sval, farba, (intenzity[partia] ?: 0f).coerceIn(0f, 1f) * nabeh))
            }
        }
    }
}
