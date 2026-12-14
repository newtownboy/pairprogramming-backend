package com.develop.pairprogramming.sandbox;

import com.github.dockerjava.api.DockerClient;
import com.github.dockerjava.core.DefaultDockerClientConfig;
import com.github.dockerjava.core.DockerClientConfig;
import com.github.dockerjava.core.DockerClientImpl;
import com.github.dockerjava.httpclient5.ApacheDockerHttpClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationListener;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

@Slf4j
@Configuration
@EnableConfigurationProperties(SandboxProperties.class)
public class SandboxConfig {
    /**
     * DOCKER_HOST 환경 변수로 Docker에 붙는다. 로컬에서는 tcp://127.0.0.1:2375(루프백 전용)를 쓴다.
     */
    @Bean(destroyMethod = "close")
    public DockerClient sandboxDockerClient() {
        DockerClientConfig config = DefaultDockerClientConfig.createDefaultConfigBuilder().build();
        ApacheDockerHttpClient httpClient = new ApacheDockerHttpClient.Builder()
                .dockerHost(config.getDockerHost())
                .sslConfig(config.getSSLConfig())
                .maxConnections(20)
                .connectionTimeout(Duration.ofSeconds(5))
                .responseTimeout(Duration.ofMinutes(10))
                .build();
        return DockerClientImpl.getInstance(config, httpClient);
    }

    @Bean
    public DockerSandboxExecutor codeExecutor(DockerClient sandboxDockerClient, SandboxProperties properties) {
        return new DockerSandboxExecutor(sandboxDockerClient, properties);
    }

    /**
     * 서버가 뜬 뒤 별도 스레드에서 남은 컨테이너를 지우고 샌드박스를 한 번 실행해 둔다. Docker가 없어도 서버 시작은 막지 않는다.
     */
    @Bean
    public ApplicationListener<ApplicationReadyEvent> sandboxWarmUp(DockerSandboxExecutor executor, SandboxProperties properties) {
        return event -> {
            if (!properties.isPrepareOnStartup()) {
                return;
            }
            Thread.ofVirtual().name("sandbox-warm-up").start(() -> {
                try {
                    executor.removeLeftovers();
                    executor.warmUp();
                } catch (RuntimeException e) {
                    log.warn("샌드박스 준비 실패. Docker 연결(DOCKER_HOST)을 확인하세요.", e);
                }
            });
        };
    }
}
