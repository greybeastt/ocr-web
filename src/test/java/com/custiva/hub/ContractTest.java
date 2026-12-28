package com.custiva.hub;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import static org.assertj.core.api.Assertions.assertThat;

/** docs/api/openapi.yaml and the controllers must list the same operations. Schemas are not compared. */
@ApiTest
class ContractTest {

	private static final Set<String> METHODS = Set.of("get", "put", "post", "patch", "delete");

	@Autowired
	@Qualifier("requestMappingHandlerMapping")
	RequestMappingHandlerMapping handlers;

	@Autowired
	MockMvcTester mvc;

	@Test
	void everyOperationIsInTheContractAndTheCode() throws Exception {
		Set<String> implemented = new TreeSet<>();
		handlers.getHandlerMethods().forEach((info, method) -> {
			for (String path : info.getPatternValues()) {
				if (path.startsWith("/v1/")) {
					info.getMethodsCondition()
						.getMethods()
						.forEach(verb -> implemented.add(verb.name().toLowerCase() + " " + path.substring(3)));
				}
			}
		});
		assertThat(implemented).isEqualTo(contract());
	}

	@Test
	void swaggerUiShowsTheContract() throws Exception {
		assertThat(mvc.get().uri("/swagger-ui.html")).hasStatusOk().bodyText().contains("/swagger/openapi.yaml");
		assertThat(mvc.get().uri("/webjars/swagger-ui/swagger-ui-bundle.js")).hasStatusOk();
		assertThat(mvc.get().uri("/swagger/openapi.yaml")).hasStatusOk()
			.body()
			.isEqualTo(Files.readAllBytes(Path.of("docs/api/openapi.yaml")));
	}

	@SuppressWarnings("unchecked")
	private static Set<String> contract() throws Exception {
		Map<String, Object> document = new Yaml().load(Files.readString(Path.of("docs/api/openapi.yaml")));
		Set<String> operations = new TreeSet<>();
		((Map<String, Map<String, Object>>) document.get("paths")).forEach((path, item) -> item.forEach((verb, op) -> {
			if (METHODS.contains(verb) && !"planned".equals(((Map<String, Object>) op).get("x-status"))) {
				operations.add(verb + " " + path);
			}
		}));
		return operations;
	}

}
