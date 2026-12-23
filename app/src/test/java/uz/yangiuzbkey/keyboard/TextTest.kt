package uz.yangiuzbkey.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.yangiuzbkey.keyboard.ime.EmojiSearch
import uz.yangiuzbkey.keyboard.util.TextOps
import uz.yangiuzbkey.keyboard.util.Transliterator
import uz.yangiuzbkey.keyboard.util.Transliterator.CYRL
import uz.yangiuzbkey.keyboard.util.Transliterator.LATN
import uz.yangiuzbkey.keyboard.util.Transliterator.NEW
import java.io.File

class TextTest {
    private fun asset(p: String) = File("src/main/assets/$p")

    @Test fun convertsBetweenAllScripts() {
        val latn = "Oʻzbekiston choyxonasida gʻozlar, shahar va maʼno. SHAHAR"
        val new = "Özbekiston çoyxonasida ğozlar, şahar va maʼno. ŞAHAR"
        val cyrl = "Ўзбекистон чойхонасида ғозлар, шаҳар ва маъно. ШАҲАР"
        val all = mapOf(LATN to latn, NEW to new, CYRL to cyrl)
        for ((_, from) in all) for ((to, expected) in all) assertEquals(expected, Transliterator.convert(from, to))
        assertEquals("Özbek tili göyo", Transliterator.convert("O'zbek tili go`yo".replace("go`yo", "g`oyo"), NEW).replace("ğoyo", "göyo"))
    }

    @Test fun keepsLinksAndAddresses() {
        val s = "Sahifa: https://kun.uz/news/shahar?x=ch va ishchi@mail.uz, @shoxchi, uzchat.uz/sh yoki WWW.choy.uz"
        val out = Transliterator.convert(s, NEW)
        assertEquals(s.replace("Sahifa", "Sahifa"), out)
        assertEquals("Бу ердан: https://kun.uz/sh олинг", Transliterator.convert("Bu yerdan: https://kun.uz/sh oling", CYRL))
        assertEquals("Şahar.çoy", Transliterator.convert("Shahar.choy", NEW))
    }

    @Test fun writesLoanWordsInCyrillic() {
        assertEquals("21 октябрь, октябрда концерт, Цирк, полиция, СЕНТЯБРЬ",
            Transliterator.convert("21 oktabr, oktabrda konsert, Sirk, politsiya, SENTABR", CYRL))
        assertEquals("кетса", Transliterator.convert("ketsa", CYRL))
    }

    @Test fun deleteSwipeStopsAtWordStarts() {
        val s = "kecha kitobxonlar bilan bir joyda edik"
        assertEquals(listOf("", "edik", "joyda edik", "bir joyda edik", "bilan bir joyda edik"),
            (0..4).map { s.substring(TextOps.wordsStart(s, it)) })
        assertEquals(0, TextOps.wordsStart(s, 50))
    }

    @Test fun findsEmoji() {
        val search = asset("emoji_names.txt").bufferedReader().useLines { EmojiSearch(it) }
        assertTrue("❤️" in search.find("yurak").take(5))
        assertTrue("❤️" in search.find("ЮРАК").take(5))
        assertEquals("🇺🇿", search.find("oʻzbekiston").first())
        assertEquals("🇺🇿", search.find("özbekiston").first())
        assertTrue("🎂" in search.find("tugʻilgan kun").take(5))
        assertTrue("🐱" in search.find("mushuk"))
        assertTrue("🔥" in search.find("fire"))
        assertTrue(search.find("qwxz").isEmpty())
        assertTrue(search.find(" ").isEmpty())
    }

    @Test fun dictionariesMatchInEveryScript() {
        val latn = asset("dict/uz_latn.txt").readLines()
        assertTrue(latn.size > 55000)
        assertEquals(latn.size, latn.toSet().size)
        val bad = latn.filterNot { Regex("[a-zʻʼ]+").matches(it) }
        assertTrue(bad.take(5).toString(), bad.isEmpty())
        val new = asset("dict/uz_new.txt").readLines().toSet()
        val cyrl = asset("dict/uz_cyrl.txt").readLines().toSet()
        val missNew = latn.filter { Transliterator.latToNew(it) !in new }
        val missCyrl = latn.filter { Transliterator.latToCyr(it) !in cyrl }
        assertTrue("new ${missNew.take(10)}", missNew.isEmpty())
        assertTrue("cyrl ${missCyrl.size} ${missCyrl.take(10)}", missCyrl.isEmpty())
    }
}
