package com.custiva.hub.locations.infrastructure;

import java.util.List;

import com.custiva.hub.locations.Locations;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcLocations implements Locations {

	private final JdbcClient jdbc;

	JdbcLocations(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	public List<Country> countries() {
		return jdbc.sql("select code, name from country order by name").query(Country.class).list();
	}

	@Override
	public List<Place> governorates(String countryCode) {
		return jdbc.sql("select id, name from governorate where country_code = ? order by name")
			.param(countryCode)
			.query(Place.class)
			.list();
	}

	@Override
	public List<Place> cities(String governorateId) {
		return jdbc.sql("select id, name from city where governorate_id = ? order by name")
			.param(governorateId)
			.query(Place.class)
			.list();
	}

	@Override
	public boolean governorateExists(String governorateId, String countryCode) {
		return jdbc.sql("select exists (select 1 from governorate where id = ? and country_code = ?)")
			.params(governorateId, countryCode)
			.query(Boolean.class)
			.single();
	}

	@Override
	public boolean cityExists(String cityId, String governorateId) {
		return jdbc.sql("select exists (select 1 from city where id = ? and governorate_id = ?)")
			.params(cityId, governorateId)
			.query(Boolean.class)
			.single();
	}

}
