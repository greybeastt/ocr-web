package com.custiva.hub;

import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import com.custiva.hub.onboarding.application.ReviewService;
import com.custiva.hub.onboarding.domain.Review;
import com.custiva.hub.shared.domain.StaleVersionException;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import static org.assertj.core.api.Assertions.assertThat;

/** The screens A01d to A11, end to end over HTTP. */
@ApiTest
class SellerJourneyTest {

	private static final AtomicInteger NEXT_PHONE = new AtomicInteger(10_000_000);

	private static final String PERSONAL = """
			{"firstName":"Sarah","lastName":"Ahmed","countryCode":"EG","governorateId":"gov_cairo","jobTitle":"ceo",
			 "socialMediaUrl":null,"branchCount":%d,"taxCardNumber":"441802176","commercialRegisterNumber":"12458-9331",
			 "authorisedBrands":[{"brandName":"Samsung","certificateReference":"441-802-176"}]%s}""";

	private static final String BRANCH = """
			{"name":"Zamalek Branch","location":{"latitude":30.0609,"longitude":31.2197},"governorateId":"gov_cairo",
			 "cityId":"city_zamalek","addressDetails":"12 Mahmoud Farid Street","landmark":null,"phone":"+201000000000"}""";

	@Autowired
	MockMvcTester mvc;

	@Autowired
	Fakes.TestClock clock;

	private String phone;

	@org.junit.jupiter.api.io.TempDir
	static java.nio.file.Path evidence;

	@org.springframework.test.context.DynamicPropertySource
	static void storage(org.springframework.test.context.DynamicPropertyRegistry registry) {
		registry.add("custiva.operator.password", () -> "synthetic-local-password");
		registry.add("custiva.evidence.directory", () -> evidence.toString());
		registry.add("custiva.evidence.key", () -> java.util.Base64.getEncoder().encodeToString(new byte[32]));
	}

	@Autowired
	org.springframework.jdbc.core.simple.JdbcClient jdbc;

	private String operatorToken() {
		String body = ok(post("/v1/auth/operator", "{\"password\":\"synthetic-local-password\"}"));
		return JsonPath.read(body, "$.accessToken");
	}

	@Test
	void staffAndSellerAuthenticationAreSeparate() {
		assertThat(post("/v1/auth/operator", "{\"password\":\"wrong\"}")).hasStatus(401);
		assertThat(call(HttpMethod.GET, APP, operatorToken(), null)).hasStatus(401);
		assertProblem(call(HttpMethod.GET, "/v1/operator/reviews", token(signUp()), null), 401, "UNAUTHORIZED");
	}

	private static final String QUEUE = "/v1/operator/reviews";

	private String submitted(String owner) throws Exception {
		String tag = call(HttpMethod.GET, APP, owner, null).getResponse().getHeader("ETag");
		String front = upload(owner, "front", tag, image("png"));
		String both = upload(owner, "back", front, image("jpeg"));
		return JsonPath.read(ok(submit(owner, both, "first"), 201), "$.id");
	}

	@Autowired
	ReviewService reviews;

	@Test
	void twoOperatorsCanOpenButOnlyTheDecidingOperatorCanReplay() throws Exception {
		UUID id = UUID.fromString(submitted(onlineTrainer()));
		var first = new Review.Operator(UUID.randomUUID(), Set.of(Review.Kind.APPLICATION), false);
		var other = new Review.Operator(UUID.randomUUID(), Set.of(Review.Kind.APPLICATION), false);
		int version = reviews.details(id, first).review().version();
		assertThat(reviews.details(id, other).review().version()).isEqualTo(version);
		var accepted = reviews.decide(id, first, version, "same", Review.Outcome.APPROVED, "Verified", List.of(), null);
		assertThat(reviews.decide(id, first, version, "same", Review.Outcome.APPROVED, "Verified", List.of(), null))
			.isEqualTo(accepted);
		org.assertj.core.api.Assertions.assertThatThrownBy(() ->
			reviews.decide(id, other, version, "same", Review.Outcome.APPROVED, "Verified", List.of(), null))
			.isInstanceOf(StaleVersionException.class);
	}

	@Test
	void authorizedOperatorOpensPendingReviewWithoutChangingIt() throws Exception {
		String id = submitted(onlineTrainer());
		String path = QUEUE + "/" + id;
		String actor = operatorToken();
		assertThat(ok(call(HttpMethod.GET, QUEUE, actor, null))).contains(id).doesNotContain("Sarah", "frontId");
		assertThat(reviewTag(actor, id)).isEqualTo("\"1\"");
		assertThat(reviewTag(actor, id)).isEqualTo("\"1\"");
		assertThat(ok(call(HttpMethod.GET, path, actor, null))).contains("Sarah").doesNotContain("frontId");
		assertThat(call(HttpMethod.GET, path + "/evidence/front", actor, null)).hasStatusOk().body()
			.isEqualTo(image("png"));
	}

	private String reviewId(String owner) {
		String state = ok(call(HttpMethod.GET, APP, owner, null));
		return jdbc.sql("select review_attempt from seller_onboarding where application_id = ?")
			.param(java.util.UUID.fromString(JsonPath.read(state, "$.id"))).query(String.class).single();
	}

	private String tag(String owner) {
		var status = call(HttpMethod.GET, APP, owner, null);
		assertThat(status).hasStatusOk();
		return status.getResponse().getHeader("ETag");
	}

	private MvcTestResult decision(String staff, String id, String version, String key, String body) {
		return mvc.post().uri(QUEUE + "/" + id + "/decisions").header("Authorization", "Bearer " + staff)
			.header("If-Match", version).header("Idempotency-Key", key)
			.contentType(MediaType.APPLICATION_JSON).content(body).exchange();
	}

	private String reviewTag(String actor, String id) {
		var result = call(HttpMethod.GET, QUEUE + "/" + id, actor, null);
		assertThat(result).hasStatusOk();
		return result.getResponse().getHeader("ETag");
	}

	private MvcTestResult reconsider(String owner, String version, String key) {
		return mvc.post().uri(APP + "/review-requests").header("Authorization", "Bearer " + owner)
			.header("If-Match", version).header("Idempotency-Key", key).exchange();
	}

	private static final String REJECT = """
			{"outcome":"rejected","reason":"Outside the supported categories"}""";

