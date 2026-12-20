package bilboka.security

import org.slf4j.Logger
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.authentication.BadCredentialsException
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse

@Component
@ConditionalOnBooleanProperty("bilboka.web.enabled")
class AuthenticationFilter : OncePerRequestFilter() {
    @Autowired
    lateinit var encodedEmailKeyAuthService: EncodedEmailKeyAuthService

    companion object {
        val log: Logger = org.slf4j.LoggerFactory.getLogger(AuthenticationFilter::class.java)
    }

    override fun doFilterInternal(
        request: HttpServletRequest,
        httpResponse: HttpServletResponse,
        filterChain: FilterChain
    ) {
        try {
            authenticate(request)
            filterChain.doFilter(request, httpResponse)
        } finally {
            SecurityContextHolder.clearContext()
        }
    }

    private fun authenticate(request: HttpServletRequest) {
        if (!encodedEmailKeyAuthService.hasApiKey(request)) {
            // Normal for open paths (e.g. the webhook from Facebook). The request continues unauthenticated,
            // and Spring Security returns 401 if the path requires login.
            return
        }
        try {
            SecurityContextHolder.getContext().authentication = encodedEmailKeyAuthService.getAuthentication(request)
        } catch (e: AccessDeniedException) {
            // TODO Skal gi 403 når eposten ikke tilhører en bruker. Nå blir det 500, siden unntaket kastes utenfor
            //  feilhåndteringen til Spring Security. Se også de deaktiverte testene i SecurityIntegrationTest.
            log.warn("Access denied for ${request.requestURI}: ${e.message}")
            throw e
        } catch (e: BadCredentialsException) {
            log.warn("Authentication failed for ${request.requestURI}: ${e.message}")
        }
    }
}
