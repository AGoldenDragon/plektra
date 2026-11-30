package rocks.pkb.plektra.inputmethod

import android.os.SystemClock
import android.view.KeyEvent
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputConnection
import android.util.Log
import rocks.pkb.plektra.inputmethod.trackpad.BidiTextDirection

/** Unit a cursor move should advance by. */
enum class CursorMoveUnit {
    CHARACTER,
    WORD,
    LINE
}

/** Direction a cursor move should advance in. */
enum class CursorMoveDirection {
    LEFT,
    RIGHT,
    UP,
    DOWN
}

/**
 * Helper for handling text selection operations.
 */
object TextSelectionHelper {
    private const val TAG = "TextSelectionHelper"

    private data class SelectionAnchorState(
        val anchor: Int,
        val selectionStart: Int,
        val selectionEnd: Int
    )

    private enum class SelectionDirection {
        Left,
        Right
    }

    private var selectionAnchorState: SelectionAnchorState? = null

    private fun clearSelectionAnchor() {
        selectionAnchorState = null
    }

    private fun selectionAnchor(
        selectionStart: Int,
        selectionEnd: Int,
        direction: SelectionDirection
    ): Int {
        val matchingAnchor = selectionAnchorState
            ?.takeIf { it.selectionStart == selectionStart && it.selectionEnd == selectionEnd }
            ?.anchor
        if (matchingAnchor != null) {
            return matchingAnchor
        }
        return when (direction) {
            SelectionDirection.Left -> selectionEnd
            SelectionDirection.Right -> selectionStart
        }
    }

    private fun movingSelectionEdge(selectionStart: Int, selectionEnd: Int, anchor: Int): Int {
        return if (anchor == selectionStart) selectionEnd else selectionStart
    }

    private fun applySelectionMove(
        inputConnection: InputConnection,
        anchor: Int,
        newMovingEdge: Int
    ): Boolean {
        if (newMovingEdge == anchor) {
            inputConnection.setSelection(anchor, anchor)
            clearSelectionAnchor()
            return true
        }

        val newStart = minOf(anchor, newMovingEdge)
        val newEnd = maxOf(anchor, newMovingEdge)
        inputConnection.setSelection(newStart, newEnd)
        selectionAnchorState = SelectionAnchorState(
            anchor = anchor,
            selectionStart = newStart,
            selectionEnd = newEnd
        )
        return true
    }

    private fun previousWordStart(text: String, cursorPosition: Int): Int {
        var position = cursorPosition.coerceIn(0, text.length)
        while (position > 0 && text[position - 1].isWhitespace()) {
            position--
        }
        while (position > 0 && !text[position - 1].isWhitespace()) {
            position--
        }
        return position
    }

    private fun nextWordStart(text: String, cursorPosition: Int): Int {
        var position = cursorPosition.coerceIn(0, text.length)
        while (position < text.length && !text[position].isWhitespace()) {
            position++
        }
        while (position < text.length && text[position].isWhitespace()) {
            position++
        }
        return position
    }

    private fun nextWordEnd(text: String, cursorPosition: Int): Int {
        var position = cursorPosition.coerceIn(0, text.length)
        while (position < text.length && text[position].isWhitespace()) {
            position++
        }
        while (position < text.length && !text[position].isWhitespace()) {
            position++
        }
        return position
    }
    
