package com.debatetimer.controller.member;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.springframework.restdocs.cookies.CookieDocumentation.cookieWithName;
import static org.springframework.restdocs.headers.HeaderDocumentation.headerWithName;
import static org.springframework.restdocs.payload.JsonFieldType.ARRAY;
import static org.springframework.restdocs.payload.JsonFieldType.BOOLEAN;
import static org.springframework.restdocs.payload.JsonFieldType.NUMBER;
import static org.springframework.restdocs.payload.JsonFieldType.OBJECT;
import static org.springframework.restdocs.payload.JsonFieldType.STRING;
import static org.springframework.restdocs.payload.PayloadDocumentation.fieldWithPath;

import com.debatetimer.controller.BaseDocumentTest;
import com.debatetimer.controller.RestDocumentationRequest;
import com.debatetimer.controller.RestDocumentationResponse;
import com.debatetimer.controller.Tag;
import com.debatetimer.domain.member.FeatureFlag;
import com.debatetimer.domain.member.Language;
import com.debatetimer.domain.member.TimerControlLayout;
import com.debatetimer.dto.member.MemberCreateRequest;
import com.debatetimer.dto.member.MemberCreateResponse;
import com.debatetimer.dto.member.MemberFeatureFlagsResponse;
import com.debatetimer.dto.member.MemberInfo;
import com.debatetimer.dto.member.MemberSettingsResponse;
import com.debatetimer.dto.member.MemberSettingsUpdateRequest;
import com.debatetimer.dto.member.TableResponse;
import com.debatetimer.dto.member.TableResponses;
import com.debatetimer.dto.member.TableType;
import com.debatetimer.dto.member.TimerControlResponse;
import com.debatetimer.dto.member.TimerControlUpdateRequest;
import com.debatetimer.exception.custom.DTClientErrorException;
import com.debatetimer.exception.errorcode.ClientErrorCode;
import io.restassured.http.ContentType;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.http.HttpHeaders;

public class MemberDocumentTest extends BaseDocumentTest {

    @Nested
    class CreateMember {

        private final RestDocumentationRequest requestDocument = request()
                .tag(Tag.MEMBER_API)
                .summary("멤버 생성")
                .description("신규 회원이면 `Accept-Language` 가 영어(`en`)로 시작할 때 언어 설정을 영어(`en`), 그 외에는 한국어(`ko`)로 만듭니다. 기존 회원의 설정은 바꾸지 않습니다.")
                .requestHeader(
                        headerWithName(HttpHeaders.ACCEPT_LANGUAGE).description("브라우저 언어").optional()
                )
                .requestBodyField(
                        fieldWithPath("code").type(STRING).description("인가 코드"),
                        fieldWithPath("redirectUrl").type(STRING).description("리다이렉트 URL")
                );

        private final RestDocumentationResponse responseDocument = response()
                .responseBodyField(
                        fieldWithPath("id").type(NUMBER).description("멤버 ID"),
                        fieldWithPath("email").type(STRING).description("멤버 이메일")
                );

        @Test
        void 회원_생성_및_로그인_성공() {
            MemberCreateRequest request = new MemberCreateRequest("dfsfgdsg", "http://localhost:3000");
            MemberInfo memberInfo = new MemberInfo(EXIST_MEMBER_EMAIL);
            MemberCreateResponse response = new MemberCreateResponse(EXIST_MEMBER_ID, EXIST_MEMBER_EMAIL);
            doReturn(memberInfo).when(authService).getMemberInfo(request);
            doReturn(response).when(memberService).createMember(memberInfo, Language.US_EN);
            doReturn(EXIST_MEMBER_TOKEN_RESPONSE).when(authManager).issueToken(memberInfo);
            doReturn(responseCookie(EXIST_MEMBER_REFRESH_TOKEN, 500)).when(cookieManager)
                    .createCookie(any(), any(), any());

            var document = document("member/create", 201).request(requestDocument).response(responseDocument).build();

            given(document)
                    .contentType(ContentType.JSON)
                    .header(HttpHeaders.ACCEPT_LANGUAGE, "en-US,en;q=0.9")
                    .body(request)
                    .when().post("/api/member")
                    .then().statusCode(201);
        }

