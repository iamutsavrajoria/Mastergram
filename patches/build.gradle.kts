group = "com.mastergram"

patches {
    about {
        name = "Mastergram Patches"
        description = "Personal Instagram patches."
        source = "https://github.com/iamutsavrajoria/mastergram"
        author = "Utsav Rajoria"
        contact = "na"
        website = "na"
        license = "GPLv3"
    }
}

dependencies {
    // Provides app.morphe.util.* helpers (DOM, bytecode, references) used by the patches.
    implementation(libs.morphe.patches.library)
}

kotlin {
    compilerOptions {
        freeCompilerArgs.add("-Xcontext-parameters")
    }
}
