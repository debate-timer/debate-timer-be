package com.debatetimer.domainrepository.customize;

import com.debatetimer.domain.customize.CustomizeTable;
import com.debatetimer.domain.customize.CustomizeTableOverview;
import com.debatetimer.domain.customize.CustomizeTableSortType;
import com.debatetimer.domain.customize.CustomizeTimeBox;
import com.debatetimer.domain.member.Member;
import com.debatetimer.entity.customize.BellEntity;
import com.debatetimer.entity.customize.CustomizeTableEntity;
import com.debatetimer.entity.customize.CustomizeTimeBoxEntity;
import com.debatetimer.repository.customize.BellJdbcRepository;
import com.debatetimer.repository.customize.BellJdbcRepository.TimeBoxBell;
import com.debatetimer.repository.customize.BellRepository;
import com.debatetimer.repository.customize.CustomizeTableRepository;
import com.debatetimer.repository.customize.CustomizeTimeBoxJdbcRepository;
import com.debatetimer.repository.customize.CustomizeTimeBoxRepository;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Sort.Direction;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@RequiredArgsConstructor
public class CustomizeTableDomainRepository {

    private final CustomizeTableRepository tableRepository;
    private final CustomizeTimeBoxRepository timeBoxRepository;
    private final BellRepository bellRepository;
    private final CustomizeTimeBoxJdbcRepository timeBoxJdbcRepository;
    private final BellJdbcRepository bellJdbcRepository;

    @Transactional
    public CustomizeTable save(CustomizeTable table, List<CustomizeTimeBox> timeBoxes) {
        CustomizeTableEntity savedTableEntity = tableRepository.save(new CustomizeTableEntity(table));
        saveTimeBoxes(savedTableEntity, timeBoxes);

        return savedTableEntity.toDomain();
    }

    // 타임 박스와 벨을 각각 한 번의 배치로 저장해 개수만큼 쿼리가 나가지 않게 한다
    private void saveTimeBoxes(CustomizeTableEntity tableEntity, List<CustomizeTimeBox> timeBoxes) {
        List<Long> timeBoxIds = timeBoxJdbcRepository.saveAll(tableEntity.getId(), timeBoxes);
        List<TimeBoxBell> bells = IntStream.range(0, timeBoxes.size())
                .boxed()
                .flatMap(i -> timeBoxes.get(i).getBells()
                        .stream()
                        .map(bell -> new TimeBoxBell(timeBoxIds.get(i), bell)))
                .toList();
        bellJdbcRepository.saveAll(bells);
    }

    @Transactional(readOnly = true)
    public CustomizeTable getByIdAndMember(long tableId, Member member) {
        return tableRepository.getByIdAndMember(tableId, member)
                .toDomain();
    }

    @Transactional(readOnly = true)
    public CustomizeTable getById(long tableId) {
        return tableRepository.getById(tableId)
                .toDomain();
    }

    @Transactional(readOnly = true)
    public CustomizeTable getWithMemberById(long tableId) {
        return tableRepository.getWithMemberById(tableId)
                .toDomain();
    }

    @Transactional(readOnly = true)
    public CustomizeTableOverview getOverviewById(long tableId) {
        return tableRepository.getWithMemberById(tableId)
                .toOverview();
    }

    @Transactional(readOnly = true)
    public Page<CustomizeTableOverview> findOverviews(CustomizeTableSortType sortType, int page, int size) {
        return tableRepository.findAllBy(PageRequest.of(page, size, toLatestFirstSort(sortType)))
                .map(CustomizeTableEntity::toOverview);
    }

    private Sort toLatestFirstSort(CustomizeTableSortType sortType) {
        String property = switch (sortType) {
            case CREATED_AT -> "createdAt";
            case USED_AT -> "usedAt";
        };
        return Sort.by(Direction.DESC, property, "id");
    }

