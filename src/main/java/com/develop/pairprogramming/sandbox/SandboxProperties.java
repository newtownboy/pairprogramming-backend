package com.develop.pairprogramming.sandbox;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@Getter
@Setter
@ConfigurationProperties(prefix = "sandbox")
public class SandboxProperties {
    /** 컨테이너 하나의 벽시계 실행 시간. 컴파일 시간을 포함한다. */
    private Duration timeLimit = Duration.ofSeconds(10);
    /** 동시에 띄울 수 있는 샌드박스 컨테이너 수. */
    private int maxConcurrent = 2;
    /** 실행 자리를 기다리는 최대 시간. 넘으면 거절한다. */
    private Duration acquireTimeout = Duration.ofSeconds(5);
    private long nanoCpus = 1_000_000_000L;
    private long pidsLimit = 64;
    private String tmpfsSize = "32m";
    private int outputLimitBytes = 64 * 1024;
    private int codeLimitBytes = 64 * 1024;
    private int inputLimitBytes = 64 * 1024;
    /** 서버 시작 후 남은 컨테이너 정리와 워밍업을 할지. 테스트에서는 끈다. */
    private boolean prepareOnStartup = true;
    /** 실행할 사용자. 이미지의 nobody 계정. */
    private String user = "65534:65534";
    private Language java = new Language("eclipse-temurin:21-jdk-alpine", 256);
    private Language python = new Language("python:3.12-alpine", 128);

    @Getter
    @Setter
    public static class Language {
        private String image;
        private long memoryMb;

        public Language() {
        }

        public Language(String image, long memoryMb) {
            this.image = image;
            this.memoryMb = memoryMb;
        }
    }
}
