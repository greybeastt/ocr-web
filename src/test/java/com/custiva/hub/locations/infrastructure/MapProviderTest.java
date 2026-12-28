package com.custiva.hub.locations.infrastructure;

import java.net.InetSocketAddress;
import java.util.List;

import com.custiva.hub.locations.Geocoder.Pin;
import com.custiva.hub.locations.Locations;
import com.custiva.hub.shared.domain.UnavailableException;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MapProviderTest {

	@Test
	void resolvesCatalogIdsAndKeepsTheSelectedPin() throws Exception {
		var places = mock(Locations.class);
		when(places.governorates("EG")).thenReturn(List.of(new Locations.Place("gov_cairo", "Cairo")));
		when(places.cities("gov_cairo")).thenReturn(List.of(new Locations.Place("city_zamalek", "Zamalek")));
		var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/", exchange -> {
			String item = """
					{"lat":"30.06","lon":"31.22","display_name":"Zamalek, Cairo",
					 "address":{"state":"Cairo Governorate","suburb":"Zamalek"}}""";
			byte[] body = (exchange.getRequestURI().getPath().equals("/search") ? "[" + item + "]" : item).getBytes();
			exchange.getResponseHeaders().add("Content-Type", "application/json");
			exchange.sendResponseHeaders(200, body.length);
			exchange.getResponseBody().write(body);
			exchange.close();
		});
		server.start();
		try {
			var maps = new MapProvider(places, "http://127.0.0.1:" + server.getAddress().getPort());
			var address = maps.search("Zamalek, Cairo").getFirst();
			assertThat(address.cityId()).isEqualTo("city_zamalek");
			assertThat(address.location()).isEqualTo(new Pin(30.06, 31.22));
			var pin = new Pin(30.062, 31.221);
			assertThat(maps.reverse(pin).location()).isEqualTo(pin);
			assertThatThrownBy(() -> new MapProvider(places, "").search("Cairo"))
				.isInstanceOf(UnavailableException.class);
		}
		finally {
			server.stop(0);
		}
	}

}