    @Transactional(readOnly = true)
    public List<CustomizeTimeBox> getMemberCustomizeTimeBoxes(long tableId, Member member) {
        CustomizeTableEntity tableEntity = tableRepository.getByIdAndMember(tableId, member);
        List<CustomizeTimeBoxEntity> timeBoxEntityList = timeBoxRepository.findAllByCustomizeTable(tableEntity);
        List<BellEntity> bellEntityList = bellRepository.findAllByCustomizeTimeBoxIn(timeBoxEntityList);
        return toCustomizeTimeBoxes(timeBoxEntityList, bellEntityList);
    }

    @Transactional(readOnly = true)
    public List<CustomizeTimeBox> getCustomizeTimeBoxes(long tableId) {
        CustomizeTableEntity tableEntity = tableRepository.getById(tableId);
        List<CustomizeTimeBoxEntity> timeBoxEntityList = timeBoxRepository.findAllByCustomizeTable(tableEntity);
        List<BellEntity> bellEntityList = bellRepository.findAllByCustomizeTimeBoxIn(timeBoxEntityList);
        return toCustomizeTimeBoxes(timeBoxEntityList, bellEntityList);
    }

    @Transactional(readOnly = true)
    public long getTotalTimeBoxTimes(long tableId) {
        return timeBoxRepository.sumTimeByTableId(tableId);
    }

    @Transactional(readOnly = true)
    public int countTimeBoxes(long tableId) {
        return timeBoxRepository.countByCustomizeTableId(tableId);
    }

    @Transactional(readOnly = true)
    public List<LocalDateTime> findCreatedAtBetween(LocalDateTime from, LocalDateTime to) {
        return tableRepository.findCreatedAtBetween(from, to);
    }

    @Transactional(readOnly = true)
    public List<LocalDateTime> findUsedAtBetween(LocalDateTime from, LocalDateTime to) {
        return tableRepository.findUsedAtBetween(from, to);
    }

    private List<CustomizeTimeBox> toCustomizeTimeBoxes(
            List<CustomizeTimeBoxEntity> timeBoxEntities,
            List<BellEntity> bellEntities
    ) {
        Map<Long, List<BellEntity>> timeBoxIdToBellEntities = bellEntities.stream()
                .collect(Collectors.groupingBy(bellEntity -> bellEntity.getCustomizeTimeBox().getId()));
        return timeBoxEntities.stream()
                .sorted(Comparator.comparing(CustomizeTimeBoxEntity::getSequence))
                .map(timeBoxEntity -> toTimeBox(
                        timeBoxEntity,
                        timeBoxIdToBellEntities.getOrDefault(timeBoxEntity.getId(), Collections.emptyList()))
                ).toList();
    }

    private CustomizeTimeBox toTimeBox(CustomizeTimeBoxEntity timeBoxEntity, List<BellEntity> bellEntities) {
        return bellEntities.stream()
                .map(BellEntity::toDomain)
                .collect(Collectors.collectingAndThen(Collectors.toList(), timeBoxEntity::toDomain));
    }

    @Transactional
    public CustomizeTable update(CustomizeTable table, long tableId, Member member, List<CustomizeTimeBox> timeBoxes) {
        CustomizeTableEntity tableEntity = tableRepository.getByIdAndMember(tableId, member);
        tableEntity.updateTable(table);

        bellRepository.deleteAllByTable(tableEntity.getId());
        timeBoxRepository.deleteAllByTable(tableEntity.getId());

        saveTimeBoxes(tableEntity, timeBoxes);
        return tableEntity.toDomain();
    }

    @Transactional
    public CustomizeTable updateUsedAt(long tableId, Member member) {
        CustomizeTableEntity tableEntity = tableRepository.getByIdAndMember(tableId, member);
        tableEntity.updateUsedAt();
        return tableEntity.toDomain();
    }

    @Transactional
    public void delete(long tableId, Member member) {
        CustomizeTableEntity table = tableRepository.getByIdAndMember(tableId, member);

        bellRepository.deleteAllByTable(table.getId());
        timeBoxRepository.deleteAllByTable(table.getId());
        tableRepository.delete(table);
    }
}
