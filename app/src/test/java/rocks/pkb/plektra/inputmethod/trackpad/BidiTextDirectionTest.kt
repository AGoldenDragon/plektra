package rocks.pkb.plektra.inputmethod.trackpad

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BidiTextDirectionTest {

    @Test
    fun `latin paragraph is left to right`() {
        assertFalse(BidiTextDirection.isRtlParagraph("hello world", 4))
    }

    @Test
    fun `arabic paragraph is right to left`() {
        val text = "\u0645\u0631\u062d\u0628\u0627 \u0628\u0627\u0644\u0639\u0627\u0644\u0645"
        assertTrue(BidiTextDirection.isRtlParagraph(text, 3))
    }

    @Test
    fun `hebrew paragraph is right to left`() {
        val text = "\u05e9\u05dc\u05d5\u05dd \u05e2\u05d5\u05dc\u05dd"
        assertTrue(BidiTextDirection.isRtlParagraph(text, 0))
    }

    @Test
    fun `the first strong character decides inside a mixed paragraph`() {
        assertTrue(BidiTextDirection.isRtlParagraph("123 \u0645\u0631\u062d\u0628\u0627", 6))
        assertFalse(BidiTextDirection.isRtlParagraph("abc \u0645\u0631\u062d\u0628\u0627", 6))
    }

    @Test
    fun `digits and punctuation alone stay left to right`() {
        assertFalse(BidiTextDirection.isRtlParagraph("123 - 456", 5))
        assertFalse(BidiTextDirection.isRtlParagraph("", 0))
    }

    @Test
    fun `direction follows the paragraph that holds the cursor`() {
        val text = "hello\n\u0645\u0631\u062d\u0628\u0627"

        assertFalse(BidiTextDirection.isRtlParagraph(text, 2))
        assertTrue(BidiTextDirection.isRtlParagraph(text, text.length))
    }

    @Test
    fun `a supplementary right to left letter still selects a right to left paragraph`() {
        // Adlam is a right-to-left script outside the basic multilingual plane.
        val text = String(Character.toChars(0x1E900))
        assertTrue(BidiTextDirection.isRtlParagraph(text, 0))
    }
}
