plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.google.services) apply false
    alias(libs.plugins.google.devtools.ksp) apply false
    alias(libs.plugins.hilt.android) apply false
}

subprojects {
    layout.buildDirectory.set(
        file("${System.getProperty("java.io.tmpdir")}/CloudPad-build/${project.name}")
    )
}
