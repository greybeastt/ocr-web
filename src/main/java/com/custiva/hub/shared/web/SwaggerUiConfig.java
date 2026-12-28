package com.custiva.hub.shared.web;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Swagger UI for the hand-written contract in docs/api, which Maven copies to {@code classpath:/swagger/}. */
@Configuration
@Profile({ "local", "mobile-dev" })
class SwaggerUiConfig implements WebMvcConfigurer {

	@Override
	public void addResourceHandlers(ResourceHandlerRegistry registry) {
		registry.addResourceHandler("/swagger-ui.html", "/swagger/**").addResourceLocations("classpath:/swagger/");
	}

	@Bean
	@Order(1)
	SecurityFilterChain swaggerUi(HttpSecurity http) throws Exception {
		return http.securityMatcher("/swagger-ui.html", "/swagger/**", "/webjars/swagger-ui/**")
			.authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
			.build();
	}

}