	@Test
	void oneSecondReviewEvenAfterAnotherRejection() throws Exception {
		String owner = onlineTrainer();
		String id = submitted(owner);
		String staff = operatorToken();
		ok(decision(staff, id, reviewTag(staff, id), "decline", REJECT), 201);
		String version = tag(owner);
		var decided = clock.instant();
		clock.advance(Duration.ofHours(336).minusSeconds(1));
		String verdict = ok(call(HttpMethod.GET, APP, owner, null));
		assertThat(java.time.Instant.parse(JsonPath.read(verdict, "$.decidedAt"))).isEqualTo(decided);
		assertThat(java.time.Instant.parse(JsonPath.read(verdict, "$.reviewRequestUntil")))
			.isEqualTo(decided.plus(Duration.ofDays(14)));
		assertThat(call(HttpMethod.GET, APP, owner, null)).hasStatusOk().bodyJson()
			.extractingPath("$.canRequestReview").isEqualTo(true);
		String result = ok(reconsider(owner, version, "retry"), 201);
		clock.advance(Duration.ofSeconds(1));
		assertThat(ok(reconsider(owner, version, "retry"), 201)).isEqualTo(result);
		String second = reviewId(owner);
		assertThat(second).isNotEqualTo(id);
		ok(decision(staff, second, reviewTag(staff, second), "again", REJECT), 201);
		assertThat(call(HttpMethod.GET, APP, owner, null)).hasStatusOk().bodyJson()
			.extractingPath("$.canRequestReview").isEqualTo(false);
		assertThat(reconsider(owner, tag(owner), "third")).hasStatus(409);
	}

	@Test
	void closesAtExactly336Hours() throws Exception {
		String owner = onlineTrainer();
		String id = submitted(owner);
		String staff = operatorToken();
		ok(decision(staff, id, reviewTag(staff, id), "decline", REJECT), 201);
		String version = tag(owner);
		clock.advance(Duration.ofHours(336));
		assertThat(reconsider(owner, version, "too-late")).hasStatus(409);
		assertThat(call(HttpMethod.GET, APP, owner, null)).hasStatusOk().bodyJson()
			.extractingPath("$.status").isEqualTo("rejected");
	}

	@Test
	void fixesOnlyReturnedItemsThenApprovesOnce() throws Exception {
		String owner = onlineTrainer();
		String id = submitted(owner);
		String staff = operatorToken();
		String fixes = """
				{"outcome":"fixes_needed","reason":"Two items need attention","corrections":[
				{"target":"back","reason":"Blurry"},{"target":"commercialRegisterNumber","reason":"Check number"}]}""";
		String version = reviewTag(staff, id);
		assertThat(decision(staff, id, "\"0\"", "fix", fixes)).hasStatus(412);
		assertThat(decision(staff, id, version, "fix", fixes.replace("back", "sellerType"))).hasStatus(422);
		String original = ok(decision(staff, id, version, "fix", fixes), 201);
		assertThat(ok(decision(staff, id, version, "fix", fixes), 201)).isEqualTo(original);
		assertThat(decision(staff, id, version, "fix", REJECT)).hasStatus(409);
		assertThat(call(HttpMethod.GET, QUEUE + "/" + id + "/evidence/front", staff, null)).hasStatus(403);
		String current = tag(owner);
		assertThat(putImage(owner, "front", current, image("png"))).hasStatus(409);
		String corrected = upload(owner, "back", current, image("png"));
		assertSellerAction(owner, "correct_application");
		assertThat(submit(owner, corrected, "resend")).hasStatus(409);
		assertThat(mvc.patch().uri(APP).header("Authorization", "Bearer " + owner)
			.header("If-Match", corrected).contentType(MediaType.APPLICATION_JSON)
			.content("{\"commercialRegisterNumber\":\"0099\",\"sellerType\":\"maker\"}")).hasStatus(422);
		assertThat(mvc.patch().uri(APP).header("Authorization", "Bearer " + owner)
			.header("If-Match", corrected).contentType(MediaType.APPLICATION_JSON)
			.content("{\"commercialRegisterNumber\":\"0099\"}")).hasStatusOk().bodyJson()
			.extractingPath("$.nextAction").isEqualTo("resubmit");
		assertSellerAction(owner, "resubmit");
		clock.advance(Duration.ofHours(2));
		String response = ok(submit(owner, tag(owner), "resend"), 201);
		assertThat(java.time.Instant.parse(JsonPath.read(response, "$.targetAt")))
			.isEqualTo(clock.instant().plus(Duration.ofHours(24)));
		String next = reviewId(owner);
		assertThat(next).isNotEqualTo(id);
		assertThat(jdbc.sql("select count(distinct queued_at) from application_round where attempt in (?,?)")
			.params(java.util.UUID.fromString(id), java.util.UUID.fromString(next)).query(Integer.class).single()).isOne();
		assertThat(call(HttpMethod.GET, QUEUE + "/" + id, staff, null)).hasStatus(409);
		String nextTag = reviewTag(staff, next);
		assertThat(ok(call(HttpMethod.GET, QUEUE + "/" + next, staff, null))).contains("0099", "Two items");
		assertThat(call(HttpMethod.GET, QUEUE + "/" + next + "/evidence/front", staff, null))
			.hasStatusOk().body().isEqualTo(image("png"));
		ok(decision(staff, next, nextTag, "approve", "{\"outcome\":\"approved\",\"reason\":\"Verified\"}"), 201);
		assertThat(ok(call(HttpMethod.GET, APP, owner, null))).contains("approved", "crochet", "review_agreement");
		assertThat(ok(call(HttpMethod.GET, "/v1/seller/onboarding", owner, null))).contains("review_agreement");
		assertThat(ok(call(HttpMethod.GET, QUEUE, staff, null))).doesNotContain(next);
		assertThat(reconsider(owner, tag(owner), "late")).hasStatus(409);
	}

	private void assertSellerAction(String owner, String expected) {
		for (String path : java.util.List.of(APP, "/v1/seller/onboarding", "/v1/seller/home")) {
			assertThat(call(HttpMethod.GET, path, owner, null)).hasStatusOk().bodyJson()
				.extractingPath("$.nextAction").isEqualTo(expected);
		}
	}

	private static final String CONTRACT = "/v1/seller/contract";

	@Test
	void trainerResumesAfterRetakeAndKeepsDigitalReceipt() throws Exception {
		String owner = onlineTrainer();
		String staff = operatorToken();
		String id = submitted(owner);
		ok(decision(staff, id, reviewTag(staff, id), "retake", """
				{"outcome":"fixes_needed","reason":"Retake ID","corrections":[{"target":"back","reason":"Blurry"}]}"""), 201);
		String corrected = upload(owner, "back", tag(owner), image("png"));
		clock.advance(Duration.ofMinutes(2));
		String session = ok(verify(ok(requestCode("sign_in"), 201), latestCode()));
		assertThat((String) JsonPath.read(session, "$.onboarding.nextAction")).isEqualTo("resubmit");
		owner = token(session);
		ok(submit(owner, corrected, "retry"), 201);
		String next = reviewId(owner);
		ok(decision(staff, next, reviewTag(staff, next), "approve", """
				{"outcome":"approved","reason":"Verified"}"""), 201);
		var contract = call(HttpMethod.GET, CONTRACT, owner, null);
		assertThat(contract).hasStatusOk();
		String version = contract.getResponse().getHeader("ETag");
		String signed = ok(contractChange(owner, HttpMethod.POST, "/signatures", version, SIGNATURE), 201);
		String reference = JsonPath.read(signed, "$.receipt.reference");
		assertThat(reference).isNotBlank();
		assertThat(call(HttpMethod.GET, CONTRACT, owner, null)).hasStatusOk().bodyJson()
			.extractingPath("$.receipt.reference").isEqualTo(reference);
		assertSellerAction(owner, "home");
	}

