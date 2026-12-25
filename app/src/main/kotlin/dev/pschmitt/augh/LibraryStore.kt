package dev.pschmitt.augh

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject

/**
 * Keeps the [Library]. One per process: AUGH! can be open in two tasks at once when another app
 * started it, and neither may write over what the other one saved.
 */
internal class LibraryStore private constructor(context: Context) {
    private val preferences = context.getSharedPreferences("augh_library", Context.MODE_PRIVATE)

    var library by mutableStateOf(load(preferences, context))
        private set

    /** What another app asked to show. It never becomes one of the saved signs. */
    var borrowed by mutableStateOf(loadBorrowed(preferences))
        private set

    fun update(change: (Library) -> Library) {
        val next = change(library)
        if (next == library) return
        library = next
        preferences.edit().putString(KEY_LIBRARY, next.toJson()).apply()
    }

    fun borrow(sign: Sign) {
        borrowed = sign
        preferences.edit().putString(KEY_BORROWED, sign.toJsonObject().toString()).apply()
    }

    companion object {
        private const val KEY_LIBRARY = "library"
        private const val KEY_UNREADABLE = "unreadable"
        private const val KEY_BORROWED = "borrowed"

        /** Where AUGH! up to 1.0.1 kept its deck. Still holds the crash report setting. */
        const val OLD_PREFERENCES = "augh"

        private var instance: LibraryStore? = null

        @Synchronized
        fun get(context: Context): LibraryStore =
            instance ?: LibraryStore(context.applicationContext).also { instance = it }

        private fun load(preferences: SharedPreferences, context: Context): Library {
            val saved = preferences.getString(KEY_LIBRARY, null)
            saved
                ?.let { runCatching { libraryFromJson(it) }.getOrNull() }
                ?.let {
                    return it
                }
            // The old deck is read, never changed or removed: going back to the old version, or a
            // failed write here, loses nothing
            val old = context.getSharedPreferences(OLD_PREFERENCES, Context.MODE_PRIVATE)
            val library = libraryFromOldPreferences(old.all)
            preferences
                .edit()
                .apply { if (saved != null) putString(KEY_UNREADABLE, saved) }
                .putString(KEY_LIBRARY, library.toJson())
                .commit()
            return library
        }

        private fun loadBorrowed(preferences: SharedPreferences): Sign? =
            preferences.getString(KEY_BORROWED, null)?.let {
                runCatching { signFromJson(JSONObject(it)) }.getOrNull()
            }
    }
}