    /**
     * Expands selection one character to the left.
     * If there's no selection, creates a selection of one character to the left of cursor.
     */
    fun expandSelectionLeft(inputConnection: InputConnection): Boolean {
        try {
            // Ottieni la selezione corrente usando ExtractedTextRequest
            val extractedText = inputConnection.getExtractedText(
                ExtractedTextRequest().apply {
                    flags = android.view.inputmethod.ExtractedText.FLAG_SELECTING
                },
                0
            )
            
            if (extractedText == null) {
                // Fallback: usa getTextBeforeCursor e getTextAfterCursor per stimare la posizione
                val textBefore = inputConnection.getTextBeforeCursor(1000, 0)
                val textAfter = inputConnection.getTextAfterCursor(1, 0)
                
                if (textBefore != null && textBefore.isNotEmpty()) {
                    // If there's text after, there's probably a selection
                    // For simplicity, assume cursor is at end of text before
                    val currentPos = textBefore.length
                    val newStart = currentPos - 1
                    
                    if (newStart >= 0) {
                        // Create or expand selection one character to the left
                        inputConnection.setSelection(newStart, currentPos)
                        selectionAnchorState = SelectionAnchorState(currentPos, newStart, currentPos)
                        Log.d(TAG, "expandSelectionLeft: selection created/expanded to [$newStart, $currentPos]")
                        return true
                    }
                }
                return false
            }
            
            val selectionStart = extractedText.selectionStart
            val selectionEnd = extractedText.selectionEnd
            
            if (selectionStart < 0 || selectionEnd < 0) {
                Log.d(TAG, "expandSelectionLeft: unable to get selection")
                return false
            }
            
            val anchor = selectionAnchor(selectionStart, selectionEnd, SelectionDirection.Left)
            val movingEdge = movingSelectionEdge(selectionStart, selectionEnd, anchor)
            val newMovingEdge = movingEdge - 1
            if (newMovingEdge < 0) {
                Log.d(TAG, "expandSelectionLeft: selection already at start of text, can't move edge left")
                return false
            }

            val handled = applySelectionMove(inputConnection, anchor, newMovingEdge)
            Log.d(TAG, "expandSelectionLeft: selection moved from [$selectionStart, $selectionEnd] to edge $newMovingEdge with anchor $anchor")
            return handled
        } catch (e: Exception) {
            Log.e(TAG, "Error in expandSelectionLeft", e)
        }
        return false
    }
    
    /**
     * Expands selection one character to the right.
     * If there's no selection, creates a selection of one character to the right of cursor.
     */
    fun expandSelectionRight(inputConnection: InputConnection): Boolean {
        try {
            // Ottieni la selezione corrente usando ExtractedTextRequest
            val extractedText = inputConnection.getExtractedText(
                ExtractedTextRequest().apply {
                    flags = android.view.inputmethod.ExtractedText.FLAG_SELECTING
                },
                0
            )
            
            if (extractedText == null) {
                // Fallback: usa getTextBeforeCursor e getTextAfterCursor per stimare la posizione
                val textBefore = inputConnection.getTextBeforeCursor(1000, 0)
                val textAfter = inputConnection.getTextAfterCursor(1000, 0)
                
                if (textAfter != null && textAfter.isNotEmpty()) {
                    // If there's text after, we can expand selection
                    val currentPos = textBefore?.length ?: 0
                    val newEnd = currentPos + 1
                    
                    // Create or expand selection one character to the right
                    inputConnection.setSelection(currentPos, newEnd)
                    selectionAnchorState = SelectionAnchorState(currentPos, currentPos, newEnd)
                    Log.d(TAG, "expandSelectionRight: selection created/expanded to [$currentPos, $newEnd]")
                    return true
                }
                return false
            }
            
            val selectionStart = extractedText.selectionStart
            val selectionEnd = extractedText.selectionEnd
            
            if (selectionStart < 0 || selectionEnd < 0) {
                Log.d(TAG, "expandSelectionRight: unable to get selection")
                return false
            }
            
            // Verify total text length
            val fullText = extractedText.text?.toString() ?: ""
            val textLength = fullText.length
            
            val anchor = selectionAnchor(selectionStart, selectionEnd, SelectionDirection.Right)
            val movingEdge = movingSelectionEdge(selectionStart, selectionEnd, anchor)
            val newMovingEdge = movingEdge + 1
            if (newMovingEdge > textLength) {
                Log.d(TAG, "expandSelectionRight: selection already at end of text (movingEdge: $movingEdge, textLength: $textLength), can't move edge right")
                return false
            }

            val handled = applySelectionMove(inputConnection, anchor, newMovingEdge)
            Log.d(TAG, "expandSelectionRight: selection moved from [$selectionStart, $selectionEnd] to edge $newMovingEdge with anchor $anchor")
            return handled
        } catch (e: Exception) {
            Log.e(TAG, "Error in expandSelectionRight", e)
        }
        return false
    }
    
