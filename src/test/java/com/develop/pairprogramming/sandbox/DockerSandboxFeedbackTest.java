package com.develop.pairprogramming.sandbox;

import com.develop.pairprogramming.model.ProblemLanguage;
import com.github.dockerjava.api.DockerClient;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** 채점 피드백에 쓰는 값(오류 줄 번호, 끊기기 전까지의 케이스 결과)을 실제 컨테이너에서 확인한다. */
@Tag("docker")
class DockerSandboxFeedbackTest {
    private static DockerClient docker;
    private static DockerSandboxExecutor executor;

    @BeforeAll
    static void setUp() {
        docker = new SandboxConfig().sandboxDockerClient();
        executor = new DockerSandboxExecutor(docker, new SandboxProperties());
        executor.warmUp();
    }

    @AfterAll
    static void tearDown() throws Exception {
        docker.close();
    }

    private static ExecutionResult run(ProblemLanguage language, String code, String... inputs) {
        return executor.execute(new ExecutionRequest(language, code, List.of(inputs)));
    }

    @Test
    void 자바_문법_오류의_줄_번호는_사용자_코드_기준이다() {
        ExecutionResult result = run(ProblemLanguage.JAVA, """
                public class Solution {
                    public static String solution(String input) {
                        String answer = ""
                        return answer;
                    }
                }
                """, "x");

        assertThat(result.status()).as("%s", result).isEqualTo(ExecutionStatus.COMPILE_ERROR);
        assertThat(result.compileErrorLine()).isEqualTo(3);
        assertThat(result.message()).startsWith("Solution.java:3:").doesNotContain("src/", "/tmp");
    }

    @Test
    void 파이썬_문법_오류의_줄_번호는_사용자_코드_기준이다() {
        ExecutionResult result = run(ProblemLanguage.PYTHON, """
                def solution(input):
                    answer = ""
                    if input
                        answer = input
                    return answer
                """, "x");

        assertThat(result.status()).as("%s", result).isEqualTo(ExecutionStatus.COMPILE_ERROR);
        assertThat(result.compileErrorLine()).isEqualTo(3);
        assertThat(result.message()).doesNotContain("/tmp");
    }

    @Test
    void 파이썬_실행_중에_난_SyntaxError는_컴파일_오류가_아니다() {
        ExecutionResult result = run(ProblemLanguage.PYTHON, "eval('1 +')\ndef solution(input):\n    return input\n", "x");

        assertThat(result.status()).as("%s", result).isEqualTo(ExecutionStatus.RUNTIME_ERROR);
    }

    @Test
    void 시간_초과여도_앞에서_끝난_케이스는_남는다() {
        ExecutionResult result = run(ProblemLanguage.PYTHON, """
                def solution(input):
                    while input == "slow":
                        pass
                    return input
                """, "a", "b", "slow", "c");

        assertThat(result.status()).as("%s", result).isEqualTo(ExecutionStatus.TIME_LIMIT_EXCEEDED);
        assertThat(result.cases()).extracting(CaseResult::output).containsExactly("a", "b");
    }

    @Test
    void 출력이_넘치면_넘친_케이스_앞까지만_남는다() {
        ExecutionResult result = run(ProblemLanguage.PYTHON, """
                def solution(input):
                    return "x" * 200000 if input == "big" else input
                """, "a", "big", "c");

        assertThat(result.status()).as("%s", result).isEqualTo(ExecutionStatus.OUTPUT_LIMIT_EXCEEDED);
        assertThat(result.cases()).extracting(CaseResult::output).containsExactly("a");
    }
}
