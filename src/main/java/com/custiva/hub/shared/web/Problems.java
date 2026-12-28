package com.custiva.hub.shared.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

public final class Problems {

	private Problems() {
	}

	public static ProblemDetail of(HttpStatus status, String code, String message) {
		ProblemDetail problem = ProblemDetail.forStatus(status);
		problem.setTitle(message);
		problem.setProperty("code", code);
		return problem;
	}

}
