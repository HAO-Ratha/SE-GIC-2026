package edu.itc.shop.config;

import java.io.IOException;
import java.net.URI;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import tools.jackson.databind.json.JsonMapper;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

	@Bean
	SecurityFilterChain api(HttpSecurity http, JsonMapper json, JwtAuthenticationConverter converter) throws Exception {
		AuthenticationEntryPoint unauthorized = (request, response, exception) -> {
			boolean invalidToken = exception instanceof OAuth2AuthenticationException;
			response.setHeader(HttpHeaders.WWW_AUTHENTICATE, invalidToken ? "Bearer error=\"invalid_token\"" : "Bearer");
			writeProblem(json, request, response, HttpStatus.UNAUTHORIZED,
					invalidToken ? "Token expired or invalid" : "Authentication required");
		};

		http.authorizeHttpRequests(auth -> auth
				.requestMatchers(HttpMethod.GET, "/api/products/**").permitAll()
				.requestMatchers(HttpMethod.DELETE, "/api/products/**").hasRole("ADMIN")
				.requestMatchers(HttpMethod.POST, "/api/register").permitAll()
				.requestMatchers("/api/auth/**").permitAll()
				.requestMatchers("/api/**").authenticated()
				.anyRequest().denyAll())
				.oauth2ResourceServer(oauth -> oauth.authenticationEntryPoint(unauthorized)
						.jwt(jwt -> jwt.jwtAuthenticationConverter(converter)))
				.formLogin(form -> form.disable())
				.logout(logout -> logout.disable())
				// CSRF is disabled because the API accepts only explicit Bearer credentials in Authorization.
				.csrf(csrf -> csrf.disable())
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.exceptionHandling(exceptions -> exceptions
						.authenticationEntryPoint(unauthorized)
						.accessDeniedHandler((request, response, exception) ->
								writeProblem(json, request, response, HttpStatus.FORBIDDEN, "Access denied")));
		return http.build();
	}

	private static void writeProblem(JsonMapper json, HttpServletRequest request, HttpServletResponse response,
			HttpStatus status, String detail) throws IOException {
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
		problem.setInstance(URI.create(request.getRequestURI()));
		response.setStatus(status.value());
		response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		json.writeValue(response.getOutputStream(), problem);
	}
}
