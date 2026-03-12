import org.jetbrains.intellij.platform.gradle.TestFrameworkType

plugins {
    id("org.jetbrains.kotlin.jvm") version "2.1.21"
    id("org.jetbrains.intellij.platform") version "2.12.0"
    id("org.jetbrains.kotlin.plugin.serialization") version "2.1.21"
}

group = "com.claudehistory"
version = "1.0.0"

repositories {
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

dependencies {
    intellijPlatform {
        webstorm("2025.3")
        bundledPlugin("org.jetbrains.plugins.terminal")
        bundledPlugin("com.intellij.platform.images")
        // instrumentationTools() removed in 2.12.0 — instrumentation is now automatic
        testFramework(TestFrameworkType.Platform)
    }

    // Search — Lucene 9.x (NOT 10.x — Panama FFI conflicts with plugin classloader)
    implementation("org.apache.lucene:lucene-core:9.12.3")
    implementation("org.apache.lucene:lucene-queryparser:9.12.3")
    implementation("org.apache.lucene:lucene-analysis-common:9.12.3")

    // Serialization — NOT bundled by platform
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

    // Coroutines — DO NOT add as implementation; bundled by platform (intellij-deps-kotlinx.coroutines)
    // Adding it would create a duplicate on the classpath and cause ClassCastException

    // Testing
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testImplementation("io.mockk:mockk:1.14.9") {
        // Exclude coroutines — platform bundles its own patched version; adding it causes NoSuchMethodError
        exclude(group = "org.jetbrains.kotlinx", module = "kotlinx-coroutines-core")
        exclude(group = "org.jetbrains.kotlinx", module = "kotlinx-coroutines-bom")
    }
    // Required by IntelliJ Platform test framework — NOT included transitively (IJPL-157292)
    testRuntimeOnly("org.opentest4j:opentest4j:1.3.0")
    testImplementation("junit:junit:4.13.2")
    // Required by Gradle 9 when using useJUnitPlatform() — not included transitively
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.11.4")
    // Required to run JUnit 4 (BasePlatformTestCase) tests via useJUnitPlatform()
    testRuntimeOnly("org.junit.vintage:junit-vintage-engine:5.11.4")
}

kotlin {
    jvmToolchain(21)
}

intellijPlatform {
    pluginConfiguration {
        ideaVersion {
            sinceBuild = "253"
            untilBuild = "263.*"
        }
    }

    signing {
        certificateChainFile = providers.environmentVariable("CERTIFICATE_CHAIN_FILE")
            .map { file(it) }
        privateKeyFile = providers.environmentVariable("PRIVATE_KEY_FILE")
            .map { file(it) }
        password = providers.environmentVariable("PRIVATE_KEY_PASSWORD")
    }

    publishing {
        token = providers.environmentVariable("PUBLISH_TOKEN")
    }

    pluginVerification {
        ides {
            recommended()
        }
    }
}

tasks {
    test {
        useJUnitPlatform()
    }
}
