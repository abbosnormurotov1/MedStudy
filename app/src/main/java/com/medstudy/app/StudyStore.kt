package com.medstudy.app

import android.content.Context

/** Reading data is isolated per account; guest reading data stays on the device. */
class StudyStore(context: Context, accountId: String?) {
    private val prefs = context.getSharedPreferences("medstudy_reading_${accountId ?: "guest"}", Context.MODE_PRIVATE)
    fun saved(): Set<String> = prefs.getStringSet("saved", emptySet())?.toSet().orEmpty()
    fun completed(): Set<String> = prefs.getStringSet("completed", emptySet())?.toSet().orEmpty()
    fun toggleSaved(id: Int): Set<String> = toggle("saved", id)
    private fun toggle(key: String, id: Int): Set<String> {
        val set = prefs.getStringSet(key, emptySet())?.toMutableSet() ?: mutableSetOf()
        if (!set.add(id.toString())) set.remove(id.toString())
        prefs.edit().putStringSet(key, set).apply()
        return set.toSet()
    }
    fun complete(id: Int): Set<String> {
        val set = completed() + id.toString()
        prefs.edit().putStringSet("completed", set).apply()
        return set
    }
    fun lastRead(): Int = prefs.getInt("last_read", -1)
    fun open(id: Int) { prefs.edit().putInt("last_read", id).apply() }
}

/** Normalizes apostrophes used on Uzbek keyboards without altering stored content. */
fun normalizedSearch(value: String): String = value.trim().lowercase(java.util.Locale.ROOT)
    .replace('‘', '\'').replace('’', '\'').replace('ʻ', '\'').replace('ʼ', '\'').replace('`', '\'')
