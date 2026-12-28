package com.custiva.hub.onboarding.infrastructure;

import com.custiva.hub.onboarding.application.Rounds;
import com.custiva.hub.onboarding.domain.Contract;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@Profile({ "local", "mobile-dev" })
class LocalDecisionMessages {

	@TransactionalEventListener
	void signed(Contract.Receipt receipt) {
		System.getLogger(getClass().getName()).log(System.Logger.Level.INFO,
				"Local signing receipt notification for receipt {0}. Open My contract.", receipt.reference());
	}

	@TransactionalEventListener
	void afterCommit(Rounds.Decision decision) {
		System.getLogger(getClass().getName()).log(System.Logger.Level.INFO,
				"Local decision message for review {0}. Open application status.", decision.attempt());
	}

}
