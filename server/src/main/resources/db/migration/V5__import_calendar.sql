-- Google 일정 식별자는 ASCII이며 1,024자까지 쓸 수 있다. 여러 날에 걸친 일정은 뒤에 날짜를 붙여 나눈다.
ALTER TABLE fixed_schedule
    MODIFY external_event_id VARCHAR(1040) CHARACTER SET ascii COLLATE ascii_bin NULL
        COMMENT 'Google 캘린더에서 가져온 일정의 식별자';

-- 알림은 휴대폰마다 허용 여부가 달라 설정을 휴대폰에 저장한다.
DROP TABLE notification_setting;
