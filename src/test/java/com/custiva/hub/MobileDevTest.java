package com.custiva.hub;

import java.nio.file.Path;

import com.jayway.jsonpath.JsonPath;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
		"custiva.identity.jwt-secret=synthetic-signing-key-for-integration-tests",
		"custiva.identity.otp-secret=synthetic-challenge-key-for-integration-tests" })
@ActiveProfiles("mobile-dev")
@AutoConfigureMockMvc
@DirtiesContext
class MobileDevTest {

	@TempDir
	static Path directory;

	@DynamicPropertySource
	static void database(DynamicPropertyRegistry properties) {
		properties.add("CUSTIVA_DB_PATH", () -> directory.resolve("mobile.sqlite").toString());
	}

	@Test
	void sqliteSettings(@Autowired HikariDataSource pool, @Autowired JdbcClient jdbc) {
		assertThat(pool.getMaximumPoolSize()).isOne();
		assertThat(jdbc.sql("pragma foreign_keys").query(Integer.class).single()).isOne();
		assertThat(jdbc.sql("pragma journal_mode").query(String.class).single()).isEqualTo("wal");
		assertThat(directory.resolve("mobile.sqlite")).isRegularFile();
	}

	@Test
	void seedAddsOnlyTestDocuments(@Autowired JdbcClient jdbc) {
		assertThat(jdbc.sql("select count(*) from flyway_schema_history where success and type='SQL'").query(Integer.class).single()).isOne();
		assertThat(jdbc.sql("select code from catalog_option where option_group='JOB_TITLES' order by position")
			.query(String.class).list()).containsExactly("ceo", "owner", "founder", "general_manager", "sales_manager", "instructor");
		assertThat(jdbc.sql("select count(*) from account where phone = '+201000000099'").query(Integer.class).single()).isZero();
		assertThat(jdbc.sql("select version from legal_document").query(String.class).list())
			.containsOnly("test-draft");
		assertThat(jdbc.sql("select count(*) from agreement_template").query(Integer.class).single()).isOne();
	}

	@Autowired
	MockMvcTester mvc;

	@Test
	void passwordSessionsAndFixedCode() throws Exception {
		String account = """
				{"email":"tester@example.com","password":"synthetic-password"}
				""";
		assertThat(mvc.post().uri("/v1/auth/password/sign-up").contentType(MediaType.APPLICATION_JSON)
			.content(account)).hasStatus(201);
		assertThat(mvc.post().uri("/v1/auth/password/sign-in").contentType(MediaType.APPLICATION_JSON)
			.content(account)).hasStatusOk();
		var challenge = mvc.post().uri("/v1/auth/otp/challenges").contentType(MediaType.APPLICATION_JSON)
			.content("""
					{"purpose":"sign_up","phone":"+201000000000","acceptedTermsVersion":"test-draft","acknowledgedPrivacyVersion":"test-draft"}
					""").exchange();
		assertThat(challenge).hasStatus(201);
		String id = JsonPath.read(challenge.getResponse().getContentAsString(), "$.id");
		assertThat(mvc.post().uri("/v1/auth/otp/challenges/" + id + "/verify").contentType(MediaType.APPLICATION_JSON)
			.content("""
					{"code":"1234"}
					""")).hasStatusOk().bodyJson().extractingPath("$.tokens.accessToken").isNotNull();
		assertThat(mvc.get().uri("/v1/auth/otp/codes/+201000000000")).hasStatus(404);
		assertThat(mvc.get().uri("/swagger-ui.html")).hasStatusOk();
	}

	@Test
	void operatorNeedsAPassword() {
		assertThat(mvc.post().uri("/v1/auth/operator").contentType(MediaType.APPLICATION_JSON)
			.content("""
					{"password":"not-configured-here"}
					""")).hasStatus(401);
	}

}
