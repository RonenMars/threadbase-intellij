import org.jetbrains.intellij.platform.gradle.TestFrameworkType

plugins {
    id("org.jetbrains.kotlin.jvm") version "2.3.10"
    id("org.jetbrains.intellij.platform") version "2.16.0"
    id("org.jetbrains.kotlin.plugin.serialization") version "2.3.10"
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

    // Serialization — NOT bundled by platform
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.10.0")

    // Coroutines — DO NOT add as implementation; bundled by platform (intellij-deps-kotlinx.coroutines)
    // Adding it would create a duplicate on the classpath and cause ClassCastException

    // Testing
    testImplementation("org.junit.jupiter:junit-jupiter:5.14.3")
    testImplementation("io.mockk:mockk:1.14.9") {
        // Exclude coroutines — platform bundles its own patched version; adding it causes NoSuchMethodError
        exclude(group = "org.jetbrains.kotlinx", module = "kotlinx-coroutines-core")
        exclude(group = "org.jetbrains.kotlinx", module = "kotlinx-coroutines-bom")
    }
    // Required by IntelliJ Platform test framework — NOT included transitively (IJPL-157292)
    testRuntimeOnly("org.opentest4j:opentest4j:1.3.0")
    testImplementation("junit:junit:4.13.2")
    // Required by Gradle 9 when using useJUnitPlatform() — not included transitively
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.14.3")
    // Required to run JUnit 4 (BasePlatformTestCase) tests via useJUnitPlatform()
    testRuntimeOnly("org.junit.vintage:junit-vintage-engine:5.14.3")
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

    val buildWebview by registering(Exec::class) {
        description = "Build React webview assets into src/main/resources/webview/"
        group = "build"
        workingDir = file("webview")
        commandLine("npm", "run", "build")
        inputs.dir("webview/src")
        inputs.file("webview/package.json")
        inputs.file("webview/vite.config.mts")
        outputs.dir("src/main/resources/webview")
    }

    processResources {
        dependsOn(buildWebview)
    }
}
