plugins {
    `kotlin-dsl`
}

repositories {
    mavenCentral()
    google()
}

dependencies {
    /* Depend on the kotlin plugins, since we want to access them in our plugin */
    // Eneste sted Kotlin-versjonen settes. Kotlin-pluginen legger til kotlin-stdlib selv.
    implementation("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.20")
    implementation("org.jetbrains.kotlin:kotlin-allopen:2.4.20")

    // Eneste sted Spring Boot-versjonen settes. BOM-versjonen utledes fra denne (se Libs).
    implementation("org.springframework.boot:spring-boot-gradle-plugin:4.2.0")
}

