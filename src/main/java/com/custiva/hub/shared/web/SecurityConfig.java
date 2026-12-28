package com.custiva.hub.shared.web;

import jakarta.servlet.DispatcherType;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
class SecurityConfig {

	@Bean
	AuthenticationEntryPoint unauthorized(JsonMapper json) {
		return (request, response, ex) -> {
			response.setStatus(HttpStatus.UNAUTHORIZED.value());
			response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
			json.writeValue(response.getOutputStream(),
					Problems.of(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Sign in to continue."));
		};
	}

	@Bean
	SecurityFilterChain api(HttpSecurity http, AuthenticationEntryPoint unauthorized) throws Exception {
		// CSRF is off because requests authenticate with a bearer token, never a cookie.
		return http.csrf(AbstractHttpConfigurer::disable)
			.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.authorizeHttpRequests(requests -> requests.dispatcherTypeMatchers(DispatcherType.ERROR)
				.permitAll()
				.requestMatchers("/v1/operator/**").denyAll()
				.requestMatchers(HttpMethod.POST, "/v1/auth/**")
				.permitAll()
				.requestMatchers(HttpMethod.GET, "/v1/legal-documents/**", "/v1/catalog/**", "/v1/locations/countries",
						"/v1/locations/governorates", "/v1/locations/cities", "/v1/auth/otp/codes/*", "/actuator/health/**")
				.permitAll()
				.anyRequest()
				.authenticated())
			.oauth2ResourceServer(server -> server.jwt(Customizer.withDefaults()).authenticationEntryPoint(unauthorized))
			.exceptionHandling(errors -> errors.authenticationEntryPoint(unauthorized))
			.build();
	}

}
