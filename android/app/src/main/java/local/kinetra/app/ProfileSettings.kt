package local.kinetra.app

import android.content.Context

internal object ProfileSettings {
    const val NAME = "profileDisplayName"
    const val REVISION = "profileRevision"
    fun normalizeName(value: String) = value.trim().replace(Regex("\\s+"), " ")
    fun validName(value: String): Boolean {
        val name = normalizeName(value)
        return name.codePointCount(0, name.length) <= 40 && name.none { Character.isISOControl(it) }
    }
    fun saveName(context: Context, value: String) {
        require(validName(value))
        val preferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        val editor = preferences.edit().putLong(REVISION, preferences.getLong(REVISION, 0) + 1)
        val name = normalizeName(value)
        if (name.isEmpty()) editor.remove(NAME) else editor.putString(NAME, name)
        check(editor.commit())
    }
}
