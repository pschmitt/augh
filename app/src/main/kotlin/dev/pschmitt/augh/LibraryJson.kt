package dev.pschmitt.augh

import org.json.JSONArray
import org.json.JSONObject

private const val LIBRARY_VERSION = 1

internal fun Library.toJson(): String =
    JSONObject()
        .put("version", LIBRARY_VERSION)
        .put("signs", JSONArray().also { array -> signs.forEach { array.put(it.toJsonObject()) } })
        .put("currentId", currentId ?: JSONObject.NULL)
        .put("recentTexts", JSONArray(recentTexts))
        .put(
            "settings",
            JSONObject()
                .put("keepScreenAwake", settings.keepScreenAwake)
                .put("maxBrightness", settings.maxBrightness)
                .put("loopPages", settings.loopPages)
                .put("highIntensity", settings.highIntensity),
        )
        .toString()

internal fun Sign.toJsonObject(): JSONObject =
    JSONObject()
        .put("id", id)
        .put("selected", selected)
        .put("transition", transition.name)
        .put("transitionSpeed", transitionSpeed.toDouble())
        .put("tapAction", tapAction.name)
        .putOpt("keepScreenAwake", keepScreenAwake)
        .put(
            "pages",
            JSONArray().also { array ->
                pages.forEach { page ->
                    array.put(
                        JSONObject()
                            .put("text", page.text)
                            .put("font", page.look.font.name)
                            .put("position", page.look.position.name)
                            .put("foreground", page.look.foreground.name)
                            .put("background", page.look.background.name)
                            .put("animation", page.look.animation.name)
                            .put("speed", page.look.speed.toDouble())
                            .put("blinkRateHz", page.look.blinkRateHz.toDouble())
                            .put("blinkIntensity", page.look.blinkIntensity.toDouble())
                    )
                }
            },
        )

/** Throws when [json] is not a library. */
internal fun libraryFromJson(json: String): Library {
    val root = JSONObject(json)
    val settings = root.getJSONObject("settings")
    val defaults = ShowSettings()
    return Library(
        signs = root.getJSONArray("signs").objects().map(::signFromJson),
        currentId = if (root.isNull("currentId")) null else root.getLong("currentId"),
        recentTexts = root.getJSONArray("recentTexts").strings(),
        settings =
            ShowSettings(
                keepScreenAwake = settings.optBoolean("keepScreenAwake", defaults.keepScreenAwake),
                maxBrightness = settings.optBoolean("maxBrightness", defaults.maxBrightness),
                loopPages = settings.optBoolean("loopPages", defaults.loopPages),
                highIntensity = settings.optBoolean("highIntensity", defaults.highIntensity),
            ),
    )
}

internal fun signFromJson(json: JSONObject): Sign {
    val pages =
        json.getJSONArray("pages").objects().map { page ->
            val defaults = Look()
            Page(
                text = page.getString("text"),
                look =
                    Look(
                        font = enumNamed(page.optString("font")) ?: defaults.font,
                        position = enumNamed(page.optString("position")) ?: defaults.position,
                        foreground = enumNamed(page.optString("foreground")) ?: defaults.foreground,
                        background = enumNamed(page.optString("background")) ?: defaults.background,
                        animation = enumNamed(page.optString("animation")) ?: defaults.animation,
                        speed = page.optDouble("speed", defaults.speed.toDouble()).toFloat(),
                        blinkRateHz =
                            page
                                .optDouble("blinkRateHz", defaults.blinkRateHz.toDouble())
                                .toFloat(),
                        blinkIntensity =
                            page
                                .optDouble("blinkIntensity", defaults.blinkIntensity.toDouble())
                                .toFloat(),
                    ),
            )
        }
    return Sign(
        id = json.getLong("id"),
        pages = pages,
        selected = json.optInt("selected").coerceIn(pages.indices),
        transition = enumNamed(json.optString("transition")) ?: TransitionStyle.NONE,
        transitionSpeed = json.optDouble("transitionSpeed", 1.0).toFloat(),
        tapAction = enumNamed(json.optString("tapAction")) ?: TapAction.OFF,
        keepScreenAwake =
            if (json.has("keepScreenAwake")) json.getBoolean("keepScreenAwake") else null,
    )
}

/**
 * The one deck, the look and the settings that AUGH! up to 1.0.1 kept in its preferences, as a
 * library with one sign. Without a saved deck there is no sign, only the settings.
 */
internal fun libraryFromOldPreferences(old: Map<String, Any?>): Library {
    val defaults = Look()
    val speed = old["speed"] as? Float ?: defaults.speed
    val look =
        Look(
            font = enumNamed(old["font"] as? String) ?: defaults.font,
            foreground = enumNamed(old["foreground"] as? String) ?: defaults.foreground,
            background = enumNamed(old["background"] as? String) ?: defaults.background,
            animation = enumNamed(old["animation"] as? String) ?: defaults.animation,
            speed = speed,
            blinkRateHz = old["blinkRateHz"] as? Float ?: defaults.blinkRateHz,
            blinkIntensity = old["blinkIntensity"] as? Float ?: defaults.blinkIntensity,
        )
    val pages = oldTexts(old["pages"]).map { Page(it, look) }
    val sign =
        if (pages.isEmpty()) null
        else
            Sign(
                id = 1,
                pages = pages,
                selected = (old["selectedPage"] as? Int ?: 0).coerceIn(pages.indices),
                transition = enumNamed(old["transition"] as? String) ?: TransitionStyle.NONE,
                transitionSpeed = speed,
                tapAction = enumNamed(old["tapAction"] as? String) ?: TapAction.OFF,
            )
    val settings = ShowSettings()
    return Library(
        signs = listOfNotNull(sign),
        currentId = sign?.id,
        recentTexts =
            oldTexts(old["recentTexts"]).filter { it.isNotBlank() }.take(MAX_RECENT_TEXTS),
        settings =
            ShowSettings(
                keepScreenAwake = old["keepScreenAwake"] as? Boolean ?: settings.keepScreenAwake,
                maxBrightness =
                    old["maxBrightnessWhenPresenting"] as? Boolean ?: settings.maxBrightness,
                loopPages = old["loopPages"] as? Boolean ?: settings.loopPages,
                highIntensity = old["highIntensityMode"] as? Boolean ?: settings.highIntensity,
            ),
    )
}

private fun oldTexts(saved: Any?): List<String> =
    runCatching { JSONArray(saved as String).strings() }.getOrDefault(emptyList())

private fun JSONArray.objects() = List(length()) { getJSONObject(it) }

private fun JSONArray.strings() = List(length()) { optString(it) }

/** The value called [name], whichever way it is capitalised. */
internal inline fun <reified T : Enum<T>> enumNamed(name: String?): T? =
    enumValues<T>().firstOrNull { it.name.equals(name, ignoreCase = true) }
