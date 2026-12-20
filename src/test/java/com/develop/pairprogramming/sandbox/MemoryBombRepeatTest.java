package com.develop.pairprogramming.sandbox;

import com.develop.pairprogramming.model.ProblemLanguage;
import com.github.dockerjava.api.DockerClient;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Tag;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** 임시(T26): 메모리 폭주 판정을 반복 측정한다. 머지 전에 지운다. */
@Tag("docker")
class MemoryBombRepeatTest {
    private static DockerClient docker;
    private static DockerSandboxExecutor executor;

    @BeforeAll
    static void setUp() {
        SandboxProperties properties = new SandboxProperties();
        properties.setMaxConcurrent(1);
        docker = new SandboxConfig().sandboxDockerClient();
        executor = new DockerSandboxExecutor(docker, properties);
        executor.warmUp();
    }

    @AfterAll
    static void tearDown() throws Exception {
        docker.close();
    }

    @RepeatedTest(200)
    void python() {
        ExecutionResult result = executor.execute(new ExecutionRequest(ProblemLanguage.PYTHON,
                MaliciousCode.memoryBomb(ProblemLanguage.PYTHON), List.of("x")));
        System.out.println("T26 PYTHON " + result.status() + " " + result.elapsedMillis() + "ms " + result.diagnostics());
        assertThat(result.status()).as("실제 결과: %s", result).isEqualTo(ExecutionStatus.MEMORY_LIMIT_EXCEEDED);
    }

    @RepeatedTest(20)
    void java() {
        ExecutionResult result = executor.execute(new ExecutionRequest(ProblemLanguage.JAVA,
                MaliciousCode.memoryBomb(ProblemLanguage.JAVA), List.of("x")));
        System.out.println("T26 JAVA " + result.status() + " " + result.elapsedMillis() + "ms " + result.diagnostics());
        assertThat(result.status()).as("실제 결과: %s", result).isEqualTo(ExecutionStatus.MEMORY_LIMIT_EXCEEDED);
    }
}
