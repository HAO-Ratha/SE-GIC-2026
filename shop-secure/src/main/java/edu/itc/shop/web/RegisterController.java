package edu.itc.shop.web;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

import edu.itc.shop.domain.Role;
import edu.itc.shop.service.AccountService;
import edu.itc.shop.web.dto.RegisterRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.validation.BindingResult;
import org.springframework.validation.BindException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class RegisterController {

	private final AccountService accounts;

	public RegisterController(AccountService accounts) {
		this.accounts = accounts;
	}

	@PostMapping("/register")
	@ResponseStatus(HttpStatus.CREATED)
	RegisteredAccount register(@Valid @RequestBody RegisterRequest request, BindingResult errors) throws BindException {
		if (!errors.hasFieldErrors("password") && request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
			errors.rejectValue("password", "bcrypt.length", "must fit in 72 UTF-8 bytes");
		}
		if (errors.hasErrors()) {
			throw new RegistrationValidationException(errors);
		}
		return new RegisteredAccount(accounts.register(request.username(), request.password(), Set.of(Role.CUSTOMER))
				.getUsername());
	}

	@GetMapping("/me")
	CurrentAccount me(Authentication authentication) {
		return new CurrentAccount(authentication.getName(), authentication.getAuthorities().stream()
				.map(GrantedAuthority::getAuthority)
				.filter(authority -> authority.startsWith("ROLE_"))
				.sorted()
				.toList());
	}

	record RegisteredAccount(String username) {
	}

	record CurrentAccount(String name, List<String> roles) {
	}

	private static class RegistrationValidationException extends BindException {

		RegistrationValidationException(BindingResult errors) {
			super(errors);
		}

		@Override
		public String getMessage() {
			return "Registration validation failed";
		}
	}
}
