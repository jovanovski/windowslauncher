package rocks.gorjan.gokixp.apps.commandprompt

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.util.TypedValue
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import rocks.gorjan.gokixp.winui.WinUi
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * The window of the MS-DOS Prompt / Command Prompt: a black console over a [DosInterpreter].
 *
 * The screen is one text view for what has scrolled by, and under it the live line, a prompt
 * label and an edit field. The field is what brings up the keyboard and blinks the cursor.
 * Commands run on a single background thread so that a big DIR or COPY never stalls the UI,
 * and the live line is see-through until the answer is back. It is never really hidden, since
 * that would take the focus, and the keyboard with it, away from the field.
 *
 * @throws java.io.IOException if [root] cannot be reached
 */
class CommandPromptApp(
    private val context: Context,
    era: DosEra,
    root: File,
    programs: Map<String, String>,
    launch: (String) -> Unit,
    private val onCloseWindow: () -> Unit
) {
    private val interpreter = DosInterpreter(root, era, programs, launch)
    private val ui = WinUi(context)
    private val handler = Handler(Looper.getMainLooper())
    private val executor: ExecutorService = Executors.newSingleThreadExecutor()

    private val density = context.resources.displayMetrics.density
    private val screen = StringBuilder()
    private var screenLines = 0
    private val history = mutableListOf<String>()
    private var historyPos = 0
    private var busy = false
    private var closed = false

    private lateinit var scroller: ScrollView
    private lateinit var screenView: TextView
    private lateinit var liveLine: LinearLayout
    private lateinit var promptView: TextView
    private lateinit var input: EditText
    private val keyboardWatcher = ViewTreeObserver.OnGlobalLayoutListener { stayAboveKeyboard() }

    fun setupApp(): View {
        scroller = ui.scroller()
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(4), dp(2), dp(4), dp(4))
        }
        screenView = TextView(context).apply {
            typeface = Typeface.MONOSPACE
            setTextSize(TypedValue.COMPLEX_UNIT_SP, TEXT_SIZE_SP)
            includeFontPadding = false
        }
        promptView = TextView(context).apply {
            typeface = Typeface.MONOSPACE
            setTextSize(TypedValue.COMPLEX_UNIT_SP, TEXT_SIZE_SP)
            includeFontPadding = false
        }
        input = EditText(context).apply {
            typeface = Typeface.MONOSPACE
            setTextSize(TypedValue.COMPLEX_UNIT_SP, TEXT_SIZE_SP)
            includeFontPadding = false
            background = null
            setPadding(0, 0, 0, 0)
            isSingleLine = true
            // Not a password variation: password managers take that as a login field and
            // offer to fill it. Autofill is switched off for the same reason.
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
            imeOptions = EditorInfo.IME_ACTION_SEND or EditorInfo.IME_FLAG_NO_EXTRACT_UI
            setOnEditorActionListener { _, _, event ->
                if (event == null || event.action == KeyEvent.ACTION_DOWN) submit()
                true
            }
            setOnKeyListener { _, keyCode, event ->
                if (event.action != KeyEvent.ACTION_DOWN) return@setOnKeyListener false
                when (keyCode) {
                    KeyEvent.KEYCODE_DPAD_UP -> { recall(-1); true }
                    KeyEvent.KEYCODE_DPAD_DOWN -> { recall(1); true }
                    else -> false
                }
            }
        }
        liveLine = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(promptView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            addView(input, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        column.addView(screenView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        column.addView(liveLine, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        scroller.addView(column, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        // Anywhere on the black is the console: a tap brings the keyboard up
        val focus = View.OnClickListener { focusInput() }
        scroller.setOnClickListener(focus)
        column.setOnClickListener(focus)
        screenView.setOnClickListener(focus)

        applyAttribute(DosInterpreter.DEFAULT_ATTRIBUTE)
        append(interpreter.banner())
        promptView.text = interpreter.prompt()
        // Added and removed with the window: the observer belongs to the activity and outlives this view
        scroller.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = v.viewTreeObserver.addOnGlobalLayoutListener(keyboardWatcher)
            override fun onViewDetachedFromWindow(v: View) = v.viewTreeObserver.removeOnGlobalLayoutListener(keyboardWatcher)
        })
        scroller.post { focusInput() }
        return scroller
    }

    /** The keyboard covers the lower part of the window, so the console ends where it begins. */
    private fun stayAboveKeyboard() {
        if (closed || !scroller.isAttachedToWindow) return
        val visible = Rect()
        scroller.getWindowVisibleDisplayFrame(visible)
        val at = IntArray(2)
        scroller.getLocationOnScreen(at)
        val covered = (at[1] + scroller.height - visible.bottom).coerceIn(0, scroller.height / 2)
        if (covered == scroller.paddingBottom) return
        scroller.setPadding(scroller.paddingLeft, scroller.paddingTop, scroller.paddingRight, covered)
        scrollToEnd()
    }

    private fun dp(value: Int) = (value * density + 0.5f).toInt()

    private fun focusInput() {
        if (closed || busy) return
        input.requestFocus()
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT)
        scrollToEnd()
    }

    private fun scrollToEnd() {
        // Not fullScroll, which moves the focus as well
        scroller.post { scroller.scrollTo(0, scroller.getChildAt(0).height) }
    }

    private fun submit() {
        if (busy || closed) return
        val line = input.text.toString()
        input.setText("")
        if (line.isNotBlank() && !interpreter.awaitingAnswer && history.lastOrNull() != line) history.add(line)
        historyPos = history.size
        append(promptView.text.toString() + line + "\n")
        busy = true
        liveLine.alpha = 0f
        executor.execute {
            val result = try {
                interpreter.execute(line)
            } catch (e: Exception) {
                DosResult("Access is denied.\n")
            }
            handler.post { if (!closed) show(result) }
        }
    }

    private fun show(result: DosResult) {
        if (result.clear) { screen.setLength(0); screenLines = 0 }
        result.color?.let { applyAttribute(it) }
        var text = result.output
        var question = ""
        // A question is the last, unfinished line: it sits on the live line, in front of the answer
        if (interpreter.awaitingAnswer) {
            val cut = text.lastIndexOf('\n') + 1
            question = text.substring(cut)
            text = text.substring(0, cut)
        }
        append(text)
        if (result.exit) { onCloseWindow(); return }
        promptView.text = if (interpreter.awaitingAnswer) question else interpreter.prompt()
        busy = false
        liveLine.alpha = 1f
        focusInput()
    }

    private fun recall(step: Int) {
        if (history.isEmpty() || interpreter.awaitingAnswer) return
        historyPos = (historyPos + step).coerceIn(0, history.size)
        input.setText(history.getOrElse(historyPos) { "" })
        input.setSelection(input.text.length)
    }

    private fun append(text: String) {
        if (text.isEmpty()) return
        screen.append(text)
        screenLines += text.count { it == '\n' }
        if (screenLines > MAX_SCROLLBACK_LINES) {
            var drop = screenLines - MAX_SCROLLBACK_LINES
            var cut = 0
            while (drop > 0) { cut = screen.indexOf("\n", cut) + 1; drop-- }
            screen.delete(0, cut)
            screenLines = MAX_SCROLLBACK_LINES
        }
        screenView.text = screen.toString()
        scrollToEnd()
    }

    private fun applyAttribute(attr: Int) {
        val fg = PALETTE[attr and 15]
        val bg = PALETTE[(attr shr 4) and 15]
        scroller.setBackgroundColor(bg)
        for (v in listOf(screenView, promptView, input)) v.setTextColor(fg)
        // The DOS cursor is an underscore, a block's width wide
        val bar = GradientDrawable().apply { setColor(fg); setSize(dp(8), dp(16)) }
        input.textCursorDrawable = InsetDrawable(bar, 0f, 0.85f, 0f, 0f)
    }

    fun cleanup() {
        closed = true
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        // The window is already gone from the screen here, so its own views have no token any more
        (context as? Activity)?.let { imm.hideSoftInputFromWindow(it.window.decorView.windowToken, 0) }
        executor.shutdownNow()
    }

    companion object {
        private const val MAX_SCROLLBACK_LINES = 1500

        /** Small enough for a line of DIR with a short file name to fit the default window. */
        private const val TEXT_SIZE_SP = 10f

        /** The sixteen console colors, in the order of the COLOR command's hex digits. */
        private val PALETTE = intArrayOf(
            0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xAA5500, 0xAAAAAA,
            0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF
        ).map { Color.rgb((it shr 16) and 255, (it shr 8) and 255, it and 255) }.toIntArray()
    }
}
