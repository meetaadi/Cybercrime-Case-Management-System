package com.cybercrime.casemanagement.controller;

import com.cybercrime.casemanagement.dao.CaseRepository;
import com.cybercrime.casemanagement.dao.UserRepository;
import com.cybercrime.casemanagement.dao.CaseWorkflowRepository;
import com.cybercrime.casemanagement.service.AuthService;
import com.cybercrime.casemanagement.service.CaseService;
import com.cybercrime.casemanagement.service.AdminService;
import com.cybercrime.casemanagement.service.CaseWorkflowService;
import com.cybercrime.casemanagement.util.DatabaseConnectionFactory;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.SessionCookieConfig;
import jakarta.servlet.SessionTrackingMode;
import jakarta.servlet.annotation.WebListener;

import java.util.EnumSet;

@WebListener
public final class ApplicationContextListener implements ServletContextListener {
    public static final String AUTH_SERVICE = AuthService.class.getName();
    public static final String CASE_SERVICE = CaseService.class.getName();
    public static final String ADMIN_SERVICE = AdminService.class.getName();
    public static final String CASE_WORKFLOW_SERVICE = CaseWorkflowService.class.getName();
    public static final String DATABASE_CONNECTIONS = DatabaseConnectionFactory.class.getName();

    @Override
    public void contextInitialized(ServletContextEvent event) {
        var context = event.getServletContext();
        DatabaseConnectionFactory connections = DatabaseConnectionFactory.fromConfiguration();
        context.setAttribute(DATABASE_CONNECTIONS, connections);
        UserRepository users = new UserRepository(connections);
        CaseRepository cases = new CaseRepository(connections);
        AuthService auth = new AuthService(users);
        context.setAttribute(AUTH_SERVICE, auth);
        CaseService caseService = new CaseService(cases);
        context.setAttribute(CASE_SERVICE, caseService);
        context.setAttribute(ADMIN_SERVICE, new AdminService(cases, users, auth));
        context.setAttribute(CASE_WORKFLOW_SERVICE, new CaseWorkflowService(caseService, new CaseWorkflowRepository(connections)));
        context.setSessionTimeout(30);
        SessionCookieConfig cookie = context.getSessionCookieConfig();
        cookie.setHttpOnly(true);
        cookie.setSecure(Boolean.parseBoolean(System.getenv().getOrDefault("COOKIE_SECURE", "false")));
        context.setSessionTrackingModes(EnumSet.of(SessionTrackingMode.COOKIE));
    }
}
