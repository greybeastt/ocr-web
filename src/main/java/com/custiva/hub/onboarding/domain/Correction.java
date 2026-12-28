package com.custiva.hub.onboarding.domain;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.custiva.hub.shared.domain.InvalidFieldException;

public record Correction(String target, String reason, boolean addressed) {

	public static final String REGISTER = "commercialRegisterNumber";
	private static final Set<String> TARGETS = Set.of("front", "back", REGISTER);

	public static void validate(Review.Outcome outcome, List<Correction> fixes) {
		boolean needsFixes = outcome == Review.Outcome.FIXES_NEEDED;
		if (needsFixes != (fixes.size() > 0)) {
			throw invalid();
		}
		var distinct = new HashSet<String>();
		for (var fix : fixes) {
			if (fix.target == null || !TARGETS.contains(fix.target) || !distinct.add(fix.target)
					|| fix.reason == null || fix.reason.isBlank() || fix.addressed) {
				throw invalid();
			}
		}
	}

	private static InvalidFieldException invalid() {
		return new InvalidFieldException("corrections", "INVALID", "Give one reason per distinct correction target.");
	}

}
