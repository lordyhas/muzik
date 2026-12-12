package com.lordyhas.muzik.data.repository

import android.content.Context
import androidx.core.content.edit
import java.util.TimeZone

/**
 * The day's "Mix for you" (song ids in order), kept in `muzik_prefs` so it stays the same all
 * day, across restarts, and in Android Auto.
 */
object MixStore {

    private const val PREFS = "muzik_prefs"
    private const val KEY_DAY = "mix_day"
    private const val KEY_IDS = "mix_ids"

    /** Days since epoch in the device's time zone: the mix changes at local midnight. */
    fun today(nowMillis: Long = System.currentTimeMillis()): Long =
        (nowMillis + TimeZone.getDefault().getOffset(nowMillis)) / 86_400_000L

    /** The day the stored mix was made for, -1 when there is none. */
    fun day(context: Context): Long = prefs(context).getLong(KEY_DAY, -1L)

    fun ids(context: Context): List<Long> =
        prefs(context).getString(KEY_IDS, null)?.split(",")?.mapNotNull { it.trim().toLongOrNull() }.orEmpty()

    fun save(context: Context, day: Long, ids: List<Long>) {
        prefs(context).edit {
            putLong(KEY_DAY, day)
            putString(KEY_IDS, ids.joinToString(","))
        }
    }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
