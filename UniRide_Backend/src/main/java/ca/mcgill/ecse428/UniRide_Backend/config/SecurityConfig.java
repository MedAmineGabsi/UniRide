package ca.mcgill.ecse428.UniRide_Backend.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    /** TID098: body of every 401 sent before the request reaches a controller. */
    public static final String UNAUTHORIZED_MESSAGE = "Unauthorized request";

    /** Same shape as {@code ErrorResponse.of(UNAUTHORIZED_MESSAGE)}. */
    private static final String UNAUTHORIZED_BODY =
            "{\"message\":\"" + UNAUTHORIZED_MESSAGE + "\",\"errors\":{}}";

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> auth
                        // Registration happens before the user has an account, so it must be public
                        .requestMatchers(HttpMethod.POST, "/api/users/register").permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(errors -> errors.authenticationEntryPoint(unauthorizedJson()))
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(Customizer.withDefaults())
                        .authenticationEntryPoint(unauthorizedJson()));
        return http.build();
    }

    /**
     * A missing, expired or invalid token gets the same JSON error as the controllers send,
     * {"message": "Unauthorized request"}, instead of an empty 401.
     */
    private static AuthenticationEntryPoint unauthorizedJson() {
        return (request, response, exception) -> {
            response.setStatus(HttpStatus.UNAUTHORIZED.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");
            response.setHeader("WWW-Authenticate", "Bearer");
            response.getWriter().write(UNAUTHORIZED_BODY);
        };
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
