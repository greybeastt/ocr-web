package com.custiva.hub.onboarding.application;

import java.time.Clock;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.custiva.hub.onboarding.OnboardingView;
import com.custiva.hub.onboarding.domain.Application;
import com.custiva.hub.onboarding.domain.Contract;
import com.custiva.hub.onboarding.domain.Contracts;
import com.custiva.hub.onboarding.domain.Correction;
import com.custiva.hub.onboarding.domain.Paper;
import com.custiva.hub.onboarding.domain.Review.Operator;
import com.custiva.hub.onboarding.domain.Review;
import com.custiva.hub.onboarding.domain.ReviewHistory;
import com.custiva.hub.onboarding.domain.SellerOnboarding;
import com.custiva.hub.onboarding.domain.SellerOnboardingRepository;
import com.custiva.hub.shared.domain.ConflictException;
import com.custiva.hub.shared.domain.ForbiddenException;
import com.custiva.hub.shared.domain.InvalidFieldException;
import com.custiva.hub.shared.domain.SellerId;
import com.custiva.hub.shared.domain.StaleVersionException;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ReviewService {

	private final ReviewHistory history;
	private final Clock clock;
	private final ApplicationEventPublisher events;
	private final Rounds rounds;
	private final SellerOnboardingRepository sellers;
	private final Contracts contracts;
	private final EvidenceFiles files;

	ReviewService(ReviewHistory history, Rounds rounds, SellerOnboardingRepository sellers,
			Contracts contracts, EvidenceFiles files, Clock clock, ApplicationEventPublisher events) {
		this.events = events;
		this.clock = clock;
		this.history = history;
		this.rounds = rounds;
		this.sellers = sellers;
		this.contracts = contracts;
		this.files = files;
	}

	public record Page(List<Rounds.Item> data, UUID nextCursor) {
	}

	public record Details(Rounds.Item review, OnboardingView registration, List<Rounds.Decision> history, Paper.Copy copy) {
	}

	public Page queue(Operator actor, UUID cursor, Review.Kind kind) {
		if (actor.decisions().isEmpty() || (kind != null && !actor.decisions().contains(kind))) {
			throw new ForbiddenException();
		}
		var filter = kind == null && actor.decisions().size() == 1 ? actor.decisions().iterator().next() : kind;
		var items = rounds.pending(cursor, filter);
		return items.size() > 25 ? new Page(items.subList(0, 25), items.get(24).id()) : new Page(items, null);
	}

	/** Called by submission inside its transaction with the saved submission or paper check ID. */
	public void start(UUID attempt, SellerId owner, Review.Kind kind) {
		history.append(Review.start(attempt, owner, kind, clock.instant()));
	}

	public Review.Status status(UUID attempt, SellerId seller) {
		return history.current(attempt).status(seller);
	}

	private Rounds.Item item(Review review) {
		var round = rounds.get(review.id());
		return new Rounds.Item(review.id(), review.kind(), review.version(), round.queuedAt(), round.targetAt());
	}

	public Details details(UUID id, Operator actor) {
		var draft = lock(id);
		var review = history.current(id);
		review.requireOpen(actor);
		var copy = review.kind() == Review.Kind.PAPER_SIGNATURE ? contracts.current(review.owner()).paper().copy() : null;
		return new Details(item(review), OnboardingViews.of(draft, rounds), rounds.history(review.owner()), copy);
	}

	public ContractService.Document evidence(UUID id, Operator actor, String item) {
		var draft = lock(id);
		var review = history.current(id);
		review.requireEvidenceAccess(actor);
		ContractService.Document result;
		if ("paper_copy".equals(item) && review.kind() == Review.Kind.PAPER_SIGNATURE) {
			var paper = contracts.current(review.owner()).paper();
			result = new ContractService.Document(paper.copy().mediaType(), files.read(paper.file()));
		}
		else {
			var side = switch (item) {
				case "front" -> Application.Side.FRONT;
				case "back" -> Application.Side.BACK;
				default -> throw new InvalidFieldException("item", "INVALID", "Choose evidence for this case.");
			};
			byte[] image = files.read(draft.application().image(side));
			result = new ContractService.Document(image[0] == (byte) 0xff ? "image/jpeg" : "image/png", image);
		}
		System.getLogger(getClass().getName()).log(System.Logger.Level.INFO,
				"Operator {0} read {1} for review {2}", actor.id(), item, id);
		return result;
	}

	public Rounds.Decision decide(UUID id, Operator actor, int version, String key, Review.Outcome outcome,
			String reason, List<Correction> fixes, Integer page) {
		var owner = history.current(id).owner();
		var draft = sellers.lock(owner).orElseThrow(ReviewService::stale);
		Review review = history.current(id);
		review.requirePermission(actor);
		boolean paper = review.kind() == Review.Kind.PAPER_SIGNATURE;
		if ((!paper && page != null) || (paper && !fixes.isEmpty())) {
			throw new InvalidFieldException("outcome", "INVALID", "Choose fields for this type of review.");
		}
		Correction.validate(outcome, fixes);
		var round = rounds.get(id);
		if (key.equals(round.decisionKey()) && actor.id().equals(review.reviewer())) {
			if (paper) {
				var checked = contracts.replay(owner, "paper_decision", id.toString()).orElseThrow(ReviewService::stale);
				if (!java.util.Objects.equals(page, checked.paper().affectedPage())) {
					throw new ConflictException("KEY_REUSED", "The original decision was different.");
				}
			}
			var original = rounds.corrections(id).stream()
				.map(f -> new Correction(f.target(), f.reason(), false)).toList();
			if (version != review.version() - 1 || outcome != review.outcome() || reason == null
					|| !reason.strip().equals(review.reason()) || !Set.copyOf(original).equals(Set.copyOf(fixes))) {
				throw new ConflictException("KEY_REUSED", "The original decision was different.");
			}
			return receipt(review);
		}
		requireCurrent(draft, review);
		if (review.version() != version) {
			throw new StaleVersionException();
		}
		var decision = review.decide(actor, outcome, reason, clock.instant());
		if (paper) {
			Contract checked = contracts.current(owner).checked(decision, page);
			contracts.append(owner, checked, "paper_decision", id.toString());
		}
		else {
			draft.decide(decision);
			sellers.save(draft);
		}
		history.append(decision);
		rounds.finish(id, key, fixes);
		events.publishEvent(receipt(decision));
		return receipt(decision);
	}

	private static Rounds.Decision receipt(Review decision) {
		return new Rounds.Decision(decision.id(), decision.outcome(), decision.reason(), decision.at());
	}

	private SellerOnboarding lock(UUID id) {
		var owner = history.current(id).owner();
		var draft = sellers.lock(owner).orElseThrow(ReviewService::stale);
		requireCurrent(draft, history.current(id));
		return draft;
	}

	private void requireCurrent(SellerOnboarding draft, Review review) {
		if (review.kind() == Review.Kind.PAPER_SIGNATURE) {
			Paper paper = contracts.current(draft.sellerId()).paper();
			if (paper == null || !review.id().equals(paper.checkId())) {
				throw stale();
			}
		}
		else if (!review.id().equals(draft.application().attempt())) {
			throw stale();
		}
	}

	private static ConflictException stale() {
		return new ConflictException("STALE_REVIEW", "This review is no longer current.");
	}

}
