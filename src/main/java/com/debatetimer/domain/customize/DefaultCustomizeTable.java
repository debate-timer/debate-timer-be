package com.debatetimer.domain.customize;

import com.debatetimer.domain.member.Member;
import java.time.LocalDateTime;
import java.util.List;

// 처음 가입한 회원에게 제공하는 기본 토론 시간표
public final class DefaultCustomizeTable {

    public static final String NAME = "나의 시간표";
    public static final String AGENDA = "나의 토론 주제";
    public static final String PROS_TEAM_NAME = "찬성";
    public static final String CONS_TEAM_NAME = "반대";
    public static final boolean WARNING_BELL = false;
    public static final boolean FINISH_BELL = false;

    // TIME_BOXES보다 먼저 초기화되어야 하므로 위에 선언한다
    private static final int SPEECH_TIME = 180;
    private static final Bell FINISH_ALERT_BELL = new Bell(BellType.BEFORE_END, 0, 2);

    public static final List<CustomizeTimeBox> TIME_BOXES = List.of(
            normalTimeBox(Stance.PROS, "입론", "1번"),
            normalTimeBox(Stance.CONS, "입론", "1번"),
            normalTimeBox(Stance.PROS, "반론", "2번"),
            normalTimeBox(Stance.CONS, "반론", "2번"),
            new TimeBasedTimeBox(Stance.NEUTRAL, "자유토론", "2번", 420, 120),
            normalTimeBox(Stance.PROS, "최종 발언", "3번"),
            normalTimeBox(Stance.CONS, "최종 발언", "3번")
    );

    private DefaultCustomizeTable() {
    }

    public static CustomizeTable createTable(Member member) {
        return new CustomizeTable(member, NAME, AGENDA, PROS_TEAM_NAME, CONS_TEAM_NAME,
                WARNING_BELL, FINISH_BELL, LocalDateTime.now());
    }

    private static NormalTimeBox normalTimeBox(Stance stance, String speechType, String speaker) {
        return new NormalTimeBox(stance, speechType, speaker, SPEECH_TIME, List.of(FINISH_ALERT_BELL));
    }
}
