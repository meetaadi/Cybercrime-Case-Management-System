package com.cybercrime.casemanagement.service;

import com.cybercrime.casemanagement.dao.CaseRepository;
import com.cybercrime.casemanagement.model.AuthenticatedUser;
import com.cybercrime.casemanagement.model.CaseCreateRequest;
import com.cybercrime.casemanagement.model.CaseRecord;
import com.cybercrime.casemanagement.model.UserRole;

import java.sql.SQLException;
import java.util.Locale;
import java.util.Set;

public final class CaseService {
    private static final Set<String> CATEGORIES = Set.of(
            "ONLINE_FRAUD", "IDENTITY_TAKEOVER", "PHISHING", "CYBERSTALKING", "HARASSMENT",
            "SEXTORTION", "IMPERSONATION", "UNAUTHORIZED_ACCESS", "PRIVACY_BREACH", "OTHER");
    private final CaseRepository cases;

    public CaseService(CaseRepository cases) {
        this.cases = cases;
    }

    public CaseRecord submit(CaseCreateRequest request, AuthenticatedUser actor) throws SQLException {
        if (actor.role() != UserRole.COMPLAINANT) {
            throw new ApiException(403, "FORBIDDEN", "Only complainants may submit a new case.");
        }
        String category = request == null || request.categoryCode() == null ? ""
                : request.categoryCode().strip().toUpperCase(Locale.ROOT);
        String title = request == null || request.title() == null ? "" : request.title().strip();
        String description = request == null || request.description() == null ? "" : request.description().strip();
        String jurisdiction = request == null || request.jurisdictionCode() == null ? null
                : request.jurisdictionCode().strip().toUpperCase(Locale.ROOT);
        if (!CATEGORIES.contains(category)) throw new ApiException(400, "INVALID_CATEGORY", "Choose a supported case category.");
        if (title.isBlank() || title.length() > 200) throw new ApiException(400, "INVALID_TITLE", "Title must be between 1 and 200 characters.");
        if (description.isBlank() || description.length() > 20_000) throw new ApiException(400, "INVALID_DESCRIPTION", "Description must be between 1 and 20,000 characters.");
        if (jurisdiction != null && (jurisdiction.isBlank() || jurisdiction.length() > 32)) {
            throw new ApiException(400, "INVALID_JURISDICTION", "Jurisdiction code cannot exceed 32 characters.");
        }
        return cases.create(category, title, description, jurisdiction, actor.id());
    }

    public java.util.List<CaseRecord> listVisibleTo(AuthenticatedUser user) throws SQLException {
        return cases.findVisibleTo(user);
    }

    public CaseRecord findVisibleByReference(AuthenticatedUser user, String reference) throws SQLException {
        if (reference == null || !reference.matches("CC-[A-F0-9]{12}")) {
            throw new ApiException(404, "CASE_NOT_FOUND", "Case not found.");
        }
        return cases.findVisibleTo(user).stream()
                .filter(record -> record.publicReference().equals(reference))
                .findFirst()
                .orElseThrow(() -> new ApiException(404, "CASE_NOT_FOUND", "Case not found."));
    }
}