	private String approved() throws Exception {
		String owner = onlineTrainer();
		String id = submitted(owner);
		String actor = operatorToken();
		ok(decision(actor, id, reviewTag(actor, id), "approve", "{\"outcome\":\"approved\",\"reason\":\"Verified\"}"), 201);
		return owner;
	}

	private MvcTestResult contractChange(String owner, HttpMethod method, String path, String tag, String body) {
		return mvc.method(method).uri(CONTRACT + path).header("Authorization", "Bearer " + owner)
			.header("If-Match", tag).header("Idempotency-Key", "seller-action")
			.contentType(MediaType.APPLICATION_JSON).content(body).exchange();
	}

	private static final String SIGNATURE = """
			{"agreementVersion":"local-draft-0","refundVersion":"local-draft","offersVersion":"local-draft",
			"fullName":"Sarah Ahmed","agreed":true}""";

	@Test
	void signingRequiresApprovalCurrentVersionsAndExplicitAgreement() throws Exception {
		String stranger = token(signUp());
		assertThat(call(HttpMethod.GET, CONTRACT, stranger, null)).hasStatus(409);
		assertThat(call(HttpMethod.GET, "/v1/seller/home", stranger, null)).hasStatusOk().bodyJson()
			.extractingPath("$.active").isEqualTo(false);
		newPhone();
		String owner = approved();
		var ready = call(HttpMethod.GET, CONTRACT, owner, null);
		assertThat(ready).hasStatusOk().bodyJson().extractingPath("$.active").isEqualTo(false);
		String tag = ready.getResponse().getHeader("ETag");
		assertThat(contractChange(owner, HttpMethod.POST, "/signatures", tag, SIGNATURE.replace("true", "false")))
			.hasStatus(422);
		assertThat(contractChange(owner, HttpMethod.POST, "/signatures", "\"999\"", SIGNATURE)).hasStatus(412);
		assertThat(contractChange(owner, HttpMethod.POST, "/signatures", tag, SIGNATURE.replace("draft-0", "draft-1")))
			.hasStatus(409);
		String result = ok(contractChange(owner, HttpMethod.POST, "/signatures", tag, SIGNATURE), 201);
		assertThat(ok(contractChange(owner, HttpMethod.POST, "/signatures", tag, SIGNATURE), 201)).isEqualTo(result);
		assertThat(contractChange(owner, HttpMethod.POST, "/signatures", tag, SIGNATURE.replace("Sarah", "Other")))
			.hasStatus(409);
		assertThat(call(HttpMethod.GET, CONTRACT + "/document", stranger, null)).hasStatus(409);
		assertBlankAgreement(owner);
		assertThat(call(HttpMethod.GET, "/v1/seller/home", owner, null)).hasStatusOk().bodyJson()
			.extractingPath("$.active").isEqualTo(true);
		assertThat(call(HttpMethod.GET, "/v1/seller/onboarding", owner, null)).hasStatusOk().bodyJson()
			.extractingPath("$.nextAction").isEqualTo("home");
	}

	private static final String DISCOUNT = "/v1/seller/discount-selection";
	private static final String COMBINED = """
			{"optionCode":"combined"}""";

	@Test
	void preferenceBelongsToApprovedSellerAndCannotReviseTheAgreement() throws Exception {
		String owner = token(signUp());
		assertThat(call(HttpMethod.GET, DISCOUNT, owner, null)).hasStatus(409);
		assertThat(call(HttpMethod.PUT, DISCOUNT, owner, COMBINED)).hasStatus(409);
		newPhone();
		owner = approved();
		assertThat(call(HttpMethod.GET, DISCOUNT, owner, null)).hasStatusOk().bodyJson()
			.extractingPath("$.discount").isEqualTo(null);
		assertThat(call(HttpMethod.PUT, DISCOUNT, owner, """
				{"optionCode":"fixed","percentage":110}""")).hasStatus(422)
			.bodyJson().extractingPath("$.errors[0].field").isEqualTo("percentage");
		assertThat(call(HttpMethod.PUT, DISCOUNT, owner, """
				{"optionCode":"combined","percentage":10}""")).hasStatus(422);
		var contract = call(HttpMethod.GET, CONTRACT, owner, null);
		String tag = contract.getResponse().getHeader("ETag");
		String choice = """
				{"optionCode":"permanent","percentage":10}""";
		ok(call(HttpMethod.PUT, DISCOUNT, owner, choice));
		assertThat(call(HttpMethod.GET, DISCOUNT, owner, null)).hasStatusOk().bodyJson()
			.extractingPath("$.discount.percentage").isEqualTo(10);
		assertThat(ok(call(HttpMethod.GET, CONTRACT, owner, null))).isEqualTo(ok(contract));
		String signed = ok(contractChange(owner, HttpMethod.POST, "/signatures", tag, SIGNATURE), 201);
		ok(call(HttpMethod.PUT, DISCOUNT, owner, COMBINED));
		ok(call(HttpMethod.PUT, DISCOUNT, owner, COMBINED));
		assertThat(call(HttpMethod.GET, DISCOUNT, owner, null)).hasStatusOk().bodyJson()
			.extractingPath("$.discount.optionCode").isEqualTo("combined");
		assertThat(ok(call(HttpMethod.GET, CONTRACT, owner, null))).isEqualTo(signed);
		assertThat(ok(contractChange(owner, HttpMethod.POST, "/signatures", tag, SIGNATURE), 201)).isEqualTo(signed);
		newPhone();
		String other = approved();
		assertThat(call(HttpMethod.GET, DISCOUNT, other, null)).hasStatusOk().bodyJson()
			.extractingPath("$.discount").isEqualTo(null);
	}

