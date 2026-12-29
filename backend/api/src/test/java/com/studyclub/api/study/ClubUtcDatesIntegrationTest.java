package com.studyclub.api.study;

import static org.assertj.core.api.Assertions.assertThat;

import com.studyclub.api.auth.JwtService;
import com.studyclub.domain.account.AccountRepository;
import com.studyclub.domain.study.ClubPeriod;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class ClubUtcDatesIntegrationTest {

    private static final ZoneId UTC = ZoneId.of("UTC");
    private static final Long ADMIN_ID = 8621L;

    @Autowired TestRestTemplate rest;
    @Autowired JwtService jwtService;
    @Autowired AccountRepository accountRepository;
    @Autowired JdbcTemplate jdbcTemplate;

    // 종료일은 지금보다 뒤여야 해서 내년 달로 잡는다
    private final YearMonth month = YearMonth.now(UTC).plusYears(1);
    private final LocalDate first = ClubPeriod.of(month).firstDay();
    private final LocalDate last = ClubPeriod.of(month).lastDay();

    @BeforeEach
    void setUp() {
        rest.getRestTemplate().setRequestFactory(new JdkClientHttpRequestFactory());
        if (accountRepository.findById(ADMIN_ID).isPresent()) {
            return;
        }
        Timestamp now = Timestamp.from(Instant.now());
        jdbcTemplate.update(
                "INSERT INTO ACCOUNT (REAL_NAME, JOB_TITLE, COUNTRY_CODE, CITY, ID, EMAIL, NICKNAME, SYSTEM_ROLE, TIME_ZONE,"
                        + " ONBOARDING_COMPLETED_AT, CREATED_AT, UPDATED_AT)"
                        + " VALUES ('홍길동', 'BE', 'KR', 'Seoul', ?, 'admin-club-utc@example.test',"
                        + " 'club_utc_admin', 'ADMIN', 'Asia/Seoul', ?, ?, ?)",
                ADMIN_ID,
                now,
                now,
                now);
    }

    @Test
    @DisplayName("성공 - 헤더 시간대와 상관없이 클럽의 시작 · 종료 · 회차는 UTC 0시다")
    void create_savesUtcDates() {
        Long studyId = createClub("UTC 클럽", "America/New_York");

        assertThat(startAtOf(studyId)).isEqualTo(first.atStartOfDay(UTC).toInstant());
        assertThat(endAtOf(studyId)).isEqualTo(last.plusDays(1).atStartOfDay(UTC).toInstant());
        assertThat(meetingTimes(studyId))
                .containsExactlyElementsOf(
                        first.datesUntil(last.plusDays(1))
                                .map(day -> day.atStartOfDay(UTC).toInstant())
                                .toList());

        for (String zone : List.of("Asia/Seoul", "America/New_York")) {
            Map<?, ?> detail = get("/api/admin/studies/" + studyId + "?displayTimeZone=" + zone);
            assertThat(detail.get("endDate")).isEqualTo(last.toString());
            assertThat(((Map<?, ?>) detail.get("startAtFormatted")).get("localDate"))
                    .isEqualTo(first.toString());

            Map<?, ?> list =
                    get("/api/admin/studies?studyId=" + studyId + "&displayTimeZone=" + zone);
            Map<?, ?> item = (Map<?, ?>) ((List<?>) list.get("items")).getFirst();
            assertThat(((Map<?, ?>) item.get("startAtFormatted")).get("localDate"))
                    .isEqualTo(first.toString());
        }
    }

    @Test
    @DisplayName("성공 - 날짜만 보낸 클럽 모집 마감은 UTC 의 23:59:59 이고, 어느 헤더에서도 같은 날짜로 읽힌다")
    void dateOnlyDeadline_isUtc() {
        Long studyId = createClub("마감 날짜", "America/Los_Angeles");
        LocalDate deadline = first.minusDays(5);

        assertThat(
                        patch(
                                        studyId,
                                        "America/Los_Angeles",
                                        Map.of("recruitDeadline", deadline.toString()))
                                .getStatusCode()
                                .is2xxSuccessful())
                .isTrue();

        assertThat(
                        instantOf(
                                "SELECT RECRUIT_DEADLINE_AT FROM STUDY_RECRUITMENT WHERE STUDY_ID = ?",
                                studyId))
                .isEqualTo(deadline.atTime(23, 59, 59).atZone(UTC).toInstant());
        Map<?, ?> detail = get("/api/admin/studies/" + studyId + "?displayTimeZone=Asia/Seoul");
        assertThat(((Map<?, ?>) detail.get("recruitDeadlineFormatted")).get("localDate"))
                .isEqualTo(deadline.toString());
    }

    @Test
    @DisplayName("성공 - 종료일만 고쳐도 UTC 날짜로 읽고 회차를 맞춘다")
    void patchEnd_readsUtcDate() {
        Long studyId = createClub("종료일 변경", "America/New_York");

        var response = patch(studyId, "Asia/Seoul", Map.of("endAt", last.minusDays(1).toString()));

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(endAtOf(studyId)).isEqualTo(last.atStartOfDay(UTC).toInstant());
        assertThat(meetingTimes(studyId))
                .containsExactlyElementsOf(
                        first.datesUntil(last)
                                .map(day -> day.atStartOfDay(UTC).toInstant())
                                .toList());
    }

    @Test
    @DisplayName("성공 - 다음 달 기수의 날짜와 모집 마감도 UTC 다")
    void nextCohort_usesUtc() {
        Long studyId = createClub("다음 달", "America/New_York");
        LocalDate nextStart = last.plusDays(1);
        LocalDate nextEnd = ClubPeriod.of(month.plusMonths(1)).lastDay();

        var response = nextCohort(studyId);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Long nextId = ((Number) response.getBody().get("studyId")).longValue();
        assertThat(startAtOf(nextId)).isEqualTo(nextStart.atStartOfDay(UTC).toInstant());
        assertThat(endAtOf(nextId)).isEqualTo(nextEnd.plusDays(1).atStartOfDay(UTC).toInstant());
        assertThat(
                        instantOf(
                                "SELECT RECRUIT_DEADLINE_AT FROM STUDY_RECRUITMENT WHERE STUDY_ID = ?",
                                nextId))
                .isEqualTo(nextStart.atStartOfDay(UTC).minusSeconds(1).toInstant());
    }

    @Test
    @DisplayName("성공 - 새 클럽의 기본 기간은 헤더와 상관없이 UTC 기준 다음 달이다")
    void clubPeriod_usesUtc() {
        Map<?, ?> period = get("/api/admin/studies/club-period?displayTimeZone=Pacific/Kiritimati");

        assertThat(period.get("startDate"))
                .isEqualTo(ClubPeriod.following(Instant.now()).firstDay().toString());
    }

    @Test
    @DisplayName("400 - 클럽 기본 반의 시간대는 반 수정으로 바꾸지 않는다")
    void groupTimeZoneIsNotEditable() {
        Long studyId = createClub("반 시간대", "America/New_York");
        String before = groupZoneOf(studyId);

        var response =
                rest.exchange(
                        "/api/admin/studies/" + studyId + "/groups/" + groupIdOf(studyId),
                        HttpMethod.PATCH,
                        authenticated(Map.of("timezone", "Europe/London")),
                        Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(groupZoneOf(studyId)).isEqualTo(before);
    }

    @Test
    @DisplayName("성공 - 클럽의 모집 시간대는 무엇이 와도 한국 미국 동시로 저장한다 (400 이 아니다)")
    void recruitmentTimeZones_areFixed() {
        Long studyId = createClub("동시 진행", "America/New_York");
        assertThat(recruitmentModeOf(studyId)).isEqualTo("all");

        // 예전에 다른 값으로 저장된 클럽은 그대로 두다가, 다음에 저장할 때 바뀐다
        jdbcTemplate.update(
                "UPDATE STUDY_RECRUITMENT SET RECRUITMENT_TZ_MODE = 'unset' WHERE STUDY_ID = ?",
                studyId);
        assertThat(recruitmentModeOf(studyId)).isEqualTo("unset");
        assertThat(
                        patch(studyId, "Asia/Seoul", Map.of("title", "제목만"))
                                .getStatusCode()
                                .is2xxSuccessful())
                .isTrue();
        assertThat(recruitmentModeOf(studyId)).isEqualTo("all");

        var empty =
                patch(
                        studyId,
                        "Asia/Seoul",
                        Map.of(
                                "recruitmentTimeZones",
                                Map.of("mode", "selected", "zones", List.of())));
        assertThat(empty.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(recruitmentModeOf(studyId)).isEqualTo("all");

        var next = nextCohort(studyId);
        assertThat(next.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(recruitmentModeOf(((Number) next.getBody().get("studyId")).longValue()))
                .isEqualTo("all");
    }

    @Test
    @DisplayName("성공 - 클럽의 추가 모집은 직전 회차의 값이 달라도 한국 미국 동시다")
    void reopen_usesAllForClub() {
        Long studyId = createClub("추가 모집", "America/New_York");
        jdbcTemplate.update("UPDATE STUDY SET STATUS = 'OPEN' WHERE ID = ?", studyId);
        jdbcTemplate.update(
                "UPDATE STUDY_RECRUITMENT SET RECRUITMENT_TZ_MODE = 'unset',"
                        + " RECRUIT_DEADLINE_AT = ? WHERE STUDY_ID = ?",
                Timestamp.from(Instant.now().minusSeconds(60)),
                studyId);

        var response =
                rest.exchange(
                        "/api/admin/studies/" + studyId + "/recruitments",
                        HttpMethod.POST,
                        authenticated(
                                Map.of(
                                        "recruitDeadline",
                                        Instant.now().plusSeconds(86_400).toString())),
                        Void.class);

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(recruitmentModeOf(studyId)).isEqualTo("all");
    }

    @Test
    @DisplayName("400 - 클럽은 반을 더 만들 수 없다")
    void clubHasOnlyDefaultGroup() {
        Long studyId = createClub("반 하나", "America/New_York");

        var response =
                rest.exchange(
                        "/api/admin/studies/" + studyId + "/groups",
                        HttpMethod.POST,
                        authenticated(Map.of("name", "B반")),
                        Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(groupIdOf(studyId)).isNotNull();
    }

    private Object recruitmentModeOf(Long studyId) {
        Map<?, ?> detail = get("/api/admin/studies/" + studyId);
        return ((Map<?, ?>) detail.get("recruitmentTimeZones")).get("mode");
    }

    private Long createClub(String title, String zone) {
        Map<String, Object> body = new HashMap<>();
        body.put("title", title);
        body.put("programTitle", title);
        body.put("studyKind", "CLUB");
        body.put("oneLineSummary", "소개");
        body.put("category", "DATA");
        body.put("startAt", first.toString());
        body.put("endAt", last.toString());
        body.put("recruitDeadline", Instant.now().plusSeconds(86_400).toString());
        var response =
                rest.exchange(
                        "/api/admin/studies?displayTimeZone=" + zone,
                        HttpMethod.POST,
                        authenticated(body),
                        Void.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String path = response.getHeaders().getLocation().getPath();
        return Long.parseLong(path.substring(path.lastIndexOf('/') + 1));
    }

    private ResponseEntity<Map> nextCohort(Long studyId) {
        return rest.exchange(
                "/api/admin/studies/" + studyId + "/next-cohort",
                HttpMethod.POST,
                authenticated(Map.of()),
                Map.class);
    }

    private ResponseEntity<Map> patch(Long studyId, String zone, Map<String, Object> body) {
        return rest.exchange(
                "/api/admin/studies/" + studyId + "?displayTimeZone=" + zone,
                HttpMethod.PATCH,
                authenticated(body),
                Map.class);
    }

    private Map<?, ?> get(String path) {
        var response = rest.exchange(path, HttpMethod.GET, authenticated(null), Map.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return response.getBody();
    }

    private HttpEntity<Object> authenticated(Object body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(
                jwtService.issueAccess(String.valueOf(ADMIN_ID), "admin-club-utc@example.test"));
        headers.setContentType(MediaType.APPLICATION_JSON);
        return new HttpEntity<>(body, headers);
    }

    private Long groupIdOf(Long studyId) {
        return jdbcTemplate.queryForObject(
                "SELECT ID FROM STUDY_GROUP WHERE STUDY_ID = ?", Long.class, studyId);
    }

    private String groupZoneOf(Long studyId) {
        return jdbcTemplate.queryForObject(
                "SELECT TIMEZONE FROM STUDY_GROUP WHERE STUDY_ID = ?", String.class, studyId);
    }

    private Instant startAtOf(Long studyId) {
        return instantOf("SELECT START_AT FROM STUDY WHERE ID = ?", studyId);
    }

    private Instant endAtOf(Long studyId) {
        return instantOf("SELECT END_AT FROM STUDY WHERE ID = ?", studyId);
    }

    private Instant instantOf(String sql, Long studyId) {
        return jdbcTemplate.queryForObject(sql, Timestamp.class, studyId).toInstant();
    }

    private List<Instant> meetingTimes(Long studyId) {
        return jdbcTemplate
                .queryForList(
                        "SELECT SCHEDULED_AT FROM STUDY_MEETING WHERE STUDY_GROUP_ID = ?"
                                + " ORDER BY SCHEDULED_AT",
                        Timestamp.class,
                        groupIdOf(studyId))
                .stream()
                .map(Timestamp::toInstant)
                .toList();
    }
}
