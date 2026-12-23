package uz.yangiuzbkey.keyboard

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputConnectionWrapper
import android.widget.EditText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import org.robolectric.util.ReflectionHelpers
import uz.yangiuzbkey.keyboard.ime.ClipboardHistory
import uz.yangiuzbkey.keyboard.ime.SuggestionEngine
import uz.yangiuzbkey.keyboard.ime.SuggestionStrip
import uz.yangiuzbkey.keyboard.ime.YangiKeyboardService
import uz.yangiuzbkey.keyboard.keyboard.Key
import uz.yangiuzbkey.keyboard.keyboard.KeyboardView
import uz.yangiuzbkey.keyboard.util.Transliterator
import java.io.File

/** Drives the real keyboard service against a real text field. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h800dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ServiceTest {
    private lateinit var service: YangiKeyboardService
    private lateinit var field: EditText
    private lateinit var root: View

    private fun <T> get(name: String): T = ReflectionHelpers.getField(service, name)
    private val kv: KeyboardView get() = get("kv")
    private val strip: SuggestionStrip get() = get("strip")
    private val text get() = field.text.toString()

    @Before fun setUp() {
        val ctx = org.robolectric.RuntimeEnvironment.getApplication()
        androidx.preference.PreferenceManager.getDefaultSharedPreferences(ctx).edit()
            .putString("languages", "uz_latn,uz_new,en").putString("current_language", "uz_latn").commit()
        service = Robolectric.buildService(YangiKeyboardService::class.java).create().get()
        root = service.onCreateInputView()
        open("")
    }

    /** Focuses a field holding [value] with the cursor at the end. */
    private fun open(value: String, restarting: Boolean = false, type: Int = InputType.TYPE_CLASS_TEXT or
        InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_MULTI_LINE, ime: Int = 0) {
        if (!restarting) {
            field = EditText(service).apply { inputType = type; imeOptions = ime; setText(value); setSelection(value.length) }
            val act = Robolectric.buildActivity(android.app.Activity::class.java).setup().get()
            act.setContentView(field); field.requestFocus()
        }
        val info = EditorInfo()
        // Robolectric does not route key events back to the view, so hand them over directly.
        val ic: InputConnection = object : InputConnectionWrapper(field.onCreateInputConnection(info), true) {
            override fun sendKeyEvent(event: KeyEvent) = field.dispatchKeyEvent(event)
        }
        ReflectionHelpers.setField(service, "mStartedInputConnection", ic)
        ReflectionHelpers.setField(service, "mInputConnection", ic)
        ReflectionHelpers.setField(service, "mInputEditorInfo", info)
        service.onStartInputView(info, restarting)
        get<SuggestionEngine>("engine").awaitIdle()
        ShadowLooper.idleMainLooper()
        root.measure(View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1600, View.MeasureSpec.AT_MOST))
        root.layout(0, 0, root.measuredWidth, root.measuredHeight)
    }

    private fun type(s: String) = s.forEach {
        if (it == ' ') service.onKey(Key(Key.SPACE, " "), " ")
        else service.onKey(Key.char(it.toString()), if (kv.shift != KeyboardView.ShiftState.OFF) it.uppercase() else it.toString())
    }

    private fun cells(): List<String?> {
        val list: List<Any> = ReflectionHelpers.getField(strip, "cells")
        return list.map { ReflectionHelpers.getField<String?>(it, "text") }
    }

    private fun tapCell(label: String) {
        val list: List<Any> = ReflectionHelpers.getField(strip, "cells")
        val cell = list.first { ReflectionHelpers.getField<String?>(it, "text") == label }
        ReflectionHelpers.getField<() -> Unit>(cell, "onTap")()
    }

    private fun shot(name: String) {
        val dir = System.getProperty("shots") ?: return
        root.measure(View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1600, View.MeasureSpec.AT_MOST))
        root.layout(0, 0, root.measuredWidth, root.measuredHeight)
        val b = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(b))
        File(dir).mkdirs()
        File(dir, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun shiftFollowsTheTextOfEachField() {
        assertEquals("empty field starts a sentence", KeyboardView.ShiftState.ON, kv.shift)
        open("bugun maktabga ")
        assertEquals("middle of a sentence", KeyboardView.ShiftState.OFF, kv.shift)
        type("bordim")
        assertEquals("bugun maktabga bordim", text)
        kv.shift = KeyboardView.ShiftState.LOCKED
        open("salom ", restarting = false)
        assertEquals("caps lock does not leak", KeyboardView.ShiftState.OFF, kv.shift)
        kv.shift = KeyboardView.ShiftState.LOCKED
        open("", restarting = true)
        assertEquals("caps lock survives a restart", KeyboardView.ShiftState.LOCKED, kv.shift)
        open("Tugadi. ")
        assertEquals(KeyboardView.ShiftState.ON, kv.shift)
    }

    @Test fun glideAlternativeReplacesTheWord() {
        open("bugun ")
        service.onGlide("salom")
        val first = text
        assertTrue(first, first.startsWith("bugun s"))
        val other = cells().filterNotNull().first()
        tapCell(other)
        assertEquals("bugun $other ", text)
        service.onGlide("kitob")
        service.onFunctional(Key.DELETE)
        assertEquals("one tap removes the glided word", "bugun $other ", text)
    }

    @Test fun deleteSwipeRemovesWholeWords() {
        open("kecha kitobxonlar bilan bir joyda edik")
        for (n in listOf(1, 2, 3, 4, 3)) service.onDeleteSwipe(n)
        service.onDeleteSwipeEnd(true)
        assertEquals("kecha kitobxonlar bilan ", text)
        service.onDeleteSwipe(2); service.onDeleteSwipeEnd(false)
        assertEquals("kecha kitobxonlar bilan ", text)
        assertEquals(text.length, field.selectionStart)
    }

    @Test fun emojiDeleteRemovesTheWholeEmoji() {
        for (e in listOf("🇺🇿", "👨‍👩‍👧‍👦", "👍🏽", "❤️", "😀")) {
            open("a$e")
            service.onEmojiDelete(); ShadowLooper.idleMainLooper()
            assertEquals(e, "a", text)
        }
    }

    @Test fun numberPadTypesSpacesAndReturns() {
        open("tel ")
        service.onFunctional(Key.NUMPAD)
        val keys = kv.keyboard!!.rows.flatten()
        assertTrue(keys.any { it.code == Key.SPACE } && keys.any { it.code == Key.ALPHA } && keys.any { it.code == Key.DELETE })
        type("90 123")
        assertEquals("tel 90 123", text)
        shot("numpad")
        service.onFunctional(Key.ALPHA)
        assertTrue(kv.keyboard!!.rows.flatten().any { it.label == "q" })
    }

    @Test fun incognitoKeepsTheClipboardOut() {
        val cm = service.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val history: ClipboardHistory = get("clipHistory")
        cm.setPrimaryClip(ClipData.newPlainText("", "oddiy")); ShadowLooper.idleMainLooper()
        assertEquals(listOf("oddiy"), history.items.map { it.text })
        open("", ime = 0x1000000)
        cm.setPrimaryClip(ClipData.newPlainText("", "maxfiy")); ShadowLooper.idleMainLooper()
        open("")
        assertEquals(listOf("oddiy"), history.items.map { it.text })
        history.remove(history.items.first())
        open("")
        assertTrue("a removed clip stays removed", history.items.isEmpty())
    }

    @Test fun oldClipsExpireButPinnedStay() {
        val history: ClipboardHistory = get("clipHistory")
        history.add("eski"); history.add("mahkam"); history.togglePin(history.items.first { it.text == "mahkam" })
        Thread.sleep(5)
        history.purge(0); assertEquals(2, history.items.size)
        history.purge(1); assertEquals(listOf("mahkam"), history.items.map { it.text })
    }

    @Test fun clipboardSearchPastesSeveral() {
        val history: ClipboardHistory = get("clipHistory")
        history.add("Manzil: Toshkent"); history.add("karta raqami"); history.add("Тошкент шаҳри")
        open("x ")
        service.onToolbar(SuggestionStrip.Action.CLIPBOARD); shot("clipboard")
        service.onClipSearch()
        type("toshkent")
        assertEquals("typing stays out of the app", "x ", text)
        assertEquals(setOf("Manzil: Toshkent", "Тошкент шаҳри"), cells().filterNotNull().drop(1).toSet())
        shot("clip_search")
        tapCell("Тошкент шаҳри"); tapCell("Manzil: Toshkent")
        assertEquals("x Тошкент шаҳриManzil: Toshkent", text)
        service.onFunctional(Key.ENTER)
        type(" ok")
        assertTrue(text.endsWith("Toshkent ok"))
    }

    @Test fun emojiSearch() {
        open("salom ")
        service.onToolbar(SuggestionStrip.Action.EMOJI); shot("emoji")
        service.onEmojiSearch()
        type("yurakk"); service.onFunctional(Key.DELETE)
        shot("emoji_search")
        assertTrue(cells().toString(), "❤️" in cells())
        tapCell("❤️")
        assertEquals("salom ❤️", text)
        open("yangi ")
        type("a")
        assertEquals("a new field ends the search", "yangi a", text)
    }

    @Test fun convertCanBeUndone() {
        open("Shahar va choy https://sh.uz/ch")
        service.onConvert(Transliterator.NEW)
        assertEquals("Şahar va çoy https://sh.uz/ch", text)
        shot("converted")
        service.onConvertUndo()
        assertEquals("Shahar va choy https://sh.uz/ch", text)
    }

    @Test fun suggestionsPredictAndForget() {
        open("ish kerak ")
        type("emas")
        type(" ")
        open("bu kerak ")
        assertTrue(cells().toString(), "emas" in cells())
        shot("suggest")
        // A real long press on the suggestion; delayed work only runs in an attached view.
        Robolectric.buildActivity(android.app.Activity::class.java).setup().get().setContentView(root)
        ShadowLooper.idleMainLooper()
        val list: List<Any> = ReflectionHelpers.getField(strip, "cells")
        val r: android.graphics.RectF = ReflectionHelpers.getField(list.first { ReflectionHelpers.getField<String?>(it, "text") == "emas" }, "rect")
        val now = android.os.SystemClock.uptimeMillis()
        fun touch(a: Int) = strip.onTouchEvent(android.view.MotionEvent.obtain(now, now, a, r.centerX(), r.centerY(), 0))
        touch(android.view.MotionEvent.ACTION_DOWN)
        ShadowLooper.idleMainLooper(600, java.util.concurrent.TimeUnit.MILLISECONDS)
        touch(android.view.MotionEvent.ACTION_UP)
        assertEquals("long press must not type the word", "bu kerak ", text)
        shot("forget")
        tapCell(service.getString(R.string.forget_yes))
        assertFalse(cells().toString(), "emas" in cells())
    }

    @Test fun alphabetHelperConverts() {
        val intent = android.content.Intent().putExtra("text", "Shahar choyxonasi")
        val act = Robolectric.buildActivity(uz.yangiuzbkey.keyboard.settings.AlphabetActivity::class.java, intent)
        act.get().setTheme(R.style.Theme_YangiUzbKey)
        act.setup()
        assertEquals("Şahar çoyxonasi", act.get().findViewById<EditText>(R.id.alphabet_input).text.toString())
        val v = act.get().window.decorView
        v.measure(View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(2300, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, 800, 2300)
        System.getProperty("shots")?.let { d ->
            val b = Bitmap.createBitmap(800, 2300, Bitmap.Config.ARGB_8888); v.draw(Canvas(b))
            File(d, "alphabet.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test fun selectionMenuReturnsConvertedText() {
        val intent = android.content.Intent().putExtra(android.content.Intent.EXTRA_PROCESS_TEXT, "Gʻisht va choʻp")
        val act = Robolectric.buildActivity(uz.yangiuzbkey.keyboard.settings.ProcessTextActivity::class.java, intent).create().get()
        val out = org.robolectric.Shadows.shadowOf(act)
        assertEquals("Ğişt va çöp", out.resultIntent.getStringExtra(android.content.Intent.EXTRA_PROCESS_TEXT))
        assertTrue(act.isFinishing)
    }
}