	@Test
	void changedConsentSuspendsActivationUntilRenewed() throws Exception {
		String owner = approved();
		ok(contractChange(owner, HttpMethod.POST, "/signatures", "\"0\"", SIGNATURE), 201);
		jdbc.sql("insert into legal_document values ('PRIVACY_POLICY','new-test','Test','Synthetic',?)")
			.param(java.sql.Timestamp.from(clock.instant())).update();
		try {
			assertThat(call(HttpMethod.GET, "/v1/seller/home", owner, null)).hasStatusOk().bodyJson()
				.extractingPath("$.active").isEqualTo(false);
			String path = "/v1/seller/consents/privacy_policy";
			assertThat(call(HttpMethod.PUT, path, owner, "{\"action\":\"accept\",\"version\":\"new-test\"}")).hasStatus(422);
			clock.advance(Duration.ofSeconds(1));
			ok(call(HttpMethod.PUT, path, owner, "{\"action\":\"acknowledge\",\"version\":\"new-test\"}"));
			assertThat(call(HttpMethod.GET, CONTRACT, owner, null)).hasStatusOk().bodyJson()
				.extractingPath("$.active").isEqualTo(true);
		}
		finally {
			jdbc.sql("delete from legal_document where version='new-test'").update();
		}
	}

	private static final String PAPER = CONTRACT + "/paper-copy";

	private MvcTestResult attach(String owner, String tag, byte[] bytes) {
		var request = mvc.put().uri(PAPER).multipart().file("file", bytes).header("Authorization", "Bearer " + owner);
		if (tag != null) {
			request.header("If-Match", tag);
		}
		return request.exchange();
	}

	private MvcTestResult sendPaper(String owner, String key, MvcTestResult attached) {
		String body = ok(attached);
		String payload = """
				{"copyId":"%s","agreementVersion":"%s","signedConfirmed":true}"""
			.formatted((String) JsonPath.read(body, "$.copy.copyId"), (String) JsonPath.read(body, "$.agreementVersion"));
		return mvc.post().uri(CONTRACT + "/signature-checks").header("Authorization", "Bearer " + owner)
			.header("If-Match", attached.getResponse().getHeader("ETag")).header("Idempotency-Key", key)
			.contentType(MediaType.APPLICATION_JSON).content(payload).exchange();
	}

	private String paperId(String staff) {
		String queue = ok(call(HttpMethod.GET, QUEUE + "?kind=paper_signature", staff, null));
		assertThat(queue).contains("paper_signature").doesNotContain("application", "Sarah");
		return JsonPath.read(queue, "$.data[0].id");
	}

	private String paperReturn(String owner, String staff) throws Exception {
		var copy = attach(owner, "\"0\"", image("png"));
		var pending = sendPaper(owner, "paper", copy);
		String receipt = ok(pending, 201);
		ok(call(HttpMethod.PUT, DISCOUNT, owner, COMBINED));
		assertThat(ok(call(HttpMethod.GET, CONTRACT, owner, null))).isEqualTo(receipt);
		assertThat(ok(sendPaper(owner, "paper", copy), 201)).isEqualTo(receipt);
		assertThat(java.time.Instant.parse(JsonPath.read(receipt, "$.targetAt")))
			.isEqualTo(clock.instant().plus(Duration.ofHours(24)));
		assertThat(call(HttpMethod.GET, APP, owner, null)).hasStatusOk().bodyJson()
			.extractingPath("$.nextAction").isEqualTo("check_signature");
		String tag = pending.getResponse().getHeader("ETag");
		assertThat(attach(owner, null, image("jpeg"))).hasStatus(409);
		assertThat(contractChange(owner, HttpMethod.POST, "/signatures", tag, SIGNATURE)).hasStatus(409);
		assertThat(mvc.delete().uri(PAPER).header("Authorization", "Bearer " + owner)).hasStatus(409);
		clock.advance(Duration.ofHours(25));
		var home = ok(call(HttpMethod.GET, "/v1/seller/home", owner, null));
		assertThat(home).contains("pending_check", "check_signature").doesNotContain("create_offer", "publish", "redeem_deal");
		assertThat((Boolean) JsonPath.read(home, "$.active")).isFalse();
		String id = paperId(staff);
		String path = QUEUE + "/" + id;
		String reviewVersion = reviewTag(staff, id);
		assertThat(ok(call(HttpMethod.GET, path, staff, null))).contains("copyId", "image/png");
		assertThat(call(HttpMethod.GET, path + "/evidence/paper_copy", staff, null)).hasStatusOk().body()
			.isEqualTo(image("png"));
		String body = """
				{"outcome":"copy_rejected","reason":"Missing signature","affectedPage":1}""";
		assertThat(decision(staff, id, reviewVersion, "wrong-page", body.replace(":1", ":2"))).hasStatus(422);
		String first = ok(decision(staff, id, reviewVersion, "return", body), 201);
		assertThat(ok(decision(staff, id, reviewVersion, "return", body), 201)).isEqualTo(first);
		assertThat(call(HttpMethod.GET, path + "/evidence/paper_copy", staff, null)).hasStatus(403);
		assertThat(ok(call(HttpMethod.GET, APP, owner, null))).contains("approved");
		var returned = call(HttpMethod.GET, CONTRACT, owner, null);
		assertThat(ok(returned)).contains("Missing signature", "copy_rejected");
		return returned.getResponse().getHeader("ETag");
	}

	@Test
	void returnedPaperMaySwitchToDigital() throws Exception {
		String owner = approved();
		String tag = paperReturn(owner, operatorToken());
		assertThat(contractChange(owner, HttpMethod.POST, "/signatures", tag, SIGNATURE)).hasStatus(201)
			.bodyJson().extractingPath("$.active").isEqualTo(true);
	}

	@Test
	void businessOwnerWithOneOfFiveBranchesReplacesReturnedPaperBeforeActivation() throws Exception {
		String owner = token(signUp());
		ok(put(owner, "/offering", """
				{"offering":"market"}"""));
		ok(put(owner, "/seller-type", """
				{"sellerType":"business_owner"}"""));
		ok(put(owner, "/shop-details", """
				{"kind":"market","name":"Sarah Supplies","sectors":["yarn_threads"]}"""));
		ok(put(owner, "/personal-details", PERSONAL.formatted(5, "")));
		ok(put(owner, "/branches/3", BRANCH));
		assertThat(call(HttpMethod.POST, "/v1/seller/onboarding/branches/confirm", owner, null))
			.hasStatusOk().bodyJson().extractingPath("$.branches.length()").isEqualTo(5);
		String application = submitted(owner);
		String staff = operatorToken();
		ok(decision(staff, application, reviewTag(staff, application), "approve", """
				{"outcome":"approved","reason":"Verified"}"""), 201);
		String tag = paperReturn(owner, staff);
		var attachment = attach(owner, tag, image("jpeg"));
		assertThat(ok(attachment)).contains("copy_attached");
		var sent = sendPaper(owner, "replacement", attachment);
		assertThat(sent).hasStatus(201).bodyJson().extractingPath("$.active").isEqualTo(false);
		String id = paperId(staff);
		String reviewVersion = reviewTag(staff, id);
		assertThat(decision(staff, id, reviewVersion, "wrong", REJECT)).hasStatus(409);
		ok(decision(staff, id, reviewVersion, "accept", "{\"outcome\":\"signed\",\"reason\":\"All pages checked\"}"), 201);
		assertThat(call(HttpMethod.GET, "/v1/seller/home", owner, null)).hasStatusOk()
			.bodyJson().extractingPath("$.active").isEqualTo(true);
		assertThat(ok(call(HttpMethod.GET, CONTRACT, owner, null))).contains("signed", "paper", "Sarah Ahmed");
		assertThat(call(HttpMethod.GET, APP, owner, null)).hasStatusOk().bodyJson()
			.extractingPath("$.nextAction").isEqualTo("home");
		assertBlankAgreement(owner);
	}

