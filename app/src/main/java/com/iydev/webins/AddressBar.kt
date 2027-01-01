package com.iydev.webins

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.viewinterop.AndroidView

/**
 * Native EditText: unlike the Compose text field, it scrolls while the cursor handle is dragged to
 * an edge.
 */
@Composable
fun AddressBar(
    value: String,
    onValueChange: (String) -> Unit,
    onGo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnGo by rememberUpdatedState(onGo)
    val textColor = MaterialTheme.colorScheme.onSurface.toArgb()
    val hintColor = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
    val borderColor = MaterialTheme.colorScheme.outline.toArgb()

    AndroidView(
        modifier = modifier,
        factory = { context ->
            EditText(context).apply {
                val density = resources.displayMetrics.density
                setSingleLine()
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
                imeOptions = EditorInfo.IME_ACTION_GO
                hint = "Address or search"
                textSize = 16f
                val side = (12 * density).toInt()
                val vertical = (10 * density).toInt()
                background =
                    GradientDrawable().apply {
                        cornerRadius = 12 * density
                        setStroke(density.toInt().coerceAtLeast(1), borderColor)
                    }
                setPadding(side, vertical, side, vertical)
                addTextChangedListener(
                    object : TextWatcher {
                        override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}

                        override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}

                        override fun afterTextChanged(s: Editable?) {
                            currentOnValueChange(s.toString())
                        }
                    }
                )
                setOnEditorActionListener { view, actionId, _ ->
                    if (actionId != EditorInfo.IME_ACTION_GO) return@setOnEditorActionListener false
                    currentOnGo()
                    view.clearFocus()
                    val keyboard =
                        context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                    keyboard.hideSoftInputFromWindow(view.windowToken, 0)
                    true
                }
            }
        },
        update = { field ->
            field.setTextColor(textColor)
            field.setHintTextColor(hintColor)
            // Only overwrite when the page changed the address, to keep the cursor in place
            if (field.text.toString() != value) field.setText(value)
        },
    )
}
