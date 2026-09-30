package bilboka.dependencies

object Versions {
    const val spring = "2.6.3"

    const val kotlin = "2.4.20"
    const val jUnitJupiter = "6.1.3"
    const val jUnitPlatform = "6.1.3"

    const val exposed = "1.5.0"
    const val okHttp = "5.5.0"
    const val h2 = "2.5.252"
    const val flyway = "8.5.13" // Siste som er kompatibel med Spring Boot 2.6

    const val kTor = "1.6.0"
}

object Libs {
    const val springbootDependencies = "org.springframework.boot:spring-boot-dependencies:${Versions.spring}"
    const val springbootGradle = "org.springframework.boot:spring-boot-gradle-plugin:${Versions.spring}"
    const val okHttp = "com.squareup.okhttp3:okhttp-bom:${Versions.okHttp}"

    const val ktorServerNetty = "io.ktor:ktor-server-netty:${Versions.kTor}"
    const val ktorHtmlBuilder = "io.ktor:ktor-html-builder:${Versions.kTor}"
}
