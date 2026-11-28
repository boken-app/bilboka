package bilboka

import org.jetbrains.exposed.v1.jdbc.Database
import org.slf4j.LoggerFactory
import org.springframework.boot.SpringApplication
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.security.autoconfigure.SecurityAutoConfiguration
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration
import org.springframework.scheduling.annotation.EnableScheduling
import java.net.URI

@SpringBootApplication(
    exclude = [
        SecurityAutoConfiguration::class,
        UserDetailsServiceAutoConfiguration::class, // Autentisering skjer i AuthenticationFilter, ingen innebygde brukere
    ]
)
@EnableScheduling
class BilbokaApplication

private val logger = LoggerFactory.getLogger(BilbokaApplication::class.java)

fun main(args: Array<String>) {
    val app = SpringApplication(BilbokaApplication::class.java)
    val port = System.getenv("PORT")
    logger.info("Setting port [{}] from env", port)

    app.setDefaultProperties(
        mapOf("server.port" to (port ?: "8080"))
    )
    configureDatabase()
    app.run(*args)
}

private fun configureDatabase(): Database {
    val dbUri = URI(System.getenv("DATABASE_URL"))

    val username: String = dbUri.userInfo.split(":")[0]
    val pwd: String = dbUri.userInfo.split(":")[1]
    val dbUrl =
        "jdbc:postgresql://" + dbUri.host + ':' + dbUri.port + dbUri.path.toString() + "?sslmode=require"

    logger.debug("Creating datasource config for database $dbUrl")

    return Database.connect(
        url = dbUrl,
        user = username,
        password = pwd
    )
}
