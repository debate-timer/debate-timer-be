package com.debatetimer.config.recordingv2;

import com.debatetimer.client.recordingv2.AudioSpoolV2;
import com.debatetimer.client.recordingv2.SpeechTranscriberV2;
import com.debatetimer.client.recordingv2.SttAudioStorageV2;
import com.debatetimer.client.storage.SttAudioStorageProperties;
import com.debatetimer.client.stt.SonioxClient;
import com.debatetimer.client.stt.SonioxProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.lang.Nullable;
import org.springframework.web.client.RestClient;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

/**
 * 다기기 녹음 V2 부품. S3 클라이언트와 SonioxClient는 빈으로 등록하지 않고 V2 부품 안에 둔다.
 */
@Slf4j
@Configuration
@EnableConfigurationProperties({RecordingV2Properties.class, SonioxProperties.class,
        SttAudioStorageProperties.class})
public class RecordingV2Config {

    @Bean
    public AudioSpoolV2 audioSpoolV2(RecordingV2Properties properties,
                                     @Value("${server.port:8080}") String serverPort) {
        return new AudioSpoolV2(properties.spoolDirectory(serverPort), properties.maxSpoolBytes());
    }

    @Bean(destroyMethod = "close")
    public SttAudioStorageV2 sttAudioStorageV2(SttAudioStorageProperties properties) {
        return new SttAudioStorageV2(createS3Client(properties), properties);
    }

    // 전사는 V2 작업 스레드에서만 하므로 동시 전사 수를 작업 스레드 수에 맞춘다.
    @Bean
    public SpeechTranscriberV2 speechTranscriberV2(RestClient.Builder restClientBuilder,
                                                   SonioxProperties sonioxProperties,
                                                   RecordingV2Properties properties) {
        SonioxProperties v2Properties = new SonioxProperties(sonioxProperties.apiKey(), sonioxProperties.model(),
                sonioxProperties.baseUrl(), sonioxProperties.timeout(), sonioxProperties.pollInterval(),
                sonioxProperties.maxWait(), sonioxProperties.connectTimeout(), properties.workers());
        return new SpeechTranscriberV2(new SonioxClient(restClientBuilder, v2Properties));
    }

    // 꺼져 있거나 설정이 비어 있으면 S3 클라이언트를 만들지 않고, 오디오도 저장하지 않는다.
    @Nullable
    private S3Client createS3Client(SttAudioStorageProperties properties) {
        if (!properties.enabled()) {
            return null;
        }
        if (!properties.isComplete()) {
            log.warn("STT 오디오 S3 보관이 켜져 있지만 버킷·리전·키 설정이 비어 있어 저장하지 않습니다.");
            return null;
        }
        return S3Client.builder()
                .region(Region.of(properties.region()))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(properties.accessKey(), properties.secretKey())))
                .build();
    }
}
