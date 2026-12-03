package com.debatetimer.exception.errorcode;

import com.debatetimer.domain.customize.Agenda;
import com.debatetimer.domain.customize.Bell;
import com.debatetimer.domain.customize.TableName;
import com.debatetimer.domain.customize.TeamName;
import com.debatetimer.domain.member.MemberSettings;
import com.debatetimer.domain.member.TimerControl;
import com.debatetimer.domain.organization.OrganizationIcon;
import com.debatetimer.domain.stats.StatPeriod;
import com.debatetimer.entity.customize.CustomizeTimeBoxEntity;
import com.debatetimer.service.admin.AdminTableService;
import com.debatetimer.service.admin.SharingStatsService;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public enum ClientErrorCode implements ResponseErrorCode {

    INVALID_TABLE_NAME_LENGTH(
            HttpStatus.BAD_REQUEST,
            "테이블 이름은 1자 이상 %d자 이하여야 합니다".formatted(TableName.NAME_MAX_LENGTH)
    ),
    INVALID_TABLE_NAME_FORM(
            HttpStatus.BAD_REQUEST,
            "테이블 이름에 이모지를 넣을 수 없습니다"
    ),
    INVALID_TABLE_TIME(HttpStatus.BAD_REQUEST, "시간은 양수만 가능합니다"),

    INVALID_TIME_BOX_SEQUENCE(HttpStatus.BAD_REQUEST, "순서는 양수만 가능합니다"),
    INVALID_TIME_BOX_SPEAKER(HttpStatus.BAD_REQUEST, "발표자 번호는 양수만 가능합니다"),
    INVALID_TIME_BOX_TIME(HttpStatus.BAD_REQUEST, "시간은 양수만 가능합니다"),
    INVALID_TIME_BOX_STANCE(HttpStatus.BAD_REQUEST, "타임박스 유형과 일치하지 않는 입장입니다."),
    INVALID_TIME_BOX_FORMAT(HttpStatus.BAD_REQUEST, "타임박스 유형과 일치하지 않는 형식입니다"),
    INVALID_TIME_BASED_TIME(HttpStatus.BAD_REQUEST, "팀 발언 시간은 개인 발언 시간보다 길어야합니다"),
    INVALID_TIME_BOX_SPEECH_TYPE_LENGTH(
            HttpStatus.BAD_REQUEST,
            "발언 유형 이름은 1자 이상 %d자 이하여야 합니다.".formatted(CustomizeTimeBoxEntity.SPEECH_TYPE_MAX_LENGTH)
    ),
    INVALID_TIME_BOX_SPEAKER_LENGTH(
            HttpStatus.BAD_REQUEST,
            "발언자 이름은 1자 이상 %d자 이하여야 합니다.".formatted(CustomizeTimeBoxEntity.SPEAKER_MAX_LENGTH)
    ),
    INVALID_TEAM_NAME_LENGTH(
            HttpStatus.BAD_REQUEST,
            "팀 이름은 1자 이상 %d자 이하여야 합니다.".formatted(TeamName.NAME_MAX_LENGTH)
    ),
    INVALID_TEAM_NAME_FORM(
            HttpStatus.BAD_REQUEST,
            "팀 이름에 이모지를 넣을 수 없습니다"
    ),
    INVALID_AGENDA_LENGTH(
            HttpStatus.BAD_REQUEST,
            "토론 주제는 1자 이상 %d자 이하여야 합니다.".formatted(Agenda.AGENDA_MAX_LENGTH)
    ),

    INVALID_POLL_PARTICIPANT_NAME(HttpStatus.BAD_REQUEST, "잘못된 투표자 이름입니다"),
    INVALID_POLL_PARTICIPANT_CODE(HttpStatus.BAD_REQUEST, "잘못된 투표참여 코드입니다"),
    ALREADY_DONE_POLL(HttpStatus.BAD_REQUEST, "이미 완료된 투표 입니다"),
    ALREADY_VOTED_PARTICIPANT(HttpStatus.BAD_REQUEST, "이미 참여한 투표자 입니다"),

    INVALID_ROOM_ID(HttpStatus.BAD_REQUEST, "잘못된 roomId 값입니다"),
    CHAIRMAN_SESSION_REQUIRED(HttpStatus.BAD_REQUEST, "사회자 세션 식별자가 필요합니다"),

    TABLE_NOT_FOUND(HttpStatus.NOT_FOUND, "토론 테이블을 찾을 수 없습니다."),
    NOT_TABLE_OWNER(HttpStatus.FORBIDDEN, "테이블을 소유한 회원이 아닙니다."),
    POLL_NOT_FOUND(HttpStatus.NOT_FOUND, "투표를 찾을 수 없습니다."),
    SHARING_LOG_NOT_FOUND(HttpStatus.NOT_FOUND, "공유 기록을 찾을 수 없습니다."),
    TRANSCRIPT_NOT_FOUND(HttpStatus.NOT_FOUND, "토론 기록을 찾을 수 없습니다."),
    EMPTY_TRANSCRIPT(HttpStatus.BAD_REQUEST, "기록된 발언이 없습니다."),
    EMPTY_AUDIO(HttpStatus.BAD_REQUEST, "전사할 오디오가 비어 있습니다."),
    STT_TOO_MANY_REQUESTS(HttpStatus.TOO_MANY_REQUESTS, "음성 인식 요청이 많습니다. 잠시 후 다시 시도해 주세요."),
    RECORDING_V2_DISABLED(HttpStatus.NOT_FOUND, "사용할 수 없는 기능입니다."),
    RECORDING_SESSION_NOT_FOUND(HttpStatus.NOT_FOUND, "녹음 세션을 찾을 수 없습니다."),
    RECORDING_SESSION_CLOSED(HttpStatus.CONFLICT, "이미 끝난 녹음 세션입니다."),
    INVALID_RECORDING_JOIN_CODE(HttpStatus.FORBIDDEN, "녹음 참가 코드가 올바르지 않습니다."),
    INVALID_RECORDING_DEVICE(HttpStatus.FORBIDDEN, "녹음에 참가한 기기가 아닙니다."),
    RECORDING_DEVICE_LIMIT_EXCEEDED(HttpStatus.CONFLICT, "녹음에 참가할 수 있는 기기 수를 넘었습니다."),
    INVALID_RECORDING_TURN(HttpStatus.BAD_REQUEST, "잘못된 녹음 턴 정보입니다."),
    RECORDING_TURN_CLOSED(HttpStatus.CONFLICT, "이미 마감된 녹음 턴입니다."),
    RECORDING_BUSY(HttpStatus.TOO_MANY_REQUESTS, "녹음 업로드가 많습니다. 잠시 후 다시 시도해 주세요."),
    UNAUTHORIZED_MEMBER(HttpStatus.UNAUTHORIZED, "접근 권한이 없습니다"),
    FEATURE_NOT_ALLOWED(HttpStatus.FORBIDDEN, "사용 권한이 없는 기능입니다."),
    EXPIRED_TOKEN(HttpStatus.UNAUTHORIZED, "토큰 기한이 만료되었습니다"),

    MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "해당 회원이 존재하지 않습니다"),
    EMPTY_MEMBER_SETTINGS(HttpStatus.BAD_REQUEST, "변경할 설정 값이 없습니다"),
    INVALID_MEMBER_VOLUME(HttpStatus.BAD_REQUEST, "음량은 %.0f 이상 %.0f 이하여야 합니다"
            .formatted(MemberSettings.MIN_VOLUME, MemberSettings.MAX_VOLUME)),
    INVALID_TIMER_CONTROL_HIDE_DELAY(HttpStatus.BAD_REQUEST, "도크 자동 숨김 지연 시간은 %d 이상 %d 이하의 정수여야 합니다"
            .formatted(TimerControl.MIN_HIDE_DELAY, TimerControl.MAX_HIDE_DELAY)),
    ORGANIZATION_NOT_FOUND(HttpStatus.NOT_FOUND, "해당 단체가 존재하지 않습니다"),
    ORGANIZATION_TEMPLATE_NOT_FOUND(HttpStatus.NOT_FOUND, "해당 단체에 템플릿이 존재하지 않습니다"),
    INVALID_ICON_FILE(HttpStatus.BAD_REQUEST, "아이콘은 PNG, JPEG, WEBP 이미지만 %dMB 이하로 업로드할 수 있습니다"
            .formatted(OrganizationIcon.MAX_SIZE_BYTES / 1024 / 1024)),
    INVALID_ICON_NAME(HttpStatus.BAD_REQUEST, "아이콘 이름은 영문 소문자, 숫자, '_', '-'로 %d자 이하여야 합니다"
            .formatted(OrganizationIcon.MAX_NAME_LENGTH)),
    ICON_ALREADY_EXISTS(HttpStatus.CONFLICT, "같은 이름의 아이콘이 이미 있습니다"),

    INVALID_OAUTH_REQUEST(HttpStatus.BAD_REQUEST, "구글 OAuth 요청 파라미터 값이 잘못되었습니다."),

    FIELD_ERROR(HttpStatus.BAD_REQUEST, "입력이 잘못되었습니다."),
    URL_PARAMETER_ERROR(HttpStatus.BAD_REQUEST, "입력이 잘못되었습니다."),
    METHOD_ARGUMENT_TYPE_MISMATCH(HttpStatus.BAD_REQUEST, "입력한 값의 타입이 잘못되었습니다."),
    MISSING_REQUEST_PARAMETER(HttpStatus.BAD_REQUEST, "필수 요청 값이 누락되었습니다."),
    MESSAGE_NOT_READABLE(HttpStatus.BAD_REQUEST, "요청 본문을 읽을 수 없습니다."),
    NO_RESOURCE_FOUND(HttpStatus.NOT_FOUND, "요청한 리소스를 찾을 수 없습니다."),
    METHOD_NOT_SUPPORTED(HttpStatus.METHOD_NOT_ALLOWED, "허용되지 않은 메서드입니다."),
    MEDIA_TYPE_NOT_SUPPORTED(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "허용되지 않은 미디어 타입입니다."),
    ALREADY_DISCONNECTED(HttpStatus.BAD_REQUEST, "이미 클라이언트에서 요청이 종료되었습니다."),
    NO_COOKIE_FOUND(HttpStatus.BAD_REQUEST, "필수 쿠키 값이 존재하지 않습니다."),
    FILE_UPLOAD_ERROR(HttpStatus.BAD_REQUEST, "파일 업로드에 실패했습니다."),

    INVALID_BELL_TIME(HttpStatus.BAD_REQUEST, "벨 시간은 0 이상의 정수여야 합니다."),
    INVALID_BELL_COUNT(HttpStatus.BAD_REQUEST, "벨 카운트는 1 이상 %d 이하의 정수여야 합니다.".formatted(Bell.MAX_BELL_COUNT)),

    INVALID_NORMAL_TIMER_EVENT_DATA(HttpStatus.BAD_REQUEST, "잘못된 일반 타이머 이벤트 데이터입니다"),
    INVALID_TIME_BASED_TIMER_EVENT_DATA(HttpStatus.BAD_REQUEST, "잘못된 자유토론 타이머 이벤트 데이터입니다"),
    INVALID_TIMER_EVENT(HttpStatus.BAD_REQUEST, "잘못된 타이머 이벤트 데이터입니다"),
    INVALID_SYNC_TIMER_EVENT_DATA(HttpStatus.BAD_REQUEST, "잘못된 동기화 타이머 이벤트 데이터입니다"),
    VERSION_REQUIRED_TIMER_EVENT(HttpStatus.BAD_REQUEST, "버전이 필요한 타이머 이벤트입니다"),

    INVALID_ADMIN_PASSWORD(HttpStatus.UNAUTHORIZED, "어드민 비밀번호가 올바르지 않습니다"),
    INVALID_STATS_PERIOD(HttpStatus.BAD_REQUEST, "조회 기간은 시작일이 종료일보다 늦을 수 없고, 최대 %d일까지 조회할 수 있습니다"
            .formatted(SharingStatsService.MAX_PERIOD_DAYS)),
    INVALID_STATS_RANGE(HttpStatus.BAD_REQUEST, "조회 기간은 시작일이 종료일보다 늦을 수 없고, 최대 %d개 구간까지 조회할 수 있습니다"
            .formatted(StatPeriod.MAX_PERIOD_COUNT)),
    INVALID_PAGE_REQUEST(HttpStatus.BAD_REQUEST, "페이지는 0 이상, 페이지 크기는 1 이상 %d 이하여야 합니다"
            .formatted(AdminTableService.MAX_PAGE_SIZE)),
    ;

    private final HttpStatus status;
    private final String message;

    ClientErrorCode(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }
}
