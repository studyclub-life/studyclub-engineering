package com.studyclub.api.calendar;

import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.studyclub.common.event.EventMeta;
import com.studyclub.domain.calendar.CalendarConnection;
import com.studyclub.domain.calendar.CalendarConnectionRepository;
import com.studyclub.domain.calendar.CalendarConnectionStoredStatus;
import com.studyclub.domain.participant.ParticipantStatus;
import com.studyclub.domain.participant.StudyParticipant;
import com.studyclub.domain.participant.StudyParticipantRepository;
import com.studyclub.domain.study.StudyGroup;
import com.studyclub.domain.study.StudyGroupRepository;
import com.studyclub.domain.study.StudyMeetingChanged;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class CalendarSyncListenerTest {

    private static final long GROUP = 10L;
    private static final List<CalendarConnectionStoredStatus> SYNCED =
            List.of(
                    CalendarConnectionStoredStatus.CONNECTED,
                    CalendarConnectionStoredStatus.PENDING);

    private final CalendarConnectionRepository connections =
            mock(CalendarConnectionRepository.class);
    private final StudyParticipantRepository participants = mock(StudyParticipantRepository.class);
    private final CalendarSyncService sync = mock(CalendarSyncService.class);
    private final StudyGroupRepository groups = mock(StudyGroupRepository.class);
    private final CalendarSyncListener listener =
            new CalendarSyncListener(connections, participants, sync, groups);

    private static StudyParticipant member(long accountId) {
        return StudyParticipant.builder()
                .accountId(accountId)
                .studyGroupId(GROUP)
                .studyId(1L)
                .status(ParticipantStatus.ACTIVE)
                .build();
    }

    private static CalendarConnection connection(long id, long accountId) {
        CalendarConnection connection = mock(CalendarConnection.class);
        when(connection.getId()).thenReturn(id);
        when(connection.getAccountId()).thenReturn(accountId);
        return connection;
    }

    @Test
    @DisplayName("회차가 바뀌면 그 분반의 ACTIVE 참여자 연동만 대조한다 — 다른 분반 사용자까지 Google 을 부르지 않게")
    void meetingChangeReconcilesOnlyGroupMembers() {
        when(participants.findByStudyGroupIdAndStatusIn(GROUP, List.of(ParticipantStatus.ACTIVE)))
                .thenReturn(List.of(member(1L), member(2L)));
        CalendarConnection c1 = connection(101L, 1L);
        when(connections.findByAccountIdInAndStatusIn(List.of(1L, 2L), SYNCED))
                .thenReturn(List.of(c1));

        listener.onStudyMeetingChanged(new StudyMeetingChanged(EventMeta.now(null), 1L, GROUP));

        ArgumentCaptor<java.util.Collection<Long>> accounts = ArgumentCaptor.captor();
        verify(connections).findByAccountIdInAndStatusIn(accounts.capture(), anyCollection());
        org.assertj.core.api.Assertions.assertThat(accounts.getValue()).containsExactly(1L, 2L);
        verify(sync).reconcileQuietly(101L);
        verify(connections, never()).findByStatusIn(anyCollection());
    }

    @Test
    @DisplayName("공통 킥오프가 바뀌면 모든 분반의 ACTIVE 참여자를 대조한다 — 킥오프 반에는 명부가 없다")
    void kickoffChangeReconcilesAllStudyMembers() {
        when(groups.findById(GROUP)).thenReturn(Optional.of(StudyGroup.createKickoff(1L)));
        StudyParticipant otherGroup =
                StudyParticipant.builder()
                        .accountId(2L)
                        .studyGroupId(20L)
                        .studyId(1L)
                        .status(ParticipantStatus.ACTIVE)
                        .build();
        when(participants.findByStudyIdAndStatusIn(1L, List.of(ParticipantStatus.ACTIVE)))
                .thenReturn(List.of(member(1L), otherGroup));
        CalendarConnection c1 = connection(101L, 1L);
        CalendarConnection c2 = connection(102L, 2L);
        when(connections.findByAccountIdInAndStatusIn(List.of(1L, 2L), SYNCED))
                .thenReturn(List.of(c1, c2));

        listener.onStudyMeetingChanged(new StudyMeetingChanged(EventMeta.now(null), 1L, GROUP));

        verify(sync).reconcileQuietly(101L);
        verify(sync).reconcileQuietly(102L);
        verify(participants, never()).findByStudyGroupIdAndStatusIn(anyLong(), anyCollection());
        verify(connections, never()).findByStatusIn(anyCollection());
    }

    @Test
    @DisplayName("분반에 ACTIVE 참여자가 없으면 연동을 조회하지도 않는다")
    void noMembersNoReconcile() {
        when(participants.findByStudyGroupIdAndStatusIn(GROUP, List.of(ParticipantStatus.ACTIVE)))
                .thenReturn(List.of());

        listener.onStudyMeetingChanged(new StudyMeetingChanged(EventMeta.now(null), 1L, GROUP));

        verify(connections, never()).findByAccountIdInAndStatusIn(anyCollection(), anyCollection());
        verify(sync, never()).reconcileQuietly(anyLong());
    }
}
