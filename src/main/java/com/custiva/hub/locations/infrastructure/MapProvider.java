package com.custiva.hub.locations.infrastructure;

import java.time.Duration;
import java.util.List;

import com.custiva.hub.locations.Geocoder;
import com.custiva.hub.locations.Locations;
import com.custiva.hub.shared.domain.NotFoundException;
import com.custiva.hub.shared.domain.RateLimitedException;
import com.custiva.hub.shared.domain.UnavailableException;
import tools.jackson.databind.JsonNode;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
class MapProvider implements Geocoder {

	private final Locations places;
	private final RestClient client;

	MapProvider(Locations places, @Value("${custiva.maps.url:}") String url) {
		this.places = places;
		var requests = new SimpleClientHttpRequestFactory();
		requests.setConnectTimeout(Duration.ofSeconds(3));
		requests.setReadTimeout(Duration.ofSeconds(5));
		client = url.isBlank() ? null : RestClient.builder().baseUrl(url).requestFactory(requests)
			.defaultHeader("Accept-Language", "en").build();
	}

	@Override
	public List<Address> search(String query) {
		JsonNode results = get("/search?format=jsonv2&addressdetails=1&countrycodes=eg&limit=10&q={q}", query);
		if (!results.isArray()) {
			throw unavailable();
		}
		return results.values().stream().limit(10).map(item -> address(item, null)).toList();
	}

	@Override
	public Address reverse(Pin pin) {
		JsonNode result = get("/reverse?format=jsonv2&addressdetails=1&lat={lat}&lon={lon}",
				pin.latitude(), pin.longitude());
		if (result.has("error")) {
			throw missing();
		}
		return address(result, pin);
	}

	private JsonNode get(String path, Object... params) {
		if (client == null) {
			throw unavailable();
		}
		try {
			JsonNode result = client.get().uri(path, params).retrieve().body(JsonNode.class);
			if (result == null) {
				throw unavailable();
			}
			return result;
		}
		catch (HttpClientErrorException.TooManyRequests ex) {
			throw new RateLimitedException(Duration.ofMinutes(1));
		}
		catch (HttpClientErrorException.NotFound ex) {
			throw missing();
		}
		catch (RestClientException ex) {
			throw unavailable();
		}
	}

	private Address address(JsonNode result, Pin pin) {
		String label = result.path("display_name").asString("");
		if (label.isBlank()) {
			throw unavailable();
		}
		if (pin == null) {
			double lat = result.path("lat").asDouble(Double.NaN);
			double lon = result.path("lon").asDouble(Double.NaN);
			if (!(Math.abs(lat) <= 90 && Math.abs(lon) <= 180)) {
				throw unavailable();
			}
			pin = new Pin(lat, lon);
		}
		JsonNode parts = result.path("address");
		String state = parts.path("state").asString("").replaceFirst("(?i) Governorate$", "");
		String gov = places.governorates("EG").stream().filter(p -> p.name().equalsIgnoreCase(state))
			.map(Locations.Place::id).findFirst().orElse(null);
		String city = null;
		if (gov != null) {
			List<Locations.Place> cities = places.cities(gov);
			for (String field : List.of("suburb", "city_district", "town", "city")) {
				String name = parts.path(field).asString("");
				city = cities.stream().filter(p -> p.name().equalsIgnoreCase(name))
					.map(Locations.Place::id).findFirst().orElse(null);
				if (city != null) {
					break;
				}
			}
		}
		return new Address(pin, result.path("name").asString(label), label, gov, city);
	}

	private static UnavailableException unavailable() {
		return new UnavailableException("MAPS_UNAVAILABLE", "Map lookup is unavailable. Enter the address manually.");
	}

	private static NotFoundException missing() {
		return new NotFoundException("NOT_FOUND", "No address found at this pin.");
	}

}
