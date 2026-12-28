package com.custiva.hub.locations;

import java.util.List;

public interface Geocoder {

	record Pin(double latitude, double longitude) {
	}

	record Address(Pin location, String title, String formattedAddress, String governorateId, String cityId) {
	}

	List<Address> search(String query);

	Address reverse(Pin pin);

}
