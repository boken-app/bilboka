package bilboka.dependencies

import org.springframework.boot.gradle.plugin.SpringBootPlugin

object Versions {
    // The Spring Boot version is set in buildSrc/build.gradle.kts (spring-boot-gradle-plugin)

    const val java = 25 // Remember system.properties (Heroku) and CI

    const val exposed = "1.6.1"
    const val okHttp = "5.5.1" // No longer managed by the Spring Boot BOM

    const val springMockk = "5.0.1"
    const val mockk = "1.14.12"
}

object Libs {
    val springbootDependencies: String = SpringBootPlugin.BOM_COORDINATES
    const val okHttp = "com.squareup.okhttp3:okhttp-bom:${Versions.okHttp}"

    const val springMockk = "com.ninja-squad:springmockk:${Versions.springMockk}"
    const val mockk = "io.mockk:mockk:${Versions.mockk}"
}
