package com.capilo.common;

import com.fasterxml.jackson.annotation.JsonInclude;

/** Error body returned by the API. The message is always in Spanish (research §11). */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiError(String message, String field) {

    public static ApiError of(String message) {
        return new ApiError(message, null);
    }
}
