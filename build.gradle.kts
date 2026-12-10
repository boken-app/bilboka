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

    // Java-versjonen settes i Versions.java. Kotlin-pluginen følger Java-toolchainen.
    extensions.configure<JavaPluginExtension> {
        toolchain.languageVersion.set(JavaLanguageVersion.of(Versions.java))
    }

    tasks.withType<Test> {
        useJUnitPlatform()
        // ByteBuddy (via MockK) bruker sun.misc.Unsafe, som gir advarsler fra JDK 24+
        jvmArgs("--sun-misc-unsafe-memory-access=allow")
    }
}