	private byte[] assertBlankAgreement(String owner) throws Exception {
		var pdf = call(HttpMethod.GET, CONTRACT + "/document", owner, null);
		byte[] expected = new org.springframework.core.io.ClassPathResource("agreements/local-draft.pdf").getContentAsByteArray();
		assertThat(pdf).hasStatusOk().hasContentType(MediaType.APPLICATION_PDF).body().isEqualTo(expected);
		return expected;
	}

	@Test
	void validateAndRemoveOnlyUnsentAttachments() throws Exception {
		String owner = approved();
		assertProblem(attach(owner, null, "%PDF-invalid".getBytes()), 415, "UNSUPPORTED_MEDIA_TYPE");
		assertProblem(attach(owner, null, new byte[10_000_001]), 413, "CONTENT_TOO_LARGE");
		byte[] printable = assertBlankAgreement(owner);
		var first = attach(owner, null, printable);
		assertThat(first).hasStatusOk().bodyJson().extractingPath("$.copy.pages").isEqualTo(1);
		assertProblem(attach(owner, "\"0\"", image("png")), 412, "STALE_VERSION");
		var second = attach(owner, null, image("png"));
		assertThat(second).hasStatusOk();
		assertThat(sendPaper(owner, "stale", first)).hasStatus(412);
		assertProblem(mvc.delete().uri(PAPER).header("Authorization", "Bearer " + owner)
			.header("If-Match", first.getResponse().getHeader("ETag")).exchange(), 412, "STALE_VERSION");
		assertThat(mvc.delete().uri(PAPER).header("Authorization", "Bearer " + owner)).hasStatus(204);
		assertThat(call(HttpMethod.GET, CONTRACT, owner, null)).hasStatusOk().bodyJson()
			.extractingPath("$.status").isEqualTo("ready");
	}

	private static final String APP = "/v1/seller/application";

	@Test
	void requiresPrivacyAndPreservesTheDraftOnAnInterruptedRetake() throws Exception {
		String missing = """
				{"purpose":"sign_up","phone":"%s","acceptedTermsVersion":"local-draft"}""".formatted(phone);
		assertThat(post("/v1/auth/otp/challenges", missing)).hasStatus(422).bodyJson()
			.extractingPath("$.errors[0].field").isEqualTo("acknowledgedPrivacyVersion");
		String owner = onlineTrainer();
		String tag = call(HttpMethod.GET, APP, owner, null).getResponse().getHeader("ETag");
		byte[] png = image("png");
		String updated = upload(owner, "back", tag, png);
		assertProblem(mvc.post().uri(APP + "/submissions").header("Authorization", "Bearer " + owner)
			.header("Idempotency-Key", "missing-tag").exchange(), 428, "MISSING_VERSION");
		var offline = evidence.resolveSibling(evidence.getFileName() + "-offline");
		java.nio.file.Files.move(evidence, offline);
		try {
			assertThat(putImage(owner, "back", updated, image("jpeg"))).hasStatus(503);
		}
		finally {
			java.nio.file.Files.move(offline, evidence);
		}
		assertThat(call(HttpMethod.GET, APP, owner, null).getResponse().getHeader("ETag")).isEqualTo(updated);
		assertThat(call(HttpMethod.GET, APP + "/id-images/back", owner, null)).hasStatusOk().body().isEqualTo(png);
	}

	@Test
	void onlineSellerSubmitsBothSidesExactlyOnce() throws Exception {
		String owner = onlineTrainer();
		MvcTestResult draft = call(HttpMethod.GET, APP, owner, null);
		assertThat(draft).hasStatusOk().bodyJson().extractingPath("$.nextAction").isEqualTo("upload_front");
		String initial = draft.getResponse().getHeader("ETag");
		byte[] png = image("png");
		byte[] jpg = image("jpeg");
		String back = upload(owner, "back", null, png);
		assertThat(submit(owner, back, "incomplete")).hasStatus(422).bodyJson()
			.extractingPath("$.errors[0].field").isEqualTo("front");
		assertProblem(putImage(owner, "front", initial, jpg), 412, "STALE_VERSION");
		assertProblem(putImage(owner, "front", "bad", jpg), 412, "STALE_VERSION");
		assertProblem(putImage(owner, "front", null, new byte[] { 1, 2 }), 415, "UNSUPPORTED_MEDIA_TYPE");
		assertProblem(putImage(owner, "front", null, new byte[5 * 1024 * 1024 + 1]), 413, "CONTENT_TOO_LARGE");
		String both = upload(owner, "front", null, png);
		String ready = upload(owner, "front", null, jpg);
		assertProblem(submit(owner, both, "stale"), 412, "STALE_VERSION");
		assertThat(call(HttpMethod.GET, APP + "/id-images/back", owner, null)).hasStatusOk().body().isEqualTo(png);
		assertThat(call(HttpMethod.GET, APP + "/id-images/front", owner, null)).hasContentType(MediaType.IMAGE_JPEG)
			.body().isEqualTo(jpg);
		assertThat(call(HttpMethod.GET, APP + "/id-images/front", null, null)).hasStatus(401);
		newPhone();
		String other = onlineTrainer();
		assertThat(call(HttpMethod.GET, APP + "/id-images/front", other, null)).hasStatus(404);
		assertThat(call(HttpMethod.GET, APP, owner, null)).hasStatusOk().bodyJson()
			.extractingPath("$.nextAction").isEqualTo("confirm");

		String receipt = ok(submit(owner, ready, "confirm"), 201);
		assertThat((String) JsonPath.read(receipt, "$.status")).isEqualTo("under_review");
		assertThat(ok(submit(owner, ready, "confirm"), 201)).isEqualTo(receipt);
		assertThat(submit(owner, ready, "another")).hasStatus(409);
		assertThat(put(owner, "/offering", "{\"offering\":\"both\"}")).hasStatus(409);
		assertThat(putImage(owner, "front", null, png)).hasStatus(409);
		assertThat(call(HttpMethod.GET, APP + "/id-images/back", owner, null)).hasStatus(409);
		assertThat(call(HttpMethod.GET, "/v1/seller/onboarding", owner, null)).hasStatusOk()
			.bodyJson().extractingPath("$.nextAction").isEqualTo("check_status");
		assertThat(jdbc.sql("select count(*) from review_history where attempt = ?")
			.param(java.util.UUID.fromString(JsonPath.read(receipt, "$.id"))).query(Integer.class).single()).isOne();
	}

