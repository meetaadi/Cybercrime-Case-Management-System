package com.cybercrime.casemanagement.controller;

import com.cybercrime.casemanagement.model.AuthenticatedUser;
import com.cybercrime.casemanagement.model.CaseCreateRequest;
import com.cybercrime.casemanagement.model.CaseResponse;
import com.cybercrime.casemanagement.model.CaseNoteRequest;
import com.cybercrime.casemanagement.model.EvidenceCreateRequest;
import com.cybercrime.casemanagement.model.ForensicAnalysisRequest;
import com.cybercrime.casemanagement.service.ApiException;
import com.cybercrime.casemanagement.service.CaseService;
import com.cybercrime.casemanagement.service.CaseWorkflowService;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;

@WebServlet("/api/cases/*")
public final class CaseServlet extends ApiServlet {
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            AuthenticatedUser user = requireUser(request);
            requirePasswordRotationComplete(user);
            String path = request.getPathInfo();
            if (path == null || "/".equals(path)) {
                List<CaseResponse> visible = caseService().listVisibleTo(user).stream().map(CaseResponse::from).toList();
                sendJson(response, 200, visible);
            } else {
                String[] segments=segments(path);
                if (segments.length == 1) {
                    sendJson(response, 200, CaseResponse.from(caseService().findVisibleByReference(user, segments[0])));
                } else if (segments.length == 2) {
                    switch (segments[1]) {
                        case "notes" -> sendJson(response, 200, workflow().notes(segments[0], user));
                        case "evidence" -> sendJson(response, 200, workflow().evidence(segments[0], user));
                        case "analysis" -> sendJson(response, 200, workflow().analyses(segments[0], user));
                        default -> throw new ApiException(404, "NOT_FOUND", "Endpoint not found.");
                    }
                } else {
                    throw new ApiException(404, "NOT_FOUND", "Endpoint not found.");
                }
            }
        } catch (Exception exception) {
            sendFailure(request, response, exception);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            AuthenticatedUser user = requireUser(request);
            requirePasswordRotationComplete(user);
            requireCsrf(request);
            requireJson(request);
            String path = request.getPathInfo();
            if (path == null || "/".equals(path)) {
                CaseCreateRequest body = ApiJson.read(request.getInputStream(), CaseCreateRequest.class);
                CaseResponse created = CaseResponse.from(caseService().submit(body, user));
                response.setHeader("Location", request.getContextPath() + "/api/cases/" + created.publicReference());
                sendJson(response, 201, created);
            } else {
                String[] segments=segments(path);
                if(segments.length!=2)throw new ApiException(404,"NOT_FOUND","Endpoint not found.");
                switch(segments[1]){
                    case "notes" -> {CaseNoteRequest body=ApiJson.read(request.getInputStream(),CaseNoteRequest.class);sendJson(response,201,workflow().addNote(segments[0],body==null?null:body.noteType(),body==null?null:body.body(),user));}
                    case "evidence" -> sendJson(response,201,workflow().addEvidence(segments[0],ApiJson.read(request.getInputStream(),EvidenceCreateRequest.class),user));
                    case "analysis" -> sendJson(response,201,workflow().addAnalysis(segments[0],ApiJson.read(request.getInputStream(),ForensicAnalysisRequest.class),user));
                    default -> throw new ApiException(404,"NOT_FOUND","Endpoint not found.");
                }
            }
        } catch (Exception exception) {
            sendFailure(request, response, exception);
        }
    }

    private CaseService caseService() {
        return (CaseService) getServletContext().getAttribute(ApplicationContextListener.CASE_SERVICE);
    }

    private CaseWorkflowService workflow(){return (CaseWorkflowService)getServletContext().getAttribute(ApplicationContextListener.CASE_WORKFLOW_SERVICE);}
    private String[] segments(String path){return path.startsWith("/")?path.substring(1).split("/"):path.split("/");}
}
