package com.develop.pairprogramming.sandbox;

import com.develop.pairprogramming.model.ProblemLanguage;
import com.github.dockerjava.api.DockerClient;
import com.github.dockerjava.api.model.Container;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 같은 악성 코드 테스트를 Docker 샌드박스에 돌린다. DOCKER_HOST로 Docker에 붙는다.
 * 위험한 코드는 모두 제한을 건 컨테이너 안에서만 실행된다.
 */
@Tag("docker")
class DockerSandboxMaliciousCodeTest extends MaliciousCodeContractTest {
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

    @Override
    protected CodeExecutor executor() {
        return executor;
    }

    @Test
    void 컴파일_에러는_메시지와_함께_돌려준다() {
        ExecutionResult result = executor.execute(new ExecutionRequest(ProblemLanguage.JAVA,
                "public class Solution { public static String solution(String input) { return 1 } }", List.of("x")));

        assertThat(result.status()).isEqualTo(ExecutionStatus.COMPILE_ERROR);
        assertThat(result.message()).contains("';' expected");
    }

    @Test
    void 실행이_끝나면_컨테이너가_남지_않는다() {
        executor.execute(new ExecutionRequest(ProblemLanguage.PYTHON, MaliciousCode.infiniteLoop(ProblemLanguage.PYTHON), List.of("x")));

        List<Container> leftovers = docker.listContainersCmd()
                .withShowAll(true)
                .withLabelFilter(List.of(DockerSandboxExecutor.LABEL))
                .exec();
        assertThat(leftovers).isEmpty();
    }

    @Test
    void 서버가_죽어서_남은_컨테이너는_다시_시작할_때_지운다() {
        docker.createContainerCmd("python:3.12-alpine")
                .withLabels(java.util.Map.of(DockerSandboxExecutor.LABEL, "true"))
                .withCmd("sleep", "300")
                .exec();

        int removed = executor.removeLeftovers();

        assertThat(removed).isEqualTo(1);
        assertThat(docker.listContainersCmd().withShowAll(true)
                .withLabelFilter(List.of(DockerSandboxExecutor.LABEL)).exec()).isEmpty();
    }
}
