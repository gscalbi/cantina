@file:Suppress("MagicNumber") // Medidas del formato WebP.

package ar.com.cfbc.cantina

import java.io.ByteArrayOutputStream

internal class WebpFrame(
    val webp: ByteArray,
    val millis: Int,
)

private const val RIFF_HEADER = 12
private const val CHUNK_HEADER = 8
private const val HAS_ALPHA_AND_ANIMATION = 0x12

/** El cuadro reemplaza al anterior en vez de dibujarse encima. */
private const val NO_BLEND = 0x02

/**
 * Junta [frames], WebP sueltos de [side] píxeles de lado, en uno animado que se repite sin fin. Android sabe leerlos y
 * no escribirlos. El formato está en https://developers.google.com/speed/webp/docs/riff_container.
 */
internal fun animatedWebp(
    frames: List<WebpFrame>,
    side: Int,
): ByteArray {
    val size = (side - 1).bytes(3) + (side - 1).bytes(3)
    val body = ByteArrayOutputStream()
    body.write("WEBP".encodeToByteArray())
    body.write(chunk("VP8X", HAS_ALPHA_AND_ANIMATION.bytes(4) + size))
    body.write(chunk("ANIM", 0.bytes(4) + 0.bytes(2)))
    for (frame in frames) {
        val header = 0.bytes(3) + 0.bytes(3) + size + frame.millis.bytes(3) + NO_BLEND.bytes(1)
        body.write(chunk("ANMF", header + frame.webp.imageChunks()))
    }
    return chunk("RIFF", body.toByteArray())
}

/** La transparencia y la imagen: lo que un cuadro lleva de un WebP suelto. */
private fun ByteArray.imageChunks(): ByteArray {
    val image = ByteArrayOutputStream()
    var at = RIFF_HEADER
    while (at < size) {
        val length = (0..3).sumOf { (this[at + 4 + it].toInt() and 0xFF) shl (8 * it) }
        val end = at + CHUNK_HEADER + length + length % 2
        if (decodeToString(at, at + 4) in setOf("ALPH", "VP8 ", "VP8L")) image.write(this, at, end - at)
        at = end
    }
    return image.toByteArray()
}

private fun chunk(
    name: String,
    content: ByteArray,
) = name.encodeToByteArray() + content.size.bytes(4) + content + ByteArray(content.size % 2)

private fun Int.bytes(count: Int) = ByteArray(count) { (this shr (8 * it)).toByte() }
