package com.custiva.hub.onboarding.application;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import com.custiva.hub.legal.TermsConsent;
import com.custiva.hub.onboarding.domain.Application.Image;
import com.custiva.hub.onboarding.domain.Application.Side;
import com.custiva.hub.onboarding.domain.Application;
import com.custiva.hub.onboarding.domain.Correction;
import com.custiva.hub.onboarding.domain.Review;
import com.custiva.hub.onboarding.domain.ReviewHistory;
import com.custiva.hub.onboarding.domain.SellerOnboarding;
import com.custiva.hub.onboarding.domain.SellerOnboardingRepository;
import com.custiva.hub.onboarding.domain.ShopDetails;
import com.custiva.hub.shared.domain.ConflictException;
import com.custiva.hub.shared.domain.NotFoundException;
import com.custiva.hub.shared.domain.SellerId;
import com.custiva.hub.shared.domain.StaleVersionException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ApplicationService {

	private final SellerOnboardingRepository drafts;
	private final EvidenceFiles files;
	private final TermsConsent consent;
	private final ContractService contracts;
	private final ReviewService reviews;
	private final Rounds rounds;
	private final ReviewHistory history;
	private final Clock clock;

	ApplicationService(SellerOnboardingRepository drafts, EvidenceFiles files, TermsConsent consent,
			ReviewService reviews, Rounds rounds, ReviewHistory history, Clock clock, ContractService contracts) {
		this.contracts = contracts;
		this.history = history;
		this.drafts = drafts;
		this.files = files;
		this.consent = consent;
		this.reviews = reviews;
		this.rounds = rounds;
		this.clock = clock;
	}

	public record State(UUID id, int version, String status, List<String> presentSides, Instant submittedAt,
			Instant targetAt, String nextAction, List<Correction> corrections, String reason, String rejectionReason,
			Instant decidedAt, Instant reviewRequestUntil, boolean canRequestReview, List<String> eligibleCategories) {
	}

	public State current(SellerId seller) {
		var draft = locked(seller);
		var app = draft.application();
		if (!app.submitted()) {
			draft.requireDocuments();
			List<String> sides = new ArrayList<>();
			if (app.front() != null) {
				sides.add("front");
			}
			if (app.back() != null) {
				sides.add("back");
			}
			String action = app.front() == null ? "upload_front" : app.back() == null ? "upload_back" : "confirm";
			return new State(app.id(), app.version(), "draft", sides, null, null, action, List.of(), null, null,
					null, null, false, List.of());
		}
		var round = rounds.get(app.attempt());
		if (app.outcome() == Review.Outcome.PENDING) {
			return receipt(app.id(), round);
		}
		var review = history.current(app.attempt());
		var fixes = rounds.corrections(app.attempt());
		var until = Application.deadline(review, round.secondUsed());
		String action = app.nextAction(fixes);
		if (app.outcome() == Review.Outcome.APPROVED) {
			action = contracts.nextAction(seller);
		}
		List<String> categories = app.outcome() == Review.Outcome.APPROVED ? switch (draft.shopDetails()) {
			case ShopDetails.Market m -> m.sectors();
			case ShopDetails.Education e -> e.subjects();
			case ShopDetails.Workshop w -> w.fields();
		} : List.of();
		return new State(app.id(), app.version(), app.outcome().name().toLowerCase(Locale.ROOT),
				List.of("front", "back"), app.submittedAt(), null, action, fixes, review.reason(),
				app.outcome() == Review.Outcome.REJECTED ? review.reason() : null, review.at(), until,
				until != null && clock.instant().isBefore(until), categories);
	}

	private State receipt(UUID id, Rounds.Round round) {
		return new State(id, round.requestVersion() + 1, "under_review", List.of("front", "back"),
				round.submittedAt(), round.targetAt(), "check_status", List.of(), null, null, null, null, false, List.of());
	}

	private List<Correction> requireSide(SellerOnboarding draft, Side side) {
		var app = draft.application();
		if (!app.submitted()) {
			draft.requireDocuments();
			return List.of();
		}
		var fixes = rounds.corrections(app.attempt());
		app.requireCorrection(side.name().toLowerCase(Locale.ROOT), fixes);
		return fixes;
	}

	public byte[] preview(SellerId seller, Side side) {
		var draft = locked(seller);
		requireSide(draft, side);
		Image image = draft.application().image(side);
		if (image == null) {
			throw new NotFoundException("NOT_FOUND", "Upload this side first.");
		}
		return files.read(image);
	}

	public State replace(SellerId seller, Side side, Integer version, byte[] bytes) {
		var draft = locked(seller);
		var fixes = requireSide(draft, side);
		checkVersion(draft.application(), version);
		Image saved = files.replace(draft.application().image(side), bytes);
		draft.replaceImage(side, saved, fixes);
		if (draft.application().submitted()) {
			rounds.address(draft.application().attempt(), side.name().toLowerCase(Locale.ROOT));
		}
		drafts.save(draft);
		return current(seller);
	}

	public State correctRegister(SellerId seller, int version, String number) {
		var draft = locked(seller);
		var app = draft.application();
		checkVersion(app, version);
		if (!app.submitted()) {
			throw notReady();
		}
		draft.correctRegister(number, rounds.corrections(app.attempt()));
		rounds.address(app.attempt(), Correction.REGISTER);
		drafts.save(draft);
		return current(seller);
	}

	public State submit(SellerId seller, int version, String key, boolean reconsider) {
		var draft = locked(seller);
		var app = draft.application();
		String operation = reconsider ? "reconsider" : "submit";
		var existing = rounds.receipt(seller, operation, key);
		if (existing.isPresent()) {
			if (version != existing.get().requestVersion()) {
				throw new ConflictException("KEY_REUSED", "The original request used another version.");
			}
			return receipt(app.id(), existing.get());
		}
		if (app.outcome() == Review.Outcome.PENDING) {
			throw new ConflictException("ONBOARDING_LOCKED", "Already submitted. Check application status.");
		}
		checkVersion(app, version);
		Instant now = clock.instant();
		Rounds.Round next;
		if (app.submitted()) {
			var prior = rounds.get(app.attempt());
			var attempt = UUID.randomUUID();
			draft.reopen(attempt, key, now, reconsider, history.current(app.attempt()), prior.secondUsed(),
					rounds.corrections(app.attempt()));
			next = new Rounds.Round(attempt, reconsider ? now : prior.queuedAt(), now,
					app.reviewTarget(now), reconsider || prior.secondUsed(), version, null);
		}
		else {
			if (reconsider) {
				throw notReady();
			}
			draft.submit(key, now);
			next = new Rounds.Round(app.id(), now, now, null, false, version, null);
		}
		if (!reconsider) {
			consent.checkConsent(seller, null, null);
		}
		rounds.add(seller, next, operation, key);
		drafts.save(draft);
		reviews.start(next.attempt(), seller, Review.Kind.APPLICATION);
		return receipt(app.id(), next);
	}

	private SellerOnboarding locked(SellerId seller) {
		return drafts.lock(seller).orElseThrow(ApplicationService::notReady);
	}

	private static void checkVersion(Application current, Integer expected) {
		if (expected != null && current.version() != expected) {
			throw new StaleVersionException();
		}
	}

	private static ConflictException notReady() {
		return new ConflictException("STEP_NOT_AVAILABLE", "Finish registration details first.");
	}

}