    /**
     * Moves cursor one character to the left (without creating a selection).
     * This is safer than using DPAD keys as it only affects the text field, not UI navigation.
     * 
     * @return true if cursor was moved, false if already at start or error occurred
     */
    fun moveCursorLeft(inputConnection: InputConnection): Boolean {
        try {
            // Get current cursor position using ExtractedTextRequest
            val extractedText = inputConnection.getExtractedText(
                ExtractedTextRequest().apply {
                    flags = android.view.inputmethod.ExtractedText.FLAG_SELECTING
                },
                0
            )
            
            if (extractedText == null) {
                // Fallback: use getTextBeforeCursor to estimate position
                val textBefore = inputConnection.getTextBeforeCursor(1000, 0)
                
                if (textBefore != null && textBefore.isNotEmpty()) {
                    val currentPos = textBefore.length
                    val newPos = currentPos - 1
                    
                    if (newPos >= 0) {
                        // Move cursor without creating selection (same start and end)
                        inputConnection.setSelection(newPos, newPos)
                        clearSelectionAnchor()
                        Log.d(TAG, "moveCursorLeft: cursor moved from $currentPos to $newPos")
                        return true
                    }
                }
                return false
            }
            
            val selectionStart = extractedText.selectionStart
            val selectionEnd = extractedText.selectionEnd
            
            if (selectionStart < 0 || selectionEnd < 0) {
                Log.d(TAG, "moveCursorLeft: unable to get cursor position")
                return false
            }
            
            // If there's a selection, collapse it to the start position first
            val currentPos = if (selectionStart != selectionEnd) {
                selectionStart // Collapse selection to start
            } else {
                selectionStart // Already at cursor position
            }
            
            // Can't move left if already at start
            if (currentPos <= 0) {
                Log.d(TAG, "moveCursorLeft: cursor already at start of text")
                return false
            }
            
            val newPos = currentPos - 1
            
            // Move cursor without creating selection (same start and end)
            inputConnection.setSelection(newPos, newPos)
            clearSelectionAnchor()
            Log.d(TAG, "moveCursorLeft: cursor moved from $currentPos to $newPos")
            return true
        } catch (e: Exception) {
            Log.e(TAG, "Error in moveCursorLeft", e)
        }
        return false
    }
    
    /**
     * Moves cursor one character to the right (without creating a selection).
     * This is safer than using DPAD keys as it only affects the text field, not UI navigation.
     * 
     * @return true if cursor was moved, false if already at end or error occurred
     */
    fun moveCursorRight(inputConnection: InputConnection): Boolean {
        try {
            // Get current cursor position using ExtractedTextRequest
            val extractedText = inputConnection.getExtractedText(
                ExtractedTextRequest().apply {
                    flags = android.view.inputmethod.ExtractedText.FLAG_SELECTING
                },
                0
            )
            
            if (extractedText == null) {
                // Fallback: use getTextBeforeCursor and getTextAfterCursor to estimate position
                val textBefore = inputConnection.getTextBeforeCursor(1000, 0)
                val textAfter = inputConnection.getTextAfterCursor(1, 0)
                
                if (textAfter != null && textAfter.isNotEmpty()) {
                    val currentPos = textBefore?.length ?: 0
                    val newPos = currentPos + 1
                    
                    // Move cursor without creating selection (same start and end)
                    inputConnection.setSelection(newPos, newPos)
                    clearSelectionAnchor()
                    Log.d(TAG, "moveCursorRight: cursor moved from $currentPos to $newPos")
                    return true
                }
                return false
            }
            
            val selectionStart = extractedText.selectionStart
            val selectionEnd = extractedText.selectionEnd
            
            if (selectionStart < 0 || selectionEnd < 0) {
                Log.d(TAG, "moveCursorRight: unable to get cursor position")
                return false
            }
            
            // Verify total text length
            val fullText = extractedText.text?.toString() ?: ""
            val textLength = fullText.length
            
            // If there's a selection, collapse it to the end position first
            val currentPos = if (selectionStart != selectionEnd) {
                selectionEnd // Collapse selection to end
            } else {
                selectionEnd // Already at cursor position
            }
            
            // Can't move right if already at end
            if (currentPos >= textLength) {
                Log.d(TAG, "moveCursorRight: cursor already at end of text (pos: $currentPos, length: $textLength)")
                return false
            }
            
            val newPos = currentPos + 1
            
            // Move cursor without creating selection (same start and end)
            inputConnection.setSelection(newPos, newPos)
            clearSelectionAnchor()
            Log.d(TAG, "moveCursorRight: cursor moved from $currentPos to $newPos")
            return true
        } catch (e: Exception) {
            Log.e(TAG, "Error in moveCursorRight", e)
        }
        return false
    }

