import bilboka.dependencies.Libs
import org.springframework.boot.gradle.tasks.bundling.BootJar

plugins {
    kotlin("jvm")

    id("bilboka.plugin")
}

group = "bilboka"
version = "0.0.1-SNAPSHOT"

repositories {
    mavenCentral()
}

dependencyManagement {
    imports { mavenBom(Libs.springbootDependencies) }
}

dependencies {
    api("org.jetbrains.exposed:exposed-core:${bilboka.dependencies.Versions.exposed}")
    api("org.jetbrains.exposed:exposed-dao:${bilboka.dependencies.Versions.exposed}")
    api("org.jetbrains.exposed:exposed-jdbc:${bilboka.dependencies.Versions.exposed}")
    api("org.jetbrains.exposed:exposed-java-time:${bilboka.dependencies.Versions.exposed}")

    implementation("org.thymeleaf:thymeleaf:3.1.7.RELEASE")
    implementation("org.xhtmlrenderer:flying-saucer-pdf:10.8.0")

    api(project(":bilboka-autosys-integration")) // Autosys-DTO-er er en del av core sitt API

    runtimeOnly("com.h2database:h2")

    testImplementation(bilboka.dependencies.Libs.mockk)
}

tasks.getByName<BootJar>("bootJar") {
    enabled = false
}

tasks.getByName<Jar>("jar") {
    enabled = true
}
