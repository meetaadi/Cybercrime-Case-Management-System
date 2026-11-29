package com.cybercrime.casemanagement.util;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

/** One-time operator command that upgrades V1 if needed and restores the prior training staff identities. */
public final class ProvisionLegacyStaff {
    private static final int ITERATIONS=310_000;
    private static final String TEMPORARY_PASSWORD="Casework#2026";
    private static final SecureRandom RANDOM=new SecureRandom();
    private static final List<Staff> STAFF=List.of(
            new Staff("avery.morgan@team1.casework.local","Avery Morgan","INVESTIGATOR","TEAM_1"),
            new Staff("casey.brooks@team1.casework.local","Casey Brooks","INVESTIGATOR","TEAM_1"),
            new Staff("riley.chen@team1.casework.local","Riley Chen","FORENSIC_ANALYST","TEAM_1"),
            new Staff("devon.price@team2.casework.local","Devon Price","INVESTIGATOR","TEAM_2"),
            new Staff("reese.bennett@team2.casework.local","Reese Bennett","INVESTIGATOR","TEAM_2"),
            new Staff("jules.park@team2.casework.local","Jules Park","FORENSIC_ANALYST","TEAM_2"),
            new Staff("kai.thompson@team3.casework.local","Kai Thompson","INVESTIGATOR","TEAM_3"),
            new Staff("sage.wilson@team3.casework.local","Sage Wilson","INVESTIGATOR","TEAM_3"),
            new Staff("noor.ali@team3.casework.local","Noor Ali","FORENSIC_ANALYST","TEAM_3"),
            new Staff("emery.clark@team4.casework.local","Emery Clark","INVESTIGATOR","TEAM_4"),
            new Staff("finley.gray@team4.casework.local","Finley Gray","INVESTIGATOR","TEAM_4"),
            new Staff("dakota.ross@team4.casework.local","Dakota Ross","FORENSIC_ANALYST","TEAM_4"),
            new Staff("morgan.ellis@admin.casework.local","Morgan Ellis","ADMINISTRATOR",null),
            new Staff("harper.lee@admin.casework.local","Harper Lee","ADMINISTRATOR",null),
            new Staff("cameron.reed@admin.casework.local","Cameron Reed","ADMINISTRATOR",null),
            new Staff("blake.patel@admin.casework.local","Blake Patel","ADMINISTRATOR",null));

    private ProvisionLegacyStaff() { }

    public static void main(String[] args)throws Exception{
        DatabaseConnectionFactory factory=DatabaseConnectionFactory.fromConfiguration();
        try(Connection connection=factory.openConnection()){
            ensureCredentialsMigration(connection);
            ensureStaffMetadataMigration(connection);
            ensureForensicAnalysisTable(connection);
            int created=0,existing=0;
            for(Staff staff:STAFF){if(exists(connection,staff.email)){existing++;continue;}insert(connection,staff);created++;}
            System.out.println("Staff provisioning complete. New accounts: "+created+"; already present: "+existing+".");
            System.out.println("Login emails and one-time password: Casework#2026");
            System.out.println("Every provisioned account must change that password at first sign-in.");
            STAFF.forEach(staff->System.out.println(staff.email));
        }
    }

    private static void ensureCredentialsMigration(Connection connection)throws Exception{
        if(columnExists(connection,"login_email"))return;
        try(Statement statement=connection.createStatement()){
            statement.execute("ALTER TABLE app_user ADD COLUMN login_email VARCHAR(254) NULL, ADD COLUMN password_salt BINARY(16) NULL, ADD COLUMN password_hash BINARY(32) NULL, ADD COLUMN password_iterations INT UNSIGNED NULL, ADD UNIQUE KEY uq_app_user_login_email (login_email), ADD CONSTRAINT ck_app_user_credentials CHECK ((password_salt IS NULL AND password_hash IS NULL AND password_iterations IS NULL) OR (password_salt IS NOT NULL AND password_hash IS NOT NULL AND password_iterations BETWEEN 100000 AND 1000000))");
        }
    }

