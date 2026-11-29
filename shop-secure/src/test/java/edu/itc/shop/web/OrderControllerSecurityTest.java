package edu.itc.shop.web;

import java.util.List;
import java.util.Optional;

import edu.itc.shop.config.CorsConfig;
import edu.itc.shop.config.MethodSecurityConfig;
import edu.itc.shop.config.SecurityConfig;
import edu.itc.shop.domain.Order;
import edu.itc.shop.repository.OrderRepository;
import edu.itc.shop.service.OrderService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(OrderController.class)
@ContextConfiguration(classes = {OrderController.class, ApiExceptionHandler.class})
@Import({SecurityConfig.class, CorsConfig.class, MethodSecurityConfig.class, OrderService.class})
class OrderControllerSecurityTest {

	@Autowired MockMvc mvc;
	@MockitoBean OrderRepository orders;
	@MockitoBean JwtDecoder decoder;
	@MockitoBean JwtAuthenticationConverter jwtConverter;

	@Test
	void anonymousCannotShip() throws Exception {
		mvc.perform(post("/api/orders/1/ship"))
				.andExpect(status().isUnauthorized())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.detail").value("Authentication required"));
		verifyNoInteractions(orders);
	}

	@Test
	void customerCannotShip() throws Exception {
		mvc.perform(post("/api/orders/1/ship").with(jwt()
						.jwt(token -> token.subject("alice").claim("roles", List.of("ROLE_CUSTOMER")))
						.authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"))))
				.andExpect(status().isForbidden())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.detail").value("Access denied"));
		verifyNoInteractions(orders);
	}

	@Test
	void adminCanShip() throws Exception {
		Order order = new Order("alice", 2L, 1);
		when(orders.findById(1L)).thenReturn(Optional.of(order));
		mvc.perform(post("/api/orders/1/ship").with(jwt()
						.jwt(token -> token.subject("admin").claim("roles", List.of("ROLE_ADMIN")))
						.authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
				.andExpect(status().isNoContent());
		assertThat(order.getStatus()).isEqualTo(Order.Status.SHIPPED);
	}

	@Test
	void malformedBearerTokenReturnsProblemJson() throws Exception {
		when(decoder.decode("not.a.jwt")).thenThrow(new BadJwtException("Invalid token"));
		mvc.perform(post("/api/orders/1/ship").header("Authorization", "Bearer not.a.jwt"))
				.andExpect(status().isUnauthorized())
				.andExpect(header().string("WWW-Authenticate", "Bearer error=\"invalid_token\""))
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.detail").value("Token expired or invalid"));
	}
}
