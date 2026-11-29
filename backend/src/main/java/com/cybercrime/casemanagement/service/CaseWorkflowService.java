package com.cybercrime.casemanagement.service;

import com.cybercrime.casemanagement.dao.CaseWorkflowRepository;
import com.cybercrime.casemanagement.model.AuthenticatedUser;
import com.cybercrime.casemanagement.model.CaseNoteResponse;
import com.cybercrime.casemanagement.model.EvidenceCreateRequest;
import com.cybercrime.casemanagement.model.EvidenceResponse;
import com.cybercrime.casemanagement.model.ForensicAnalysisRequest;
import com.cybercrime.casemanagement.model.ForensicAnalysisResponse;
import com.cybercrime.casemanagement.model.UserRole;

import java.security.MessageDigest;
import java.sql.SQLException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class CaseWorkflowService {
    private static final Set<String> NOTE_TYPES=Set.of("OBSERVATION","INTERPRETATION","CONCLUSION","ACTION","GENERAL");
    private static final Set<String> EVIDENCE_TYPES=Set.of("IMAGE","VIDEO","CHAT","EMAIL","DOCUMENT","URL","LOG","DEVICE_EXPORT","OTHER");
    private static final String CASE_REFERENCE="CC-[A-F0-9]{12}";
    private final CaseService cases;
    private final CaseWorkflowRepository records;

    public CaseWorkflowService(CaseService cases,CaseWorkflowRepository records){this.cases=cases;this.records=records;}

    public List<CaseNoteResponse> notes(String reference,AuthenticatedUser actor)throws SQLException{
        requireAssigned(reference,actor,false);return records.listNotes(reference,actor);
    }
    public CaseNoteResponse addNote(String reference,String rawType,String rawBody,AuthenticatedUser actor)throws SQLException{
        requireAssigned(reference,actor,false);String type=upper(rawType);String body=rawBody==null?"":rawBody.strip();
        if(!NOTE_TYPES.contains(type))throw new ApiException(400,"INVALID_NOTE_TYPE","Choose a supported note type.");
        if(body.isBlank()||body.length()>20000)throw new ApiException(400,"INVALID_NOTE","A note must contain 1 to 20,000 characters.");
        return records.createNote(reference,type,body,actor);
    }

    public List<EvidenceResponse> evidence(String reference,AuthenticatedUser actor)throws SQLException{
        requireAssigned(reference,actor,false);return records.listEvidence(reference,actor);
    }
    public EvidenceResponse addEvidence(String reference,EvidenceCreateRequest request,AuthenticatedUser actor)throws SQLException{
        requireAssigned(reference,actor,false);
        if(request==null)throw new ApiException(400,"INVALID_REQUEST","Evidence metadata is required.");
        String type=upper(request.evidenceType());String description=clean(request.description());String source=clean(request.sourceReference());
        if(!EVIDENCE_TYPES.contains(type))throw new ApiException(400,"INVALID_EVIDENCE_TYPE","Choose a supported evidence type.");
        requiredLength(description,1000,"INVALID_DESCRIPTION","Description must contain 1 to 1,000 characters.");
        requiredLength(source,1000,"INVALID_SOURCE","Source reference must contain 1 to 1,000 characters.");
        optionalLength(request.acquisitionMethod(),160,"INVALID_METHOD");optionalLength(request.authorityBasis(),500,"INVALID_AUTHORITY");
        String zone=clean(request.collectedTimezone());if(zone.isBlank()||zone.length()>64)throw new ApiException(400,"INVALID_TIMEZONE","Provide a valid collection time zone.");
        try{ZoneId.of(zone);}catch(Exception exception){throw new ApiException(400,"INVALID_TIMEZONE","Provide a valid IANA time zone.");}
        Instant collected;
        try{collected=Instant.parse(request.collectedAt());}catch(Exception exception){throw new ApiException(400,"INVALID_COLLECTION_TIME","Provide the collection time in ISO-8601 format.");}
        byte[] hash=null;String hashValue=clean(request.hashValue());String algorithm=upper(request.hashAlgorithm());
        if(!hashValue.isBlank()||!algorithm.isBlank()){
            if(!"SHA-256".equals(algorithm)||!hashValue.matches("(?i)[0-9a-f]{64}"))throw new ApiException(400,"INVALID_HASH","Optional integrity metadata must be a 64-character SHA-256 digest.");
            hash=HexFormat.of().parseHex(hashValue);
        }
        EvidenceCreateRequest normalized=new EvidenceCreateRequest(type,description,source,clean(request.acquisitionMethod()),clean(request.authorityBasis()),request.collectedAt(),zone,hash==null?null:"SHA-256",hashValue);
        return records.createEvidence(reference,normalized,collected,hash,actor);
    }

    public List<ForensicAnalysisResponse> analyses(String reference,AuthenticatedUser actor)throws SQLException{
        requireAssigned(reference,actor,true);return records.listAnalyses(reference,actor);
    }
    public ForensicAnalysisResponse addAnalysis(String reference,ForensicAnalysisRequest request,AuthenticatedUser actor)throws SQLException{
        requireAssigned(reference,actor,true);
        if(request==null)throw new ApiException(400,"INVALID_REQUEST","Analysis draft details are required.");
        String observation=clean(request.observation()),interpretation=clean(request.interpretation()),conclusion=clean(request.conclusion());
        if(observation.isBlank()||interpretation.isBlank()||conclusion.isBlank())throw new ApiException(400,"INCOMPLETE_ANALYSIS","Record observations, interpretation, and conclusion/limitations separately.");
        if(observation.length()>20000||interpretation.length()>20000||conclusion.length()>20000)throw new ApiException(400,"ANALYSIS_TOO_LONG","Each analysis field is limited to 20,000 characters.");
        String tool=clean(request.toolName()),version=clean(request.toolVersion());requiredLength(tool,160,"INVALID_TOOL","Enter a tool or method name.");requiredLength(version,80,"INVALID_TOOL_VERSION","Enter a tool/method version, or 'Not applicable'.");
        String status=upper(request.workflowStatus());if(!Set.of("DRAFT","PENDING_REVIEW").contains(status))throw new ApiException(400,"INVALID_ANALYSIS_STATUS","A new analysis can be saved as draft or submitted for review.");
        return records.createAnalysis(reference,new ForensicAnalysisRequest(observation,interpretation,conclusion,tool,version,status),actor);
    }

    private void requireAssigned(String reference,AuthenticatedUser actor,boolean forensicOnly)throws SQLException{
        boolean allowed=forensicOnly?actor.role()==UserRole.FORENSIC_ANALYST:actor.role()==UserRole.INVESTIGATOR||actor.role()==UserRole.FORENSIC_ANALYST;
        if(!allowed)throw new ApiException(403,"FORBIDDEN",forensicOnly?"Only forensic analysts can manage analysis records.":"This workflow is available to assigned investigators and forensic analysts.");
        if(reference==null||!reference.matches(CASE_REFERENCE))throw new ApiException(404,"CASE_NOT_FOUND","Case not found.");
        cases.findVisibleByReference(actor,reference);
    }
    private String upper(String value){return value==null?"":value.strip().toUpperCase(Locale.ROOT);}
    private String clean(String value){return value==null?"":value.strip();}
    private void requiredLength(String value,int max,String code,String message){if(value==null||value.isBlank()||value.strip().length()>max)throw new ApiException(400,code,message);}
    private void optionalLength(String value,int max,String code){if(value!=null&&value.strip().length()>max)throw new ApiException(400,code,"Field exceeds the allowed length.");}
}
