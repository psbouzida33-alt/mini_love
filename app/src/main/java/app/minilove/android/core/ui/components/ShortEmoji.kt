package app.minilove.android.core.ui.components

private const val ZWJ = 0x200D
private const val EMOJI_STYLE = 0xFE0F
private const val KEYCAP = 0x20E3

private fun isRegional(cp: Int) = cp in 0x1F1E6..0x1F1FF
private fun isSkinTone(cp: Int) = cp in 0x1F3FB..0x1F3FF
private fun isTag(cp: Int) = cp in 0xE0020..0xE007F
private fun isKeycapBase(cp: Int) = cp in '0'.code..'9'.code || cp == '#'.code || cp == '*'.code
private fun isPictograph(cp: Int) =
    cp in 0x1F000..0x1FAFF || cp in 0x2600..0x27BF || cp in 0x2B00..0x2BFF ||
        cp in 0x2300..0x23FF || cp in 0x2190..0x21FF

/** True when a message is 1 to 3 emoji and nothing else. It is then shown large, without a bubble. */
fun isShortEmoji(text: String): Boolean {
    val cps = text.trim().codePoints().toArray()
    var i = 0
    var count = 0
    while (i < cps.size) {
        when {
            isKeycapBase(cps[i]) -> {
                i++
                if (cps.getOrNull(i) == EMOJI_STYLE) i++
                if (cps.getOrNull(i) != KEYCAP) return false
                i++
            }
            isRegional(cps[i]) -> {
                if (cps.getOrNull(i + 1)?.let(::isRegional) != true) return false
                i += 2
            }
            isPictograph(cps[i]) -> {
                i++
                while (i < cps.size) {
                    val cp = cps[i]
                    if (cp == EMOJI_STYLE || isSkinTone(cp) || isTag(cp)) {
                        i++
                    } else if (cp == ZWJ && cps.getOrNull(i + 1)?.let(::isPictograph) == true) {
                        i += 2
                    } else {
                        break
                    }
                }
            }
            else -> return false
        }
        if (++count > 3) return false
    }
    return count > 0
}
