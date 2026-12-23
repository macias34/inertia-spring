import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi

plugins {
    `java-library`
    `maven-publish`
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.power.assert)
    alias(libs.plugins.detekt)
    alias(libs.plugins.spotless)
}

description = "inertia-spring Vite: asset tags, the React refresh preamble and the manifest hash for a Vite build"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

// A library: every public declaration states its visibility and type on purpose.
kotlin {
    explicitApi()
}

dependencies {
    // The manifest is Vite's file, not app data: a tree read with a JsonMapper of its own.
    implementation(platform(libs.spring.boot.dependencies))
    implementation(libs.jackson.databind)

    testImplementation(libs.kotest.runner.junit6)
    testImplementation(libs.kotest.assertions.core)
}

// Better assertion messages in tests: shows the value of every part of the expression.
@OptIn(ExperimentalKotlinGradlePluginApi::class)
powerAssert {
    functions = setOf("kotlin.assert", "io.kotest.matchers.shouldBe")
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom(files("$rootDir/config/detekt/detekt.yml"))
}

spotless {
    kotlin {
        ktlint(libs.versions.ktlint.get())
    }
    kotlinGradle {
        ktlint(libs.versions.ktlint.get())
    }
}

// Published with publishToMavenLocal as io.github.macias34:<project name>.
publishing {
    publications {
        create<MavenPublication>("inertiaVite") {
            from(components["java"])
        }
    }
}

tasks.withType<Test> {
    useJUnitPlatform()
}

// Rules that need type resolution (e.g. ForbiddenMethodCall) only run in detektMain/detektTest.
tasks.check {
    dependsOn("detektMain", "detektTest")
}
