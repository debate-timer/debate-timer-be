package com.debatetimer.service.sharing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.debatetimer.config.sharing.SubscriptionMessageSender;
import com.debatetimer.domain.customize.CustomizeBoxType;
import com.debatetimer.domain.sharing.ChairmanNoticeType;
import com.debatetimer.domain.sharing.TimerEventType;
import com.debatetimer.dto.sharing.request.ChairmanSharingRequest;
import com.debatetimer.dto.sharing.request.RecordingJoinRequest;
import com.debatetimer.dto.sharing.request.SharingRequest;
import com.debatetimer.dto.sharing.request.TimerEventInfoRequest;
import com.debatetimer.dto.sharing.response.SharingResponse;
import com.debatetimer.exception.custom.DTClientErrorException;
import com.debatetimer.exception.errorcode.ClientErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.messaging.simp.SimpMessageSendingOperations;

class SharingServiceTest {

    private static final Instant NOW = Instant.parse("2026-09-23T10:00:00.123Z");
    private static final long ROOM_ID = 1L;

    private static final String CHAIRMAN = "tab-a";
    private static final String SIMP_SESSION = "simp-1";
    private static final String AUDIENCE_SESSION = "audience-simp-1";
    private static final String AUDIENCE_SUBSCRIPTION = "sub-0";

