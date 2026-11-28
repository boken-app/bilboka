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

    // FIX KAPT incapacity to find the right variant
    // https://youtrack.jetbrains.com/issue/KT-31641
    val usage = Attribute.of("org.gradle.usage", Usage::class.java)

    dependencies {
        attributesSchema {
            attribute(usage)
        }
    }

    configurations.all {
        afterEvaluate {
            if (isCanBeResolved) {
                attributes {
                    attribute(usage, project.objects.named(Usage::class.java, "java-runtime"))
                }
            }
        }
    }
    // END FIX KAPT incapacity to find the right variant
}
