plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.spring)
    alias(libs.plugins.kotlin.jpa)
    alias(libs.plugins.spring.boot)
    alias(libs.plugins.detekt)
    alias(libs.plugins.spotless)
}

description = "A gallery of what inertia-spring does, one page per feature, on JPA and H2"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

dependencies {
    implementation(platform(libs.spring.boot.dependencies))
    implementation(project(":inertia-spring-boot-starter"))
    implementation(libs.spring.boot.starter.data.jpa)
    runtimeOnly(libs.h2)

    testImplementation(libs.kotest.runner.junit6)
    testImplementation(libs.kotest.assertions.core)
}

// `npm run build` writes the client build to frontend/dist/static/build; as a resources folder it lands on the
// classpath at static/build, where the starter looks for the Vite manifest and Spring serves /build/**.
sourceSets {
    main {
        resources.srcDir("frontend/dist")
    }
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

tasks.withType<Test> {
    useJUnitPlatform()
}

tasks.check {
    dependsOn("detektMain", "detektTest")
}
