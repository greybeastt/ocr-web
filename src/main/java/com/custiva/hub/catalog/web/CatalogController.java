package com.custiva.hub.catalog.web;

import com.custiva.hub.catalog.Catalog;
import com.custiva.hub.catalog.CatalogGroup;
import com.custiva.hub.catalog.CatalogOption;
import com.custiva.hub.shared.web.DataResponse;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class CatalogController {

	private final Catalog catalog;

	CatalogController(Catalog catalog) {
		this.catalog = catalog;
	}

	@GetMapping("/catalog/options")
	DataResponse<CatalogOption> options(@RequestParam CatalogGroup group) {
		return new DataResponse<>(catalog.options(group));
	}

}
