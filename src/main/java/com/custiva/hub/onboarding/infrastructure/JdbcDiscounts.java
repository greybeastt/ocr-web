package com.custiva.hub.onboarding.infrastructure;

import java.util.Optional;

import com.custiva.hub.onboarding.domain.Discount;
import com.custiva.hub.onboarding.domain.Discounts;
import com.custiva.hub.shared.domain.SellerId;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcDiscounts implements Discounts {

	private final JdbcClient jdbc;

	JdbcDiscounts(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	public Optional<Discount> find(SellerId seller) {
		return jdbc.sql("select option_code, percentage from seller_discount where seller_id = ?")
			.param(seller.value())
			.query((rs, row) -> new Discount(Discount.Option.valueOf(rs.getString(1)), rs.getBigDecimal(2)))
			.optional();
	}

	@Override
	public void save(SellerId seller, Discount choice) {
		jdbc.sql("""
				insert into seller_discount (seller_id, option_code, percentage) values (?, ?, ?)
				on conflict (seller_id) do update
				set option_code = excluded.option_code, percentage = excluded.percentage
				""").params(seller.value(), choice.optionCode().name(), choice.percentage()).update();
	}
}
