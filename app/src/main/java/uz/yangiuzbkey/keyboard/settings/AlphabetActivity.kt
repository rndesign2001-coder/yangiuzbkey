package uz.yangiuzbkey.keyboard.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import uz.yangiuzbkey.keyboard.R
import uz.yangiuzbkey.keyboard.util.Transliterator

/** Short guide to the 2026 alphabet and a converter between the three scripts. */
class AlphabetActivity : AppCompatActivity() {

    private lateinit var input: TextInputEditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val muted = com.google.android.material.R.attr.colorOnSurfaceVariant
        val col = vertical(16)
        col.addView(text(getString(R.string.alphabet_intro), 15f))

        col.addView(sectionTitle(getString(R.string.alphabet_letters)))
        val letters = card()
        val rows = vertical(16)
        for ((old, new, example) in LETTERS) {
            rows.addView(LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(6), 0, dp(6))
                addView(text("$old  →  $new", 20f, true), LinearLayout.LayoutParams(0, WRAP, 1f))
                addView(text(example, 15f, attr = muted), LinearLayout.LayoutParams(0, WRAP, 1f))
            })
        }
        letters.addView(rows)
        col.addView(letters)

        col.addView(sectionTitle(getString(R.string.alphabet_convert)))
        input = TextInputEditText(this).apply { minLines = 4; gravity = Gravity.TOP; id = R.id.alphabet_input }
        if (savedInstanceState == null) input.setText(intent.getStringExtra(EXTRA_TEXT).orEmpty())
        col.addView(TextInputLayout(this, null, com.google.android.material.R.attr.textInputOutlinedStyle).apply {
            hint = getString(R.string.alphabet_input)
            addView(input)
        })
        val buttons = LinearLayout(this).apply { setPadding(0, dp(8), 0, 0) }
        fun target(label: Int, script: String) = buttons.addView(MaterialButton(this).apply {
            text = getString(label); maxLines = 1
            setOnClickListener { convert(script) }
        }, LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginStart = dp(4); marginEnd = dp(4) })
        target(R.string.to_new, Transliterator.NEW)
        target(R.string.to_latn, Transliterator.LATN)
        target(R.string.to_cyrl, Transliterator.CYRL)
        col.addView(buttons)
        col.addView(MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = getString(R.string.copy_result)
            setOnClickListener { copy() }
        }, LinearLayout.LayoutParams(MATCH, WRAP).apply { marginStart = dp(4); marginEnd = dp(4) })
        col.addView(text(getString(R.string.alphabet_note), 13f, attr = muted).apply { setPadding(dp(4), dp(8), dp(4), 0) })

        col.addView(sectionTitle(getString(R.string.alphabet_typing)))
        col.addView(text(getString(R.string.alphabet_typing_text), 15f))

        setScreen(getString(R.string.alphabet_title), ScrollView(this).apply { addView(col) })
        if (savedInstanceState == null && !input.text.isNullOrEmpty()) convert(Transliterator.NEW)
    }

    private fun convert(script: String) {
        val old = input.text?.toString().orEmpty()
        val new = Transliterator.convert(old, script)
        if (new == old) Toast.makeText(this, R.string.nothing_to_convert, Toast.LENGTH_SHORT).show()
        else { input.setText(new); input.setSelection(new.length) }
    }

    private fun copy() {
        val out = input.text?.toString().orEmpty()
        if (out.isEmpty()) return
        (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("text", out))
        Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show()
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }

    companion object {
        const val EXTRA_TEXT = "text"
        private val LETTERS = listOf(
            Triple("Oʻ oʻ", "Ö ö", "oʻzbek → özbek"),
            Triple("Gʻ gʻ", "Ğ ğ", "togʻ → toğ"),
            Triple("Sh sh", "Ş ş", "shahar → şahar"),
            Triple("Ch ch", "Ç ç", "choy → çoy"),
        )
    }
}
