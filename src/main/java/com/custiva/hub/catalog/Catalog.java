package com.custiva.hub.catalog;

import java.util.Collection;
import java.util.List;

/** Read-only option lists behind the multi-selects and dropdowns. */
public interface Catalog {

	List<CatalogOption> options(CatalogGroup group);

	/** True when every code exists in the group. */
	boolean containsAll(CatalogGroup group, Collection<String> codes);

}
