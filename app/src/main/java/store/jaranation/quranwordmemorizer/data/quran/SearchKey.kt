package store.jaranation.quranwordmemorizer.data.quran

import java.text.Normalizer

private val WAW_AS_A = Regex("\u0648\u0670")
private val YA_AS_A = Regex("\u0649\u0670(?=[\u0621-\u064A\u0671])")
private val ALEFS = Regex("[\u0627\u0623\u0625\u0622\u0671\u0621\u0624\u0626]")
private val DOUBLES = Regex("([\u0644\u0648\u064A])\\1")

/**
 * One spelling for the Quran's script and everyday Arabic, so a word copied from anywhere can be found.
 * Must do exactly the same as `search_key` in tools/build_quran_db.py.
 */
fun searchKey(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFKC)
    .replace(WAW_AS_A, "").replace(YA_AS_A, "")
    .filter { it in '\u0621'..'\u063A' || it in '\u0641'..'\u064A' || it == '\u0671' }
    .replace(ALEFS, "").replace('\u0649', '\u064A').replace('\u0629', '\u0647')
    .replace(DOUBLES, "$1")
