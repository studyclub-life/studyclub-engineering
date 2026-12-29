package com.studyclub.api.study;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.jdbc.datasource.init.ScriptUtils;

/** V85 — 클럽 기수의 저장 시각만 서울 0시 기준에서 UTC 0시 기준으로 옮긴다. */
class ClubDatesUtcMigrationTest {

    private static final long CLUB = 1;
    private static final long STUDY = 2;

    @Test
    @DisplayName("클럽은 적힌 날짜 그대로 UTC 로 옮기고, 스터디와 이미 UTC 인 값은 두며, 두 번 돌려도 같다")
    void movesOnlySeoulBasedClubTimes() throws SQLException {
        SingleConnectionDataSource dataSource =
                new SingleConnectionDataSource(
                        "jdbc:h2:mem:club_utc_migration;MODE=MySQL", "sa", "", true);
        try {
            JdbcTemplate jdbc = new JdbcTemplate(dataSource);
            createTables(jdbc);
            jdbc.update("INSERT INTO STUDY_PROGRAM VALUES (1, 'CLUB'), (2, 'STUDY')");
            // 서울 3/1 0시 ~ 4/5 0시(마지막 날 4/4), 마감 서울 2/28 23:59:59
            for (long id : List.of(CLUB, STUDY)) {
                jdbc.update(
                        "INSERT INTO STUDY VALUES (?, ?, '2027-02-28 15:00:00', '2027-04-04 15:00:00')",
                        id,
                        id);
                jdbc.update(
                        "INSERT INTO STUDY_RECRUITMENT VALUES (?, ?, '2027-02-28 14:59:59')",
                        id,
                        id);
                jdbc.update("INSERT INTO STUDY_GROUP VALUES (?, ?, 'REGULAR')", id, id);
                jdbc.update(
                        "INSERT INTO STUDY_MEETING VALUES (?, ?, '2027-02-28 15:00:00')", id, id);
            }
            // 이미 UTC 인 클럽 행과, 시각을 직접 당긴 마감
            jdbc.update(
                    "INSERT INTO STUDY VALUES (3, 1, '2027-05-01 00:00:00', '2027-06-01 00:00:00')");
            jdbc.update("INSERT INTO STUDY_RECRUITMENT VALUES (3, 3, '2027-04-30 23:59:59')");
            jdbc.update("INSERT INTO STUDY_RECRUITMENT VALUES (4, 3, '2027-04-10 03:12:45')");

            migrate(dataSource);
            migrate(dataSource);

            assertThat(times(jdbc, "SELECT START_AT FROM STUDY ORDER BY ID"))
                    .containsExactly(
                            at("2027-03-01T00:00"), at("2027-02-28T15:00"), at("2027-05-01T00:00"));
            assertThat(times(jdbc, "SELECT END_AT FROM STUDY ORDER BY ID"))
                    .containsExactly(
                            at("2027-04-05T00:00"), at("2027-04-04T15:00"), at("2027-06-01T00:00"));
            assertThat(times(jdbc, "SELECT RECRUIT_DEADLINE_AT FROM STUDY_RECRUITMENT ORDER BY ID"))
                    .containsExactly(
                            at("2027-02-28T23:59:59"),
                            at("2027-02-28T14:59:59"),
                            at("2027-04-30T23:59:59"),
                            at("2027-04-10T03:12:45"));
            assertThat(times(jdbc, "SELECT SCHEDULED_AT FROM STUDY_MEETING ORDER BY ID"))
                    .containsExactly(at("2027-03-01T00:00"), at("2027-02-28T15:00"));
        } finally {
            dataSource.destroy();
        }
    }

    private static void createTables(JdbcTemplate jdbc) {
        jdbc.execute("CREATE TABLE STUDY_PROGRAM (ID BIGINT, STUDY_KIND VARCHAR(10))");
        jdbc.execute(
                "CREATE TABLE STUDY (ID BIGINT, PROGRAM_ID BIGINT, START_AT DATETIME, END_AT DATETIME)");
        jdbc.execute(
                "CREATE TABLE STUDY_RECRUITMENT (ID BIGINT, STUDY_ID BIGINT, RECRUIT_DEADLINE_AT DATETIME)");
        jdbc.execute(
                "CREATE TABLE STUDY_GROUP (ID BIGINT, STUDY_ID BIGINT, GROUP_TYPE VARCHAR(10))");
        jdbc.execute(
                "CREATE TABLE STUDY_MEETING (ID BIGINT, STUDY_GROUP_ID BIGINT, SCHEDULED_AT DATETIME)");
    }

    private static void migrate(SingleConnectionDataSource dataSource) throws SQLException {
        Connection connection = dataSource.getConnection();
        ScriptUtils.executeSqlScript(
                connection, new ClassPathResource("db/migration/V85__club_dates_to_utc.sql"));
    }

    private static List<LocalDateTime> times(JdbcTemplate jdbc, String sql) {
        return jdbc.queryForList(sql, LocalDateTime.class);
    }

    private static LocalDateTime at(String value) {
        return LocalDateTime.parse(value);
    }
}
