package com.custiva.hub;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

@Configuration(proxyBeanMethods = false)
@Profile({ "local", "mobile-dev" })
class DevSeed {

	@Bean
	FlywayMigrationStrategy migrateAndSeed(@Value("${custiva.seed}") String script) {
		return flyway -> {
			// Flyway must release the single SQLite connection before the seed script runs.
			flyway.migrate();
			new ResourceDatabasePopulator(new ClassPathResource(script))
				.execute(flyway.getConfiguration().getDataSource());
		};
	}

}
