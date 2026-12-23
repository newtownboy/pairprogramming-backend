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
    void Docker가_OOM을_놓쳐도_cgroup의_oom_kill이_있으면_메모리_초과다() {
        // CI 러너에서 PID 1이 OOM kill되면 OOMKilled=false, 종료 코드 137, 러너 출력 없음으로 오는 경우가 있다.
        String stdout = "@@PP OOM\n";

        ExecutionResult result = ExecutionJudge.judge(new ContainerExit(137L, false), stdout, false, 1, 10);

        assertThat(result.status()).isEqualTo(ExecutionStatus.MEMORY_LIMIT_EXCEEDED);
        assertThat(result.message()).isEqualTo("메모리 제한을 넘었습니다.");
    }

    @Test
    void OOM_흔적_없이_SIGKILL로_끝나면_메모리_초과로_보지_않는다() {
        ExecutionResult result = ExecutionJudge.judge(new ContainerExit(137L, false), "", false, 1, 10);

        assertThat(result.status()).isEqualTo(ExecutionStatus.RUNTIME_ERROR);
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

    @Test
    void 케이스마다_오류와_메모리_초과를_구분한다() {
        String stdout = caseLine("OK", "a") + caseLine("ERR", "boom") + caseLine("MLE", "MemoryError") + "@@PP DONE\n";

        ExecutionResult result = ExecutionJudge.judge(new ContainerExit(0L, false), stdout, false, 3, 10);

        assertThat(result.cases()).extracting(CaseResult::status).containsExactly(
                ExecutionStatus.OK, ExecutionStatus.RUNTIME_ERROR, ExecutionStatus.MEMORY_LIMIT_EXCEEDED);
    }

    @Test
    void 도중에_OOM으로_끝나도_앞_케이스_결과는_남긴다() {
        String stdout = caseLine("OK", "a") + caseLine("OK", "b") + "@@PP OOM\n";

        ExecutionResult result = ExecutionJudge.judge(new ContainerExit(137L, false), stdout, false, 4, 10);

        assertThat(result.status()).isEqualTo(ExecutionStatus.MEMORY_LIMIT_EXCEEDED);
        assertThat(result.cases()).extracting(CaseResult::output).containsExactly("a", "b");
    }

    @Test
    void 출력이_잘리면_끝까지_나온_케이스만_남긴다() {
        String cut = caseLine("OK", "x".repeat(300)).substring(0, 100);

        ExecutionResult result = ExecutionJudge.judge(new ContainerExit(0L, false), caseLine("OK", "a") + cut, true, 3, 10);

        assertThat(result.status()).isEqualTo(ExecutionStatus.OUTPUT_LIMIT_EXCEEDED);
        assertThat(result.cases()).extracting(CaseResult::output).containsExactly("a");
    }

    @Test
    void 시간_초과로_끊겨도_앞_케이스_결과는_남긴다() {
        ExecutionResult result = ExecutionJudge.timedOut(caseLine("OK", "a"), 3, "시간 초과", 10_000, "killed");

        assertThat(result.status()).isEqualTo(ExecutionStatus.TIME_LIMIT_EXCEEDED);
        assertThat(result.message()).isEqualTo("시간 초과");
        assertThat(result.cases()).extracting(CaseResult::output).containsExactly("a");
    }

    @Test
    void 끊긴_실행은_결과가_다_나와도_마지막_케이스를_실패로_남긴다() {
        ExecutionResult result = ExecutionJudge.timedOut(caseLine("OK", "a") + caseLine("OK", "b"), 2, "시간 초과", 10_000, "killed");

        assertThat(result.cases()).extracting(CaseResult::output).containsExactly("a");
    }

    @Test
    void 끊긴_실행에_깨진_줄이_있어도_판정은_유지한다() {
        ExecutionResult result = ExecutionJudge.timedOut(caseLine("OK", "a") + "@@PP CASE\n@@PP CASE OK x !!\n", 3, "시간 초과", 10_000, "killed");

        assertThat(result.status()).isEqualTo(ExecutionStatus.TIME_LIMIT_EXCEEDED);
        assertThat(result.cases()).hasSize(1);
    }

    @Test
    void 자바_컴파일_오류는_첫_오류의_줄_번호를_찾는다() {
        String stdout = "@@PP COMPILE_ERROR\nSolution.java:2: warning: [x] y\nSolution.java:7: error: ';' expected\n  code\nSolution.java:9: error: z\n2 errors\n";

        ExecutionResult result = ExecutionJudge.judge(new ContainerExit(0L, false), stdout, false, 1, 10);

        assertThat(result.compileErrorLine()).isEqualTo(7);
    }

    @Test
    void 파이썬_문법_오류의_줄_번호를_찾는다() {
        String stdout = "@@PP COMPILE_ERROR\nexpected an indented block after function definition on line 1 (solution.py, line 2)\n";

        ExecutionResult result = ExecutionJudge.judge(new ContainerExit(0L, false), stdout, false, 1, 10);

        assertThat(result.compileErrorLine()).isEqualTo(2);
    }

    @Test
    void 사용자_코드의_줄이_아니면_줄_번호를_비운다() {
        String stdout = "@@PP COMPILE_ERROR\nPpRunner.java:17: error: duplicate class: PpRunner\n1 error\n";

        ExecutionResult result = ExecutionJudge.judge(new ContainerExit(0L, false), stdout, false, 1, 10);

        assertThat(result.compileErrorLine()).isNull();
    }
}
