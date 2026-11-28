package bilboka.dependencies

import org.springframework.boot.gradle.plugin.SpringBootPlugin

object Versions {
    // Spring Boot-versjonen settes i buildSrc/build.gradle.kts (spring-boot-gradle-plugin)

    const val java = 25 // Husk system.properties (Heroku) og CI

    const val kotlin = "2.4.20"

    const val exposed = "1.6.1"
    const val okHttp = "5.5.1" // Ikke lenger styrt av Spring Boot BOM

    const val springMockk = "5.0.1"
    const val mockk = "1.14.12"
}

object Libs {
    val springbootDependencies: String = SpringBootPlugin.BOM_COORDINATES
    const val okHttp = "com.squareup.okhttp3:okhttp-bom:${Versions.okHttp}"

    const val springMockk = "com.ninja-squad:springmockk:${Versions.springMockk}"
    const val mockk = "io.mockk:mockk:${Versions.mockk}"
}
