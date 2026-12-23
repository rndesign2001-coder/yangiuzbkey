package uz.yangiuzbkey.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import uz.yangiuzbkey.keyboard.ime.SuggestionEngine
import uz.yangiuzbkey.keyboard.keyboard.Languages
import java.io.File

class SuggestionEngineTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun engine(id: String) = SuggestionEngine(tmp.root) { File("src/main/assets/$it").inputStream() }
        .also { it.load(Languages.byId(id)); it.awaitIdle() }

    @Test fun suggestsEverydayForms() {
        val e = engine("uz_latn")
        assertTrue("maktabga" in e.suggest("maktabg").words)
        assertTrue("qilyapsiz" in e.suggest("qilyaps").words)
        assertTrue("Кitob".length == 5 && e.suggest("Kito").words.all { it.startsWith("Kito") })
        assertTrue("işlayapman" in engine("uz_new").suggest("işlayapm").words)
        assertTrue("ишлаяпман" in engine("uz_cyrl").suggest("ишлаяпм").words)
    }

    @Test fun inflectedWordsAreNotTypos() {
        for ((id, words) in mapOf(
            "uz_latn" to listOf("uyimizdan", "kitoblarimizdagilar", "telefonlaringizdan", "maktabimizdagi"),
            "uz_new" to listOf("uyimizdan", "döstlarimizdagi", "işxonalarimizdan"),
            "uz_cyrl" to listOf("уйимиздан", "китобларимиздагилар"),
        )) {
            val e = engine(id)
            for (w in words) { assertTrue("$id $w", e.isKnown(w)); assertNull(w, e.suggest(w, 3, true).autocorrect) }
        }
        val e = engine("uz_latn")
        assertFalse(e.isKnown("kitpbqz"))
        assertEquals("maktabga", e.suggest("makatbga", 3, true).autocorrect)
    }

    @Test fun predictsWithoutHistoryAndPrefersOwnPairs() {
        val e = engine("uz_latn")
        assertEquals("alaykum", e.predict("assalomu").first())
        assertTrue("emas" in e.predict("kerak"))
        assertEquals("rahmat", engine("uz_new").predict("katta").first())
        e.learnPair("kerak", "bugun")
        assertEquals("bugun", e.predict("kerak").first())
        assertEquals(3, e.predict("kerak").size)
    }

    @Test fun forgottenWordStaysHiddenAfterRestart() {
        val e = engine("uz_latn")
        repeat(5) { e.learn("maktabgqa"); e.learnPair("kerak", "maktabgqa") }
        assertEquals("maktabgqa", e.suggest("maktabg", 3, false).words.first())
        e.forget("maktabgqa"); e.forget("maktabga")
        fun check(x: SuggestionEngine) {
            assertFalse(x.suggest("maktabg", 3, true).words.any { it == "maktabgqa" || it == "maktabga" })
            assertFalse("maktabgqa" in x.predict("kerak"))
        }
        check(e)
        e.flush(); e.awaitIdle()
        val again = engine("uz_latn")
        check(again)
        again.clearLearned(); again.awaitIdle()
        assertTrue("maktabga" in engine("uz_latn").suggest("maktabg").words)
    }

    @Test fun fullVocabularyKeepsFrequentWords() {
        val e = engine("en")
        repeat(50) { e.learn("zzfavourite") }
        for (i in 0 until 6000) e.learn("zz" + (0..3).map { 'a' + (i shr (it * 4) and 15) }.joinToString(""))
        assertEquals("zzfavourite", e.suggest("zz", 3, false).words.first())
    }

    @Test fun glideReadsApostropheWords() {
        val e = engine("uz_latn")
        assertEquals("maʼno", e.glide("mano").first { it.contains('ʼ') })
        assertTrue("salom" in e.glide("sasdfghjklomn".replace("mn", "m")))
    }

    @Test fun staysFastWithTheLargeList() {
        val e = engine("uz_latn")
        repeat(20) { e.suggest("qwx", 3, true); e.glide("salkjhuiom") }
        val t = System.nanoTime()
        repeat(20) { e.suggest("maktabgz", 3, true) }
        val suggest = (System.nanoTime() - t) / 20_000_000.0
        val g = System.nanoTime()
        repeat(20) { e.glide("salkjhuiom") }
        val glide = (System.nanoTime() - g) / 20_000_000.0
        println("suggest %.1f ms, glide %.1f ms".format(suggest, glide))
        assertTrue("suggest $suggest ms", suggest < 60)
        assertTrue("glide $glide ms", glide < 60)
    }
}
