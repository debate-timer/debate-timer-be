package com.debatetimer.repository.customize;

import com.debatetimer.domain.customize.CustomizeTimeBox;
import com.debatetimer.entity.customize.CustomizeTimeBoxEntity;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class CustomizeTimeBoxJdbcRepository {

    private static final String INSERT_SQL = """
            INSERT INTO customize_time_box
                (table_id, sequence, stance, speech_type, box_type, time, speaker, time_per_team, time_per_speaking)
            VALUES
                (:tableId, :sequence, :stance, :speechType, :boxType, :time, :speaker, :timePerTeam, :timePerSpeaking)
            """;
    private static final String[] KEY_COLUMN_NAMES = {"id"};

    private final NamedParameterJdbcTemplate jdbcTemplate;

    // 타임 박스를 한 번의 배치로 저장하고, 순서(sequence)대로 생성된 id를 반환한다
    public List<Long> saveAll(long tableId, List<CustomizeTimeBox> timeBoxes) {
        if (timeBoxes.isEmpty()) {
            return List.of();
        }
        SqlParameterSource[] parameterSources = IntStream.range(0, timeBoxes.size())
                .mapToObj(i -> toParameterSource(tableId, timeBoxes.get(i), i + 1))
                .toArray(SqlParameterSource[]::new);
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.batchUpdate(INSERT_SQL, parameterSources, keyHolder, KEY_COLUMN_NAMES);

        return keyHolder.getKeyList()
                .stream()
                .map(this::toGeneratedId)
                .toList();
    }

    // 드라이버마다 생성 키 컬럼 이름이 달라(MySQL은 GENERATED_KEY) 첫 번째 값을 id로 사용한다
    private long toGeneratedId(Map<String, Object> keys) {
        return ((Number) keys.values().iterator().next()).longValue();
    }

    private SqlParameterSource toParameterSource(long tableId, CustomizeTimeBox timeBox, int sequence) {
        return new MapSqlParameterSource()
                .addValue("tableId", tableId)
                .addValue("sequence", sequence)
                .addValue("stance", timeBox.getStance().name())
                .addValue("speechType", timeBox.getSpeechType())
                .addValue("boxType", timeBox.getBoxType().name())
                .addValue("time", toTime(timeBox))
                .addValue("speaker", timeBox.getSpeaker())
                .addValue("timePerTeam", timeBox.getTimePerTeam())
                .addValue("timePerSpeaking", timeBox.getTimePerSpeaking());
    }

    // 시간 총량제 타임 박스는 time이 비어 있으므로 양 팀 시간(팀당 시간 x 2)으로 저장한다
    private int toTime(CustomizeTimeBox timeBox) {
        if (timeBox.getTime() == null) {
            return timeBox.getTimePerTeam() * CustomizeTimeBoxEntity.TIME_MULTIPLIER;
        }
        return timeBox.getTime();
    }
}
