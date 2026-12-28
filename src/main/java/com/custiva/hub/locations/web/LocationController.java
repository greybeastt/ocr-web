package com.custiva.hub.locations.web;

import com.custiva.hub.locations.Geocoder;
import com.custiva.hub.locations.Locations;
import com.custiva.hub.shared.domain.InvalidFieldException;
import com.custiva.hub.shared.web.DataResponse;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/locations")
class LocationController {

	private final Locations locations;

	private final Geocoder maps;

	LocationController(Locations locations, Geocoder maps) {
		this.maps = maps;
		this.locations = locations;
	}

	@GetMapping("/search")
	DataResponse<Geocoder.Address> search(@RequestParam String q) {
		String query = q.strip();
		if (query.length() < 2 || query.length() > 100) {
			throw new InvalidFieldException("q", "INVALID", "Enter 2 to 100 characters.");
		}
		return new DataResponse<>(maps.search(query));
	}

	@GetMapping("/reverse-geocode")
	Geocoder.Address reverse(@RequestParam double latitude, @RequestParam double longitude) {
		if (!Double.isFinite(latitude) || Math.abs(latitude) > 90) {
			throw new InvalidFieldException("latitude", "INVALID", "Choose a valid latitude.");
		}
		if (!Double.isFinite(longitude) || Math.abs(longitude) > 180) {
			throw new InvalidFieldException("longitude", "INVALID", "Choose a valid longitude.");
		}
		return maps.reverse(new Geocoder.Pin(latitude, longitude));
	}

	@GetMapping("/countries")
	DataResponse<Locations.Country> countries() {
		return new DataResponse<>(locations.countries());
	}

	@GetMapping("/governorates")
	DataResponse<Locations.Place> governorates(@RequestParam String countryCode) {
		return new DataResponse<>(locations.governorates(countryCode));
	}

	@GetMapping("/cities")
	DataResponse<Locations.Place> cities(@RequestParam String governorateId) {
		return new DataResponse<>(locations.cities(governorateId));
	}

}
