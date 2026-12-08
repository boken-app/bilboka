package bilboka.plugin

import bilboka.dependencies.Libs
import bilboka.dependencies.Versions
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

val kotlinReflect = "org.jetbrains.kotlin:kotlin-reflect"
val springBootStarter = "org.springframework.boot:spring-boot-starter"
val springBootStarterJdbc = "org.springframework.boot:spring-boot-starter-jdbc"
val springBootStarterTest = "org.springframework.boot:spring-boot-starter-test"
val h2 = "com.h2database:h2" // Kun i tester. I produksjon skal en manglende database stoppe oppstarten

// Versjoner styres av Spring Boot BOM
val jUnitApi = "org.junit.jupiter:junit-jupiter-api"
val jUnitEngine = "org.junit.jupiter:junit-jupiter-engine"
val jUnitParams = "org.junit.jupiter:junit-jupiter-params"
val jUnitPlatformCommons = "org.junit.platform:junit-platform-commons"
val jUnitPlatformLauncher = "org.junit.platform:junit-platform-launcher"

val kotlinStandardLibrary = "org.jetbrains.kotlin:kotlin-stdlib-jdk8:${Versions.kotlin}"

val slf4jApi = "org.slf4j:slf4j-api"
val logbackClassic = "ch.qos.logback:logback-classic"
val locbackCore = "ch.qos.logback:logback-core"

internal fun Project.configureDependencies() = dependencies {
    add("implementation", springBootStarter)
    add("implementation", springBootStarterJdbc)
    add("implementation", kotlinStandardLibrary)
    add("implementation", kotlinReflect)

    add("api", platform(Libs.springbootDependencies))

    add("implementation", slf4jApi)
    add("implementation", logbackClassic)
    add("implementation", locbackCore)

    add("testImplementation", springBootStarterTest)
    add("testImplementation", jUnitApi)
    add("testImplementation", jUnitParams)
    add("testRuntimeOnly", jUnitEngine)
    add("testRuntimeOnly", h2)
    add("testImplementation", jUnitPlatformCommons)
    add("testImplementation", jUnitPlatformLauncher)
}
