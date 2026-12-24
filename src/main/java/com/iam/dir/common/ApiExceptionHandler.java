package com.iam.dir.common;

import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class ApiExceptionHandler {

	@ExceptionHandler(NotFoundException.class)
	ResponseEntity<ApiError> notFound(NotFoundException ex) {
		return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiError.of("not_found"));
	}

	/** The only unique constraint written to in v1 is users.user_name, so a duplicate key means the email is taken. */
	@ExceptionHandler(DuplicateKeyException.class)
	ResponseEntity<ApiError> duplicate(DuplicateKeyException ex) {
		return ResponseEntity.status(HttpStatus.CONFLICT).body(ApiError.of("email_taken"));
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	ResponseEntity<ApiError> invalidBody(MethodArgumentNotValidException ex) {
		List<String> details = ex.getBindingResult()
			.getFieldErrors()
			.stream()
			.map(e -> e.getField() + ": " + e.getDefaultMessage())
			.sorted()
			.toList();
		return badRequest(details);
	}

	@ExceptionHandler(HandlerMethodValidationException.class)
	ResponseEntity<ApiError> invalidParameter(HandlerMethodValidationException ex) {
		List<String> details = ex.getAllErrors().stream().map(e -> String.valueOf(e.getDefaultMessage())).toList();
		return badRequest(details);
	}

	@ExceptionHandler({ HttpMessageNotReadableException.class, MissingServletRequestParameterException.class,
			MethodArgumentTypeMismatchException.class })
	ResponseEntity<ApiError> unreadable(Exception ex) {
		return badRequest(List.of());
	}

	private static ResponseEntity<ApiError> badRequest(List<String> details) {
		return ResponseEntity.badRequest().body(new ApiError("bad_request", details));
	}

}