        @EnumSource(value = ClientErrorCode.class, names = {"MEMBER_NOT_FOUND"}) // PR #160 병합 시 변경
        @ParameterizedTest
        void 회원_생성_및_로그인_실패(ClientErrorCode errorCode) {
            MemberCreateRequest request = new MemberCreateRequest("dfsfgdsg", "http://localhost:3000");
            doThrow(new DTClientErrorException(errorCode)).when(authService).getMemberInfo(request);

            var document = document("member/create", errorCode)
                    .request(requestDocument)
                    .response(ERROR_RESPONSE)
                    .build();

            given(document)
                    .contentType(ContentType.JSON)
                    .body(request)
                    .when().post("/api/member")
                    .then().statusCode(errorCode.getStatus().value());
        }
    }

    @Nested
    class GetSettings {

        private final RestDocumentationRequest requestDocument = request()
                .tag(Tag.MEMBER_API)
                .summary("회원 설정 조회")
                .description("""
                        로그인한 회원의 언어 · 음량 · 타이머 조작부 설정을 조회합니다. 접속 · 로그인 시 1회 조회합니다.
                        저장된 설정이 없는 회원은 기본값을 응답합니다. 비회원은 브라우저 저장소를 사용하므로 호출하지 않습니다.
                        - 신규 회원 기본값 : `ko` 또는 `en`(Accept-Language) / 0.5 / `DOCK`, 자동 숨김 꺼짐, 3초
                        - 기존 회원 마이그레이션 값 : `timerControl` 만 `CLASSIC`, 자동 숨김 꺼짐, 3초로 채웁니다. 언어 · 음량은 기존 저장값을 유지합니다.
                        - `timerControl` 과 하위 필드는 `layout` 이 `CLASSIC` 이어도 null 로 응답하지 않습니다.
                        """)
                .requestHeader(
                        headerWithName(HttpHeaders.AUTHORIZATION).description("액세스 토큰")
                );

        private final RestDocumentationResponse responseDocument = response().responseBodyField(
                fieldWithPath("language").type(STRING).description("언어 (ko : 한국어 / en : 영어)"),
                fieldWithPath("volume").type(NUMBER).description("음량 (0 ~ 1, 소수점 1자리)"),
                fieldWithPath("timerControl").type(OBJECT).description("타이머 조작부 설정"),
                fieldWithPath("timerControl.layout").type(STRING).description("레이아웃 (CLASSIC : 기존 UI / DOCK : 하단 도크 UI)"),
                fieldWithPath("timerControl.autoHide").type(BOOLEAN).description("도크 자동 숨김 여부"),
                fieldWithPath("timerControl.hideDelay").type(NUMBER).description("도크 자동 숨김 지연 시간(초, 1 ~ 5 정수)"));

        @Test
        void 회원_설정_조회_성공() {
            MemberSettingsResponse response = new MemberSettingsResponse(Language.KO_KR, new BigDecimal("0.5"),
                    new TimerControlResponse(TimerControlLayout.DOCK, false, 3));
            doReturn(response).when(memberService).getSettings(EXIST_MEMBER_ID);

            var document = document("member/settings/get", 200)
                    .request(requestDocument)
                    .response(responseDocument)
                    .build();

            given(document)
                    .headers(EXIST_MEMBER_HEADER)
                    .when().get("/api/member/settings")
                    .then().statusCode(200);
        }
    }

    @Nested
    class UpdateSettings {