    fun moveCursorWordLeft(inputConnection: InputConnection): Boolean {
        try {
            val extractedText = inputConnection.getExtractedText(
                ExtractedTextRequest().apply {
                    flags = android.view.inputmethod.ExtractedText.FLAG_SELECTING
                },
                0
            )

            if (extractedText == null) {
                val textBefore = inputConnection.getTextBeforeCursor(1000, 0)?.toString() ?: return false
                val newPosition = previousWordStart(textBefore, textBefore.length)
                if (newPosition == textBefore.length) return false
                inputConnection.setSelection(newPosition, newPosition)
                clearSelectionAnchor()
                return true
            }

            val selectionStart = extractedText.selectionStart
            val selectionEnd = extractedText.selectionEnd
            if (selectionStart < 0 || selectionEnd < 0) return false

            val text = extractedText.text?.toString() ?: return false
            val currentPosition = if (selectionStart != selectionEnd) selectionStart else selectionStart
            val newPosition = previousWordStart(text, currentPosition)
            if (newPosition == currentPosition) return false
            inputConnection.setSelection(newPosition, newPosition)
            clearSelectionAnchor()
            Log.d(TAG, "moveCursorWordLeft: cursor moved from $currentPosition to $newPosition")
            return true
        } catch (e: Exception) {
            Log.e(TAG, "Error in moveCursorWordLeft", e)
        }
        return false
    }

    fun moveCursorWordRight(inputConnection: InputConnection): Boolean {
        try {
            val extractedText = inputConnection.getExtractedText(
                ExtractedTextRequest().apply {
                    flags = android.view.inputmethod.ExtractedText.FLAG_SELECTING
                },
                0
            )

            if (extractedText == null) {
                val textBefore = inputConnection.getTextBeforeCursor(1000, 0)?.toString() ?: ""
                val textAfter = inputConnection.getTextAfterCursor(1000, 0)?.toString() ?: return false
                val combinedText = textBefore + textAfter
                val currentPosition = textBefore.length
                val newPosition = nextWordStart(combinedText, currentPosition)
                if (newPosition == currentPosition) return false
                inputConnection.setSelection(newPosition, newPosition)
                clearSelectionAnchor()
                return true
            }

            val selectionStart = extractedText.selectionStart
            val selectionEnd = extractedText.selectionEnd
            if (selectionStart < 0 || selectionEnd < 0) return false

            val text = extractedText.text?.toString() ?: return false
            val currentPosition = if (selectionStart != selectionEnd) selectionEnd else selectionEnd
            val newPosition = nextWordStart(text, currentPosition)
            if (newPosition == currentPosition) return false
            inputConnection.setSelection(newPosition, newPosition)
            clearSelectionAnchor()
            Log.d(TAG, "moveCursorWordRight: cursor moved from $currentPosition to $newPosition")
            return true
        } catch (e: Exception) {
            Log.e(TAG, "Error in moveCursorWordRight", e)
        }
        return false
    }

