package com.memome.app.ui

import android.graphics.Paint
import android.graphics.Typeface
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.viewinterop.AndroidView

/**
 * A classic Android text field (EditText) shown inside the Compose screen.
 * Each field is its own Android view, so every keyboard app connects to it the usual way
 * (some keyboards, like ai.type, lose input when switching between Compose text fields).
 */
@Composable
fun NativeTextField(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    textColor: Color,
    textSizeSp: Float,
    modifier: Modifier = Modifier,
    bold: Boolean = false,
    singleLine: Boolean = false,
    minLines: Int = 1,
    strikeThrough: Boolean = false,
    onNext: (() -> Unit)? = null,
    onCreated: (EditText) -> Unit = {},
    onReleased: (EditText) -> Unit = {},
) {
    val currentOnChange by rememberUpdatedState(onValueChange)
    val currentOnNext by rememberUpdatedState(onNext)

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            EditText(ctx).apply {
                background = null
                val padH = (16 * resources.displayMetrics.density).toInt()
                val padV = (12 * resources.displayMetrics.density).toInt()
                setPadding(padH, padV, padH, padV)
                gravity = Gravity.START or Gravity.TOP
                textDirection = android.view.View.TEXT_DIRECTION_FIRST_STRONG
                setText(value)
                setSelection(value.length)
                addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                    override fun afterTextChanged(s: Editable?) {
                        currentOnChange(s?.toString() ?: "")
                    }
                })
                setOnEditorActionListener { _, actionId, _ ->
                    val next = currentOnNext
                    if (actionId == EditorInfo.IME_ACTION_NEXT && next != null) {
                        next()
                        true
                    } else {
                        false
                    }
                }
                onCreated(this)
            }
        },
        onRelease = { onReleased(it) },
        update = { et ->
            if (et.text.toString() != value) {
                et.setText(value)
                et.setSelection(value.length)
            }
            et.setTextColor(textColor.toArgb())
            et.setHintTextColor(textColor.copy(alpha = 0.45f).toArgb())
            et.hint = hint
            et.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)
            et.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            et.paintFlags = if (strikeThrough) {
                et.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
            } else {
                et.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
            }
            if (singleLine) {
                if (et.inputType != InputType.TYPE_CLASS_TEXT) {
                    et.inputType = InputType.TYPE_CLASS_TEXT
                    et.setSingleLine(true)
                }
            } else {
                val multi = InputType.TYPE_CLASS_TEXT or
                    InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                    InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                if (et.inputType != multi) {
                    et.inputType = multi
                    et.setSingleLine(false)
                }
                et.setLineSpacing(0f, 1.2f)
            }
            et.minLines = minLines
            et.imeOptions = if (onNext != null) EditorInfo.IME_ACTION_NEXT else EditorInfo.IME_ACTION_UNSPECIFIED
        },
    )
}

/** Puts the cursor in a classic text field and opens the keyboard. */
fun focusAndShowKeyboard(et: EditText) {
    et.requestFocus()
    et.setSelection(et.text.length)
    val imm = et.context.getSystemService(InputMethodManager::class.java)
    imm?.showSoftInput(et, InputMethodManager.SHOW_IMPLICIT)
}
