package com.develop.pairprogramming.sandbox;

import com.github.dockerjava.api.DockerClient;
import com.github.dockerjava.core.DefaultDockerClientConfig;
import com.github.dockerjava.core.DockerClientConfig;
import com.github.dockerjava.core.DockerClientImpl;
import com.github.dockerjava.httpclient5.ApacheDockerHttpClient;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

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
    public CodeExecutor codeExecutor(DockerClient sandboxDockerClient, SandboxProperties properties) {
        return new DockerSandboxExecutor(sandboxDockerClient, properties);
    }
}
