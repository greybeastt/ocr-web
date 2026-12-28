package com.custiva.hub.onboarding.application;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.custiva.hub.legal.LegalDocument;
import com.custiva.hub.legal.TermsConsent;
import com.custiva.hub.onboarding.domain.Contract;
import com.custiva.hub.onboarding.domain.Contracts;
import com.custiva.hub.onboarding.domain.Paper;
import com.custiva.hub.onboarding.domain.Review;
import com.custiva.hub.onboarding.domain.SellerOnboarding;
import com.custiva.hub.onboarding.domain.SellerOnboardingRepository;
import com.custiva.hub.shared.domain.ConflictException;
import com.custiva.hub.shared.domain.InvalidFieldException;
import com.custiva.hub.shared.domain.SellerId;
import com.custiva.hub.shared.domain.StaleVersionException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ContractService {

	private final SellerOnboardingRepository sellers;
	private final Contracts contracts;
	private final TermsConsent consent;
	private final Clock clock;
	private final EvidenceFiles files;
	private final Rounds rounds;
	private final ReviewService reviews;
	private final String supportNumber;
	private final ApplicationEventPublisher events;

	ContractService(SellerOnboardingRepository sellers, Contracts contracts, TermsConsent consent, Clock clock,
			EvidenceFiles files, Rounds rounds, ReviewService reviews, ApplicationEventPublisher events,
			@Value("${custiva.support.whatsapp:}") String supportNumber) {
		this.sellers = sellers;
		this.events = events;
		this.files = files;
		this.rounds = rounds;
		this.reviews = reviews;
		this.contracts = contracts;
		this.consent = consent;
		this.clock = clock;
		this.supportNumber = supportNumber;
	}

	public record Support(String whatsapp, String reference) {
	}

	public record View(Contract contract, boolean consentCurrent, Support support) {
	}

	public record Metrics(Integer redeemedToday, Integer soldThisWeek, Integer dueEgp) {
	}

	public record Home(String applicationStatus, String contractStatus, boolean active, String nextAction,
			List<String> allowedActions, List<String> deals, Metrics metrics, Support support) {
	}

	public void consent(SellerId seller, LegalDocument.Type type, String version, String action) {
		if (type == LegalDocument.Type.SELLER_TERMS && "accept".equals(action)) {
			consent.requireCurrent(version);
			consent.record(seller, version);
		}
		else if (type == LegalDocument.Type.PRIVACY_POLICY && "acknowledge".equals(action)) {
			consent.requirePrivacy(version);
			consent.acknowledgePrivacy(seller, version);
		}
		else {
			throw new InvalidFieldException("action", "INVALID", "Choose the action for this document.");
		}
	}

	private SellerOnboarding approved(SellerId seller) {
		return sellers.lock(seller).filter(s -> s.application().outcome() == Review.Outcome.APPROVED)
			.orElseThrow(() -> new ConflictException("NOT_APPROVED", "An approved application is required."));
	}

	private Support support(SellerOnboarding seller) {
		return supportNumber.isBlank() ? null : new Support(supportNumber, seller.application().id().toString());
	}

	private View view(SellerOnboarding seller, Contract contract) {
		return new View(contract, consent.currentFor(seller.sellerId()), support(seller));
	}

	public View current(SellerId seller) {
		return view(approved(seller), contracts.current(seller));
	}

	String nextAction(SellerId seller) {
		return contracts.current(seller).nextAction(consent.currentFor(seller));
	}

	private Contract version(SellerId seller, Integer expected) {
		var current = contracts.current(seller);
		if (expected != null && current.version() != expected) {
			throw new StaleVersionException();
		}
		return current;
	}

	public View sign(SellerId seller, int expected, String key, Contract.Signature input) {
		var draft = approved(seller);
		var prior = contracts.replay(seller, "digital", key);
		if (prior.isPresent()) {
			var signed = prior.get();
			signed.validate(input);
			if (signed.version() != expected + 1 || !signed.receipt().signer().equals(input.fullName().strip())) {
				throw new ConflictException("KEY_REUSED", "This key was used for another signature.");
			}
			return view(draft, signed);
		}
		consent.checkConsent(seller, null, null);
		var current = version(seller, expected);
		var signed = current.sign(input, clock.instant());
		discardReturnedFile(current);
		contracts.append(seller, signed, "digital", key);
		events.publishEvent(signed.receipt());
		return view(draft, signed);
	}

	private void discardReturnedFile(Contract current) {
		if (current.paper() != null) {
			files.replace(current.paper().file(), null);
		}
	}

	public record Upload(String name, String type, byte[] bytes, int pages) {
	}

	public View attach(SellerId seller, Integer expected, Upload upload) {
		var draft = approved(seller);
		var current = version(seller, expected);
		current.requireUpload();
		var previous = current.paper();
		var file = files.replace(previous == null ? null : previous.file(), upload.bytes());
		var person = draft.personalDetails();
		var paper = Paper.attach(upload.name(), upload.type(), upload.bytes().length, upload.pages(),
				clock.instant(), person.firstName() + " " + person.lastName(), file);
		var updated = current.attach(paper);
		contracts.append(seller, updated, "attach", null);
		return view(draft, updated);
	}

	public void remove(SellerId seller, Integer expected) {
		approved(seller);
		var current = version(seller, expected);
		var updated = current.attach(null);
		files.replace(current.paper().file(), null);
		contracts.append(seller, updated, "remove", null);
	}

	public View send(SellerId seller, int expected, String key, Paper.Confirmation input) {
		var draft = approved(seller);
		var prior = contracts.replay(seller, "paper", key);
		if (prior.isPresent()) {
			var sent = prior.get();
			if (sent.version() != expected + 1 || !sent.paper().copy().copyId().equals(input.copyId())
					|| !sent.agreementVersion().equals(input.agreementVersion()) || !input.signedConfirmed()) {
				throw new ConflictException("KEY_REUSED", "The original paper submission was different.");
			}
			return view(draft, sent);
		}
		consent.checkConsent(seller, null, null);
		var now = clock.instant();
		var sent = version(seller, expected).send(input, now);
		var paper = sent.paper();
		contracts.append(seller, sent, "paper", key);
		rounds.add(seller, new Rounds.Round(paper.checkId(), now, now, paper.targetAt(), false, expected, null),
				"paper", key);
		reviews.start(paper.checkId(), seller, Review.Kind.PAPER_SIGNATURE);
		return view(draft, sent);
	}

	public record Document(String type, byte[] bytes) {
	}

	public void requireApproved(SellerId seller) {
		approved(seller);
	}

	@Transactional(readOnly = true)
	public Home home(SellerId seller) {
		var draft = sellers.find(seller).orElse(null);
		var actions = new ArrayList<>(List.of("home", "status"));
		var contact = draft == null ? null : support(draft);
		if (contact != null) {
			actions.add("support");
		}
		String status = "draft";
		String contractStatus = null;
		boolean active = false;
		String next = "offering";
		if (draft != null) {
			var app = draft.application();
			next = OnboardingViews.nextAction(draft, rounds);
			if (app.submitted()) {
				status = app.outcome() == Review.Outcome.PENDING ? "under_review"
						: app.outcome().name().toLowerCase(Locale.ROOT);
			}
			if (app.outcome() == Review.Outcome.APPROVED) {
				var contract = contracts.current(seller);
				boolean current = consent.currentFor(seller);
				contractStatus = contract.status();
				active = contract.active(current);
				next = contract.nextAction(current);
				actions.add("view_contract");
				if (current && ("ready".equals(contractStatus) || "copy_rejected".equals(contractStatus))) {
					actions.add("sign_digital");
					actions.add("attach_copy");
				}
				if ("copy_attached".equals(contractStatus)) {
					actions.add("remove_copy");
					actions.add("replace_copy");
				}
			}
		}
		if (!actions.contains(next)) {
			actions.add(next);
		}
		return new Home(status, contractStatus, active, next, actions, List.of(), new Metrics(null, null, null), contact);
	}

}
