package com.custiva.hub.onboarding.domain;

import java.util.List;

import com.custiva.hub.shared.domain.InvalidFieldException;

/** Shop name plus the selections that apply to the seller type. Selections are catalog codes. */
public sealed interface ShopDetails {

	enum Kind {

		MARKET, EDUCATION, WORKSHOP

	}

	Kind kind();

	String name();

	record Market(String name, List<String> sectors) implements ShopDetails {

		public Market {
			requireName(name);
			sectors = requireSelection("sectors", sectors);
		}

		@Override
		public Kind kind() {
			return Kind.MARKET;
		}

	}

	record Education(String name, List<String> formats, List<String> subjects) implements ShopDetails {

		public Education {
			requireName(name);
			formats = requireSelection("formats", formats);
			subjects = requireSelection("subjects", subjects);
		}

		@Override
		public Kind kind() {
			return Kind.EDUCATION;
		}

	}

	record Workshop(String name, List<String> services, List<String> fields) implements ShopDetails {

		public Workshop {
			requireName(name);
			services = requireSelection("services", services);
			fields = requireSelection("fields", fields);
		}

		@Override
		public Kind kind() {
			return Kind.WORKSHOP;
		}

	}

	private static void requireName(String name) {
		if (name == null || name.isBlank()) {
			throw new InvalidFieldException("name", "REQUIRED", "Enter a name.");
		}
	}

	private static List<String> requireSelection(String field, List<String> codes) {
		if (codes == null || codes.isEmpty()) {
			throw new InvalidFieldException(field, "REQUIRED", "Choose at least one.");
		}
		return List.copyOf(codes);
	}

}
