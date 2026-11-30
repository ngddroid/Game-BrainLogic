// Top-level build file. Modules: :app (Android, Compose + embedded Godot) and :vaultcore (pure Kotlin game rules).
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.jvm) apply false
}