    fun expandSelectionWordLeft(inputConnection: InputConnection): Boolean {
        try {
            val extractedText = inputConnection.getExtractedText(
                ExtractedTextRequest().apply {
                    flags = android.view.inputmethod.ExtractedText.FLAG_SELECTING
                },
                0
            ) ?: return false

            val selectionStart = extractedText.selectionStart
            val selectionEnd = extractedText.selectionEnd
            if (selectionStart < 0 || selectionEnd < 0) return false

            val text = extractedText.text?.toString() ?: return false
            val anchor = selectionAnchor(selectionStart, selectionEnd, SelectionDirection.Left)
            val movingEdge = movingSelectionEdge(selectionStart, selectionEnd, anchor)
            val newMovingEdge = previousWordStart(text, movingEdge)
            if (newMovingEdge == movingEdge) return false
            val handled = applySelectionMove(inputConnection, anchor, newMovingEdge)
            Log.d(TAG, "expandSelectionWordLeft: selection moved from [$selectionStart, $selectionEnd] to edge $newMovingEdge with anchor $anchor")
            return handled
        } catch (e: Exception) {
            Log.e(TAG, "Error in expandSelectionWordLeft", e)
        }
        return false
    }

    fun expandSelectionWordRight(inputConnection: InputConnection): Boolean {
        try {
            val extractedText = inputConnection.getExtractedText(
                ExtractedTextRequest().apply {
                    flags = android.view.inputmethod.ExtractedText.FLAG_SELECTING
                },
                0
            ) ?: return false

            val selectionStart = extractedText.selectionStart
            val selectionEnd = extractedText.selectionEnd
            if (selectionStart < 0 || selectionEnd < 0) return false

            val text = extractedText.text?.toString() ?: return false
            val anchor = selectionAnchor(selectionStart, selectionEnd, SelectionDirection.Right)
            val movingEdge = movingSelectionEdge(selectionStart, selectionEnd, anchor)
            val newMovingEdge = nextWordEnd(text, movingEdge)
            if (newMovingEdge == movingEdge) return false
            val handled = applySelectionMove(inputConnection, anchor, newMovingEdge)
            Log.d(TAG, "expandSelectionWordRight: selection moved from [$selectionStart, $selectionEnd] to edge $newMovingEdge with anchor $anchor")
            return handled
        } catch (e: Exception) {
            Log.e(TAG, "Error in expandSelectionWordRight", e)
        }
        return false
    }
    
