package com.cybercrime.casemanagement.controller;

import com.cybercrime.casemanagement.model.AuthenticatedUser;
import com.cybercrime.casemanagement.service.ApiException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.security.MessageDigest;
import java.sql.SQLException;

abstract class ApiServlet extends HttpServlet {
    static final String USER_SESSION_KEY = AuthenticatedUser.class.getName();
    static final String CSRF_SESSION_KEY = ApiServlet.class.getName() + ".csrf";

    AuthenticatedUser requireUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object value = session == null ? null : session.getAttribute(USER_SESSION_KEY);
        if (value instanceof AuthenticatedUser user) return user;
        throw new ApiException(401, "UNAUTHENTICATED", "Sign in to use this resource.");
    }

    void requirePasswordRotationComplete(AuthenticatedUser user) {
        if (user.mustChangePassword()) {
            throw new ApiException(403, "PASSWORD_CHANGE_REQUIRED", "Change your temporary password before using the case workspace.");
        }
    }

    void requireCsrf(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object expected = session == null ? null : session.getAttribute(CSRF_SESSION_KEY);
        String supplied = request.getHeader("X-CSRF-Token");
        if (!(expected instanceof String token) || supplied == null
                || !MessageDigest.isEqual(token.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                supplied.getBytes(java.nio.charset.StandardCharsets.UTF_8))) {
            throw new ApiException(403, "CSRF_REJECTED", "Request verification failed. Refresh and try again.");
        }
    }

    void requireJson(HttpServletRequest request) {
        String contentType = request.getContentType();
        if (contentType == null || !contentType.toLowerCase(java.util.Locale.ROOT).startsWith("application/json")) {
            throw new ApiException(415, "JSON_REQUIRED", "Send the request as application/json.");
        }
        if (request.getContentLengthLong() > 65_536) {
            throw new ApiException(413, "REQUEST_TOO_LARGE", "Request body exceeds 64 KB.");
        }
    }

    void sendJson(HttpServletResponse response, int status, Object body) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");
        response.getOutputStream().write(ApiJson.bytes(body));
    }

    void sendFailure(HttpServletRequest request, HttpServletResponse response, Exception exception) throws IOException {
        if (exception instanceof ApiException api) {
            sendJson(response, api.status(), ApiJson.error(api.code(), api.getMessage()));
        } else if (exception instanceof IOException) {
            sendJson(response, 400, ApiJson.error("INVALID_REQUEST", "The request body is invalid."));
        } else if (exception instanceof SQLException sql) {
            getServletContext().log("Database request failed", sql);
            sendJson(response, 503, ApiJson.error("DATABASE_UNAVAILABLE", "The request could not be completed right now."));
        } else {
            getServletContext().log("Unexpected API request failure: " + request.getRequestURI(), exception);
            sendJson(response, 500, ApiJson.error("INTERNAL_ERROR", "The request could not be completed."));
        }
    }
}
