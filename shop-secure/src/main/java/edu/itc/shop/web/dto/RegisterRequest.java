package edu.itc.shop.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
		@NotBlank @Size(min = 3, max = 40)
		@Pattern(regexp = "[a-z0-9_.]+", message = "lower-case letters, digits, _ and . only")
		String username,
		@NotBlank @Size(min = 12, max = 72)
		@Pattern(regexp = "(?s)(?=.*[0-9])(?=.*[a-z])(?=.*[A-Z]).*",
				message = "must contain an upper-case letter, a lower-case letter and a digit")
		String password) {

	@Override
	public String toString() {
		return "RegisterRequest[username=" + username + "]";
	}
}