        private final RestDocumentationRequest requestDocument = request()
                .tag(Tag.MEMBER_API)
                .summary("회원 설정 수정")
                .description("""
                        로그인한 회원의 언어 · 음량 · 타이머 조작부 설정을 수정합니다. 생략(null)한 값은 기존 값을 유지합니다.
                        - 사용자가 직접 언어를 선택했을 때만 호출합니다. 영어 링크로 접속했다는 이유만으로 호출하지 않습니다.
                        - 음량은 소수점 1자리로 반올림해 저장합니다. 슬라이더 연속 조작 시 debounce 후 호출을 권장합니다.
                        - `timerControl` 은 하위 필드 단위로 부분 수정합니다. 생략한 하위 필드는 기존 값을 유지합니다.
                        - 지원하지 않는 언어 · 레이아웃 값이면 `400 MESSAGE_NOT_READABLE` 을 응답합니다.
                        - 변경할 값이 하나도 없으면(`{}`, `{ "timerControl" : {} }` 포함) `400 EMPTY_MEMBER_SETTINGS` 를 응답합니다.
                        """)
                .requestHeader(
                        headerWithName(HttpHeaders.AUTHORIZATION).description("액세스 토큰")
                )
                .requestBodyField(
                        fieldWithPath("language").type(STRING).description("언어 (ko : 한국어 / en : 영어)").optional(),
                        fieldWithPath("volume").type(NUMBER).description("음량 (0 ~ 1)").optional(),
                        fieldWithPath("timerControl").type(OBJECT).description("타이머 조작부 설정").optional(),
                        fieldWithPath("timerControl.layout").type(STRING)
                                .description("레이아웃 (CLASSIC : 기존 UI / DOCK : 하단 도크 UI)").optional(),
                        fieldWithPath("timerControl.autoHide").type(BOOLEAN).description("도크 자동 숨김 여부").optional(),
                        fieldWithPath("timerControl.hideDelay").type(NUMBER)
                                .description("도크 자동 숨김 지연 시간(초, 1 ~ 5 정수)").optional()
                );

        private final RestDocumentationResponse responseDocument = response().responseBodyField(
                fieldWithPath("language").type(STRING).description("변경 후 언어 (ko / en)"),
                fieldWithPath("volume").type(NUMBER).description("변경 후 음량 (0 ~ 1, 소수점 1자리)"),
                fieldWithPath("timerControl").type(OBJECT).description("변경 후 타이머 조작부 설정"),
                fieldWithPath("timerControl.layout").type(STRING).description("변경 후 레이아웃 (CLASSIC / DOCK)"),
                fieldWithPath("timerControl.autoHide").type(BOOLEAN).description("변경 후 도크 자동 숨김 여부"),
                fieldWithPath("timerControl.hideDelay").type(NUMBER).description("변경 후 도크 자동 숨김 지연 시간(초)"));

        @Test
        void 회원_설정_수정_성공() {
            MemberSettingsUpdateRequest request = new MemberSettingsUpdateRequest(Language.US_EN, 0.5,
                    new TimerControlUpdateRequest(TimerControlLayout.DOCK, false, 3.0));
            MemberSettingsResponse response = new MemberSettingsResponse(Language.US_EN, new BigDecimal("0.5"),
                    new TimerControlResponse(TimerControlLayout.DOCK, false, 3));
            doReturn(response).when(memberService).updateSettings(EXIST_MEMBER_ID, request);

            var document = document("member/settings/patch", 200)
                    .request(requestDocument)
                    .response(responseDocument)
                    .build();

            given(document)
                    .contentType(ContentType.JSON)
                    .headers(EXIST_MEMBER_HEADER)
                    .body(request)
                    .when().patch("/api/member/settings")
                    .then().statusCode(200);
        }

        @EnumSource(value = ClientErrorCode.class, names = {
                "EMPTY_MEMBER_SETTINGS", "INVALID_MEMBER_VOLUME", "INVALID_TIMER_CONTROL_HIDE_DELAY"
        })
        @ParameterizedTest
        void 회원_설정_수정_실패(ClientErrorCode errorCode) {
            MemberSettingsUpdateRequest request = new MemberSettingsUpdateRequest(Language.US_EN, 1.5, null);
            doThrow(new DTClientErrorException(errorCode)).when(memberService)
                    .updateSettings(eq(EXIST_MEMBER_ID), any());

            var document = document("member/settings/patch", errorCode)
                    .request(requestDocument)
                    .response(ERROR_RESPONSE)
                    .build();

            given(document)
                    .contentType(ContentType.JSON)
                    .headers(EXIST_MEMBER_HEADER)
                    .body(request)
                    .when().patch("/api/member/settings")
                    .then().statusCode(errorCode.getStatus().value());
        }
    }

    @Nested
    class GetFeatureFlags {

