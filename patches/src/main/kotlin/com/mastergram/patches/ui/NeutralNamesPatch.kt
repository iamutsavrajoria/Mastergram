package com.mastergram.patches.ui

import app.morphe.patcher.patch.resourcePatch
import com.mastergram.patches.shared.Constants.COMPATIBILITY_INSTAGRAM

/** Longest phrases first, so "Piko settings" does not become "Instagram* settings". */
private val NAMES = listOf(
    "Piko Patches" to "Extra features",
    "Piko patches" to "extra features",
    "Piko settings" to "More settings",
    "Piko" to "Instagram*",
)

private val PIKO_STRING = Regex("(<string name=\"piko_[^\"]*\"[^>]*>)(.*?)(</string>)", RegexOption.DOT_MATCHES_ALL)

// The download patch is applied first and brings its own name with it. Only the
// words people read change; resource names and licence files stay.
@Suppress("unused")
val neutralNamesPatch = resourcePatch(
    name = "Neutral names",
    description = "Takes the add-on's name out of the menus and pop-ups it brings.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_INSTAGRAM)

    execute {
        get("res").listFiles()
            ?.filter { it.name == "values" || it.name.startsWith("values-") }
            ?.map { it.resolve("strings.xml") }
            ?.filter { it.isFile }
            ?.forEach { file ->
                val text = file.readText()
                val renamed = PIKO_STRING.replace(text) { match ->
                    val (open, value, close) = match.destructured
                    open + NAMES.fold(value) { v, (old, new) -> v.replace(old, new) } + close
                }
                if (renamed != text) file.writeText(renamed)
            }
    }
}
