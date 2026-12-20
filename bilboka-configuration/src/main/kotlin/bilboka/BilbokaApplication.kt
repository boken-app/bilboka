package bilboka

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.boot.security.autoconfigure.SecurityAutoConfiguration
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration
import org.springframework.scheduling.annotation.EnableScheduling

@SpringBootApplication(
    exclude = [
        SecurityAutoConfiguration::class,
        UserDetailsServiceAutoConfiguration::class, // Autentisering skjer i AuthenticationFilter, ingen innebygde brukere
    ]
)
@EnableScheduling
class BilbokaApplication

fun main(args: Array<String>) {
    runApplication<BilbokaApplication>(*args)
}
