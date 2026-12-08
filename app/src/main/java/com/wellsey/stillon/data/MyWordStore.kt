package com.wellsey.stillon.data

import android.content.Context
import android.content.SharedPreferences
import com.wellsey.stillon.detect.MyWord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

/** The words and phrases you've taught the app, saved on the phone. */
object MyWordStore {
    private var prefs: SharedPreferences? = null
    private val _words = MutableStateFlow<List<MyWord>>(emptyList())
    val words: StateFlow<List<MyWord>> = _words

    fun init(ctx: Context) {
        if (prefs != null) return
        val p = ctx.getSharedPreferences("my_words", Context.MODE_PRIVATE)
        prefs = p
        _words.value = try {
            val arr = JSONArray(p.getString("words", "[]"))
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.getJSONObject(i)
                val kind = MyWord.Kind.entries.firstOrNull { it.name == o.optString("kind") } ?: return@mapNotNull null
                MyWord(o.optString("phrase"), kind, o.optString("meaning"), o.optString("also"))
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** Adds [word], or replaces [replacing] with it. */
    fun save(word: MyWord, replacing: MyWord? = null) {
        val clean = word.copy(phrase = word.phrase.trim(), meaning = word.meaning.trim(), alsoActivity = word.alsoActivity.trim())
        val list = _words.value.toMutableList()
        val i = if (replacing != null) list.indexOf(replacing) else -1
        if (i >= 0) list[i] = clean else list += clean
        write(list)
    }

    fun remove(word: MyWord) = write(_words.value - word)

    private fun write(list: List<MyWord>) {
        _words.value = list
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().put("phrase", it.phrase).put("kind", it.kind.name).put("meaning", it.meaning).put("also", it.alsoActivity))
        }
        prefs?.edit()?.putString("words", arr.toString())?.apply()
    }
}
