package com.personal.musicdl

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Ajustes y estadísticas sencillas guardadas en SharedPreferences. */
class Prefs(context: Context) {
    private val p = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var auddToken: String
        get() = p.getString("audd_token", "") ?: ""
        set(v) = p.edit().putString("audd_token", v).apply()

    var sortKey: SortKey
        get() = runCatching { SortKey.valueOf(p.getString("sort", SortKey.DATE_ADDED.name)!!) }.getOrDefault(SortKey.DATE_ADDED)
        set(v) = p.edit().putString("sort", v.name).apply()

    var sortAsc: Boolean
        get() = p.getBoolean("sort_asc", false)
        set(v) = p.edit().putBoolean("sort_asc", v).apply()

    var minDurationSec: Int
        get() = p.getInt("min_dur", 30)
        set(v) = p.edit().putInt("min_dur", v).apply()

    var excludedFolders: Set<String>
        get() = p.getStringSet("excluded", emptySet())!!.toSet()
        set(v) = p.edit().putStringSet("excluded", v).apply()

    var favorites: Set<String>
        get() = p.getStringSet("favs", emptySet())!!.toSet()
        set(v) = p.edit().putStringSet("favs", v).apply()

    /** Últimos ids reproducidos, el más reciente primero. */
    var history: List<Long>
        get() = JSONArray(p.getString("history", "[]")).let { a -> (0 until a.length()).map { a.getLong(it) } }
        set(v) = p.edit().putString("history", JSONArray(v.take(500)).toString()).apply()

    var historyTotal: Int
        get() = p.getInt("history_total", 0)
        set(v) = p.edit().putInt("history_total", v).apply()

    var playCounts: Map<Long, Int>
        get() = JSONObject(p.getString("counts", "{}")!!).let { o ->
            o.keys().asSequence().associate { it.toLong() to o.getInt(it) }
        }
        set(v) = p.edit().putString("counts", JSONObject(v.mapKeys { it.key.toString() }).toString()).apply()

    var searchHistory: List<String>
        get() = JSONArray(p.getString("search_hist", "[]")).let { a -> (0 until a.length()).map { a.getString(it) } }
        set(v) = p.edit().putString("search_hist", JSONArray(v.take(15)).toString()).apply()

    var recognized: List<String>
        get() = JSONArray(p.getString("recognized", "[]")).let { a -> (0 until a.length()).map { a.getString(it) } }
        set(v) = p.edit().putString("recognized", JSONArray(v.take(30)).toString()).apply()

    /** 0 = según el sistema, 1 = día, 2 = noche */
    var themeMode: Int
        get() = p.getInt("theme", 0)
        set(v) = p.edit().putInt("theme", v).apply()

    /** Categorías del usuario: nombre → ids de canciones (en orden de creación). */
    var categories: Map<String, List<Long>>
        get() {
            val o = JSONObject(p.getString("categories", "{}")!!)
            val m = LinkedHashMap<String, List<Long>>()
            o.keys().forEach { k -> val a = o.getJSONArray(k); m[k] = (0 until a.length()).map { a.getLong(it) } }
            return m
        }
        set(v) {
            val o = JSONObject()
            v.forEach { (k, ids) -> o.put(k, JSONArray(ids)) }
            p.edit().putString("categories", o.toString()).apply()
        }

    var coverVersion: Int
        get() = p.getInt("cover_v", 0)
        set(v) = p.edit().putInt("cover_v", v).apply()

    /** 0 = menú simplificado (iconos), 1 = detallado */
    var menuStyle: Int
        get() = p.getInt("menu_style", 0)
        set(v) = p.edit().putInt("menu_style", v).apply()

    var dropAnimation: Boolean
        get() = p.getBoolean("drop_anim", true)
        set(v) = p.edit().putBoolean("drop_anim", v).apply()

    /** Mosaico/widget: 0 = audio interno (Android pide permiso), 1 = micrófono directo (sin diálogo) */
    var quickMode: Int
        get() = p.getInt("quick_mode", 0)
        set(v) = p.edit().putInt("quick_mode", v).apply()
}
