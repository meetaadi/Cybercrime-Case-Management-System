package com.cybercrime.casemanagement.controller;

import com.cybercrime.casemanagement.model.AuthRequest;
import com.cybercrime.casemanagement.model.AuthenticatedUser;
import com.cybercrime.casemanagement.model.RegistrationRequest;
import com.cybercrime.casemanagement.model.SessionResponse;
import com.cybercrime.casemanagement.model.PasswordChangeRequest;
import com.cybercrime.casemanagement.service.ApiException;
import com.cybercrime.casemanagement.service.AuthService;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.security.SecureRandom;
import java.sql.SQLException;
import java.util.Base64;
import java.util.concurrent.ConcurrentHashMap;

@WebServlet("/api/auth/*")
public final class AuthServlet extends ApiServlet {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final ConcurrentHashMap<String, LoginWindow> LOGIN_WINDOWS = new ConcurrentHashMap<>();
    private static final int MAX_LOGIN_ATTEMPTS = 8;
    private static final long LOGIN_WINDOW_MILLIS = 15 * 60 * 1000L;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            if (!"/me".equals(request.getPathInfo())) throw new ApiException(404, "NOT_FOUND", "Endpoint not found.");
            AuthenticatedUser user = requireUser(request);
            String csrf = (String) request.getSession(false).getAttribute(CSRF_SESSION_KEY);
            sendJson(response, 200, sessionResponse(user, csrf));
        } catch (Exception exception) {
            sendFailure(request, response, exception);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            String path = request.getPathInfo();
            if ("/register".equals(path)) {
                requireJson(request);
                RegistrationRequest body = ApiJson.read(request.getInputStream(), RegistrationRequest.class);
                if (body == null) throw new ApiException(400, "INVALID_REQUEST", "Registration details are required.");
                AuthenticatedUser user = authService().registerComplainant(body.email(), body.password(), body.displayName());
                sendJson(response, 201, startSession(request, user));
            } else if ("/login".equals(path)) {
                requireJson(request);
                checkLoginLimit(request);
                AuthRequest body = ApiJson.read(request.getInputStream(), AuthRequest.class);
                if (body == null) throw new ApiException(400, "INVALID_REQUEST", "Sign-in details are required.");
                AuthenticatedUser user = authService().authenticate(body.email(), body.password())
                        .orElseGet(() -> { recordLoginFailure(request); throw new ApiException(401, "INVALID_CREDENTIALS", "Email or password is incorrect."); });
                LOGIN_WINDOWS.remove(loginKey(request));
                sendJson(response, 200, startSession(request, user));
            } else if ("/logout".equals(path)) {
                requireUser(request);
                requireCsrf(request);
                HttpSession session = request.getSession(false);
                if (session != null) session.invalidate();
                sendJson(response, 200, ApiJson.error("SIGNED_OUT", "You have signed out."));
            } else {
                throw new ApiException(404, "NOT_FOUND", "Endpoint not found.");
            }
        } catch (Exception exception) {
            sendFailure(request, response, exception);
        }
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            if (!"/password".equals(request.getPathInfo())) throw new ApiException(404, "NOT_FOUND", "Endpoint not found.");
            requireJson(request);
            AuthenticatedUser user = requireUser(request);
            requireCsrf(request);
            PasswordChangeRequest body = ApiJson.read(request.getInputStream(), PasswordChangeRequest.class);
            if (body == null) throw new ApiException(400, "INVALID_REQUEST", "Password details are required.");
            AuthenticatedUser updated = authService().changePassword(user, body.currentPassword(), body.newPassword());
            request.getSession(false).setAttribute(USER_SESSION_KEY, updated);
            String csrf = (String) request.getSession(false).getAttribute(CSRF_SESSION_KEY);
            sendJson(response, 200, sessionResponse(updated, csrf));
        } catch (Exception exception) { sendFailure(request, response, exception); }
    }

    private AuthService authService() {
        return (AuthService) getServletContext().getAttribute(ApplicationContextListener.AUTH_SERVICE);
    }

    private SessionResponse startSession(HttpServletRequest request, AuthenticatedUser user) {
        HttpSession previous = request.getSession(false);
        if (previous != null) previous.invalidate();
        HttpSession session = request.getSession(true);
        request.changeSessionId();
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String csrf = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        session.setAttribute(USER_SESSION_KEY, user);
        session.setAttribute(CSRF_SESSION_KEY, csrf);
        return sessionResponse(user, csrf);
    }

    private SessionResponse sessionResponse(AuthenticatedUser user, String csrf) {
        return new SessionResponse(user.id(), user.email(), user.displayName(), user.role(),
                user.teamCode(), user.mustChangePassword(), csrf);
    }

    private void checkLoginLimit(HttpServletRequest request) {
        String key = loginKey(request);
        LoginWindow window = LOGIN_WINDOWS.compute(key, (ignored, current) -> current == null
                || System.currentTimeMillis() - current.startedAt() >= LOGIN_WINDOW_MILLIS
                ? new LoginWindow(System.currentTimeMillis(), 0) : current);
        if (window.attempts() >= MAX_LOGIN_ATTEMPTS) {
            throw new ApiException(429, "TOO_MANY_ATTEMPTS", "Too many sign-in attempts. Try again later.");
        }
    }

    private void recordLoginFailure(HttpServletRequest request) {
        LOGIN_WINDOWS.computeIfPresent(loginKey(request), (ignored, current) ->
                new LoginWindow(current.startedAt(), current.attempts() + 1));
    }

    private String loginKey(HttpServletRequest request) {
        return request.getRemoteAddr() == null ? "unknown" : request.getRemoteAddr();
    }

    private record LoginWindow(long startedAt, int attempts) { }
}
