package com.mastergram.patches.settings

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import com.mastergram.patches.shared.Constants.COMPATIBILITY_INSTAGRAM

private const val ENTRY_POINTS = "Lapp/morphe/extension/instagram/settings/SettingsEntryPoints;"

// The download patch adds its own settings button and gear. Ours is the only one
// kept, and its page opens theirs.
@Suppress("unused")
val singleSettingsButtonPatch = bytecodePatch(
    name = "Single settings button",
    description = "Removes the add-on's own settings buttons.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_INSTAGRAM)

    execute {
        val entryPoints = classDefByOrNull(ENTRY_POINTS) ?: return@execute
        mutableClassDefBy(entryPoints).methods.forEach { method ->
            when (method.name) {
                "addSettingsButton" -> method.addInstructions(0, "return-void")
                "addSettingsGear" -> method.addInstructions(0, "const/4 v0, 0x0\nreturn-object v0")
            }
        }
    }
}
