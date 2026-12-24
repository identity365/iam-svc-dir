package com.iam.dir.common;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/** Error body shared by every endpoint: {"error": "<code>"} plus optional details for bad input. */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ApiError(String error, List<String> details) {

	public static ApiError of(String error) {
		return new ApiError(error, List.of());
	}

}
