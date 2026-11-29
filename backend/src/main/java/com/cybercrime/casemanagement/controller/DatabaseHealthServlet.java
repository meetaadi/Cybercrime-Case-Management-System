package com.cybercrime.casemanagement.controller;

import com.cybercrime.casemanagement.util.DatabaseConnectionFactory;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.SQLException;
import java.util.Map;

@WebServlet("/api/health/database")
public final class DatabaseHealthServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try (var connection = connectionFactory().openConnection();
             var statement = connection.prepareStatement("SELECT 1");
             var result = statement.executeQuery()) {
            if (!result.next() || result.getInt(1) != 1) throw new SQLException("Database health query returned no result");
            response.setStatus(HttpServletResponse.SC_OK);
            response.setContentType("application/json");
            response.setCharacterEncoding("UTF-8");
            response.setHeader("Cache-Control", "no-store");
            response.getOutputStream().write(ApiJson.bytes(Map.of("database", "connected")));
        } catch (Exception exception) {
            getServletContext().log("Database connectivity check failed", exception);
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            response.setContentType("application/json");
            response.setCharacterEncoding("UTF-8");
            response.setHeader("Cache-Control", "no-store");
            response.getOutputStream().write(ApiJson.bytes(Map.of("database", "unavailable")));
        }
    }

    private DatabaseConnectionFactory connectionFactory() {
        return (DatabaseConnectionFactory) getServletContext().getAttribute(ApplicationContextListener.DATABASE_CONNECTIONS);
    }
}
