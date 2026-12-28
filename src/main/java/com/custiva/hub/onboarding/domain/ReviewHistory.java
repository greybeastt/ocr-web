package com.custiva.hub.onboarding.domain;

import java.util.UUID;

public interface ReviewHistory {

	void append(Review review);

	Review current(UUID attempt);

}
