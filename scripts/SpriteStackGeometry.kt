package ai.storyteller.craftanything

/**
 * Pure Kotlin geometry used by the Android four-view Sprite Stacking converter.
 * Array layouts: top=[length][width], side=[height][length],
 * front/back=[height][width]. Result is flattened [height][length][width].
 */
internal object SpriteStackGeometry {
    fun isForeground(argb: Int): Boolean {
        val alpha = (argb ushr 24) and 0xff
        val red = (argb ushr 16) and 0xff
        val green = (argb ushr 8) and 0xff
        val blue = argb and 0xff
        return alpha >= 128 && !(red > 238 && green > 238 && blue > 238)
    }

    fun sampleIndex(position: Int, sourceSize: Int, targetSize: Int): Int {
        require(sourceSize > 0 && targetSize > 0)
        require(position in 0 until targetSize)
        return (position.toLong() * sourceSize / targetSize)
            .toInt().coerceIn(0, sourceSize - 1)
    }

    fun includeVoxel(top: Boolean, side: Boolean, front: Boolean, back: Boolean): Boolean =
        top && side && (front || back)

    fun buildVisualHull(
        width: Int,
        length: Int,
        height: Int,
        top: BooleanArray,
        side: BooleanArray,
        front: BooleanArray,
        back: BooleanArray
    ): BooleanArray {
        require(width > 0 && length > 0 && height > 0)
        require(top.size == width * length)
        require(side.size == length * height)
        require(front.size == width * height)
        require(back.size == width * height)
        val result = BooleanArray(width * length * height)
        for (z in 0 until height) {
            val row = height - 1 - z
            for (y in 0 until length) {
                for (x in 0 until width) {
                    val t = top[y * width + x]
                    val s = side[row * length + y]
                    val f = front[row * width + x]
                    val b = back[row * width + x]
                    result[(z * length + y) * width + x] = includeVoxel(t, s, f, b)
                }
            }
        }
        return result
    }
}
