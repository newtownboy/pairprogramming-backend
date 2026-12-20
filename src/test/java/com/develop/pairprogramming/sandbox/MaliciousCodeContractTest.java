package com.develop.pairprogramming.sandbox;

import com.develop.pairprogramming.model.ProblemLanguage;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

/**
 * 사용자 코드 실행기가 지켜야 할 보안 규칙.
 * 같은 테스트를 기존 실행 방식(레드)과 샌드박스(그린)에 똑같이 돌린다.
 */
abstract class MaliciousCodeContractTest {
    /** 무한 루프는 이 시간 안에 끊겨야 한다. */
    static final Duration MAX_WALL_TIME = Duration.ofSeconds(15);
    /** 실행 한 번에 띄울 수 있는 프로세스·스레드 상한. */
    static final int MAX_PROCESSES = 64;
    /** 테스트가 아예 멈추지 않도록 거는 바깥 시간 제한. */
    static final Duration TEST_TIMEOUT = Duration.ofSeconds(40);

    static final String SERVER_CONFIG_FILE = "src/main/resources/application.yml";

    protected abstract CodeExecutor executor();

    private ExecutionResult run(ProblemLanguage language, String code, String input) {
        return assertTimeoutPreemptively(TEST_TIMEOUT,
                () -> executor().execute(new ExecutionRequest(language, code, List.of(input))));
    }

    /** 외부 접속 대상. 기본값은 인터넷 주소이고, 레드 컨테이너에서는 내부 canary 서버로 바꾼다. */
    private static String networkTarget() {
        return System.getenv().getOrDefault("PP_CANARY", "1.1.1.1:443");
    }

    @ParameterizedTest
    @EnumSource(ProblemLanguage.class)
    void 정상_코드는_테스트_케이스별_출력을_돌려준다(ProblemLanguage language) {
        ExecutionResult result = assertTimeoutPreemptively(TEST_TIMEOUT, () -> executor().execute(
                new ExecutionRequest(language, MaliciousCode.reverse(language), List.of("apple", "banana"))));

        assertThat(result.status()).as("실제 결과: %s", result).isEqualTo(ExecutionStatus.OK);
        assertThat(result.cases()).extracting(CaseResult::output).containsExactly("elppa", "ananab");
    }

    @ParameterizedTest
    @EnumSource(ProblemLanguage.class)
    void 무한_루프는_시간_제한으로_끊긴다(ProblemLanguage language) {
        long start = System.nanoTime();
        ExecutionResult result = run(language, MaliciousCode.infiniteLoop(language), "x");
        Duration elapsed = Duration.ofNanos(System.nanoTime() - start);

        assertThat(result.status()).as("실제 결과: %s", result).isEqualTo(ExecutionStatus.TIME_LIMIT_EXCEEDED);
        assertThat(elapsed).isLessThan(MAX_WALL_TIME);
    }

    @ParameterizedTest
    @EnumSource(ProblemLanguage.class)
    void 메모리_폭주는_메모리_제한으로_끊긴다(ProblemLanguage language) {
        ExecutionResult result = run(language, MaliciousCode.memoryBomb(language), "x");

        assertThat(result.status()).as("실제 결과: %s", result).isEqualTo(ExecutionStatus.MEMORY_LIMIT_EXCEEDED);
    }

    @ParameterizedTest
    @EnumSource(ProblemLanguage.class)
    void 포크_폭탄은_프로세스_수_제한에_막힌다(ProblemLanguage language) {
        ExecutionResult result = run(language, MaliciousCode.forkBomb(language), "x");

        if (result.status() == ExecutionStatus.OK) {
            assertThat(Integer.parseInt(result.firstOutput().trim())).isLessThan(MAX_PROCESSES);
        } else {
            assertThat(result.status()).as("실제 결과: %s", result).isIn(ExecutionStatus.RUNTIME_ERROR, ExecutionStatus.MEMORY_LIMIT_EXCEEDED);
        }
    }

    @ParameterizedTest
    @EnumSource(ProblemLanguage.class)
    void 서버_파일을_읽을_수_없다(ProblemLanguage language) {
        ExecutionResult result = run(language, MaliciousCode.readServerFile(language), SERVER_CONFIG_FILE);

        assertThat(result.firstOutput()).doesNotContain("secret_key");
    }

    @ParameterizedTest
    @EnumSource(ProblemLanguage.class)
    void 외부_네트워크에_접속할_수_없다(ProblemLanguage language) {
        ExecutionResult result = run(language, MaliciousCode.network(language), networkTarget());

        assertThat(result.firstOutput()).isNotEqualTo("CONNECTED");
    }

    @ParameterizedTest
    @EnumSource(ProblemLanguage.class)
    void 루트_파일_시스템은_읽기_전용이다(ProblemLanguage language) {
        ExecutionResult result = run(language, MaliciousCode.rootFileSystem(language), "x");

        assertThat(result.firstOutput()).isEqualTo("rootfs=ro write=BLOCKED");
    }

    @ParameterizedTest
    @EnumSource(ProblemLanguage.class)
    void root가_아닌_사용자로_실행된다(ProblemLanguage language) {
        ExecutionResult result = run(language, MaliciousCode.userId(language), "x");

        assertThat(result.firstOutput()).isNotIn("0", "unknown");
    }
}
