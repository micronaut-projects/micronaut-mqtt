plugins {
    id("groovy-gradle-plugin")
}

dependencies {
    implementation(libs.graalvm.native.gradle.plugin)
    implementation(providers.gradleProperty("micronaut-build-version").map { "io.micronaut.build.internal:micronaut-kotlin-build-plugins:${it}" }.get())
    implementation (libs.micronaut.gradle.plugin)
}
