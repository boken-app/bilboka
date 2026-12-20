plugins {
    `kotlin-dsl`
}

repositories {
    mavenCentral()
    google()
}

dependencies {
    /* Depend on the kotlin plugins, since we want to access them in our plugin */
    // The only place the Kotlin version is set. The Kotlin plugin adds kotlin-stdlib itself.
    implementation("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.20")
    implementation("org.jetbrains.kotlin:kotlin-allopen:2.4.20")

    // The only place the Spring Boot version is set. The BOM version is derived from it (see Libs).
    implementation("org.springframework.boot:spring-boot-gradle-plugin:4.2.0")
}

