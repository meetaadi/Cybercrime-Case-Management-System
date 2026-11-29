package com.cybercrime.casemanagement.dao;

import com.cybercrime.casemanagement.model.AuthenticatedUser;
import com.cybercrime.casemanagement.model.CaseNoteResponse;
import com.cybercrime.casemanagement.model.EvidenceCreateRequest;
import com.cybercrime.casemanagement.model.EvidenceResponse;
import com.cybercrime.casemanagement.model.ForensicAnalysisRequest;
import com.cybercrime.casemanagement.model.ForensicAnalysisResponse;
import com.cybercrime.casemanagement.model.UserRole;
import com.cybercrime.casemanagement.util.DatabaseConnectionFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

public final class CaseWorkflowRepository {
    private final DatabaseConnectionFactory connections;

    public CaseWorkflowRepository(DatabaseConnectionFactory connections){this.connections=connections;}

    public List<CaseNoteResponse> listNotes(String reference,AuthenticatedUser actor)throws SQLException{
        try(Connection connection=connections.openConnection()){
            long caseId=assignedCaseId(connection,reference,actor);
            String sql="SELECT n.note_id,n.note_type,n.body,n.author_id,u.display_name,n.created_at FROM case_note n JOIN app_user u ON u.user_id=n.author_id WHERE n.case_id=? ORDER BY n.created_at ASC,n.note_id ASC";
            try(PreparedStatement statement=connection.prepareStatement(sql)){statement.setLong(1,caseId);try(ResultSet rows=statement.executeQuery()){List<CaseNoteResponse> result=new ArrayList<>();while(rows.next())result.add(new CaseNoteResponse(rows.getLong(1),reference,rows.getString(2),rows.getString(3),rows.getLong(4),rows.getString(5),rows.getTimestamp(6).toInstant().toString()));return List.copyOf(result);}}
        }
    }

