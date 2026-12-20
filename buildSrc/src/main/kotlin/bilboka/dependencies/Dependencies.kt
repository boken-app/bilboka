package bilboka.dependencies

import org.springframework.boot.gradle.plugin.SpringBootPlugin

object Versions {
    // The Spring Boot version is set in buildSrc/build.gradle.kts (spring-boot-gradle-plugin)

    // Used as the toolchain in all modules. When changing it, also update system.properties (Heroku) and
    // .github/workflows/build.yml. Heroku also runs Gradle on this JDK, so the Gradle version must support it.
    const val java = 25

    const val exposed = "1.6.1"
    const val okHttp = "5.5.1" // No longer managed by the Spring Boot BOM

    const val springMockk = "5.0.1"
    const val mockk = "1.14.12"
}

object Libs {
    // The dependency-management plugin forces the BOM's versions onto transitive dependencies too. To override one, set
    // its BOM property in BilbokaPlugin, e.g. project.extensions.extraProperties["h2.version"] = "...".
    val springbootDependencies: String = SpringBootPlugin.BOM_COORDINATES
    const val okHttp = "com.squareup.okhttp3:okhttp-bom:${Versions.okHttp}"

    const val springMockk = "com.ninja-squad:springmockk:${Versions.springMockk}"
    const val mockk = "io.mockk:mockk:${Versions.mockk}"
}
