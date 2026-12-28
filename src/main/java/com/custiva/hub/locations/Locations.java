package com.custiva.hub.locations;

import java.util.List;

/** Read-only countries, governorates and cities. */
public interface Locations {

	List<Country> countries();

	List<Place> governorates(String countryCode);

	List<Place> cities(String governorateId);

	boolean governorateExists(String governorateId, String countryCode);

	boolean cityExists(String cityId, String governorateId);

	record Country(String code, String name) {
	}

	record Place(String id, String name) {
	}

}
