package com.cybercrime.casemanagement.service;

import com.cybercrime.casemanagement.dao.CaseRepository;
import com.cybercrime.casemanagement.dao.UserRepository;
import com.cybercrime.casemanagement.model.AdminCaseResponse;
import com.cybercrime.casemanagement.model.AssignmentRequest;
import com.cybercrime.casemanagement.model.AuthenticatedUser;
import com.cybercrime.casemanagement.model.CaseStatus;
import com.cybercrime.casemanagement.model.StaffAccountResponse;
import com.cybercrime.casemanagement.model.StaffProvisionRequest;
import com.cybercrime.casemanagement.model.UserRole;

import java.sql.SQLException;
import java.util.List;

public final class AdminService {
    private static final String CASE_REFERENCE = "CC-[A-F0-9]{12}";
    private final CaseRepository cases;
    private final UserRepository users;
    private final AuthService auth;

    public AdminService(CaseRepository cases, UserRepository users, AuthService auth) {
        this.cases = cases; this.users = users; this.auth = auth;
    }

    public List<StaffAccountResponse> staff(AuthenticatedUser actor) throws SQLException {
        requireAdmin(actor); return auth.listStaff(actor);
    }

    public AuthenticatedUser createStaff(StaffProvisionRequest request, AuthenticatedUser actor) throws SQLException {
        requireAdmin(actor); return auth.provisionStaff(request, actor);
    }

    public List<AdminCaseResponse> cases(AuthenticatedUser actor) throws SQLException {
        requireAdmin(actor); return cases.listAdminCases();
    }

    public void replaceAssignments(String reference, AssignmentRequest request, AuthenticatedUser actor) throws SQLException {
        requireAdmin(actor); requireCase(reference);
        if (request == null) throw new ApiException(400, "INVALID_REQUEST", "Assignment details are required.");
        validateStaff(request.investigatorId(), UserRole.INVESTIGATOR);
        validateStaff(request.forensicAnalystId(), UserRole.FORENSIC_ANALYST);
        String reason=request.reason()==null?"":request.reason().strip();
        if(reason.length()>500) throw new ApiException(400,"INVALID_REASON","Assignment reason cannot exceed 500 characters.");
        cases.replaceAssignments(reference,request.investigatorId(),request.forensicAnalystId(),actor.id(),reason);
    }

    public void changeStatus(String reference, CaseStatus status, AuthenticatedUser actor) throws SQLException {
        requireAdmin(actor); requireCase(reference);
        if(status==null)throw new ApiException(400,"INVALID_STATUS","Choose a case status.");
        cases.updateStatus(reference,status,actor.id());
    }

    private void validateStaff(Long id,UserRole role)throws SQLException{
        if(id!=null&&!users.isActiveStaff(id,role))throw new ApiException(400,"INVALID_ASSIGNEE","The selected account is not an active staff member for this assignment type.");
    }
    private void requireCase(String reference)throws SQLException{
        if(reference==null||!reference.matches(CASE_REFERENCE)||cases.findByPublicReference(reference).isEmpty())
            throw new ApiException(404,"CASE_NOT_FOUND","Case not found.");
    }
    private void requireAdmin(AuthenticatedUser actor){if(actor.role()!=UserRole.ADMINISTRATOR)throw new ApiException(403,"FORBIDDEN","Administrator access is required.");}
}
