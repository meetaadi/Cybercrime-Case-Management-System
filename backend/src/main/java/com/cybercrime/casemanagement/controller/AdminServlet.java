package com.cybercrime.casemanagement.controller;

import com.cybercrime.casemanagement.model.AssignmentRequest;
import com.cybercrime.casemanagement.model.AuthenticatedUser;
import com.cybercrime.casemanagement.model.CaseStatusChangeRequest;
import com.cybercrime.casemanagement.model.StaffProvisionRequest;
import com.cybercrime.casemanagement.service.AdminService;
import com.cybercrime.casemanagement.service.ApiException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

@WebServlet("/api/admin/*")
public final class AdminServlet extends ApiServlet {
    @Override public void service(jakarta.servlet.ServletRequest request,jakarta.servlet.ServletResponse response)
            throws jakarta.servlet.ServletException, IOException {
        if (request instanceof HttpServletRequest httpRequest && response instanceof HttpServletResponse httpResponse
                && "PATCH".equalsIgnoreCase(httpRequest.getMethod())) {
            doPatch(httpRequest,httpResponse);
        } else super.service(request,response);
    }

    @Override protected void doGet(HttpServletRequest request,HttpServletResponse response)throws IOException{
        try{
            AuthenticatedUser actor=requireUser(request);requirePasswordRotationComplete(actor);
            String path=request.getPathInfo();
            if("/staff".equals(path))sendJson(response,200,service().staff(actor));
            else if("/cases".equals(path))sendJson(response,200,service().cases(actor));
            else throw new ApiException(404,"NOT_FOUND","Endpoint not found.");
        }catch(Exception exception){sendFailure(request,response,exception);}
    }

    @Override protected void doPost(HttpServletRequest request,HttpServletResponse response)throws IOException{
        try{
            AuthenticatedUser actor=requireUser(request);requirePasswordRotationComplete(actor);requireCsrf(request);requireJson(request);
            if(!"/staff".equals(request.getPathInfo()))throw new ApiException(404,"NOT_FOUND","Endpoint not found.");
            StaffProvisionRequest body=ApiJson.read(request.getInputStream(),StaffProvisionRequest.class);
            sendJson(response,201,service().createStaff(body,actor));
        }catch(Exception exception){sendFailure(request,response,exception);}
    }

    @Override protected void doPut(HttpServletRequest request,HttpServletResponse response)throws IOException{
        try{
            AuthenticatedUser actor=requireUser(request);requirePasswordRotationComplete(actor);requireCsrf(request);requireJson(request);
            String reference=referenceFor(request.getPathInfo(),"assignments");
            AssignmentRequest body=ApiJson.read(request.getInputStream(),AssignmentRequest.class);
            service().replaceAssignments(reference,body,actor);sendJson(response,200,java.util.Map.of("updated",true));
        }catch(Exception exception){sendFailure(request,response,exception);}
    }

    protected void doPatch(HttpServletRequest request,HttpServletResponse response)throws IOException{
        try{
            AuthenticatedUser actor=requireUser(request);requirePasswordRotationComplete(actor);requireCsrf(request);requireJson(request);
            String reference=referenceFor(request.getPathInfo(),"status");
            CaseStatusChangeRequest body=ApiJson.read(request.getInputStream(),CaseStatusChangeRequest.class);
            service().changeStatus(reference,body==null?null:body.status(),actor);sendJson(response,200,java.util.Map.of("updated",true));
        }catch(Exception exception){sendFailure(request,response,exception);}
    }

    private String referenceFor(String path,String operation){
        String suffix="/"+operation;
        if(path==null||!path.startsWith("/cases/")||!path.endsWith(suffix))throw new ApiException(404,"NOT_FOUND","Endpoint not found.");
        return path.substring("/cases/".length(),path.length()-suffix.length());
    }
    private AdminService service(){return (AdminService)getServletContext().getAttribute(ApplicationContextListener.ADMIN_SERVICE);}
}
