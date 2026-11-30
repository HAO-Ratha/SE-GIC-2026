package edu.itc.shop.config;

import java.io.IOException;
import java.net.URI;

import edu.itc.shop.security.RequestIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.authorization.AuthorizationEventPublisher;
import org.springframework.security.authorization.SpringAuthorizationEventPublisher;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;
import tools.jackson.databind.json.JsonMapper;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

	@Bean
	SecurityFilterChain api(HttpSecurity http, JsonMapper json, JwtAuthenticationConverter converter,
			CorsConfigurationSource corsConfigurationSource) throws Exception {
		AuthenticationEntryPoint unauthorized = (request, response, exception) -> {
			boolean invalidToken = exception instanceof OAuth2AuthenticationException;
			response.setHeader(HttpHeaders.WWW_AUTHENTICATE, invalidToken ? "Bearer error=\"invalid_token\"" : "Bearer");
			writeProblem(json, request, response, HttpStatus.UNAUTHORIZED,
					invalidToken ? "Token expired or invalid" : "Authentication required");
		};

		http.authorizeHttpRequests(auth -> auth
				.requestMatchers(HttpMethod.GET, "/api/products/**", "/products/{id}/reviews.html").permitAll()
				.requestMatchers(HttpMethod.HEAD, "/api/products/**", "/products/{id}/reviews.html").permitAll()
				.requestMatchers(HttpMethod.DELETE, "/api/products/**").hasRole("ADMIN")
				.requestMatchers(HttpMethod.POST, "/api/register").permitAll()
				.requestMatchers("/api/auth/**").permitAll()
				.requestMatchers("/api/admin/**").hasRole("ADMIN")
				.requestMatchers("/api/**").authenticated()
				.anyRequest().denyAll())
				.oauth2ResourceServer(oauth -> oauth.authenticationEntryPoint(unauthorized)
						.jwt(jwt -> jwt.jwtAuthenticationConverter(converter)))
				.formLogin(form -> form.disable())
				.logout(logout -> logout.disable())
				.cors(cors -> cors.configurationSource(corsConfigurationSource))
				.headers(headers -> headers
						.frameOptions(frame -> frame.deny())
						.httpStrictTransportSecurity(hsts -> hsts.includeSubDomains(true).maxAgeInSeconds(31_536_000))
						.contentSecurityPolicy(csp -> csp.policyDirectives(
								"default-src 'self'; frame-ancestors 'none'; object-src 'none'"))
						.referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN)))
				// CSRF is disabled because the API accepts only explicit Bearer credentials in Authorization.
				.csrf(csrf -> csrf.disable())
				.addFilterBefore(new RequestIdFilter(), CorsFilter.class)
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.exceptionHandling(exceptions -> exceptions
						.authenticationEntryPoint(unauthorized)
						.accessDeniedHandler((request, response, exception) ->
								writeProblem(json, request, response, HttpStatus.FORBIDDEN, "Access denied")));
		return http.build();
	}

	@Bean
	AuthorizationEventPublisher authorizationEventPublisher(ApplicationEventPublisher publisher) {
		return new SpringAuthorizationEventPublisher(publisher);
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
