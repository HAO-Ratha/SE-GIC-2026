package edu.itc.shop.service;

import java.util.List;

import edu.itc.shop.domain.Order;
import edu.itc.shop.repository.OrderRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.hierarchicalroles.RoleHierarchy;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@SpringBootTest
@ActiveProfiles("test")
class OrderServiceSecurityTest {

	@Autowired OrderService service;
	@Autowired RoleHierarchy roles;
	@MockitoBean OrderRepository orders;

	@Test
	@WithMockUser(username = "alice", roles = "CUSTOMER")
	void aliceReadsOwnHistory() {
		Order order = new Order("alice", 2L, 1);
		when(orders.findByCustomer("alice")).thenReturn(List.of(order));
		assertThat(service.history("alice")).containsExactly(order);
	}

	@Test
	@WithMockUser(username = "alice", roles = "CUSTOMER")
	void aliceCannotReadBobsHistory() {
		assertThrows(AccessDeniedException.class, () -> service.history("bob"));
		verifyNoInteractions(orders);
	}

	@Test
	@WithMockUser(username = "admin", roles = "ADMIN")
	void adminReadsBobsHistoryAndInheritsCustomer() {
		Order order = new Order("bob", 2L, 1);
		when(orders.findByCustomer("bob")).thenReturn(List.of(order));
		assertThat(service.history("bob")).containsExactly(order);
		assertThat(roles.getReachableGrantedAuthorities(AuthorityUtils.createAuthorityList("ROLE_ADMIN")))
				.extracting(GrantedAuthority::getAuthority)
				.containsExactlyInAnyOrder("ROLE_ADMIN", "ROLE_CUSTOMER");
	}

	@Test
	@WithMockUser(username = "alice", roles = "CUSTOMER")
	void aliceCannotShip() {
		assertThrows(AccessDeniedException.class, () -> service.ship(1L));
		verifyNoInteractions(orders);
	}

	@Test
	void historyRequiresAuthentication() {
		assertThrows(AuthenticationCredentialsNotFoundException.class, () -> service.history("alice"));
		verifyNoInteractions(orders);
	}
}