    private static void ensureStaffMetadataMigration(Connection connection)throws Exception{
        if(columnExists(connection,"team_code"))return;
        try(Statement statement=connection.createStatement()){
            statement.execute("ALTER TABLE app_user ADD COLUMN team_code VARCHAR(16) NULL, ADD COLUMN must_change_password BOOLEAN NOT NULL DEFAULT FALSE, ADD CONSTRAINT ck_app_user_team_code CHECK (team_code IS NULL OR team_code IN ('TEAM_1','TEAM_2','TEAM_3','TEAM_4'))");
        }
    }

    private static void ensureForensicAnalysisTable(Connection connection)throws Exception{
        try(PreparedStatement statement=connection.prepareStatement("SELECT 1 FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='forensic_analysis'");ResultSet row=statement.executeQuery()){
            if(row.next())return;
        }
        try(Statement statement=connection.createStatement()){
            statement.execute("CREATE TABLE forensic_analysis (analysis_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT, public_id BINARY(16) NOT NULL, case_id BIGINT UNSIGNED NOT NULL, analyst_id BIGINT UNSIGNED NOT NULL, observation TEXT NOT NULL, interpretation TEXT NOT NULL, conclusion TEXT NOT NULL, tool_name VARCHAR(160) NOT NULL, tool_version VARCHAR(80) NOT NULL, workflow_status VARCHAR(24) NOT NULL DEFAULT 'DRAFT', created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), submitted_at TIMESTAMP(6) NULL, reviewed_by BIGINT UNSIGNED NULL, reviewed_at TIMESTAMP(6) NULL, review_note VARCHAR(2000) NULL, PRIMARY KEY (analysis_id), UNIQUE KEY uq_forensic_analysis_public_id (public_id), KEY ix_forensic_analysis_case_time (case_id, created_at), KEY ix_forensic_analysis_review (workflow_status, created_at), CONSTRAINT fk_analysis_case FOREIGN KEY (case_id) REFERENCES cyber_case(case_id), CONSTRAINT fk_analysis_analyst FOREIGN KEY (analyst_id) REFERENCES app_user(user_id), CONSTRAINT fk_analysis_reviewer FOREIGN KEY (reviewed_by) REFERENCES app_user(user_id), CONSTRAINT ck_forensic_analysis_status CHECK (workflow_status IN ('DRAFT','PENDING_REVIEW','APPROVED','RETURNED'))) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci");
        }
    }

    private static boolean columnExists(Connection connection,String column)throws Exception{
        try(PreparedStatement statement=connection.prepareStatement("SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='app_user' AND column_name=?")){
            statement.setString(1,column);try(ResultSet row=statement.executeQuery()){return row.next();}
        }
    }

    private static boolean exists(Connection connection,String email)throws Exception{
        try(PreparedStatement statement=connection.prepareStatement("SELECT 1 FROM app_user WHERE login_email=?")){
            statement.setString(1,email);try(ResultSet row=statement.executeQuery()){return row.next();}
        }
    }

    private static void insert(Connection connection,Staff staff)throws Exception{
        byte[] salt=new byte[16];RANDOM.nextBytes(salt);byte[] hash=derive(TEMPORARY_PASSWORD.toCharArray(),salt);
        byte[] publicId=HexFormat.of().parseHex(UUID.randomUUID().toString().replace("-",""));
        String sql="INSERT INTO app_user (public_id,display_name,role_code,account_status,login_email,password_salt,password_hash,password_iterations,team_code,must_change_password) VALUES (?,?,?,'ACTIVE',?,?,?,?,?,TRUE)";
        try(PreparedStatement statement=connection.prepareStatement(sql)){
            statement.setBytes(1,publicId);statement.setString(2,staff.name);statement.setString(3,staff.role);statement.setString(4,staff.email);statement.setBytes(5,salt);statement.setBytes(6,hash);statement.setInt(7,ITERATIONS);
            if(staff.team==null)statement.setNull(8,java.sql.Types.VARCHAR);else statement.setString(8,staff.team);
            statement.executeUpdate();
        }finally{java.util.Arrays.fill(hash,(byte)0);java.util.Arrays.fill(salt,(byte)0);}
    }

    private static byte[] derive(char[] password,byte[] salt)throws Exception{
        PBEKeySpec spec=new PBEKeySpec(password,salt,ITERATIONS,256);java.util.Arrays.fill(password,'\0');
        try{return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();}finally{spec.clearPassword();}
    }

    private record Staff(String email,String name,String role,String team) { }
}
