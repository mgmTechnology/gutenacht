// AGP 9 bringt die Kotlin-Unterstützung mit; nur der Compose-Compiler kommt dazu.
plugins {
    id("com.android.application") version "9.5.3" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
}