    public CaseNoteResponse createNote(String reference,String noteType,String body,AuthenticatedUser actor)throws SQLException{
        try(Connection connection=connections.openConnection()){
            connection.setAutoCommit(false);
            try{
                long caseId=assignedCaseId(connection,reference,actor);
                String sql="INSERT INTO case_note(case_id,note_type,body,author_id) VALUES (?,?,?,?)";
                long id;
                try(PreparedStatement statement=connection.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS)){statement.setLong(1,caseId);statement.setString(2,noteType);statement.setString(3,body);statement.setLong(4,actor.id());statement.executeUpdate();try(ResultSet keys=statement.getGeneratedKeys()){if(!keys.next())throw new SQLException("Note id was not returned");id=keys.getLong(1);}}
                audit(connection,actor.id(),caseId,"CASE_NOTE_CREATED","noteId",id);
                CaseNoteResponse result=readNote(connection,id,reference);
                connection.commit();return result;
            }catch(SQLException exception){connection.rollback();throw exception;}finally{connection.setAutoCommit(true);}
        }
    }

    public List<EvidenceResponse> listEvidence(String reference,AuthenticatedUser actor)throws SQLException{
        try(Connection connection=connections.openConnection()){
            long caseId=assignedCaseId(connection,reference,actor);
            String sql=evidenceSelect()+" WHERE e.case_id=? ORDER BY e.created_at ASC,e.evidence_id ASC";
            try(PreparedStatement statement=connection.prepareStatement(sql)){statement.setLong(1,caseId);try(ResultSet rows=statement.executeQuery()){List<EvidenceResponse> result=new ArrayList<>();while(rows.next())result.add(readEvidence(rows,reference));return List.copyOf(result);}}
        }
    }

    public EvidenceResponse createEvidence(String reference,EvidenceCreateRequest input,Instant collectedAt,
                                           byte[] hash,AuthenticatedUser actor)throws SQLException{
        try(Connection connection=connections.openConnection()){
            connection.setAutoCommit(false);
            try{
                long caseId=assignedCaseId(connection,reference,actor);
                byte[] publicId=HexFormat.of().parseHex(UUID.randomUUID().toString().replace("-",""));
                String sql="INSERT INTO evidence_item(public_id,case_id,evidence_type,description,source_reference,acquisition_method,authority_basis,collected_by,collected_at,collected_timezone,hash_algorithm,hash_value) VALUES (?,?,?,?,?,?,?,?,?,?,?,?)";
                long id;
                try(PreparedStatement statement=connection.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS)){
                    statement.setBytes(1,publicId);statement.setLong(2,caseId);statement.setString(3,input.evidenceType());statement.setString(4,input.description());statement.setString(5,input.sourceReference());statement.setString(6,blankToNull(input.acquisitionMethod()));statement.setString(7,blankToNull(input.authorityBasis()));statement.setLong(8,actor.id());statement.setTimestamp(9,Timestamp.from(collectedAt));statement.setString(10,input.collectedTimezone());
                    if(hash==null){statement.setNull(11,java.sql.Types.VARCHAR);statement.setNull(12,java.sql.Types.VARBINARY);}else{statement.setString(11,"SHA-256");statement.setBytes(12,hash);}
                    statement.executeUpdate();try(ResultSet keys=statement.getGeneratedKeys()){if(!keys.next())throw new SQLException("Evidence id was not returned");id=keys.getLong(1);}
                }
                audit(connection,actor.id(),caseId,"EVIDENCE_METADATA_REGISTERED","evidenceId",id);
                EvidenceResponse result=readEvidenceByInternalId(connection,id,reference);
                connection.commit();return result;
            }catch(SQLException exception){connection.rollback();throw exception;}finally{connection.setAutoCommit(true);}
        }
    }

    public List<ForensicAnalysisResponse> listAnalyses(String reference,AuthenticatedUser actor)throws SQLException{
        try(Connection connection=connections.openConnection()){
            long caseId=assignedCaseId(connection,reference,actor);
            String sql=analysisSelect()+" WHERE a.case_id=? ORDER BY a.created_at ASC,a.analysis_id ASC";
            try(PreparedStatement statement=connection.prepareStatement(sql)){statement.setLong(1,caseId);try(ResultSet rows=statement.executeQuery()){List<ForensicAnalysisResponse> result=new ArrayList<>();while(rows.next())result.add(readAnalysis(rows,reference));return List.copyOf(result);}}
        }
    }

    public ForensicAnalysisResponse createAnalysis(String reference,ForensicAnalysisRequest input,AuthenticatedUser actor)throws SQLException{
        try(Connection connection=connections.openConnection()){
            connection.setAutoCommit(false);
            try{
                long caseId=assignedCaseId(connection,reference,actor);
                byte[] publicId=HexFormat.of().parseHex(UUID.randomUUID().toString().replace("-",""));
                String sql="INSERT INTO forensic_analysis(public_id,case_id,analyst_id,observation,interpretation,conclusion,tool_name,tool_version,workflow_status,submitted_at) VALUES (?,?,?,?,?,?,?,?,?,?)";
                long id;
                try(PreparedStatement statement=connection.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS)){
                    statement.setBytes(1,publicId);statement.setLong(2,caseId);statement.setLong(3,actor.id());statement.setString(4,input.observation());statement.setString(5,input.interpretation());statement.setString(6,input.conclusion());statement.setString(7,input.toolName());statement.setString(8,input.toolVersion());statement.setString(9,input.workflowStatus());if("PENDING_REVIEW".equals(input.workflowStatus()))statement.setTimestamp(10,Timestamp.from(Instant.now()));else statement.setNull(10,java.sql.Types.TIMESTAMP);
                    statement.executeUpdate();try(ResultSet keys=statement.getGeneratedKeys()){if(!keys.next())throw new SQLException("Analysis id was not returned");id=keys.getLong(1);}
                }
                audit(connection,actor.id(),caseId,"FORENSIC_ANALYSIS_CREATED","analysisId",id);
                ForensicAnalysisResponse result=readAnalysisByInternalId(connection,id,reference);
                connection.commit();return result;
            }catch(SQLException exception){connection.rollback();throw exception;}finally{connection.setAutoCommit(true);}
        }
    }

    private long assignedCaseId(Connection connection,String reference,AuthenticatedUser actor)throws SQLException{
        String sql="SELECT c.case_id FROM cyber_case c WHERE c.public_reference=? AND EXISTS (SELECT 1 FROM case_assignment a WHERE a.case_id=c.case_id AND a.assignee_id=? AND a.assignment_role=? AND a.ended_at IS NULL)";
        try(PreparedStatement statement=connection.prepareStatement(sql)){statement.setString(1,reference);statement.setLong(2,actor.id());statement.setString(3,actor.role().name());try(ResultSet row=statement.executeQuery()){if(!row.next())throw new SQLException("CASE_NOT_ASSIGNED");return row.getLong(1);}}
    }

    private String evidenceSelect(){return "SELECT e.evidence_id,e.public_id,e.evidence_type,e.description,e.source_reference,e.acquisition_method,e.authority_basis,e.collected_by,u.display_name,e.collected_at,e.collected_timezone,e.original_filename,e.media_type,e.byte_length,e.hash_algorithm,e.hash_value,e.item_status,e.created_at FROM evidence_item e JOIN app_user u ON u.user_id=e.collected_by";}
    private EvidenceResponse readEvidenceByInternalId(Connection connection,long id,String reference)throws SQLException{
        try(PreparedStatement statement=connection.prepareStatement(evidenceSelect()+" WHERE e.evidence_id=?")){statement.setLong(1,id);try(ResultSet row=statement.executeQuery()){if(!row.next())throw new SQLException("Created evidence record could not be read");return readEvidence(row,reference);}}
    }
    private EvidenceResponse readEvidence(ResultSet row,String reference)throws SQLException{
        long bytes=row.getLong("byte_length");Long byteLength=row.wasNull()?null:bytes;byte[] publicId=row.getBytes("public_id");byte[] digest=row.getBytes("hash_value");
        return new EvidenceResponse("EV-"+HexFormat.of().formatHex(publicId).toUpperCase(),reference,row.getString("evidence_type"),row.getString("description"),row.getString("source_reference"),row.getString("acquisition_method"),row.getString("authority_basis"),row.getLong("collected_by"),row.getString("display_name"),row.getTimestamp("collected_at").toInstant().toString(),row.getString("collected_timezone"),row.getString("original_filename"),row.getString("media_type"),byteLength,row.getString("hash_algorithm"),digest==null?null:HexFormat.of().formatHex(digest),row.getString("item_status"),row.getTimestamp("created_at").toInstant().toString());
    }
    private String analysisSelect(){return "SELECT a.analysis_id,a.public_id,a.analyst_id,u.display_name,a.observation,a.interpretation,a.conclusion,a.tool_name,a.tool_version,a.workflow_status,a.created_at,a.submitted_at,r.display_name reviewer_name,a.review_note FROM forensic_analysis a JOIN app_user u ON u.user_id=a.analyst_id LEFT JOIN app_user r ON r.user_id=a.reviewed_by";}
    private ForensicAnalysisResponse readAnalysisByInternalId(Connection connection,long id,String reference)throws SQLException{
        try(PreparedStatement statement=connection.prepareStatement(analysisSelect()+" WHERE a.analysis_id=?")){statement.setLong(1,id);try(ResultSet row=statement.executeQuery()){if(!row.next())throw new SQLException("Created analysis could not be read");return readAnalysis(row,reference);}}
    }
    private ForensicAnalysisResponse readAnalysis(ResultSet row,String reference)throws SQLException{
        Timestamp submitted=row.getTimestamp("submitted_at");return new ForensicAnalysisResponse("AN-"+HexFormat.of().formatHex(row.getBytes("public_id")).toUpperCase(),reference,row.getLong("analyst_id"),row.getString("display_name"),row.getString("observation"),row.getString("interpretation"),row.getString("conclusion"),row.getString("tool_name"),row.getString("tool_version"),row.getString("workflow_status"),row.getTimestamp("created_at").toInstant().toString(),submitted==null?null:submitted.toInstant().toString(),row.getString("reviewer_name"),row.getString("review_note"));
    }
    private CaseNoteResponse readNote(Connection connection,long id,String reference)throws SQLException{
        try(PreparedStatement statement=connection.prepareStatement("SELECT n.note_id,n.note_type,n.body,n.author_id,u.display_name,n.created_at FROM case_note n JOIN app_user u ON u.user_id=n.author_id WHERE n.note_id=?")){statement.setLong(1,id);try(ResultSet row=statement.executeQuery()){if(!row.next())throw new SQLException("Created note could not be read");return new CaseNoteResponse(row.getLong(1),reference,row.getString(2),row.getString(3),row.getLong(4),row.getString(5),row.getTimestamp(6).toInstant().toString());}}
    }
    private void audit(Connection connection,long actor,long caseId,String type,String key,long value)throws SQLException{
        try(PreparedStatement statement=connection.prepareStatement("INSERT INTO audit_event(actor_id,case_id,event_type,details) VALUES (?,?,?,JSON_OBJECT(?,?))")){statement.setLong(1,actor);statement.setLong(2,caseId);statement.setString(3,type);statement.setString(4,key);statement.setLong(5,value);statement.executeUpdate();}
    }
    private String blankToNull(String value){return value==null||value.isBlank()?null:value.strip();}
}
