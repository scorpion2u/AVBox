package com.github.avbox.osc.data

import com.github.avbox.osc.util.KV
import com.github.avbox.osc.util.KVKeys
import org.json.JSONArray
import org.json.JSONObject

/** 音乐页的「最近听过」与「收藏」。本地歌曲的 id 是 content:// 地址。 */
object MusicLibrary {

    private const val MAX_RECENT = 50

    data class Item(
        val source: String,
        val id: String,
        val name: String,
        val subtitle: String = "",
        val pic: String = "",
        val local: Boolean = false,
    ) {
        fun sameAs(other: Item): Boolean = source == other.source && id == other.id
    }

    fun recent(): List<Item> = read(KVKeys.MUSIC_RECENT)

    fun favorites(): List<Item> = read(KVKeys.MUSIC_FAVORITES)

    fun addRecent(item: Item) {
        val list = recent()
        if (list.firstOrNull() == item) return
        write(KVKeys.MUSIC_RECENT, (listOf(item) + list.filterNot { it.sameAs(item) }).take(MAX_RECENT))
    }

    fun isFavorite(item: Item): Boolean = favorites().any { it.sameAs(item) }

    fun setFavorite(item: Item, favorite: Boolean) {
        val others = favorites().filterNot { it.sameAs(item) }
        write(KVKeys.MUSIC_FAVORITES, if (favorite) listOf(item) + others else others)
    }

    private fun read(key: String): List<Item> = runCatching {
        val array = JSONArray(KV.get(key, "[]"))
        List(array.length()) { index ->
            val json = array.getJSONObject(index)
            Item(
                source = json.optString("source"),
                id = json.optString("id"),
                name = json.optString("name"),
                subtitle = json.optString("subtitle"),
                pic = json.optString("pic"),
                local = json.optBoolean("local"),
            )
        }
    }.getOrDefault(emptyList())

    private fun write(key: String, items: List<Item>) {
        val array = JSONArray()
        items.forEach {
            array.put(
                JSONObject()
                    .put("source", it.source)
                    .put("id", it.id)
                    .put("name", it.name)
                    .put("subtitle", it.subtitle)
                    .put("pic", it.pic)
                    .put("local", it.local),
            )
        }
        KV.put(key, array.toString())
    }
}
