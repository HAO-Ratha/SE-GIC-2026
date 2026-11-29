package edu.itc.shop.web;

import java.util.Optional;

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
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(OrderController.class)
@ContextConfiguration(classes = {OrderController.class, ApiExceptionHandler.class})
@Import({SecurityConfig.class, MethodSecurityConfig.class, OrderService.class})
class OrderControllerSecurityTest {

	@Autowired MockMvc mvc;
	@MockitoBean OrderRepository orders;

	@Test
	void anonymousCannotShip() throws Exception {
		mvc.perform(post("/api/orders/1/ship"))
				.andExpect(status().isUnauthorized())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.detail").value("Authentication required"));
		verifyNoInteractions(orders);
	}

	@Test
	@WithMockUser(roles = "CUSTOMER")
	void customerCannotShip() throws Exception {
		mvc.perform(post("/api/orders/1/ship"))
				.andExpect(status().isForbidden())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.detail").value("Access denied"));
		verifyNoInteractions(orders);
	}

	@Test
	@WithMockUser(roles = "ADMIN")
	void adminCanShip() throws Exception {
		Order order = new Order("alice", 2L, 1);
		when(orders.findById(1L)).thenReturn(Optional.of(order));
		mvc.perform(post("/api/orders/1/ship")).andExpect(status().isNoContent());
		assertThat(order.getStatus()).isEqualTo(Order.Status.SHIPPED);
	}
}
