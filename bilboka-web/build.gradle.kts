import org.springframework.boot.gradle.tasks.bundling.BootJar

plugins {
    kotlin("jvm")

    id("bilboka.plugin")
}

group = "bilboka"
version = "0.0.1-SNAPSHOT"

dependencies {
    implementation(project(":bilboka-core"))
    implementation(project(":bilboka-client"))

    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("tools.jackson.module:jackson-module-kotlin")
    implementation("org.jetbrains.kotlin:kotlin-reflect")
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation("org.springframework.boot:spring-boot-starter-security-test")

    testImplementation(bilboka.dependencies.Libs.mockk)
    testImplementation(bilboka.dependencies.Libs.springMockk)
    testImplementation(platform(bilboka.dependencies.Libs.okHttp))
    testImplementation("com.squareup.okhttp3:mockwebserver")
    testImplementation("org.jetbrains.exposed:exposed-core:${bilboka.dependencies.Versions.exposed}")
}

tasks.getByName<BootJar>("bootJar") {
    enabled = false
}

tasks.getByName<Jar>("jar") {
    enabled = true
}
