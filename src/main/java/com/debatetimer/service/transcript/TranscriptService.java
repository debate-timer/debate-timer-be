package com.debatetimer.service.transcript;

import com.debatetimer.domain.member.Member;
import com.debatetimer.domain.transcript.Transcript;
import com.debatetimer.domainrepository.transcript.TranscriptDomainRepository;
import com.debatetimer.dto.transcript.response.SharedTranscriptResponse;
import com.debatetimer.dto.transcript.response.TranscriptResponse;
import com.debatetimer.dto.transcript.response.TranscriptShareResponse;
import com.debatetimer.dto.transcript.response.TranscriptSummaryResponse;
import com.debatetimer.dto.transcript.response.TranscriptSummaryResponses;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class TranscriptService {

    private final TranscriptDomainRepository transcriptDomainRepository;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public TranscriptResponse get(long transcriptId, Member member) {
        Transcript transcript = transcriptDomainRepository.getByIdAndMemberId(transcriptId, member.getId());
        return new TranscriptResponse(transcript, readReport(transcript));
    }

    @Transactional(readOnly = true)
    public SharedTranscriptResponse getShared(String shareToken) {
        Transcript transcript = transcriptDomainRepository.getByShareToken(shareToken);
        return new SharedTranscriptResponse(transcript, readReport(transcript));
    }

    @Transactional
    public TranscriptShareResponse share(long transcriptId, Member member) {
        Transcript transcript = transcriptDomainRepository.share(transcriptId, member.getId());
        return new TranscriptShareResponse(transcript.shareToken());
    }

    @Transactional
    public void unshare(long transcriptId, Member member) {
        transcriptDomainRepository.unshare(transcriptId, member.getId());
    }

    @Transactional(readOnly = true)
    public TranscriptSummaryResponses findAll(Member member) {
        List<TranscriptSummaryResponse> transcripts = transcriptDomainRepository.findSummariesByMemberId(member.getId())
                .stream()
                .map(TranscriptSummaryResponse::new)
                .toList();
        return new TranscriptSummaryResponses(transcripts);
    }

    private JsonNode readReport(Transcript transcript) {
        if (transcript.reportJson() == null) {
            return null;
        }
        try {
            return objectMapper.readTree(transcript.reportJson());
        } catch (JsonProcessingException exception) {
            log.warn("분석 보고서를 읽지 못했습니다. transcriptId={}", transcript.id(), exception);
            return null;
        }
    }
}
