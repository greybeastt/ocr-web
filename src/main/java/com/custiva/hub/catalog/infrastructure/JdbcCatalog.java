package com.custiva.hub.catalog.infrastructure;

import java.util.Collection;
import java.util.List;
import java.util.Set;

import com.custiva.hub.catalog.Catalog;
import com.custiva.hub.catalog.CatalogGroup;
import com.custiva.hub.catalog.CatalogOption;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcCatalog implements Catalog {

	private final JdbcClient jdbc;

	JdbcCatalog(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	public List<CatalogOption> options(CatalogGroup group) {
		return jdbc.sql("select code, label from catalog_option where option_group = ? order by position")
			.param(group.name())
			.query(CatalogOption.class)
			.list();
	}

	@Override
	public boolean containsAll(CatalogGroup group, Collection<String> codes) {
		Set<String> known = jdbc.sql("select code from catalog_option where option_group = ?")
			.param(group.name())
			.query(String.class)
			.set();
		return known.containsAll(codes);
	}

}
