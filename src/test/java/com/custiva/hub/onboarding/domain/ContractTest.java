package com.custiva.hub.onboarding.domain;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import com.custiva.hub.shared.domain.ConflictException;
import com.custiva.hub.shared.domain.InvalidFieldException;
import com.custiva.hub.shared.domain.SellerId;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ContractTest {

	private final Instant now = Instant.EPOCH;
	private final Contract ready = Contract.ready(new Contract.Text("draft", "Agreement", "r", "Refund", "o", "Offers"));
	private final Contract.Signature signature = new Contract.Signature(ready.agreementVersion(), "r", "o", "Seller", true);

	@Test
	void activationRequiresASignatureAndCurrentConsent() {
		assertThat(ready.active(true)).isFalse();
		var signed = ready.sign(signature, now);
		assertThat(signed.active(false)).isFalse();
		assertThat(signed.nextAction(false)).isEqualTo("renew_consent");
		assertThat(signed.active(true)).isTrue();
		assertThatThrownBy(() -> signed.sign(signature, now)).isInstanceOf(ConflictException.class);
	}

	@Test
	void digitalSignatureRequiresAgreementAndCurrentAnnexes() {
		var refused = new Contract.Signature(ready.agreementVersion(), "r", "o", "Seller", false);
		var stale = new Contract.Signature(ready.agreementVersion(), "old", "o", "Seller", true);
		assertThatThrownBy(() -> ready.sign(refused, now)).isInstanceOf(InvalidFieldException.class);
		assertThatThrownBy(() -> ready.sign(stale, now)).isInstanceOf(ConflictException.class);
	}

	@Test
	void onlyTheCurrentCopyCanBeSentAndItStaysLockedUntilReview() {
		var paper = Paper.attach("copy.pdf", "application/pdf", 100, 1, now, "Seller",
				new Application.Image(UUID.randomUUID(), 1));
		var attached = ready.attach(paper);
		var stale = new Paper.Confirmation(UUID.randomUUID(), ready.agreementVersion(), true);
		assertThatThrownBy(() -> attached.send(stale, now)).isInstanceOf(ConflictException.class);
		var confirmation = new Paper.Confirmation(paper.copy().copyId(), ready.agreementVersion(), true);
		var sent = attached.send(confirmation, now);
		assertThatThrownBy(() -> sent.attach(null)).isInstanceOf(ConflictException.class);
		assertThatThrownBy(() -> sent.sign(signature, now)).isInstanceOf(ConflictException.class);
		assertThat(sent.active(true)).isFalse();

		var check = Review.start(sent.paper().checkId(), SellerId.newId(), Review.Kind.PAPER_SIGNATURE, now);
		var operator = new Review.Operator(UUID.randomUUID(), Set.of(Review.Kind.PAPER_SIGNATURE), true);
		var returned = check.decide(operator, Review.Outcome.COPY_REJECTED, "Unreadable", now);
		assertThatThrownBy(() -> sent.checked(returned, 2)).isInstanceOf(InvalidFieldException.class);
		assertThat(sent.checked(returned, 1).nextAction(true)).isEqualTo("replace_copy");
	}

}
