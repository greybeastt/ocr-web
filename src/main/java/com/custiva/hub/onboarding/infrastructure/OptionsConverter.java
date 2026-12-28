package com.custiva.hub.onboarding.infrastructure;

import java.util.List;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Converter
public class OptionsConverter implements AttributeConverter<List<String>, String> {

	private static final JsonMapper JSON = JsonMapper.builder().build();

	@Override
	public String convertToDatabaseColumn(List<String> options) {
		return options == null ? null : JSON.writeValueAsString(options);
	}

	@Override
	public List<String> convertToEntityAttribute(String value) {
		return value == null ? null : JSON.readValue(value, new TypeReference<List<String>>() {});
	}

}
