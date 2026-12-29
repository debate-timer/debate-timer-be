-- 다기기 녹음은 TRANSCRIPT 플래그로 사용하므로 MULTI_DEVICE_RECORDING 플래그를 없앤다
-- 플래그는 이름으로 저장하므로 enum 에서 지운 값의 행이 남으면 회원 플래그를 읽지 못한다
DELETE FROM member_feature_flag WHERE feature_flag = 'MULTI_DEVICE_RECORDING';
