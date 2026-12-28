package com.custiva.hub.shared.web;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.custiva.hub.shared.domain.ConflictException;
import com.custiva.hub.shared.domain.FileTooLargeException;
import com.custiva.hub.shared.domain.ForbiddenException;
import com.custiva.hub.shared.domain.InvalidFieldException;
import com.custiva.hub.shared.domain.MissingVersionException;
import com.custiva.hub.shared.domain.NotFoundException;
import com.custiva.hub.shared.domain.RateLimitedException;
import com.custiva.hub.shared.domain.StaleVersionException;
import com.custiva.hub.shared.domain.UnauthorizedException;
import com.custiva.hub.shared.domain.UnavailableException;
import com.custiva.hub.shared.domain.UnsupportedFileException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.core.JacksonException;

import org.springframework.beans.TypeMismatchException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** Turns every error into the {@code application/problem+json} shape of the contract. */
@RestControllerAdvice
class ApiExceptionHandler extends ResponseEntityExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

	@ExceptionHandler
	ProblemDetail handle(ForbiddenException ex) {
		return Problems.of(HttpStatus.FORBIDDEN, ex.code(), ex.getMessage());
	}

	@ExceptionHandler
	ProblemDetail handle(UnavailableException ex) {
		return Problems.of(HttpStatus.SERVICE_UNAVAILABLE, ex.code(), ex.getMessage());
	}

	@ExceptionHandler
	ProblemDetail handle(MissingVersionException ex) {
		return Problems.of(HttpStatus.PRECONDITION_REQUIRED, ex.code(), ex.getMessage());
	}

	@ExceptionHandler
	ProblemDetail handle(StaleVersionException ex) {
		return Problems.of(HttpStatus.PRECONDITION_FAILED, ex.code(), ex.getMessage());
	}

	@ExceptionHandler
	ProblemDetail handle(FileTooLargeException ex) {
		return Problems.of(HttpStatus.CONTENT_TOO_LARGE, ex.code(), ex.getMessage());
	}

	@ExceptionHandler
	ProblemDetail handle(UnsupportedFileException ex) {
		return Problems.of(HttpStatus.UNSUPPORTED_MEDIA_TYPE, ex.code(), ex.getMessage());
	}

	record FieldError(String field, String code, String message) {
	}

	@ExceptionHandler
	ProblemDetail handle(NotFoundException ex) {
		return Problems.of(HttpStatus.NOT_FOUND, ex.code(), ex.getMessage());
	}

	@ExceptionHandler
	ProblemDetail handle(ConflictException ex) {
		return Problems.of(HttpStatus.CONFLICT, ex.code(), ex.getMessage());
	}

	@ExceptionHandler
	ProblemDetail handle(UnauthorizedException ex) {
		return Problems.of(HttpStatus.UNAUTHORIZED, ex.code(), ex.getMessage());
	}

	@ExceptionHandler
	ResponseEntity<ProblemDetail> handle(RateLimitedException ex) {
		long seconds = Math.max(1, ex.retryAfter().plusMillis(999).toSeconds());
		return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
			.header(HttpHeaders.RETRY_AFTER, Long.toString(seconds))
			.body(Problems.of(HttpStatus.TOO_MANY_REQUESTS, ex.code(), ex.getMessage()));
	}

	@ExceptionHandler
	ProblemDetail handle(InvalidFieldException ex) {
		return invalid(List.of(new FieldError(ex.field(), ex.code(), ex.getMessage())));
	}

	@ExceptionHandler({ OptimisticLockingFailureException.class, DataIntegrityViolationException.class })
	ProblemDetail handleConcurrentChange(Exception ex) {
		log.warn("Write conflict", ex);
		return Problems.of(HttpStatus.CONFLICT, "CONFLICT", "This was changed by another request. Try again.");
	}

	@ExceptionHandler
	ProblemDetail handleUnexpected(Exception ex) {
		log.error("Unhandled exception", ex);
		return Problems.of(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "Something went wrong.");
	}

	@Override
	protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		return unprocessable(ex.getBindingResult()
			.getFieldErrors()
			.stream()
			.map(error -> new FieldError(error.getField(), fieldCode(error.getCode()), error.getDefaultMessage()))
			.toList());
	}

	@Override
	protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		if (ex.getCause() instanceof JacksonException json && json.getCause() instanceof InvalidFieldException invalid) {
			return ResponseEntity.unprocessableContent().body(handle(invalid));
		}
		String field = ex.getCause() instanceof JacksonException json ? path(json) : "";
		return unprocessable(List.of(new FieldError(field, "INVALID", "Missing or unreadable value")));
	}

	@Override
	protected ResponseEntity<Object> handleMissingServletRequestParameter(MissingServletRequestParameterException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		return unprocessable(List.of(new FieldError(ex.getParameterName(), "REQUIRED", "Required")));
	}

	@Override
	protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException ex, HttpHeaders headers,
			HttpStatusCode status, WebRequest request) {
		String field = ex instanceof MethodArgumentTypeMismatchException mismatch ? mismatch.getName()
				: ex.getPropertyName();
		return unprocessable(List.of(new FieldError(field, "INVALID", "Invalid value")));
	}

	/** Adds {@code code} to the errors Spring MVC builds itself, such as 404 and 405. */
	@Override
	protected ResponseEntity<Object> createResponseEntity(Object body, HttpHeaders headers, HttpStatusCode status,
			WebRequest request) {
		if (body instanceof ProblemDetail problem
				&& (problem.getProperties() == null || !problem.getProperties().containsKey("code"))) {
			HttpStatus known = HttpStatus.resolve(status.value());
			problem.setProperty("code", known == null ? "ERROR" : known.name());
		}
		return super.createResponseEntity(body, headers, status, request);
	}

	private static ResponseEntity<Object> unprocessable(List<FieldError> errors) {
		return ResponseEntity.unprocessableContent().body(invalid(errors));
	}

	private static ProblemDetail invalid(List<FieldError> errors) {
		ProblemDetail problem = Problems.of(HttpStatus.UNPROCESSABLE_CONTENT, "VALIDATION_FAILED",
				"Some fields are not valid.");
		problem.setProperty("errors", errors);
		return problem;
	}

	/** Bean Validation constraint names become contract codes: {@code NotBlank} is REQUIRED, the rest INVALID. */
	private static String fieldCode(String constraint) {
		return Map.of("NotNull", "REQUIRED", "NotBlank", "REQUIRED", "NotEmpty", "REQUIRED")
			.getOrDefault(constraint, "INVALID");
	}

	private static String path(JacksonException ex) {
		return ex.getPath()
			.stream()
			.map(ref -> ref.getPropertyName() != null ? "." + ref.getPropertyName() : "[" + ref.getIndex() + "]")
			.collect(Collectors.joining())
			.replaceFirst("^\\.", "");
	}

}
