package com.debatetimer.domain.transcript;

/**
 * 발언을 텍스트로 바꾼 음성 인식 방식. 새 속기록은 모두 다기기 녹음으로 만들어 SONIOX로 기록하고,
 * RPC는 크롬 실시간 인식을 쓰던 이전 속기록을 조회하려고 남긴다.
 */
public enum SttMode {

    // 크롬 Web Speech API(구글 음성 인식 RPC)로 발언 중 실시간 인식. 더 이상 새 속기록을 만들지 않는다.
    RPC,
    // 발언 구간 오디오를 Soniox 비동기 API로 일괄 전사
    SONIOX,
}
