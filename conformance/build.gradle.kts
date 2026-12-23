plugins {
    application
    alias(libs.plugins.kotlin.jvm)
    // @Precognitive works through CGLIB proxies, so the @Controller classes and their methods must be open.
    alias(libs.plugins.kotlin.spring)
    alias(libs.plugins.detekt)
    alias(libs.plugins.spotless)
}

description = "inertia-spring conformance: the Express test server of inertiajs/inertia, ported onto inertia-spring"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

// Bean Validation reads @Valid on a type argument (List<@Valid ItemForm>) from the bytecode.
kotlin {
    compilerOptions {
        freeCompilerArgs.add("-Xemit-jvm-type-annotations")
    }
}

application {
    mainClass = "io.github.macias34.inertia.conformance.ConformanceAppKt"
}

dependencies {
    implementation(platform(libs.spring.boot.dependencies))
    implementation(project(":inertia-spring-boot-starter"))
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

// Rules that need type resolution (e.g. ForbiddenMethodCall) only run in detektMain.
tasks.check {
    dependsOn("detektMain")
}