        private final RestDocumentationRequest requestDocument = request()
                .tag(Tag.MEMBER_API)
                .summary("회원의 피쳐 플래그 조회")
                .description("""
                        로그인한 회원에게 부여된 피쳐 플래그 목록을 조회합니다. 플래그가 없으면 빈 배열입니다.
                        프론트는 이 목록으로 플래그가 필요한 기능의 화면 노출 여부를 정합니다.

                        ### 피쳐 플래그
                        | 플래그 | 설명 | 필요한 API |
                        | :---: | --- | --- |
                        | TRANSCRIPT | 속기록 · 토론 분석 | `POST /api/stt/soniox`, `POST /api/transcripts/{tableId}`, `GET /api/transcripts`, `GET /api/transcripts/{transcriptId}` |
                        | MULTI_DEVICE_RECORDING | 다기기 녹음 (V2) | `POST /api/v2/recordings`, `GET /api/v2/recordings/{sessionKey}`, `POST /api/v2/recordings/{sessionKey}/host-device`, `POST /api/v2/recordings/{sessionKey}/finish` |

                        플래그는 어드민에서 회원별로 부여 · 회수하므로, 앱 진입이나 로그인 직후처럼 화면을 그리기 전에 다시 조회하는 것을 권장합니다.
                        플래그가 필요한 API 는 Swagger 요약 앞에 `[플래그 이름]` 이 붙어 있고, 플래그 없이 호출하면 `403 FEATURE_NOT_ALLOWED` 를 응답합니다.
                        """)
                .requestHeader(
                        headerWithName(HttpHeaders.AUTHORIZATION).description("액세스 토큰")
                );

        private final RestDocumentationResponse responseDocument = response().responseBodyField(
                fieldWithPath("featureFlags").type(ARRAY).description("회원에게 부여된 피쳐 플래그 (TRANSCRIPT)"));

        @Test
        void 피쳐_플래그_조회_성공() {
            MemberFeatureFlagsResponse response = new MemberFeatureFlagsResponse(List.of(FeatureFlag.TRANSCRIPT));
            doReturn(response).when(memberService).getFeatureFlags(EXIST_MEMBER_ID);

            var document = document("member/feature-flags", 200)
                    .request(requestDocument)
                    .response(responseDocument)
                    .build();

            given(document)
                    .headers(EXIST_MEMBER_HEADER)
                    .when().get("/api/member/feature-flags")
                    .then().statusCode(200);
        }
    }

    @Nested
    class GetTables {

        private final RestDocumentationRequest requestDocument = request()
                .tag(Tag.MEMBER_API)
                .summary("멤버의 토론 시간표 조회")
                .requestHeader(
                        headerWithName(HttpHeaders.AUTHORIZATION).description("액세스 토큰")
                );

        private final RestDocumentationResponse responseDocument = response().responseBodyField(
                fieldWithPath("tables").type(ARRAY).description("멤버의 토론 테이블들"),
                fieldWithPath("tables[].id").type(NUMBER).description("토론 테이블 ID (토론 타입 별로 ID를 가짐)"),
                fieldWithPath("tables[].name").type(STRING).description("토론 테이블 이름"),
                fieldWithPath("tables[].type").type(STRING).description("토론 타입"),
                fieldWithPath("tables[].agenda").type(STRING).description("토론 주제"));

        @Test
        void 테이블_조회_성공() {
            TableResponses response = new TableResponses(
                    List.of(new TableResponse(1L, "토론 테이블 1", TableType.CUSTOMIZE, "주제1"),
                            new TableResponse(2L, "토론 테이블 2", TableType.CUSTOMIZE, "주제2"))
            );
            doReturn(response).when(memberService).getTables(EXIST_MEMBER_ID);

            var document = document("member/table", 200)
                    .request(requestDocument)
                    .response(responseDocument)
                    .build();

            given(document)
                    .headers(EXIST_MEMBER_HEADER)
                    .when().get("/api/table")
                    .then().statusCode(200);
        }

        @EnumSource(value = ClientErrorCode.class, names = {"MEMBER_NOT_FOUND"})
        @ParameterizedTest
        void 테이블_조회_실패(ClientErrorCode errorCode) {
            doThrow(new DTClientErrorException(errorCode)).when(memberService).getTables(EXIST_MEMBER_ID);

            var document = document("member/table", errorCode)
                    .request(requestDocument)
                    .response(ERROR_RESPONSE)
                    .build();

            given(document)
                    .contentType(ContentType.JSON)
                    .headers(EXIST_MEMBER_HEADER)
                    .when().get("/api/table")
                    .then().statusCode(errorCode.getStatus().value());
        }
    }

