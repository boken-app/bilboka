import bilboka.dependencies.Versions

plugins {
    kotlin("jvm")
    kotlin("plugin.spring") apply false
}

allprojects {
    apply(plugin = "java-library")

    repositories {
        mavenCentral()
    }

    // The Java version is set in Versions.java. The Kotlin plugin follows the Java toolchain.
    extensions.configure<JavaPluginExtension> {
        toolchain.languageVersion.set(JavaLanguageVersion.of(Versions.java))
    }

    tasks.withType<Test> {
        useJUnitPlatform()
        // ByteBuddy (via MockK) uses sun.misc.Unsafe, which causes warnings from JDK 24+
        jvmArgs("--sun-misc-unsafe-memory-access=allow")
    }
}

