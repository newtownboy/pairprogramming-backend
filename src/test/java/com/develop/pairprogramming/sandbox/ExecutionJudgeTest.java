package com.develop.pairprogramming.sandbox;

import com.develop.pairprogramming.sandbox.ExecutionJudge.ContainerExit;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

class ExecutionJudgeTest {

    private static String caseLine(String kind, String body) {
        return "@@PP CASE " + kind + " 3 " + Base64.getEncoder().encodeToString(body.getBytes(StandardCharsets.UTF_8)) + "\n";
    }

    @Test
    void 정상_종료는_케이스별_출력을_돌려준다() {
        String stdout = caseLine("OK", "elppa") + caseLine("OK", "ananab") + "@@PP DONE\n";

        ExecutionResult result = ExecutionJudge.judge(new ContainerExit(0L, false), stdout, false, 2, 10);

        assertThat(result.status()).isEqualTo(ExecutionStatus.OK);
        assertThat(result.cases()).extracting(CaseResult::output).containsExactly("elppa", "ananab");
    }

    @Test
    void OOMKilled면_메모리_초과다() {
        ExecutionResult result = ExecutionJudge.judge(new ContainerExit(137L, true), "", false, 1, 10);

        assertThat(result.status()).isEqualTo(ExecutionStatus.MEMORY_LIMIT_EXCEEDED);
    }

    @Test
    void 파이썬_MemoryError는_메모리_초과다() {
        String stdout = caseLine("MLE", "MemoryError") + "@@PP DONE\n";

        ExecutionResult result = ExecutionJudge.judge(new ContainerExit(0L, false), stdout, false, 1, 10);

        assertThat(result.status()).isEqualTo(ExecutionStatus.MEMORY_LIMIT_EXCEEDED);
    }

    @Test
    void 진단_정보에_종료_코드와_OOMKilled와_출력_끝부분이_들어간다() {
        String stdout = "x".repeat(1000) + "\n@@PP FATAL " + Base64.getEncoder().encodeToString("boom".getBytes(StandardCharsets.UTF_8)) + "\n";

        ExecutionResult result = ExecutionJudge.judge(new ContainerExit(1L, false), stdout, false, 1, 10);

        assertThat(result.diagnostics())
                .contains("exit=1", "oomKilled=false", "cases=0/1", "done=false", "@@PP FATAL")
                .hasSizeLessThan(500);
        assertThat(result.toString()).contains("exit=1");
    }
}