    @Nested
    class ReissueAccessToken {
        private final RestDocumentationRequest requestDocument = request()
                .tag(Tag.MEMBER_API)
                .summary("토큰 갱신")
                .description("""
                        `refreshToken` 쿠키로 액세스 토큰과 리프레시 토큰을 재발급합니다.
                        - `refreshToken` 쿠키가 없거나 비어 있거나, 서명·토큰 타입이 유효하지 않으면 `401 UNAUTHORIZED_MEMBER` 를 응답합니다.
                        - `refreshToken` 이 만료되었으면 `401 EXPIRED_TOKEN` 을 응답합니다.
                        """)
                .requestCookie(
                        cookieWithName("refreshToken").description("리프레시 토큰")
                );

        private final RestDocumentationResponse responseDocument = response()
                .responseHeader(
                        headerWithName(HttpHeaders.AUTHORIZATION).description("액세스 토큰")
                )
                .responseCookie(
                        cookieWithName("refreshToken").description("리프레시 토큰")
                );

        @Test
        void 토큰_갱신_성공() {
            doReturn(EXIST_MEMBER_TOKEN_RESPONSE).when(authManager).reissueToken(any());
            doReturn(responseCookie(EXIST_MEMBER_REFRESH_TOKEN, 500)).when(cookieManager)
                    .createCookie(any(), any(), any());

            var document = document("member/reissue", 200)
                    .request(requestDocument)
                    .response(responseDocument)
                    .build();

            given(document)
                    .cookie("refreshToken", EXIST_MEMBER_REFRESH_TOKEN)
                    .when().post("/api/member/reissue")
                    .then().statusCode(200);
        }

        @EnumSource(value = ClientErrorCode.class, names = {"EXPIRED_TOKEN", "UNAUTHORIZED_MEMBER"})
        @ParameterizedTest
        void 토큰_갱신_실패_토큰_갱신(ClientErrorCode errorCode) {
            doThrow(new DTClientErrorException(errorCode)).when(authManager).reissueToken(any());

            var document = document("member/reissue", errorCode)
                    .request(requestDocument)
                    .response(ERROR_RESPONSE)
                    .build();

            given(document)
                    .cookie("refreshToken", EXIST_MEMBER_REFRESH_TOKEN)
                    .when().post("/api/member/reissue")
                    .then().statusCode(errorCode.getStatus().value());
        }
    }

    @Nested
    class Logout {

        private final RestDocumentationRequest requestDocument = request()
                .tag(Tag.MEMBER_API)
                .summary("로그아웃")
                .description("""
                        `refreshToken` 쿠키를 만료(`Max-Age=0`)시키는 `Set-Cookie` 헤더와 함께 `204 No Content` 를 응답합니다.
                        - 서버에 별도 토큰 상태를 저장하지 않으므로, 액세스 토큰 또는 `refreshToken` 쿠키가 없거나 만료된 상태여도 항상 `204 No Content` 로 멱등 처리합니다.
                        """)
                .requestHeader(
                        headerWithName(HttpHeaders.AUTHORIZATION).description("액세스 토큰").optional()
                )
                .requestCookie(
                        cookieWithName("refreshToken").description("리프레시 토큰").optional()
                );

        private final RestDocumentationResponse responseDocument = response()
                .responseCookie(
                        cookieWithName("refreshToken").description("만료 처리된 리프레시 토큰 (Max-Age=0)")
                );

        @Test
        void 로그아웃_성공() {
            doReturn(responseCookie("", 0)).when(cookieManager).createExpiredCookie(any());

            var document = document("member/logout", 204)
                    .request(requestDocument)
                    .response(responseDocument)
                    .build();

            given(document)
                    .headers(EXIST_MEMBER_HEADER)
                    .cookie("refreshToken", EXIST_MEMBER_REFRESH_TOKEN)
                    .when().post("/api/member/logout")
                    .then().statusCode(204);
        }
    }
}
