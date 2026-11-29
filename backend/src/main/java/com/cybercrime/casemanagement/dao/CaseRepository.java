package com.cybercrime.casemanagement.dao;

import com.cybercrime.casemanagement.model.CaseRecord;
import com.cybercrime.casemanagement.model.CaseStatus;
import com.cybercrime.casemanagement.model.AdminCaseResponse;
import com.cybercrime.casemanagement.model.AuthenticatedUser;
import com.cybercrime.casemanagement.model.UserRole;
import com.cybercrime.casemanagement.util.DatabaseConnectionFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.ArrayList;
import java.util.List;

/** JDBC persistence primitives. Do not expose through a web endpoint before Phase 1 authorization exists. */
public final class CaseRepository {
    private final DatabaseConnectionFactory connections;

    public CaseRepository(DatabaseConnectionFactory connections) {
        this.connections = connections;
    }

    public CaseRecord create(String categoryCode, String title, String description,
                             String jurisdictionCode, long createdBy) throws SQLException {
        String reference = "CC-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
        String sql = "INSERT INTO cyber_case (public_reference, category_code, title, description, "
                + "jurisdiction_code, created_by) VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection connection = connections.openConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, reference);
            statement.setString(2, categoryCode);
            statement.setString(3, title);
            statement.setString(4, description);
            statement.setString(5, jurisdictionCode);
            statement.setLong(6, createdBy);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("Database did not return the created case id");
                }
                return findById(connection, keys.getLong(1))
                        .orElseThrow(() -> new SQLException("Created case could not be read back"));
            }
        }
    }

    public Optional<CaseRecord> findByPublicReference(String publicReference) throws SQLException {
        String sql = "SELECT case_id, public_reference, category_code, title, description, jurisdiction_code, "
                + "case_status, created_by, created_at FROM cyber_case WHERE public_reference = ?";
        try (Connection connection = connections.openConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, publicReference);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? Optional.of(map(result)) : Optional.empty();
            }
        }
    }

    public List<CaseRecord> findVisibleTo(AuthenticatedUser user) throws SQLException {
        String sql;
        if (user.role() == UserRole.ADMINISTRATOR) {
            sql = "SELECT c.case_id, c.public_reference, c.category_code, c.title, c.description, "
                    + "c.jurisdiction_code, c.case_status, c.created_by, c.created_at FROM cyber_case c "
                    + "ORDER BY c.created_at DESC";
        } else if (user.role() == UserRole.COMPLAINANT) {
            sql = "SELECT c.case_id, c.public_reference, c.category_code, c.title, c.description, "
                    + "c.jurisdiction_code, c.case_status, c.created_by, c.created_at FROM cyber_case c "
                    + "WHERE c.created_by = ? ORDER BY c.created_at DESC";
        } else {
            sql = "SELECT DISTINCT c.case_id, c.public_reference, c.category_code, c.title, c.description, "
                    + "c.jurisdiction_code, c.case_status, c.created_by, c.created_at FROM cyber_case c "
                    + "JOIN case_assignment a ON a.case_id = c.case_id "
                    + "WHERE a.assignee_id = ? AND a.ended_at IS NULL AND a.assignment_role = ? "
                    + "ORDER BY c.created_at DESC";
        }
        try (Connection connection = connections.openConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            if (user.role() != UserRole.ADMINISTRATOR) {
                statement.setLong(1, user.id());
                if (user.role() != UserRole.COMPLAINANT) statement.setString(2, user.role().name());
            }
            try (ResultSet result = statement.executeQuery()) {
                List<CaseRecord> records = new ArrayList<>();
                while (result.next()) records.add(map(result));
                return List.copyOf(records);
            }
        }
    }

    public List<AdminCaseResponse> listAdminCases() throws SQLException {
        String sql = "SELECT c.case_id, c.public_reference, c.category_code, c.title, c.description, "
                + "c.jurisdiction_code, c.case_status, c.created_by, c.created_at, "
                + "(SELECT a.assignee_id FROM case_assignment a WHERE a.case_id=c.case_id AND a.assignment_role='INVESTIGATOR' AND a.ended_at IS NULL ORDER BY a.assigned_at DESC LIMIT 1) investigator_id, "
                + "(SELECT u.display_name FROM case_assignment a JOIN app_user u ON u.user_id=a.assignee_id WHERE a.case_id=c.case_id AND a.assignment_role='INVESTIGATOR' AND a.ended_at IS NULL ORDER BY a.assigned_at DESC LIMIT 1) investigator_name, "
                + "(SELECT a.assignee_id FROM case_assignment a WHERE a.case_id=c.case_id AND a.assignment_role='FORENSIC_ANALYST' AND a.ended_at IS NULL ORDER BY a.assigned_at DESC LIMIT 1) forensic_analyst_id, "
                + "(SELECT u.display_name FROM case_assignment a JOIN app_user u ON u.user_id=a.assignee_id WHERE a.case_id=c.case_id AND a.assignment_role='FORENSIC_ANALYST' AND a.ended_at IS NULL ORDER BY a.assigned_at DESC LIMIT 1) forensic_analyst_name "
                + "FROM cyber_case c ORDER BY c.created_at DESC";
        try (Connection connection=connections.openConnection(); PreparedStatement statement=connection.prepareStatement(sql);
             ResultSet rows=statement.executeQuery()) {
            List<AdminCaseResponse> result=new ArrayList<>();
            while(rows.next()) result.add(new AdminCaseResponse(rows.getLong("case_id"),rows.getString("public_reference"),
                    rows.getString("category_code"),rows.getString("title"),rows.getString("description"),
                    rows.getString("jurisdiction_code"),CaseStatus.valueOf(rows.getString("case_status")),
                    rows.getLong("created_by"),rows.getTimestamp("created_at").toInstant().toString(),
                    nullableLong(rows,"investigator_id"),rows.getString("investigator_name"),
                    nullableLong(rows,"forensic_analyst_id"),rows.getString("forensic_analyst_name")));
            return List.copyOf(result);
        }
    }

    public void replaceAssignments(String publicReference, Long investigatorId, Long forensicAnalystId,
                                   long assignedBy, String reason) throws SQLException {
        String findSql="SELECT case_id FROM cyber_case WHERE public_reference=? FOR UPDATE";
        String closeSql="UPDATE case_assignment SET ended_at=CURRENT_TIMESTAMP(6) WHERE case_id=? AND assignment_role=? AND ended_at IS NULL";
        String insertSql="INSERT INTO case_assignment (case_id,assignee_id,assignment_role,assigned_by,reason) VALUES (?,?,?,?,?)";
        try(Connection connection=connections.openConnection()) {
            connection.setAutoCommit(false);
            try {
                long caseId;
                try(PreparedStatement find=connection.prepareStatement(findSql)) {
                    find.setString(1,publicReference);
                    try(ResultSet row=find.executeQuery()){if(!row.next())throw new SQLException("CASE_NOT_FOUND");caseId=row.getLong(1);}
                }
                long priorInvestigator=activeAssignee(connection,caseId,"INVESTIGATOR");
                long priorAnalyst=activeAssignee(connection,caseId,"FORENSIC_ANALYST");
                boolean investigatorChanged=(investigatorId==null?0:investigatorId)!=priorInvestigator;
                boolean analystChanged=(forensicAnalystId==null?0:forensicAnalystId)!=priorAnalyst;
                if(!investigatorChanged&&!analystChanged){connection.commit();return;}
                if(investigatorChanged) replaceOne(connection,closeSql,insertSql,caseId,investigatorId,"INVESTIGATOR",assignedBy,reason);
                if(analystChanged) replaceOne(connection,closeSql,insertSql,caseId,forensicAnalystId,"FORENSIC_ANALYST",assignedBy,reason);
                if(investigatorId!=null) try(PreparedStatement update=connection.prepareStatement("UPDATE cyber_case SET case_status=IF(case_status='SUBMITTED','ASSIGNED',case_status) WHERE case_id=?")){update.setLong(1,caseId);update.executeUpdate();}
                try(PreparedStatement audit=connection.prepareStatement("INSERT INTO audit_event(actor_id,case_id,event_type,details) VALUES (?,?,'CASE_ASSIGNMENT_CHANGED',JSON_OBJECT('reason',?,'investigatorId',?,'forensicAnalystId',?))")){
                    audit.setLong(1,assignedBy);audit.setLong(2,caseId);audit.setString(3,reason==null?"":reason);
                    if(investigatorId==null)audit.setNull(4,java.sql.Types.BIGINT);else audit.setLong(4,investigatorId);
                    if(forensicAnalystId==null)audit.setNull(5,java.sql.Types.BIGINT);else audit.setLong(5,forensicAnalystId);
                    audit.executeUpdate();
                }
                connection.commit();
            } catch(SQLException exception){connection.rollback();throw exception;} finally {connection.setAutoCommit(true);}
        }
    }

    public void updateStatus(String publicReference, CaseStatus status, long actorId) throws SQLException {
        String sql="UPDATE cyber_case SET case_status=?, closed_at=IF(?='CLOSED',CURRENT_TIMESTAMP(6),NULL) WHERE public_reference=?";
        try(Connection connection=connections.openConnection()){
            connection.setAutoCommit(false);
            try(PreparedStatement update=connection.prepareStatement(sql)){
                update.setString(1,status.name());update.setString(2,status.name());update.setString(3,publicReference);
                if(update.executeUpdate()!=1)throw new SQLException("CASE_NOT_FOUND");
                try(PreparedStatement audit=connection.prepareStatement("INSERT INTO audit_event(actor_id,case_id,event_type,details) SELECT ?,case_id,'CASE_STATUS_CHANGED',JSON_OBJECT('status',?) FROM cyber_case WHERE public_reference=?")){
                    audit.setLong(1,actorId);audit.setString(2,status.name());audit.setString(3,publicReference);audit.executeUpdate();
                }
                connection.commit();
            }catch(SQLException exception){connection.rollback();throw exception;}finally{connection.setAutoCommit(true);}
        }
    }

    private long activeAssignee(Connection connection,long caseId,String role)throws SQLException{
        try(PreparedStatement statement=connection.prepareStatement("SELECT assignee_id FROM case_assignment WHERE case_id=? AND assignment_role=? AND ended_at IS NULL ORDER BY assigned_at DESC LIMIT 1")){
            statement.setLong(1,caseId);statement.setString(2,role);try(ResultSet row=statement.executeQuery()){return row.next()?row.getLong(1):0;}
        }
    }

    private void replaceOne(Connection connection,String closeSql,String insertSql,long caseId,Long assigneeId,String role,long actor,String reason)throws SQLException{
        try(PreparedStatement close=connection.prepareStatement(closeSql)){close.setLong(1,caseId);close.setString(2,role);close.executeUpdate();}
        if(assigneeId!=null)try(PreparedStatement insert=connection.prepareStatement(insertSql)){insert.setLong(1,caseId);insert.setLong(2,assigneeId);insert.setString(3,role);insert.setLong(4,actor);insert.setString(5,reason);insert.executeUpdate();}
    }

    private Long nullableLong(ResultSet rows,String column)throws SQLException{long value=rows.getLong(column);return rows.wasNull()?null:value;}

    private Optional<CaseRecord> findById(Connection connection, long id) throws SQLException {
        String sql = "SELECT case_id, public_reference, category_code, title, description, jurisdiction_code, "
                + "case_status, created_by, created_at FROM cyber_case WHERE case_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? Optional.of(map(result)) : Optional.empty();
            }
        }
    }

    private CaseRecord map(ResultSet result) throws SQLException {
        Timestamp createdAt = result.getTimestamp("created_at");
        return new CaseRecord(
                result.getLong("case_id"),
                result.getString("public_reference"),
                result.getString("category_code"),
                result.getString("title"),
                result.getString("description"),
                result.getString("jurisdiction_code"),
                CaseStatus.valueOf(result.getString("case_status")),
                result.getLong("created_by"),
                createdAt.toInstant());
    }
}