	private String onlineTrainer() {
		String token = token(signUp());
		assertThat(call(HttpMethod.GET, APP, token, null)).hasStatus(409);
		ok(put(token, "/offering", "{\"offering\":\"both\"}"));
		ok(put(token, "/seller-type", "{\"sellerType\":\"educator\"}"));
		ok(put(token, "/shop-details", """
				{"kind":"education","name":"Academy","formats":["workshops"],"subjects":["crochet"]}"""));
		ok(put(token, "/personal-details", """
				{"firstName":"Sarah","lastName":"Ahmed","countryCode":"EG","governorateId":"gov_cairo",
				 "jobTitle":"ceo","branchCount":0,"authorisedBrands":[]}"""));
		return token;
	}

	private static byte[] image(String format) throws Exception {
		var bytes = new java.io.ByteArrayOutputStream();
		javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(4, 4, java.awt.image.BufferedImage.TYPE_INT_RGB),
				format, bytes);
		return bytes.toByteArray();
	}

	private String upload(String token, String side, String tag, byte[] file) {
		var result = putImage(token, side, tag, file);
		assertThat(result).hasStatusOk();
		return result.getResponse().getHeader("ETag");
	}

	private MvcTestResult putImage(String token, String side, String tag, byte[] file) {
		var request = mvc.put().uri(APP + "/id-images/" + side).multipart().file("file", file)
			.header("Authorization", "Bearer " + token);
		if (tag != null) {
			request.header("If-Match", tag);
		}
		return request.exchange();
	}

	private MvcTestResult submit(String token, String tag, String key) {
		return mvc.post().uri(APP + "/submissions").header("Authorization", "Bearer " + token)
			.header("If-Match", tag).header("Idempotency-Key", key).exchange();
	}

	@BeforeEach
	void newPhone() {
		phone = "+2010" + NEXT_PHONE.getAndIncrement();
	}

	@Test
	void onlineSellerCanSkipBranchesButChangingTypeRechecksEvidence() {
		String token = token(signUp());
		ok(put(token, "/offering", "{\"offering\":\"market\"}"));
		ok(put(token, "/seller-type", "{\"sellerType\":\"individual_seller\"}"));
		ok(put(token, "/shop-details", """
				{"kind":"market","name":"Sarah Supplies","sectors":["yarn_threads"]}"""));
		String online = PERSONAL.formatted(0, "").replaceAll(",\"taxCardNumber\".*?,\"commercialRegisterNumber\":\"12458-9331\"", "");
		assertThat(put(token, "/personal-details", online)).hasStatusOk().bodyJson()
			.extractingPath("$.currentStep").isEqualTo("documents");
		assertThat(put(token, "/seller-type", "{\"sellerType\":\"business_owner\"}")).hasStatusOk().bodyJson()
			.extractingPath("$.currentStep").isEqualTo("personal_details");
		assertThat(put(token, "/personal-details", online)).hasStatus(422);
		ok(put(token, "/personal-details", PERSONAL.formatted(0, "")));
	}

	@Test
	void mapLookupsRequireAuthenticationAndValidInput() {
		String path = "/v1/locations/search?q=ab";
		assertThat(call(HttpMethod.GET, path, null, null)).hasStatus(401);
		String token = token(signUp());
		assertThat(call(HttpMethod.GET, "/v1/locations/search?q=x", token, null)).hasStatus(422);
		assertThat(call(HttpMethod.GET, "/v1/locations/reverse-geocode?latitude=91&longitude=30", token, null))
			.hasStatus(422);
	}

	@Test
	void sellerRegistersAndComesBack() {
		String session = signUp();
		assertThat((Boolean) JsonPath.read(session, "$.isNewAccount")).isTrue();
		assertThat((String) JsonPath.read(session, "$.seller.acceptedTermsVersion")).isEqualTo("local-draft");
		assertThat((String) JsonPath.read(session, "$.onboarding.currentStep")).isEqualTo("offering");
		String token = token(session);

		ok(put(token, "/offering", "{\"offering\":\"market\"}"));
		ok(put(token, "/seller-type", "{\"sellerType\":\"individual_seller\"}"));
		ok(put(token, "/shop-details",
				"{\"kind\":\"market\",\"name\":\"Sarah Supplies\",\"sectors\":[\"yarn_threads\",\"food_ingredients\"]}"));
		ok(put(token, "/personal-details", PERSONAL.formatted(3, "")));
		ok(put(token, "/branches/2", BRANCH));
		ok(put(token, "/branches/2", BRANCH.replace("Zamalek Branch", "Renamed")));
		ok(call(HttpMethod.POST, "/v1/seller/onboarding/branches/confirm", token, null));

		clock.advance(Duration.ofMinutes(2));
		String challenge = ok(requestCode("sign_in"), 201);
		String returning = ok(verify(challenge, latestCode()));
		assertThat((Boolean) JsonPath.read(returning, "$.isNewAccount")).isFalse();

		MvcTestResult state = call(HttpMethod.GET, "/v1/seller/onboarding", token(returning), null);
		assertThat(state).hasStatusOk().bodyJson().isStrictlyEqualTo("""
				{"currentStep":"documents","nextAction":"documents","offering":"market","sellerType":"individual_seller",
				 "shopDetails":{"kind":"market","name":"Sarah Supplies","sectors":["yarn_threads","food_ingredients"]},
				 "personalDetails":%s,
				 "branches":[{"slot":1,"branch":null},{"slot":2,"branch":%s},{"slot":3,"branch":null}]}"""
			.formatted(PERSONAL.formatted(3, ""), BRANCH.replace("Zamalek Branch", "Renamed")));
	}

	@Test
	void savesTheOtherTwoShopForms() {
		String token = token(signUp());
		ok(put(token, "/offering", "{\"offering\":\"both\"}"));
		ok(put(token, "/seller-type", "{\"sellerType\":\"educator\"}"));
		assertThat(put(token, "/shop-details",
				"{\"kind\":\"education\",\"name\":\"Academy\",\"formats\":[\"workshops\"],\"subjects\":[\"crochet\"]}"))
			.hasStatusOk().bodyJson().extractingPath("$.shopDetails.subjects[0]").isEqualTo("crochet");
		ok(put(token, "/seller-type", "{\"sellerType\":\"maker\"}"));
		assertThat(put(token, "/shop-details",
				"{\"kind\":\"workshop\",\"name\":\"Shop\",\"services\":[\"cnc_cutting\"],\"fields\":[\"glass\"]}"))
			.hasStatusOk().bodyJson().extractingPath("$.shopDetails.fields[0]").isEqualTo("glass");
	}

	@Test
	void wrongCodesAreCountedAcrossRequests() {
		String challenge = ok(requestCode("sign_up"), 201);
		String wrong = "0000";

		assertProblem(verify(challenge, "12"), 422, "VALIDATION_FAILED");
		MvcTestResult first = verify(challenge, wrong);
		assertProblem(first, 422, "OTP_INCORRECT");
		assertThat(first).bodyJson().extractingPath("$.attemptsRemaining").isEqualTo(1);
		assertProblem(resend(challenge, "voice"), 409, "VOICE_CALL_NOT_AVAILABLE");
		assertThat(verify(challenge, wrong)).bodyJson().extractingPath("$.voiceCallAvailable").isEqualTo(true);
		assertProblem(verify(challenge, latestCode()), 409, "OTP_ATTEMPTS_EXHAUSTED");

		clock.advance(Duration.ofMinutes(1));
		ok(resend(challenge, "voice"));
		ok(verify(challenge, latestCode()));
		assertProblem(verify(challenge, latestCode()), 404, "OTP_CHALLENGE_NOT_FOUND");
	}

	@Test
	void expiredCodesCanBeReplaced() {
		String challenge = ok(requestCode("sign_up"), 201);
		clock.advance(Duration.ofMinutes(10));
		assertProblem(verify(challenge, latestCode()), 410, "OTP_EXPIRED");
		ok(resend(challenge, "sms"));
		ok(verify(challenge, latestCode()));
	}

	@Test
	void limitsCodesPerPhone() {
		ok(requestCode("sign_up"), 201);
		MvcTestResult tooSoon = requestCode("sign_in");
		assertProblem(tooSoon, 429, "RATE_LIMITED");
		assertThat(tooSoon).hasHeader("Retry-After", "60");
		for (int i = 0; i < 4; i++) {
			clock.advance(Duration.ofMinutes(1));
			ok(requestCode("sign_in"), 201);
		}
		clock.advance(Duration.ofMinutes(1));
		MvcTestResult tooMany = requestCode("sign_in");
		assertProblem(tooMany, 429, "RATE_LIMITED");
		assertThat(tooMany).hasHeader("Retry-After", "3300");
	}

	@Test
	void signInWithoutAnAccountIsRevealedOnlyAfterTheRightCode() {
		String challenge = ok(requestCode("sign_in"), 201);
		assertProblem(verify(challenge, latestCode()), 404, "ACCOUNT_NOT_FOUND");
		assertProblem(verify(challenge, latestCode()), 404, "OTP_CHALLENGE_NOT_FOUND");
	}

	@Test
	void signUpNeedsTheCurrentTerms() {
		assertThat(post("/v1/auth/otp/challenges", "{\"purpose\":\"sign_up\",\"phone\":\"%s\"}".formatted(phone)))
			.hasStatus(422).bodyJson().extractingPath("$.errors[0].field").isEqualTo("acceptedTermsVersion");
		assertThat(call(HttpMethod.GET, "/v1/legal-documents/seller_terms", null, null)).hasStatusOk()
			.bodyJson().extractingPath("$.version").isEqualTo("local-draft");
	}

	@Test
	void refreshTokensWorkOnceAndReplayEndsTheSession() {
		String first = JsonPath.read(signUp(), "$.tokens.refreshToken");
		String second = JsonPath.read(ok(refresh(first)), "$.refreshToken");
		assertProblem(refresh(first), 401, "UNAUTHORIZED");
		assertProblem(refresh(second), 401, "UNAUTHORIZED");
	}

	@Test
	void googleSellerAcceptsTermsWithPersonalDetails() {
		assertProblem(post("/v1/auth/google", "{\"idToken\":\"bad\"}"), 401, "GOOGLE_TOKEN_INVALID");
		String body = "{\"idToken\":\"google:%s\"}".formatted(phone);
		String session = ok(post("/v1/auth/google", body));
		assertThat((Object) JsonPath.read(session, "$.seller.phone")).isNull();
		assertThat((Boolean) JsonPath.read(ok(post("/v1/auth/google", body)), "$.isNewAccount")).isFalse();

		String token = token(session);
		ok(put(token, "/offering", "{\"offering\":\"market\"}"));
		ok(put(token, "/seller-type", "{\"sellerType\":\"business_owner\"}"));
		ok(put(token, "/shop-details", "{\"kind\":\"market\",\"name\":\"Shop\",\"sectors\":[\"yarn_threads\"]}"));
		assertThat(put(token, "/personal-details", PERSONAL.formatted(1, ""))).hasStatus(422)
			.bodyJson().extractingPath("$.errors[0].field").isEqualTo("acceptedTermsVersion");
		ok(put(token, "/personal-details", PERSONAL.formatted(1, ",\"acceptedTermsVersion\":\"local-draft\",\"acknowledgedPrivacyVersion\":\"local-draft\"")));
	}

	@Test
	void signsUpAndInWithEmailAndPassword() {
		String email = phone.substring(1) + "@example.com";
		String session = ok(password("sign-up", " Seller" + email, "correct horse"), 201);
		assertThat((Boolean) JsonPath.read(session, "$.isNewAccount")).isTrue();
		assertThat((String) JsonPath.read(session, "$.seller.email")).isEqualTo("seller" + email);
		assertThat((Object) JsonPath.read(session, "$.seller.phone")).isNull();
		ok(put(token(session), "/offering", "{\"offering\":\"market\"}"));

		assertProblem(password("sign-up", "seller" + email, "another password"), 409, "EMAIL_TAKEN");
		assertProblem(password("sign-in", "seller" + email, "wrong"), 401, "INVALID_CREDENTIALS");
		assertProblem(password("sign-in", "nobody" + email, "correct horse"), 401, "INVALID_CREDENTIALS");

		String returning = ok(password("sign-in", "SELLER" + email, "correct horse"));
		assertThat((Boolean) JsonPath.read(returning, "$.isNewAccount")).isFalse();
		assertThat((String) JsonPath.read(returning, "$.onboarding.currentStep")).isEqualTo("seller_type");
	}

	@Test
	void rejectsUnusableEmailsAndPasswords() {
		assertProblem(password("sign-up", "not-an-email", "correct horse"), 422, "VALIDATION_FAILED");
		assertProblem(password("sign-up", "short@example.com", "1234567"), 422, "VALIDATION_FAILED");
		assertProblem(password("sign-up", "long@example.com", "\u0643".repeat(37)), 422, "VALIDATION_FAILED");
	}

	@Test
	void googleAccountDoesNotBlockTheSameEmailWithAPassword() {
		ok(post("/v1/auth/google", "{\"idToken\":\"google:%s\"}".formatted(phone)));
		assertProblem(password("sign-in", "seller@example.com", "correct horse"), 401, "INVALID_CREDENTIALS");
		ok(password("sign-up", "seller@example.com", "correct horse"), 201);
	}

	@Test
	void showsTheLatestCodeForAPhone() {
		assertProblem(call(HttpMethod.GET, "/v1/auth/otp/codes/" + phone, null, null), 404, "OTP_CODE_NOT_FOUND");
		assertProblem(call(HttpMethod.GET, "/v1/auth/otp/codes/123", null, null), 422, "VALIDATION_FAILED");
		String challenge = ok(requestCode("sign_up"), 201);
		assertThat(latestCode()).isEqualTo("1234");
		assertProblem(verify(challenge, "123456"), 422, "VALIDATION_FAILED");
		ok(verify(challenge, latestCode()));
	}

	@Test
	void reportsInvalidInputByField() {
		String token = token(signUp());
		assertProblem(put(token, "/seller-type", "{\"sellerType\":\"maker\"}"), 409, "STEP_NOT_AVAILABLE");
		assertThat(put(token, "/offering", "{\"offering\":\"nope\"}")).hasStatus(422)
			.bodyJson().extractingPath("$.errors[0].field").isEqualTo("offering");
		assertProblem(put(token, "/offering", "{"), 422, "VALIDATION_FAILED");
		assertThat(put(token, "/shop-details", "{\"kind\":\"market\",\"name\":\"Shop\",\"sectors\":[\"nope\"]}"))
			.hasStatus(422).bodyJson().extractingPath("$.errors[0].field").isEqualTo("sectors");
		assertThat(put(token, "/personal-details", PERSONAL.formatted(1, "").replace("Samsung", " "))).hasStatus(422)
			.bodyJson().extractingPath("$.errors[0].field").isEqualTo("authorisedBrands[0].brandName");
		assertThat(put(token, "/branches/1", BRANCH.replace("city_zamalek", "city_luxor"))).hasStatus(422)
			.bodyJson().extractingPath("$.errors[0].field").isEqualTo("cityId");
	}

	@Test
	void localSellerResumesAtPersonalDetails() {
		phone = "+201000000099";
		String session = ok(verify(ok(requestCode("sign_in"), 201), latestCode()));
		assertThat(call(HttpMethod.GET, "/v1/seller/onboarding", token(session), null)).hasStatusOk()
			.bodyJson().isLenientlyEqualTo("""
				{"currentStep":"personal_details","shopDetails":{"name":"Demo Yarn Shop","sectors":["yarn_threads"]}}
				""");
	}

	@Test
	void protectsOnboardingAndOpensReferenceData() {
		assertProblem(call(HttpMethod.GET, "/v1/seller/onboarding", null, null), 401, "UNAUTHORIZED");
		assertProblem(call(HttpMethod.GET, "/v1/seller/onboarding", "not-a-token", null), 401, "UNAUTHORIZED");
		assertThat(call(HttpMethod.GET, "/v1/catalog/seller-types?offering=market", null, null)).hasStatusOk()
			.bodyJson().extractingPath("$.data[*].code").asArray()
			.containsExactly("individual_seller", "business_owner", "maker");
		assertThat(call(HttpMethod.GET, "/v1/catalog/options?group=teaching_formats", null, null)).hasStatusOk()
			.bodyJson().extractingPath("$.data").asArray().hasSize(19);
		assertThat(call(HttpMethod.GET, "/v1/locations/governorates?countryCode=EG", null, null)).hasStatusOk()
			.bodyJson().extractingPath("$.data").asArray().hasSize(27);
		assertProblem(call(HttpMethod.GET, "/v1/catalog/options", null, null), 422, "VALIDATION_FAILED");
	}

	private String latestCode() {
		return JsonPath.read(ok(call(HttpMethod.GET, "/v1/auth/otp/codes/" + phone, null, null)), "$.code");
	}

	private String signUp() {
		return ok(verify(ok(requestCode("sign_up"), 201), latestCode()));
	}

	private MvcTestResult requestCode(String purpose) {
		String terms = purpose.equals("sign_up") ? ",\"acceptedTermsVersion\":\"local-draft\",\"acknowledgedPrivacyVersion\":\"local-draft\"" : "";
		return post("/v1/auth/otp/challenges",
				"{\"purpose\":\"%s\",\"phone\":\"%s\"%s}".formatted(purpose, phone, terms));
	}

	private MvcTestResult verify(String challenge, String code) {
		return post(challengePath(challenge) + "/verify", "{\"code\":\"%s\"}".formatted(code));
	}

	private MvcTestResult resend(String challenge, String channel) {
		return post(challengePath(challenge) + "/resend", "{\"channel\":\"%s\"}".formatted(channel));
	}

	private MvcTestResult password(String action, String email, String password) {
		return post("/v1/auth/password/" + action,
				"{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password));
	}

	private MvcTestResult refresh(String token) {
		return post("/v1/auth/token/refresh", "{\"refreshToken\":\"%s\"}".formatted(token));
	}

	private static String challengePath(String challenge) {
		return "/v1/auth/otp/challenges/" + JsonPath.<String>read(challenge, "$.id");
	}

	private static String token(String session) {
		return JsonPath.read(session, "$.tokens.accessToken");
	}

	private MvcTestResult put(String token, String path, String body) {
		return call(HttpMethod.PUT, "/v1/seller/onboarding" + path, token, body);
	}

	private MvcTestResult post(String path, String body) {
		return call(HttpMethod.POST, path, null, body);
	}

	private MvcTestResult call(HttpMethod method, String path, String token, String body) {
		var request = mvc.method(method).uri(path);
		if (token != null) {
			request.header("Authorization", "Bearer " + token);
		}
		if (body != null) {
			request.contentType(MediaType.APPLICATION_JSON).content(body);
		}
		return request.exchange();
	}

	private static String ok(MvcTestResult result) {
		return ok(result, 200);
	}

	private static String ok(MvcTestResult result, int status) {
		assertThat(result).hasStatus(status);
		return new String(result.getResponse().getContentAsByteArray(), java.nio.charset.StandardCharsets.UTF_8);
	}

	private static void assertProblem(MvcTestResult result, int status, String code) {
		assertThat(result).hasStatus(status).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
		assertThat(result).bodyJson().extractingPath("$.code").isEqualTo(code);
	}

}
