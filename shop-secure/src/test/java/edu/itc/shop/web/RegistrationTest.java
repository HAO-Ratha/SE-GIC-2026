package edu.itc.shop.web;

import edu.itc.shop.repository.UserAccountRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RegistrationTest {

	@Autowired MockMvc mvc;
	@Autowired UserAccountRepository accounts;
	@Autowired PasswordEncoder encoder;
	@Autowired JsonMapper json;

	@Test
	void registersWithBcryptAndRejectsDuplicateUsername() throws Exception {
		String body = """
				{"username":"bob","password":"Correct-Horse-9"}
				""";
		mvc.perform(post("/api/register").contentType(MediaType.APPLICATION_JSON).content(body))
				.andExpect(status().isCreated())
				.andExpect(content().json("""
						{"username":"bob"}
						""", org.springframework.test.json.JsonCompareMode.STRICT));

		var account = accounts.findByUsername("bob").orElseThrow();
		assertThat(account.isEnabled()).isTrue();
		assertThat(account.getPasswordHash()).startsWith("{bcrypt}$2a$10$");
		assertThat(encoder.matches("Correct-Horse-9", account.getPasswordHash())).isTrue();

		String login = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
				.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		String token = json.readTree(login).get("token").asString();
		mvc.perform(get("/api/me").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("bob"))
				.andExpect(jsonPath("$.roles[0]").value("ROLE_CUSTOMER"));

		mvc.perform(post("/api/register").contentType(MediaType.APPLICATION_JSON).content(body))
				.andExpect(status().isConflict())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
	}

	@Test
	void reportsInvalidUsernameAndPassword() throws Exception {
		mvc.perform(post("/api/register").contentType(MediaType.APPLICATION_JSON).content("""
				{"username":"BO","password":"short"}
				"""))
				.andExpect(status().isBadRequest())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.errors[?(@.field == 'username')]").isNotEmpty())
				.andExpect(jsonPath("$.errors[?(@.field == 'password')]").isNotEmpty());
	}

	@Test
	void rejectsPasswordsThatExceedBcryptByteLimit() throws Exception {
		String body = """
				{"username":"longpass","password":"Abc1%s"}
				""".formatted("é".repeat(35));
		mvc.perform(post("/api/register").contentType(MediaType.APPLICATION_JSON).content(body))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("password"));
	}
}
