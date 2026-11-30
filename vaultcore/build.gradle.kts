import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Pure Kotlin game rules: modes, the 10,000-level forge, the vault run state machine, scoring and economy.
plugins {
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    testImplementation(libs.junit)
}

tasks.test {
    maxHeapSize = "2g"
    testLogging { showStandardStreams = true; events("failed"); exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
    for (key in listOf("audit.out", "sim.runs")) providers.systemProperty(key).orNull?.let { systemProperty(key, it) }
}
