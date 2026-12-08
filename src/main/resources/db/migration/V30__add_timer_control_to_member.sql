-- 기존 회원은 현행 UI(CLASSIC)를 유지한다
-- 배포 중 구버전 인스턴스의 회원 생성이 실패하지 않도록 기본값을 둔다
ALTER TABLE member
    ADD COLUMN timer_control JSON NOT NULL DEFAULT ('{"layout": "CLASSIC", "autoHide": false, "hideDelay": 3}');
