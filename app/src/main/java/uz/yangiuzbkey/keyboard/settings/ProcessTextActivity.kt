package uz.yangiuzbkey.keyboard.settings

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import uz.yangiuzbkey.keyboard.util.Transliterator

/** Converts text selected in another app to the new alphabet and puts it back in place. */
class ProcessTextActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val text = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString().orEmpty()
        val readOnly = intent.getBooleanExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, false)
        if (text.isNotEmpty()) {
            if (readOnly) startActivity(Intent(this, AlphabetActivity::class.java).putExtra(AlphabetActivity.EXTRA_TEXT, text))
            else setResult(RESULT_OK, Intent().putExtra(Intent.EXTRA_PROCESS_TEXT, Transliterator.convert(text, Transliterator.NEW)))
        }
        finish()
    }
}
