plugins {
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.power.assert) apply false
    alias(libs.plugins.kotlin.spring) apply false
    alias(libs.plugins.kotlin.jpa) apply false
    alias(libs.plugins.spring.boot) apply false
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.spotless)
}

// One group and version for every module: the coordinates apps depend on.
allprojects {
    group = "io.github.macias34"
    version = "0.1.0-SNAPSHOT"
}

spotless {
    kotlinGradle {
        ktlint(libs.versions.ktlint.get())
    }
}
