-- 타이머 조작부 설정은 운영에 나가기 전이고 설정 화면에서 고를 수도 없었으므로,
-- 저장된 값은 모두 V30 의 마이그레이션 기본값이다. 앱의 기본값(DOCK, 자동 숨김 끔)으로 통일하고 더 이상 쓰지 않는 hideDelay 를 뺀다
ALTER TABLE member
    MODIFY COLUMN timer_control JSON NOT NULL DEFAULT ('{"layout": "DOCK", "autoHide": false}');

UPDATE member
SET timer_control = '{"layout": "DOCK", "autoHide": false}';
