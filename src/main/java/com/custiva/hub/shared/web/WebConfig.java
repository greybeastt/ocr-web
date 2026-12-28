package com.custiva.hub.shared.web;

import java.util.Locale;

import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.module.SimpleModule;
import tools.jackson.databind.ser.std.StdSerializer;

import org.springframework.boot.convert.ApplicationConversionService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.format.FormatterRegistry;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.HandlerTypePredicate;
import org.springframework.web.servlet.config.annotation.PathMatchConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
class WebConfig implements WebMvcConfigurer {

	@Override
	public void configurePathMatch(PathMatchConfigurer configurer) {
		configurer.addPathPrefix("/v1", HandlerTypePredicate.forAnnotation(RestController.class)
			.and(HandlerTypePredicate.forBasePackage("com.custiva.hub")));
	}

	/** Lets query and path values use the contract's lower-case enum codes. */
	@Override
	public void addFormatters(FormatterRegistry registry) {
		ApplicationConversionService.addApplicationConverters(registry);
	}

	/** Writes enums as lower snake case. Reading is case-insensitive, see application.yaml. */
	@Bean
	SimpleModule lowerCaseEnums() {
		return new SimpleModule("lower-case-enums").addSerializer(new LowerCaseEnumSerializer());
	}

	@SuppressWarnings("rawtypes")
	private static class LowerCaseEnumSerializer extends StdSerializer<Enum> {

		LowerCaseEnumSerializer() {
			super(Enum.class);
		}

		@Override
		public void serialize(Enum value, JsonGenerator generator, SerializationContext context) {
			generator.writeString(value.name().toLowerCase(Locale.ROOT));
		}

	}

}
