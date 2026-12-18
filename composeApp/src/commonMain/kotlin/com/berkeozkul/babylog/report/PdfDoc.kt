package com.berkeozkul.babylog.report

/** A4 (595 × 842 pt) sayfaları için platformdan bağımsız çizim listesi. y aşağı doğru artar; metin y = taban çizgisi. */
sealed interface PdfOp {
    /** weight: 400 normal, 500 orta, 600 yarı kalın, 700 kalın. Sayılar her zaman tabular figures ile yazılır. */
    data class Text(
        val x: Float, val y: Float, val text: String, val size: Float, val bold: Boolean = false, val color: Long = 0xFF202522,
        val alignRight: Boolean = false, val weight: Int = if (bold) 700 else 400, val center: Boolean = false,
    ) : PdfOp
    data class Line(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val width: Float, val color: Long, val dashed: Boolean = false) : PdfOp
    data class Poly(val points: List<Pair<Float, Float>>, val width: Float, val color: Long, val dashed: Boolean = false) : PdfOp
    /** Dolu çokgen (alan grafiği). */
    data class Fill(val points: List<Pair<Float, Float>>, val color: Long) : PdfOp
    data class Dot(val x: Float, val y: Float, val r: Float, val color: Long) : PdfOp
    /** Çember yayı (halka grafiği); açılar derece, 0 = saat 3, saat yönünde. */
    data class Arc(val cx: Float, val cy: Float, val r: Float, val startDeg: Float, val sweepDeg: Float, val width: Float, val color: Long) : PdfOp
    /** Dikdörtgen: fill = true ise dolu, değilse `stroke` kalınlığında çerçeve; r köşe yarıçapı. */
    /** Fotoğraf: dosya yolundaki resim kutuya ortalanıp kırpılarak (aspect fill) çizilir. */
    data class Image(val x: Float, val y: Float, val w: Float, val h: Float, val path: String) : PdfOp
    data class Rect(val x: Float, val y: Float, val w: Float, val h: Float, val color: Long, val fill: Boolean = true, val stroke: Float = 0.5f, val r: Float = 0f, val dashed: Boolean = false) : PdfOp
}

/**
 * Çok sayfalı belge. [fonts]: ağırlık → TTF baytları (Source Sans 3); boşsa platform yazı tipi kullanılır.
 */
class PdfDoc(val pages: List<List<PdfOp>>, val fonts: Map<Int, ByteArray> = emptyMap()) {
    constructor(ops: List<PdfOp>) : this(listOf(ops))
    val ops: List<PdfOp> get() = pages.firstOrNull().orEmpty()
    fun withFonts(f: Map<Int, ByteArray>) = PdfDoc(pages, f)
    companion object { const val W = 595f; const val H = 842f }
}

/** Satır satır yerleşim yapan küçük yardımcı. */
class PdfBuilder {
    val ops = mutableListOf<PdfOp>()
    fun text(x: Float, y: Float, s: String, size: Float, bold: Boolean = false, color: Long = 0xFF202522, right: Boolean = false, weight: Int = if (bold) 700 else 400, center: Boolean = false) {
        ops += PdfOp.Text(x, y, s, size, weight >= 600, color, right, weight, center)
    }
    fun line(x1: Float, y1: Float, x2: Float, y2: Float, w: Float = 0.9f, color: Long = 0xFFCCCCCC, dashed: Boolean = false) { ops += PdfOp.Line(x1, y1, x2, y2, w, color, dashed) }
    fun rect(x: Float, y: Float, w: Float, h: Float, color: Long, fill: Boolean = true, stroke: Float = 0.5f, r: Float = 0f, dashed: Boolean = false) { ops += PdfOp.Rect(x, y, w, h, color, fill, stroke, r, dashed) }
    fun poly(pts: List<Pair<Float, Float>>, w: Float, color: Long, dashed: Boolean = false) { if (pts.size > 1) ops += PdfOp.Poly(pts, w, color, dashed) }
    fun fill(pts: List<Pair<Float, Float>>, color: Long) { if (pts.size > 2) ops += PdfOp.Fill(pts, color) }
    fun dot(x: Float, y: Float, r: Float, color: Long) { ops += PdfOp.Dot(x, y, r, color) }
    fun arc(cx: Float, cy: Float, r: Float, start: Float, sweep: Float, w: Float, color: Long) { if (sweep > 0.1f) ops += PdfOp.Arc(cx, cy, r, start, sweep, w, color) }
    fun image(x: Float, y: Float, w: Float, h: Float, path: String) { ops += PdfOp.Image(x, y, w, h, path) }
    fun build() = PdfDoc(ops.toList())
}

/** Ölçüm yapılmadan kaba metin genişliği (Source Sans 3 için ortalama). */
fun approxWidth(s: String, size: Float) = s.length * size * 0.5f

fun wrap(s: String, size: Float, maxW: Float): List<String> {
    val words = s.split(" ")
    val out = mutableListOf<String>()
    var cur = ""
    for (w in words) {
        val t = if (cur.isEmpty()) w else "$cur $w"
        if (approxWidth(t, size) > maxW && cur.isNotEmpty()) { out += cur; cur = w } else cur = t
    }
    if (cur.isNotEmpty()) out += cur
    return out
}