    /**
     * Moves the cursor (or the moving selection edge) by [steps] of the given [unit].
     *
     * Horizontal movement reuses the selection helpers above; vertical movement is forwarded to the
     * text field as DPAD up/down key events so line wrapping is handled by the editor itself.
     *
     * @return true if at least one step was applied
     */
    fun moveCursor(
        inputConnection: InputConnection,
        direction: CursorMoveDirection,
        unit: CursorMoveUnit = CursorMoveUnit.CHARACTER,
        steps: Int = 1,
        extendSelection: Boolean = false,
        keepCursorInField: Boolean = false
    ): Boolean {
        if (steps <= 0) return false
        return try {
            when (direction) {
                CursorMoveDirection.LEFT,
                CursorMoveDirection.RIGHT -> moveWithinText(
                    inputConnection,
                    direction,
                    unit,
                    steps,
                    extendSelection
                )
                CursorMoveDirection.UP,
                CursorMoveDirection.DOWN -> sendLineNavigation(
                    inputConnection,
                    direction,
                    steps,
                    extendSelection,
                    keepCursorInField
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in moveCursor", e)
            false
        }
    }

    /**
     * True when the paragraph around the cursor is right-to-left, so a horizontal movement has to
     * be mirrored to match the visual layout. Falls back to left-to-right when the editor refuses
     * to extract its text.
     */
    fun isCursorInRtlText(inputConnection: InputConnection): Boolean {
        return try {
            val extractedText = inputConnection.getExtractedText(ExtractedTextRequest(), 0)
                ?: return false
            val text = extractedText.text ?: return false
            val cursor = if (extractedText.selectionEnd >= 0) extractedText.selectionEnd else 0
            BidiTextDirection.isRtlParagraph(text, cursor)
        } catch (e: Exception) {
            Log.e(TAG, "Unable to resolve paragraph direction", e)
            false
        }
    }

    private fun moveWithinText(
        inputConnection: InputConnection,
        direction: CursorMoveDirection,
        unit: CursorMoveUnit,
        steps: Int,
        extendSelection: Boolean
    ): Boolean {
        val extractedText = inputConnection.getExtractedText(
            ExtractedTextRequest().apply {
                flags = android.view.inputmethod.ExtractedText.FLAG_SELECTING
            },
            0
        )
        if (extractedText == null) {
            // Fall back to the single-step helpers when the editor refuses to extract its text.
            var handled = false
            repeat(steps) {
                val step = when (unit) {
                    CursorMoveUnit.CHARACTER -> if (direction == CursorMoveDirection.LEFT) {
                        if (extendSelection) expandSelectionLeft(inputConnection) else moveCursorLeft(inputConnection)
                    } else {
                        if (extendSelection) expandSelectionRight(inputConnection) else moveCursorRight(inputConnection)
                    }
                    CursorMoveUnit.WORD -> if (direction == CursorMoveDirection.LEFT) {
                        if (extendSelection) expandSelectionWordLeft(inputConnection) else moveCursorWordLeft(inputConnection)
                    } else {
                        if (extendSelection) expandSelectionWordRight(inputConnection) else moveCursorWordRight(inputConnection)
                    }
                    CursorMoveUnit.LINE -> false
                }
                if (!step) return@repeat
                handled = true
            }
            return handled
        }

        val text = extractedText.text?.toString() ?: return false
        val selectionStart = extractedText.selectionStart
        val selectionEnd = extractedText.selectionEnd
        if (selectionStart < 0 || selectionEnd < 0) return false
        val selectionDirection = if (direction == CursorMoveDirection.LEFT) {
            SelectionDirection.Left
        } else {
            SelectionDirection.Right
        }

        if (!extendSelection) {
            var position = if (selectionStart != selectionEnd) {
                if (direction == CursorMoveDirection.LEFT) selectionStart else selectionEnd
            } else {
                selectionStart
            }
            var moved = false
            for (step in 0 until steps) {
                val next = nextHorizontalPosition(text, position, direction, unit, extendSelection = false)
                if (next == position) break
                position = next
                moved = true
            }
            if (!moved) return false
            inputConnection.setSelection(position, position)
            clearSelectionAnchor()
            Log.d(TAG, "moveCursor: cursor moved to $position")
            return true
        }

        val anchor = selectionAnchor(selectionStart, selectionEnd, selectionDirection)
        var edge = movingSelectionEdge(selectionStart, selectionEnd, anchor)
        var moved = false
        for (step in 0 until steps) {
            val next = nextHorizontalPosition(text, edge, direction, unit, extendSelection = true)
            if (next == edge) break
            edge = next
            moved = true
        }
        if (!moved) return false
        val handled = applySelectionMove(inputConnection, anchor, edge)
        Log.d(TAG, "moveCursor: selection edge moved to $edge with anchor $anchor")
        return handled
    }

    private fun nextHorizontalPosition(
        text: String,
        position: Int,
        direction: CursorMoveDirection,
        unit: CursorMoveUnit,
        extendSelection: Boolean
    ): Int {
        val left = direction == CursorMoveDirection.LEFT
        return when (unit) {
            CursorMoveUnit.CHARACTER -> if (left) position - 1 else position + 1
            CursorMoveUnit.WORD -> when {
                left -> previousWordStart(text, position)
                extendSelection -> nextWordEnd(text, position)
                else -> nextWordStart(text, position)
            }
            CursorMoveUnit.LINE -> position
        }.coerceIn(0, text.length)
    }

    private fun sendLineNavigation(
        inputConnection: InputConnection,
        direction: CursorMoveDirection,
        steps: Int,
        extendSelection: Boolean,
        keepCursorInField: Boolean
    ): Boolean {
        // A step with no line left in that direction does not move the caret; the editor passes
        // the key on and the window moves focus to the next view, such as a send button.
        val allowedSteps = if (keepCursorInField) {
            minOf(steps, countLineBreaksAhead(inputConnection, direction))
        } else {
            steps
        }
        if (allowedSteps <= 0) return false
        val keyCode = if (direction == CursorMoveDirection.UP) {
            KeyEvent.KEYCODE_DPAD_UP
        } else {
            KeyEvent.KEYCODE_DPAD_DOWN
        }
        val metaState = if (extendSelection) {
            KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON
        } else {
            0
        }
        var handled = false
        repeat(allowedSteps) {
            val eventTime = SystemClock.uptimeMillis()
            val down = KeyEvent(eventTime, eventTime, KeyEvent.ACTION_DOWN, keyCode, 0, metaState)
            val up = KeyEvent(eventTime, eventTime, KeyEvent.ACTION_UP, keyCode, 0, metaState)
            if (inputConnection.sendKeyEvent(down)) {
                inputConnection.sendKeyEvent(up)
                handled = true
            }
        }
        return handled
    }

    /**
     * Counts the line breaks between the caret and the edge of the text in [direction], which is
     * the number of line steps that can still move the caret without leaving the field.
     */
    private fun countLineBreaksAhead(
        inputConnection: InputConnection,
        direction: CursorMoveDirection
    ): Int {
        val extractedText = try {
            inputConnection.getExtractedText(ExtractedTextRequest(), 0)
        } catch (e: Exception) {
            Log.e(TAG, "Unable to read text for line navigation", e)
            null
        } ?: return 0
        val text = extractedText.text ?: return 0
        val cursor = (if (extractedText.selectionEnd >= 0) extractedText.selectionEnd else 0)
            .coerceIn(0, text.length)
        val range = if (direction == CursorMoveDirection.UP) {
            0 until cursor
        } else {
            cursor until text.length
        }
        return range.count { index ->
            when (text[index]) {
                '\n', '\r', '\u2028', '\u2029', '\u0085' -> true
                else -> false
            }
        }
    }

    /**
     * Deletes last word before cursor.
     */
    fun deleteLastWord(inputConnection: InputConnection): Boolean {
        try {
            // Get text before cursor (up to 100 characters)
            val textBeforeCursor = inputConnection.getTextBeforeCursor(100, 0)
            
            if (textBeforeCursor != null && textBeforeCursor.isNotEmpty()) {
                // Find last word (separated by spaces or at start of text)
                var endIndex = textBeforeCursor.length
                var startIndex = endIndex
                
                // Find end of last word (ignore spaces at end)
                while (startIndex > 0 && textBeforeCursor[startIndex - 1].isWhitespace()) {
                    startIndex--
                }
                
                // Find start of last word (first space or start of text)
                while (startIndex > 0 && !textBeforeCursor[startIndex - 1].isWhitespace()) {
                    startIndex--
                }
                
                // Calculate how many characters to delete
                val charsToDelete = endIndex - startIndex
                
                if (charsToDelete > 0) {
                    // Delete last word (including any spaces after)
                    inputConnection.deleteSurroundingText(charsToDelete, 0)
                    Log.d(TAG, "deleteLastWord: deleted $charsToDelete characters")
                    return true
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in deleteLastWord", e)
        }
        return false
    }
}
