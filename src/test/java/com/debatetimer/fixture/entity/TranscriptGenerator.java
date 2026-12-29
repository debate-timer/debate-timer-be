package com.debatetimer.fixture.entity;

import com.debatetimer.domain.customize.Stance;
import com.debatetimer.domain.transcript.SttMode;
import com.debatetimer.domain.transcript.Transcript;
import com.debatetimer.domain.transcript.TranscriptLine;
import com.debatetimer.domain.transcript.TranscriptTableSnapshot;
import com.debatetimer.domainrepository.transcript.TranscriptDomainRepository;
import com.debatetimer.entity.customize.CustomizeTableEntity;
import java.util.List;
import java.util.stream.IntStream;
import org.springframework.stereotype.Component;

/**
 * 다기기 녹음 세션을 거치지 않고, 시간표의 현재 이름·주제·팀 이름으로 생성 중(PROCESSING) 속기록을 만든다.
 */
@Component
public class TranscriptGenerator {

    private final TranscriptDomainRepository transcriptDomainRepository;

    public TranscriptGenerator(TranscriptDomainRepository transcriptDomainRepository) {
        this.transcriptDomainRepository = transcriptDomainRepository;
    }

    public Transcript generate(CustomizeTableEntity table, String... texts) {
        TranscriptTableSnapshot snapshot = new TranscriptTableSnapshot(table.getName(), table.getAgenda(),
                table.getProsTeamName(), table.getConsTeamName());
        List<TranscriptLine> lines = IntStream.range(0, texts.length)
                .mapToObj(index -> new TranscriptLine(index, 0, "입론", Stance.PROS, "콜리", index * 1_000L,
                        texts[index]))
                .toList();
        return transcriptDomainRepository.create(table.getId(), table.getMember().getId(), snapshot, SttMode.SONIOX,
                lines);
    }
}
