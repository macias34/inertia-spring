import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi

plugins {
    `java-library`
    `maven-publish`
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.power.assert)
    alias(libs.plugins.detekt)
    alias(libs.plugins.spotless)
}

description = "inertia-spring: the Inertia.js v3 server protocol for Spring MVC"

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
    api(platform(libs.spring.boot.dependencies))
    api(libs.spring.webmvc)
    // PrecognitionAdvisor is an AOP advisor: an app's auto-proxy creator applies it to @Precognitive handlers.
    api(libs.spring.aop)
    // Props are written with the app's JsonMapper, a part of InertiaConfig.
    api(libs.jackson.databind)
    implementation(libs.jackson.module.kotlin)
    // The servlet container of the app provides the servlet API.
    compileOnly(libs.jakarta.servlet.api)

    testImplementation(libs.spring.test)
    // Shows that a redirect keeps the cookie of a session Spring Session starts on that request.
    testImplementation(libs.spring.session.core)
    testImplementation(libs.jakarta.servlet.api)
    // Bean Validation for the tests of @Valid forms; the app brings its own provider.
    testImplementation(libs.hibernate.validator)
    testImplementation(libs.expressly)
    testImplementation(libs.logback.classic)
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
        create<MavenPublication>("inertia") {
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