    private MutableClock clock;
    private SharingRoomRegistry sharingRoomRegistry;
    private ChairmanSessionRegistry chairmanSessionRegistry;
    private SharingLogService sharingLogService;
    private SimpMessageSendingOperations messagingTemplate;
    private SubscriptionMessageSender subscriptionMessageSender;
    private SharingService sharingService;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(NOW);
        sharingRoomRegistry = new SharingRoomRegistry(clock);
        chairmanSessionRegistry = new ChairmanSessionRegistry(clock);
        messagingTemplate = mock(SimpMessageSendingOperations.class);
        sharingLogService = mock(SharingLogService.class);
        subscriptionMessageSender = mock(SubscriptionMessageSender.class);
        sharingService = new SharingService(sharingRoomRegistry, chairmanSessionRegistry, sharingLogService,
                messagingTemplate, subscriptionMessageSender, clock);
    }

    private List<SharingResponse> sentResponses(int expectedCount) {
        ArgumentCaptor<SharingResponse> captor = ArgumentCaptor.forClass(SharingResponse.class);
        verify(messagingTemplate, times(expectedCount)).convertAndSend(eq("/room/" + ROOM_ID), captor.capture());
        return captor.getAllValues();
    }

    private List<SharingResponse> sentSnapshots(int expectedCount) {
        ArgumentCaptor<SharingResponse> captor = ArgumentCaptor.forClass(SharingResponse.class);
        verify(subscriptionMessageSender, times(expectedCount))
                .send(eq(AUDIENCE_SESSION), eq(AUDIENCE_SUBSCRIPTION), eq("/room/" + ROOM_ID), captor.capture());
        return captor.getAllValues();
    }

    private List<ChairmanSharingRequest> sentChairmanNotices(int expectedCount) {
        ArgumentCaptor<ChairmanSharingRequest> captor = ArgumentCaptor.forClass(ChairmanSharingRequest.class);
        verify(messagingTemplate, times(expectedCount)).convertAndSend(eq("/chairman/" + ROOM_ID), captor.capture());
        return captor.getAllValues();
    }

    private SharingRequest normalEvent(TimerEventType eventType, long version) {
        return new SharingRequest(
                eventType,
                version,
                new TimerEventInfoRequest(CustomizeBoxType.NORMAL, null, 0, 30, true, null, null)
        );
    }

    @Nested
    class Share {

        @BeforeEach
        void startChairman() {
            sharingService.startChairman(ROOM_ID, CHAIRMAN, SIMP_SESSION);
        }

        @Test
        void 룸_채널로_서버_시각을_담은_응답을_보낸다() {
            sharingService.share(ROOM_ID, CHAIRMAN, normalEvent(TimerEventType.PLAY, 1L));

            SharingResponse response = sentResponses(1).get(0);
            assertAll(
                    () -> assertThat(response.eventType()).isEqualTo(TimerEventType.PLAY),
                    () -> assertThat(response.version()).isEqualTo(1L),
                    () -> assertThat(response.serverTime()).isEqualTo(NOW.toEpochMilli())
            );
        }

        @Test
        void 데이터가_없는_종료_이벤트에도_서버_시각을_담는다() {
            sharingService.share(ROOM_ID, CHAIRMAN, new SharingRequest(TimerEventType.FINISHED, 1L, null));

            assertThat(sentResponses(1).get(0).serverTime()).isEqualTo(NOW.toEpochMilli());
        }

        @Test
        void 이미_공유된_버전_이하의_이벤트는_보내지_않고_룸_상태도_바꾸지_않는다() {
            sharingService.share(ROOM_ID, CHAIRMAN, new SharingRequest(TimerEventType.FINISHED, 200L, null));
            sharingRoomRegistry.reopen(ROOM_ID);

            sharingService.share(ROOM_ID, CHAIRMAN, new SharingRequest(TimerEventType.FINISHED, 100L, null));

            assertAll(
                    () -> assertThat(sentResponses(1)).extracting(SharingResponse::version).containsExactly(200L),
                    () -> assertThat(sharingRoomRegistry.isFinished(ROOM_ID)).isFalse()
            );
        }

        @Test
        void 형식이_잘못된_이벤트는_보내지_않고_버전도_소비하지_않는다() {
            SharingRequest invalid = new SharingRequest(TimerEventType.NEXT, 200L, null);
            assertThatThrownBy(() -> sharingService.share(ROOM_ID, CHAIRMAN, invalid))
                    .isInstanceOf(DTClientErrorException.class);
            verify(messagingTemplate, never()).convertAndSend(anyString(), any(Object.class));

            sharingService.share(ROOM_ID, CHAIRMAN, new SharingRequest(TimerEventType.FINISHED, 200L, null));

            assertThat(sentResponses(1)).extracting(SharingResponse::version).containsExactly(200L);
        }

        @Test
        void 버전이_없는_중단_이벤트는_거절하고_보내지_않는다() {
            SharingRequest abortWithoutVersion = new SharingRequest(TimerEventType.ABORT, null, null);

            assertAll(
                    () -> assertThatThrownBy(() -> sharingService.share(ROOM_ID, CHAIRMAN, abortWithoutVersion))
                            .isInstanceOf(DTClientErrorException.class)
                            .hasMessage(ClientErrorCode.VERSION_REQUIRED_TIMER_EVENT.getMessage()),
                    () -> verify(messagingTemplate, never()).convertAndSend(anyString(), any(Object.class))
            );
        }
    }

    @Nested
    class ShareAbort {

        @BeforeEach
        void startChairman() {
            sharingService.startChairman(ROOM_ID, CHAIRMAN, SIMP_SESSION);
        }

        private SharingRequest abort(long version) {
            return new SharingRequest(TimerEventType.ABORT, version, null);
        }

        @Test
        void 중단_이벤트를_룸_채널로_보내고_룸을_중단_상태로_만든다() {
            sharingService.share(ROOM_ID, CHAIRMAN, abort(1L));

            SharingResponse response = sentResponses(1).get(0);
            assertAll(
                    () -> assertThat(response.eventType()).isEqualTo(TimerEventType.ABORT),
                    () -> assertThat(response.version()).isEqualTo(1L),
                    () -> assertThat(response.serverTime()).isEqualTo(NOW.toEpochMilli()),
                    () -> assertThat(response.data()).isNull(),
                    () -> assertThat(sharingRoomRegistry.isAborted(ROOM_ID)).isTrue()
            );
        }

        @Test
        void 이미_중단된_룸의_중단_이벤트는_다시_보내지_않는다() {
            sharingService.share(ROOM_ID, CHAIRMAN, abort(1L));

            sharingService.share(ROOM_ID, CHAIRMAN, abort(2L));

            assertThat(sentResponses(1)).extracting(SharingResponse::version).containsExactly(1L);
        }

        @Test
        void 중단된_룸에서는_사회자의_다른_이벤트를_보내지_않고_중단_상태를_유지한다() {
            sharingService.share(ROOM_ID, CHAIRMAN, abort(1L));

            sharingService.share(ROOM_ID, CHAIRMAN, normalEvent(TimerEventType.SYNC, 2L));
            sharingService.share(ROOM_ID, CHAIRMAN, normalEvent(TimerEventType.NEXT, 3L));

            assertAll(
                    () -> assertThat(sentResponses(1)).extracting(SharingResponse::eventType)
                            .containsExactly(TimerEventType.ABORT),
                    () -> assertThat(sharingRoomRegistry.isAborted(ROOM_ID)).isTrue()
            );
        }

        @Test
        void 정상_종료된_룸에_늦게_도착한_중단_이벤트는_보내지_않고_종료_상태를_유지한다() {
            sharingService.share(ROOM_ID, CHAIRMAN, new SharingRequest(TimerEventType.FINISHED, 1L, null));

            sharingService.share(ROOM_ID, CHAIRMAN, abort(2L));

            assertAll(
                    () -> assertThat(sentResponses(1)).extracting(SharingResponse::eventType)
                            .containsExactly(TimerEventType.FINISHED),
                    () -> assertThat(sharingRoomRegistry.isFinished(ROOM_ID)).isTrue(),
                    () -> assertThat(sharingRoomRegistry.isAborted(ROOM_ID)).isFalse()
            );
        }

        @Test
        void 이미_공유된_버전_이하의_중단_이벤트는_보내지_않는다() {
            sharingService.share(ROOM_ID, CHAIRMAN, normalEvent(TimerEventType.PLAY, 2L));

            sharingService.share(ROOM_ID, CHAIRMAN, abort(1L));

            assertAll(
                    () -> assertThat(sentResponses(1)).extracting(SharingResponse::eventType)
                            .containsExactly(TimerEventType.PLAY),
                    () -> assertThat(sharingRoomRegistry.isAborted(ROOM_ID)).isFalse()
            );
        }

        @Test
        void 밀려난_사회자의_중단_이벤트는_보내지_않는다() {
            sharingService.startChairman(ROOM_ID, "tab-b", "simp-2");

            sharingService.share(ROOM_ID, CHAIRMAN, abort(1L));

            assertAll(
                    () -> verify(messagingTemplate, never()).convertAndSend(eq("/room/" + ROOM_ID), any(Object.class)),
                    () -> assertThat(sharingRoomRegistry.isAborted(ROOM_ID)).isFalse()
            );
        }

        @Test
        void 중단된_룸에서_사회자가_다시_공유를_시작하면_이벤트를_다시_보낸다() {
            sharingService.share(ROOM_ID, CHAIRMAN, abort(1L));
            sharingService.startChairman(ROOM_ID, "tab-b", "simp-2");

            sharingService.share(ROOM_ID, "tab-b", normalEvent(TimerEventType.SYNC, 1L));

            assertAll(
                    () -> assertThat(sentResponses(2)).extracting(SharingResponse::eventType)
                            .containsExactly(TimerEventType.ABORT, TimerEventType.SYNC),
                    () -> assertThat(sharingRoomRegistry.isAborted(ROOM_ID)).isFalse()
            );
        }
    }

    @Nested
    class ShareByChairmanSession {

        @Test
        void 다른_사회자가_공유를_시작하면_이전_사회자의_이벤트는_중계하지_않는다() {
            sharingService.startChairman(ROOM_ID, "tab-a", "simp-1");
            sharingService.startChairman(ROOM_ID, "tab-b", "simp-2");

            sharingService.share(ROOM_ID, "tab-a", normalEvent(TimerEventType.PLAY, 1L));

            verify(messagingTemplate, never()).convertAndSend(eq("/room/" + ROOM_ID), any(Object.class));
        }

        @Test
        void 밀려난_사회자가_이벤트를_보내면_현재_활성_사회자를_다시_알린다() {
            sharingService.startChairman(ROOM_ID, "tab-a", "simp-1");
            sharingService.startChairman(ROOM_ID, "tab-b", "simp-2");

            sharingService.share(ROOM_ID, "tab-a", normalEvent(TimerEventType.PLAY, 1L));

            assertThat(sentChairmanNotices(2))
                    .allSatisfy(notice -> assertAll(
                            () -> assertThat(notice.type()).isEqualTo(ChairmanNoticeType.REPLACED),
                            () -> assertThat(notice.activeSessionId()).isEqualTo("tab-b")
                    ));
        }

        @Test
        void 새_사회자가_공유를_시작하면_이전_사회자의_버전_기준을_초기화한다() {
            sharingService.startChairman(ROOM_ID, "tab-a", "simp-1");
            sharingService.share(ROOM_ID, "tab-a", normalEvent(TimerEventType.PLAY, 200L));
            sharingService.startChairman(ROOM_ID, "tab-b", "simp-2");

            sharingService.share(ROOM_ID, "tab-b", normalEvent(TimerEventType.PLAY, 100L));

            assertThat(sentResponses(2)).extracting(SharingResponse::version).containsExactly(200L, 100L);
        }

        @Test
        void 공유를_시작하지_않은_세션의_이벤트는_중계하지_않고_활성_사회자로_등록하지도_않는다() {
            sharingService.share(ROOM_ID, "tab-a", normalEvent(TimerEventType.PLAY, 1L));

            assertAll(
                    () -> verify(messagingTemplate, never()).convertAndSend(eq("/room/" + ROOM_ID), any(Object.class)),
                    () -> assertThat(chairmanSessionRegistry.hasActiveChairman(ROOM_ID)).isFalse()
            );
        }

        @Test
        void 다른_사회자가_공유_중일_때_등록되지_않은_세션이_이벤트를_보내면_권한을_넘겨받지_못한다() {
            sharingService.startChairman(ROOM_ID, "tab-a", "simp-1");

            sharingService.share(ROOM_ID, "tab-b", normalEvent(TimerEventType.PLAY, 1L));

            assertAll(
                    () -> verify(messagingTemplate, never()).convertAndSend(eq("/room/" + ROOM_ID), any(Object.class)),
                    () -> assertThat(chairmanSessionRegistry.isActive(ROOM_ID, "tab-a")).isTrue()
            );
        }
    }

    @Nested
    class StartChairman {

        @Test
        void 사회자가_공유를_시작하면_종료된_룸을_다시_진행_상태로_되돌린다() {
            sharingRoomRegistry.markFinished(ROOM_ID);

            sharingService.startChairman(ROOM_ID, CHAIRMAN, SIMP_SESSION);

            assertThat(sharingRoomRegistry.isFinished(ROOM_ID)).isFalse();
        }

        @Test
        void 밀려난_사회자가_다시_공유를_시작해도_종료된_룸을_되돌리지_않는다() {
            sharingService.startChairman(ROOM_ID, "tab-a", "simp-1");
            sharingService.startChairman(ROOM_ID, "tab-b", "simp-2");
            sharingRoomRegistry.markFinished(ROOM_ID);

            sharingService.startChairman(ROOM_ID, "tab-a", "simp-3");

            assertAll(
                    () -> assertThat(sharingRoomRegistry.isFinished(ROOM_ID)).isTrue(),
                    () -> assertThat(chairmanSessionRegistry.isActive(ROOM_ID, "tab-b")).isTrue()
            );
        }

        @Test
        void 다른_사회자가_공유를_시작하면_사회자_채널로_새_활성_사회자를_알린다() {
            sharingService.startChairman(ROOM_ID, "tab-a", "simp-1");

            sharingService.startChairman(ROOM_ID, "tab-b", "simp-2");

            ChairmanSharingRequest notice = sentChairmanNotices(1).get(0);
            assertAll(
                    () -> assertThat(notice.type()).isEqualTo(ChairmanNoticeType.REPLACED),
                    () -> assertThat(notice.activeSessionId()).isEqualTo("tab-b")
            );
        }

        @Test
        void 같은_사회자가_다시_공유를_시작하면_알리지_않는다() {
            sharingService.startChairman(ROOM_ID, CHAIRMAN, "simp-1");

            sharingService.startChairman(ROOM_ID, CHAIRMAN, "simp-2");

            verify(messagingTemplate, never()).convertAndSend(eq("/chairman/" + ROOM_ID), any(Object.class));
        }
    }

    @Nested
    class JoinAudienceWithSnapshot {

        @BeforeEach
        void startChairman() {
            sharingService.startChairman(ROOM_ID, CHAIRMAN, SIMP_SESSION);
        }

        @Test
        void 직전_현재_상태가_있으면_흐른_시간을_반영해_새_청중의_구독에만_보내고_사회자에게도_요청한다() {
            sharingService.share(ROOM_ID, CHAIRMAN, normalEvent(TimerEventType.SYNC, 1L));
            clock.advance(Duration.ofSeconds(3));

            sharingService.joinAudience(ROOM_ID, AUDIENCE_SESSION, AUDIENCE_SUBSCRIPTION);

            SharingResponse snapshot = sentSnapshots(1).get(0);
            assertAll(
                    () -> assertThat(sentResponses(1)).hasSize(1),
                    () -> assertThat(snapshot.eventType()).isEqualTo(TimerEventType.SYNC),
                    () -> assertThat(snapshot.version()).isEqualTo(1L),
                    () -> assertThat(snapshot.serverTime()).isEqualTo(clock.millis()),
                    () -> assertThat(snapshot.data().remainingTime()).isEqualTo(27L),
                    () -> assertThat(snapshot.data().isRunning()).isTrue(),
                    () -> assertThat(sentChairmanNotices(1).get(0)).isEqualTo(ChairmanSharingRequest.syncRequest(ROOM_ID))
            );
        }

        @Test
        void 온전히_흐른_초만_남은_시간에서_빼고_서버_시각은_그만큼_지난_시각으로_담는다() {
            sharingService.share(ROOM_ID, CHAIRMAN, normalEvent(TimerEventType.SYNC, 1L));
            long relayedAt = clock.millis();
            clock.advance(Duration.ofMillis(2_900));

            sharingService.joinAudience(ROOM_ID, AUDIENCE_SESSION, AUDIENCE_SUBSCRIPTION);

            SharingResponse snapshot = sentSnapshots(1).get(0);
            assertAll(
                    () -> assertThat(snapshot.data().remainingTime()).isEqualTo(28L),
                    () -> assertThat(snapshot.serverTime()).isEqualTo(relayedAt + 2_000L)
            );
        }

        @Test
        void 정지_상태의_현재_상태는_시간이_흘러도_그대로_보낸다() {
            sharingService.share(ROOM_ID, CHAIRMAN, new SharingRequest(
                    TimerEventType.SYNC,
                    1L,
                    new TimerEventInfoRequest(CustomizeBoxType.NORMAL, null, 0, 30, false, null, null)
            ));
            clock.advance(Duration.ofSeconds(3));

            sharingService.joinAudience(ROOM_ID, AUDIENCE_SESSION, AUDIENCE_SUBSCRIPTION);

            assertThat(sentSnapshots(1).get(0).data().remainingTime()).isEqualTo(30L);
        }

        @Test
        void 현재_상태_뒤에_상태를_바꾸는_이벤트를_중계했으면_보내지_않는다() {
            sharingService.share(ROOM_ID, CHAIRMAN, normalEvent(TimerEventType.SYNC, 1L));
            sharingService.share(ROOM_ID, CHAIRMAN, normalEvent(TimerEventType.STOP, 2L));

            sharingService.joinAudience(ROOM_ID, AUDIENCE_SESSION, AUDIENCE_SUBSCRIPTION);

            sentSnapshots(0);
        }

        @Test
        void 녹음_참여_이벤트는_타이머_상태를_바꾸지_않으므로_현재_상태를_유지한다() {
            sharingService.share(ROOM_ID, CHAIRMAN, normalEvent(TimerEventType.SYNC, 1L));
            sharingService.share(ROOM_ID, CHAIRMAN, new SharingRequest(
                    TimerEventType.RECORDING_OPENED, 2L, null, new RecordingJoinRequest("session-key", "join-code")));

            sharingService.joinAudience(ROOM_ID, AUDIENCE_SESSION, AUDIENCE_SUBSCRIPTION);

            assertThat(sentSnapshots(1).get(0).version()).isEqualTo(1L);
        }

        @Test
        void 타이머_상태를_바꾸는_이벤트의_중계에_실패해도_이전_현재_상태를_지운다() {
            sharingService.share(ROOM_ID, CHAIRMAN, normalEvent(TimerEventType.SYNC, 1L));
            doThrow(new IllegalStateException("broker failure")).when(messagingTemplate).convertAndSend(
                    eq("/room/" + ROOM_ID),
                    argThat((SharingResponse response) -> response.eventType() == TimerEventType.STOP)
            );

            assertThatThrownBy(() -> sharingService.share(ROOM_ID, CHAIRMAN, normalEvent(TimerEventType.STOP, 2L)))
                    .isInstanceOf(IllegalStateException.class);
            assertThat(sharingRoomRegistry.findSnapshot(ROOM_ID)).isEmpty();
        }

        @Test
        void 현재_상태는_중계_응답의_서버_시각과_같은_시각으로_보관한다() {
            sharingService.share(ROOM_ID, CHAIRMAN, normalEvent(TimerEventType.SYNC, 1L));

            assertThat(sharingRoomRegistry.findSnapshot(ROOM_ID).orElseThrow().relayedAt().toEpochMilli())
                    .isEqualTo(sentResponses(1).get(0).serverTime());
        }

        @Test
        void 새_사회자가_공유를_시작하면_이전_사회자의_현재_상태를_보내지_않는다() {
            sharingService.share(ROOM_ID, CHAIRMAN, normalEvent(TimerEventType.SYNC, 1L));
            sharingService.startChairman(ROOM_ID, "tab-b", "simp-2");

            sharingService.joinAudience(ROOM_ID, AUDIENCE_SESSION, AUDIENCE_SUBSCRIPTION);

            sentSnapshots(0);
        }

        @Test
        void 유지_시간이_지난_현재_상태는_보내지_않는다() {
            sharingService.share(ROOM_ID, CHAIRMAN, normalEvent(TimerEventType.SYNC, 1L));
            clock.advance(SharingRoomRegistry.SNAPSHOT_MAX_AGE);

            sharingService.joinAudience(ROOM_ID, AUDIENCE_SESSION, AUDIENCE_SUBSCRIPTION);

            assertAll(
                    () -> sentSnapshots(0),
                    () -> assertThat(sentChairmanNotices(1)).hasSize(1)
            );
        }

        @Test
        void 활성_사회자가_없으면_현재_상태_대신_사회자_부재를_알린다() {
            sharingService.share(ROOM_ID, CHAIRMAN, normalEvent(TimerEventType.SYNC, 1L));
            sharingService.leave(SIMP_SESSION);

            sharingService.joinAudience(ROOM_ID, AUDIENCE_SESSION, AUDIENCE_SUBSCRIPTION);

            assertAll(
                    () -> sentSnapshots(0),
                    () -> assertThat(sentResponses(2)).extracting(SharingResponse::eventType)
                            .containsExactly(TimerEventType.SYNC, TimerEventType.CHAIRMAN_ABSENT)
            );
        }

        @Test
        void 상태_공유_요청_간격_안에_입장한_청중에게도_현재_상태를_보낸다() {
            sharingService.share(ROOM_ID, CHAIRMAN, normalEvent(TimerEventType.SYNC, 1L));

            sharingService.joinAudience(ROOM_ID, AUDIENCE_SESSION, AUDIENCE_SUBSCRIPTION);
            sharingService.joinAudience(ROOM_ID, AUDIENCE_SESSION, AUDIENCE_SUBSCRIPTION);

            assertAll(
                    () -> assertThat(sentSnapshots(2)).extracting(SharingResponse::version)
                            .containsExactly(1L, 1L),
                    () -> assertThat(sentResponses(1)).hasSize(1),
                    () -> assertThat(sentChairmanNotices(1)).hasSize(1)
            );
        }

        @Test
        void 현재_상태를_보내지_못해도_사회자에게_상태_공유를_요청한다() {
            sharingService.share(ROOM_ID, CHAIRMAN, normalEvent(TimerEventType.SYNC, 1L));
            doThrow(new IllegalStateException("send failure")).when(subscriptionMessageSender)
                    .send(anyString(), anyString(), anyString(), any());

            sharingService.joinAudience(ROOM_ID, AUDIENCE_SESSION, AUDIENCE_SUBSCRIPTION);

            assertThat(sentChairmanNotices(1).get(0)).isEqualTo(ChairmanSharingRequest.syncRequest(ROOM_ID));
        }

        @Test
        void 버전이_없는_현재_상태는_도착_순서를_가릴_수_없으므로_보내지_않는다() {
            sharingService.share(ROOM_ID, CHAIRMAN, new SharingRequest(
                    TimerEventType.SYNC,
                    null,
                    new TimerEventInfoRequest(CustomizeBoxType.NORMAL, null, 0, 30, true, null, null)
            ));

            sharingService.joinAudience(ROOM_ID, AUDIENCE_SESSION, AUDIENCE_SUBSCRIPTION);

            assertAll(
                    () -> sentSnapshots(0),
                    () -> assertThat(sentChairmanNotices(1)).hasSize(1)
            );
        }

        @Test
        void 사회자_확인_뒤_보내기_전에_사회자_연결이_끊기면_현재_상태를_보내지_않는다() {
            ChairmanSessionRegistry releasingRegistry = new ChairmanSessionRegistry(clock) {
                private boolean released;

                @Override
                public synchronized boolean hasActiveChairman(long roomId) {
                    boolean active = super.hasActiveChairman(roomId);
                    if (active && !released) {
                        released = true;
                        release(SIMP_SESSION); // 입장 처리의 첫 확인 직후 사회자 연결이 끊긴 상황
                    }
                    return active;
                }
            };
            SharingService service = new SharingService(sharingRoomRegistry, releasingRegistry, sharingLogService,
                    messagingTemplate, subscriptionMessageSender, clock);
            service.startChairman(ROOM_ID, CHAIRMAN, SIMP_SESSION);
            service.share(ROOM_ID, CHAIRMAN, normalEvent(TimerEventType.SYNC, 1L));

            service.joinAudience(ROOM_ID, AUDIENCE_SESSION, AUDIENCE_SUBSCRIPTION);

            sentSnapshots(0);
        }

        @Test
        void 구독_식별자를_알_수_없으면_현재_상태를_보내지_않고_사회자에게만_요청한다() {
            sharingService.share(ROOM_ID, CHAIRMAN, normalEvent(TimerEventType.SYNC, 1L));

            sharingService.joinAudience(ROOM_ID, AUDIENCE_SESSION, null);

            assertAll(
                    () -> verify(subscriptionMessageSender, never()).send(any(), any(), any(), any()),
                    () -> assertThat(sentChairmanNotices(1)).hasSize(1)
            );
        }
    }

    @Nested
    class JoinAudience {

        @Test
        void 종료된_룸이면_청중에게_토론_종료를_알린다() {
            sharingService.startChairman(ROOM_ID, CHAIRMAN, SIMP_SESSION);
            sharingRoomRegistry.markFinished(ROOM_ID);

            sharingService.joinAudience(ROOM_ID, AUDIENCE_SESSION, AUDIENCE_SUBSCRIPTION);

            assertThat(sentResponses(1).get(0).eventType()).isEqualTo(TimerEventType.FINISHED);
        }

        @Test
        void 중단된_룸이면_청중에게_공유_중단을_알린다() {
            sharingService.startChairman(ROOM_ID, CHAIRMAN, SIMP_SESSION);
            sharingRoomRegistry.markAborted(ROOM_ID);

            sharingService.joinAudience(ROOM_ID, AUDIENCE_SESSION, AUDIENCE_SUBSCRIPTION);

            SharingResponse response = sentResponses(1).get(0);
            assertAll(
                    () -> assertThat(response.eventType()).isEqualTo(TimerEventType.ABORT),
                    () -> assertThat(response.data()).isNull(),
                    () -> verify(messagingTemplate, never()).convertAndSend(eq("/chairman/" + ROOM_ID), any(Object.class))
            );
        }

        @Test
        void 사회자가_중단하고_연결을_끊어도_유지_시간_안에_입장한_청중에게는_공유_중단을_알린다() {
            sharingService.startChairman(ROOM_ID, CHAIRMAN, SIMP_SESSION);
            sharingService.share(ROOM_ID, CHAIRMAN, new SharingRequest(TimerEventType.ABORT, 1L, null));
            sharingService.leave(SIMP_SESSION);
            clock.advance(SharingRoomRegistry.FINISHED_TTL.minusSeconds(1));

            sharingService.joinAudience(ROOM_ID, AUDIENCE_SESSION, AUDIENCE_SUBSCRIPTION);

            assertThat(sentResponses(2)).extracting(SharingResponse::eventType)
                    .containsExactly(TimerEventType.ABORT, TimerEventType.ABORT);
        }

        @Test
        void 중단_유지_시간이_지난_룸에_사회자보다_먼저_입장하면_청중에게_사회자_부재를_알린다() {
            sharingService.startChairman(ROOM_ID, CHAIRMAN, SIMP_SESSION);
            sharingRoomRegistry.markAborted(ROOM_ID);
            sharingService.leave(SIMP_SESSION);
            clock.advance(SharingRoomRegistry.FINISHED_TTL);

            sharingService.joinAudience(ROOM_ID, AUDIENCE_SESSION, AUDIENCE_SUBSCRIPTION);

            assertThat(sentResponses(1).get(0).eventType()).isEqualTo(TimerEventType.CHAIRMAN_ABSENT);
        }

        @Test
        void 종료_유지_시간이_지난_룸에_사회자보다_먼저_입장하면_청중에게_사회자_부재를_알린다() {
            sharingService.startChairman(ROOM_ID, CHAIRMAN, SIMP_SESSION);
            sharingRoomRegistry.markFinished(ROOM_ID);
            sharingService.leave(SIMP_SESSION);
            clock.advance(SharingRoomRegistry.FINISHED_TTL);

            sharingService.joinAudience(ROOM_ID, AUDIENCE_SESSION, AUDIENCE_SUBSCRIPTION);

            assertThat(sentResponses(1).get(0).eventType()).isEqualTo(TimerEventType.CHAIRMAN_ABSENT);
        }

        @Test
        void 활성_사회자가_없으면_청중에게_사회자_부재를_알린다() {
            sharingService.joinAudience(ROOM_ID, AUDIENCE_SESSION, AUDIENCE_SUBSCRIPTION);

            SharingResponse response = sentResponses(1).get(0);
            assertAll(
                    () -> assertThat(response.eventType()).isEqualTo(TimerEventType.CHAIRMAN_ABSENT),
                    () -> assertThat(response.version()).isNull(),
                    () -> assertThat(response.data()).isNull()
            );
        }

        @Test
        void 사회자의_연결이_끊겼으면_청중에게_사회자_부재를_알린다() {
            sharingService.startChairman(ROOM_ID, CHAIRMAN, SIMP_SESSION);
            sharingService.leave(SIMP_SESSION);

            sharingService.joinAudience(ROOM_ID, AUDIENCE_SESSION, AUDIENCE_SUBSCRIPTION);

            assertThat(sentResponses(1).get(0).eventType()).isEqualTo(TimerEventType.CHAIRMAN_ABSENT);
        }

        @Test
        void 활성_사회자가_있으면_사회자에게_상태_공유를_요청한다() {
            sharingService.startChairman(ROOM_ID, CHAIRMAN, SIMP_SESSION);

            sharingService.joinAudience(ROOM_ID, AUDIENCE_SESSION, AUDIENCE_SUBSCRIPTION);

            ChairmanSharingRequest notice = sentChairmanNotices(1).get(0);
            assertAll(
                    () -> assertThat(notice.type()).isEqualTo(ChairmanNoticeType.SYNC_REQUEST),
                    () -> assertThat(notice.roomId()).isEqualTo(ROOM_ID),
                    () -> verify(messagingTemplate, never()).convertAndSend(eq("/room/" + ROOM_ID), any(Object.class))
            );
        }

        @Test
        void 최소_간격_안에_다시_입장하면_상태_공유를_요청하지_않는다() {
            sharingService.startChairman(ROOM_ID, CHAIRMAN, SIMP_SESSION);

            sharingService.joinAudience(ROOM_ID, AUDIENCE_SESSION, AUDIENCE_SUBSCRIPTION);
            clock.advance(SharingRoomRegistry.SYNC_REQUEST_INTERVAL.minusMillis(1));
            sharingService.joinAudience(ROOM_ID, AUDIENCE_SESSION, AUDIENCE_SUBSCRIPTION);

            assertThat(sentChairmanNotices(1)).hasSize(1);
        }

        @Test
        void 최소_간격이_지난_뒤_입장하면_상태_공유를_다시_요청한다() {
            sharingService.startChairman(ROOM_ID, CHAIRMAN, SIMP_SESSION);

            sharingService.joinAudience(ROOM_ID, AUDIENCE_SESSION, AUDIENCE_SUBSCRIPTION);
            clock.advance(SharingRoomRegistry.SYNC_REQUEST_INTERVAL);
            sharingService.joinAudience(ROOM_ID, AUDIENCE_SESSION, AUDIENCE_SUBSCRIPTION);

            assertThat(sentChairmanNotices(2))
                    .allMatch(notice -> notice.type() == ChairmanNoticeType.SYNC_REQUEST);
        }
    }

    @Nested
    class SharingLog {

        @Test
        void 사회자가_공유를_시작하면_공유_기록을_시작한다() {
            sharingService.startChairman(ROOM_ID, CHAIRMAN, SIMP_SESSION);

            verify(sharingLogService).start(ROOM_ID);
        }

        @Test
        void 밀려난_사회자가_다시_공유를_시작하면_공유_기록을_시작하지_않는다() {
            sharingService.startChairman(ROOM_ID, "tab-a", "simp-1");
            sharingService.startChairman(ROOM_ID, "tab-b", "simp-2");

            sharingService.startChairman(ROOM_ID, "tab-a", "simp-3");

            verify(sharingLogService, times(2)).start(ROOM_ID);
        }

        @Test
        void 종료_이벤트를_중계하면_공유_기록을_종료한다() {
            sharingService.startChairman(ROOM_ID, CHAIRMAN, SIMP_SESSION);

            sharingService.share(ROOM_ID, CHAIRMAN, new SharingRequest(TimerEventType.FINISHED, 1L, null));

            verify(sharingLogService).finish(ROOM_ID);
        }

        @Test
        void 중단_이벤트를_중계하면_공유_기록을_중단한다() {
            sharingService.startChairman(ROOM_ID, CHAIRMAN, SIMP_SESSION);

            sharingService.share(ROOM_ID, CHAIRMAN, new SharingRequest(TimerEventType.ABORT, 1L, null));

            assertAll(
                    () -> verify(sharingLogService).abort(ROOM_ID),
                    () -> verify(sharingLogService, never()).finish(ROOM_ID),
                    () -> verify(sharingLogService, never()).recordEvent(eq(ROOM_ID), any())
            );
        }

        @Test
        void 중단_기록에_실패해도_중단_이벤트를_중계한다() {
            sharingService.startChairman(ROOM_ID, CHAIRMAN, SIMP_SESSION);
            doThrow(new IllegalStateException("db down"))
                    .when(sharingLogService).abort(ROOM_ID);

            sharingService.share(ROOM_ID, CHAIRMAN, new SharingRequest(TimerEventType.ABORT, 1L, null));

            assertThat(sentResponses(1)).extracting(SharingResponse::eventType)
                    .containsExactly(TimerEventType.ABORT);
        }

        @Test
        void 종료가_아닌_이벤트를_중계하면_진행_순서를_기록한다() {
            sharingService.startChairman(ROOM_ID, CHAIRMAN, SIMP_SESSION);

            sharingService.share(ROOM_ID, CHAIRMAN, normalEvent(TimerEventType.NEXT, 1L));

            assertAll(
                    () -> verify(sharingLogService).recordEvent(eq(ROOM_ID), any()),
                    () -> verify(sharingLogService, never()).finish(ROOM_ID)
            );
        }

        @Test
        void 중계하지_않은_이벤트는_기록하지_않는다() {
            sharingService.startChairman(ROOM_ID, CHAIRMAN, SIMP_SESSION);
            sharingService.share(ROOM_ID, CHAIRMAN, normalEvent(TimerEventType.PLAY, 2L));

            sharingService.share(ROOM_ID, CHAIRMAN, new SharingRequest(TimerEventType.FINISHED, 1L, null));

            verify(sharingLogService, never()).finish(ROOM_ID);
        }

        @Test
        void 공유_기록에_실패해도_이벤트를_중계한다() {
            sharingService.startChairman(ROOM_ID, CHAIRMAN, SIMP_SESSION);
            doThrow(new IllegalStateException("db down"))
                    .when(sharingLogService).finish(ROOM_ID);

            sharingService.share(ROOM_ID, CHAIRMAN, new SharingRequest(TimerEventType.FINISHED, 1L, null));

            assertThat(sentResponses(1)).extracting(SharingResponse::eventType)
                    .containsExactly(TimerEventType.FINISHED);
        }

        @Test
        void 청중이_입장하면_청중_수를_기록한다() {
            sharingService.startChairman(ROOM_ID, CHAIRMAN, SIMP_SESSION);

            sharingService.joinAudience(ROOM_ID, AUDIENCE_SESSION, AUDIENCE_SUBSCRIPTION);

            verify(sharingLogService).joinAudience(ROOM_ID);
        }

        @Test
        void 종료된_룸에_입장한_청중은_기록하지_않는다() {
            sharingRoomRegistry.markFinished(ROOM_ID);

            sharingService.joinAudience(ROOM_ID, AUDIENCE_SESSION, AUDIENCE_SUBSCRIPTION);

            verify(sharingLogService, never()).joinAudience(ROOM_ID);
        }

        @Test
        void 중단된_룸에_입장한_청중은_기록하지_않는다() {
            sharingRoomRegistry.markAborted(ROOM_ID);

            sharingService.joinAudience(ROOM_ID, AUDIENCE_SESSION, AUDIENCE_SUBSCRIPTION);

            verify(sharingLogService, never()).joinAudience(ROOM_ID);
        }

        @Test
        void 활성_사회자의_연결이_끊기면_공유_기록에_알린다() {
            sharingService.startChairman(ROOM_ID, CHAIRMAN, SIMP_SESSION);

            sharingService.leave(SIMP_SESSION);

            verify(sharingLogService).disconnect(ROOM_ID);
        }

        @Test
        void 사회자가_아닌_연결이_끊기면_공유_기록에_알리지_않는다() {
            sharingService.startChairman(ROOM_ID, CHAIRMAN, SIMP_SESSION);

            sharingService.leave("audience-simp");

            verify(sharingLogService, never()).disconnect(ROOM_ID);
        }
    }

    private static class MutableClock extends Clock {

        private Instant instant;

        private MutableClock(Instant instant) {
            this.instant = instant;
        }

        private void advance(Duration duration) {
            instant = instant.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
