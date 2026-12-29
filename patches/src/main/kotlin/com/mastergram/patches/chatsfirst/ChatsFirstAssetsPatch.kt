package com.mastergram.patches.chatsfirst

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.resourcePatch
import com.mastergram.patches.shared.Constants.COMPATIBILITY_INSTAGRAM

/** Bundled in the patch jar, copied to the same path under the APK's assets. */
private const val SCREENSHOT = "mastergram/chatsfirst.jpg"

// The extension is code only, so the screenshot shown by the card presenting
// ChatsFirst mode (ChatsFirstIntro) travels in the patch jar and is written
// into the APK's assets, where the extension opens it with AssetManager.
@Suppress("unused")
val chatsfirstAssetsPatch = resourcePatch(
    name = "ChatsFirst assets",
    description = "Adds the screenshot shown by the card presenting ChatsFirst mode.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_INSTAGRAM)

    execute {
        val bytes = object {}.javaClass.classLoader.getResourceAsStream(SCREENSHOT)?.use { it.readBytes() }
            ?: throw PatchException("$SCREENSHOT is missing from the patch bundle")
        val target = get("assets/$SCREENSHOT")
        target.parentFile.mkdirs()
        target.writeBytes(bytes)
    }
}
