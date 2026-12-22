package com.pixelpals.app.feature.home

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import java.util.UUID

/** In-memory Room databases still share selection, growth and household preferences. */
internal class IsolatedHomeContext(base: Context) : ContextWrapper(base) {
    private val prefix = "home-test-${UUID.randomUUID()}-"
    private val names = mutableSetOf<String>()

    override fun getApplicationContext(): Context = this

    @Synchronized
    override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
        val isolatedName = prefix + name
        names.add(isolatedName)
        return baseContext.getSharedPreferences(isolatedName, mode)
    }

    @Synchronized
    fun clearPreferences() {
        names.forEach { baseContext.deleteSharedPreferences(it) }
        names.clear()
    }
}
