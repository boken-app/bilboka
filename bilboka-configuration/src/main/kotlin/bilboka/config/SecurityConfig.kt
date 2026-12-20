package bilboka.config

import bilboka.security.AuthenticationFilter
import org.springframework.beans.factory.ObjectProvider
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty
import org.springframework.boot.web.servlet.FilterRegistrationBean
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter
import jakarta.servlet.http.HttpServletResponse


@Configuration
@EnableWebSecurity
@EnableConfigurationProperties(WebProperties::class)
class SecurityConfig {
    companion object {
        private val logger = org.slf4j.LoggerFactory.getLogger(SecurityConfig::class.java)
    }

    @Bean
    fun securityFilterChain(
        http: HttpSecurity,
        authenticationFilter: ObjectProvider<AuthenticationFilter>, // Finnes bare når bilboka.web.enabled er true
    ): SecurityFilterChain {
        authenticationFilter.ifAvailable
            ?.let { http.addFilterBefore(it, UsernamePasswordAuthenticationFilter::class.java) }
            ?: logger.info("API-autentisering er av (bilboka.web.enabled=false), stier som krever innlogging gir 401")
        http
            .csrf {
                it.ignoringRequestMatchers("/webhook")
            }
            .authorizeHttpRequests {
                // Path patterns can't have ** in the middle, so the sample endpoints are listed one by one
                it.requestMatchers(
                    "/",
                    "/webhook",
                    "/privacy",
                    "/vehicles/sample",
                    "/vehicles/*/sample",
                    "/vehicles/*/entries/sample",
                    "/vehicles/*/datapoints/sample",
                    "/error", // Error dispatches are also authorized. Without this, sendError(400) becomes 401
                ).permitAll()
                it.anyRequest().authenticated()
            }
            .sessionManagement {
                it.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
            }
            .exceptionHandling {
                it.accessDeniedHandler { request, response, ex ->
                    logger.warn("Access Denied: ${request.requestURI} (${ex.message})")
                    response.sendError(HttpServletResponse.SC_FORBIDDEN, "Forbidden")
                }
                it.authenticationEntryPoint { request, response, ex ->
                    logger.warn("Authentication Failed: ${request.requestURI} (${ex.message})")
                    response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Unauthorized")
                }
            }

        return http.build()
    }

    /**
     * Spring Boot registers all Filter beans directly in the servlet container. AuthenticationFilter should only
     * run in the Spring Security chain (added above), so the automatic registration is turned off.
     */
    @Bean
    @ConditionalOnBooleanProperty("bilboka.web.enabled")
    fun authenticationFilterRegistration(filter: AuthenticationFilter) =
        FilterRegistrationBean(filter).apply { isEnabled = false }

}
