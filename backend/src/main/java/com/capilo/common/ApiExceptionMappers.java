package com.capilo.common;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import jakarta.ws.rs.core.Response;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;

/** Maps API exceptions to JSON error bodies with Spanish messages (research §11). */
public class ApiExceptionMappers {

    @ServerExceptionMapper
    public Response invalidInput(ApiExceptions.InvalidInput e) {
        return Response.status(400).entity(new ApiError(e.getMessage(), e.field)).build();
    }

    @ServerExceptionMapper
    public Response businessRule(ApiExceptions.BusinessRule e) {
        return Response.status(409).entity(new ApiError(e.getMessage(), e.field)).build();
    }

    @ServerExceptionMapper
    public Response unavailable(ApiExceptions.Unavailable e) {
        return Response.status(503).entity(ApiError.of(e.getMessage())).build();
    }

    @ServerExceptionMapper
    public Response tooSoon(ApiExceptions.TooSoon e) {
        return Response.status(429).entity(ApiError.of(e.getMessage())).build();
    }

    @ServerExceptionMapper
    public Response notFound(ApiExceptions.NotFound e) {
        return Response.status(404).entity(ApiError.of(e.getMessage())).build();
    }

    @ServerExceptionMapper
    public Response accessDenied(ApiExceptions.AccessDenied e) {
        return Response.status(403).entity(ApiError.of(e.getMessage())).build();
    }

    @ServerExceptionMapper
    public Response constraintViolation(ConstraintViolationException e) {
        ConstraintViolation<?> first = e.getConstraintViolations().iterator().next();
        String field = null;
        for (Path.Node node : first.getPropertyPath()) {
            field = node.getName();
        }
        return Response.status(400).entity(new ApiError(first.getMessage(), field)).build();
    }
}
