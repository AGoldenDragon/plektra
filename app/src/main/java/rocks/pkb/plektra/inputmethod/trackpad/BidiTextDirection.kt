package rocks.pkb.plektra.inputmethod.trackpad

/**
 * Resolves the base direction of the paragraph that contains a text position.
 *
 * A right-to-left paragraph mirrors horizontal movement: advancing in the text runs visually
 * leftwards, so a swipe has to be flipped to keep matching what the user sees on screen.
 */
object BidiTextDirection {

    /**
     * True when the paragraph around [index] starts with a right-to-left character.
     *
     * The paragraph direction follows the Unicode first-strong rule: digits, punctuation and
     * spaces are skipped, and a paragraph without any strong character stays left-to-right.
     */
    fun isRtlParagraph(text: CharSequence, index: Int): Boolean {
        if (text.isEmpty()) return false
        val clamped = index.coerceIn(0, text.length)

        var start = clamped
        while (start > 0 && !isParagraphSeparator(text[start - 1].code)) start--

        var position = start
        while (position < text.length) {
            val codePoint = Character.codePointAt(text, position)
            if (isParagraphSeparator(codePoint)) return false
            when (Character.getDirectionality(codePoint)) {
                Character.DIRECTIONALITY_RIGHT_TO_LEFT,
                Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC -> return true
                Character.DIRECTIONALITY_LEFT_TO_RIGHT -> return false
            }
            position += Character.charCount(codePoint)
        }
        return false
    }

    private fun isParagraphSeparator(codePoint: Int): Boolean {
        return codePoint == '\n'.code ||
            codePoint == '\r'.code ||
            codePoint == 0x0085 ||
            codePoint == 0x2028 ||
            codePoint == 0x2029
    }
}
