package com.debatetimer.repository.customize;

import com.debatetimer.domain.customize.Bell;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class BellJdbcRepository {

    private static final String INSERT_SQL = """
            INSERT INTO bell (customize_time_box_id, bell_type, bell_time, count)
            VALUES (:timeBoxId, :type, :time, :count)
            """;

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public void saveAll(List<TimeBoxBell> bells) {
        if (bells.isEmpty()) {
            return;
        }
        SqlParameterSource[] parameterSources = bells.stream()
                .map(this::toParameterSource)
                .toArray(SqlParameterSource[]::new);
        jdbcTemplate.batchUpdate(INSERT_SQL, parameterSources);
    }

    private SqlParameterSource toParameterSource(TimeBoxBell timeBoxBell) {
        Bell bell = timeBoxBell.bell();
        return new MapSqlParameterSource()
                .addValue("timeBoxId", timeBoxBell.timeBoxId())
                .addValue("type", bell.getType().name())
                .addValue("time", bell.getTime())
                .addValue("count", bell.getCount());
    }

    public record TimeBoxBell(long timeBoxId, Bell bell) {
    }
}
