package com.develop.pairprogramming.service;

import com.develop.pairprogramming.exception.CompileErrorException;
import com.develop.pairprogramming.model.JudgeFeedback;
import com.develop.pairprogramming.model.JudgeStatus;
import com.develop.pairprogramming.model.Member;
import com.develop.pairprogramming.model.Problem;
import com.develop.pairprogramming.model.ProblemAnswer;
import com.develop.pairprogramming.model.ProblemAnswerSubmit;
import com.develop.pairprogramming.model.ProblemLanguage;
import com.develop.pairprogramming.model.ProblemStatus;
import com.develop.pairprogramming.model.ProblemTestCase;
import com.develop.pairprogramming.model.ProblemTestResult;
import com.develop.pairprogramming.repository.MemberRepository;
import com.develop.pairprogramming.repository.ProblemRepository;
import com.develop.pairprogramming.sandbox.CaseResult;
import com.develop.pairprogramming.sandbox.CodeExecutor;
import com.develop.pairprogramming.sandbox.ExecutionRequest;
import com.develop.pairprogramming.sandbox.ExecutionResult;
import com.develop.pairprogramming.sandbox.ExecutionStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ProblemServiceCompileTest {
    private final CodeExecutor codeExecutor = mock(CodeExecutor.class);
    private final ProblemRepository problemRepository = mock(ProblemRepository.class);
    private final ProblemService problemService = new ProblemService(codeExecutor, problemRepository, mock(MemberRepository.class));

    private final Problem problem = Problem.builder().problemId(1L).build();
    private final Member member = new Member();
    private final ProblemAnswer answer = ProblemAnswer.builder().language(ProblemLanguage.PYTHON).code("code").build();

    @BeforeEach
    void setUp() {
        when(problemRepository.findAllProblemTestCasesByProblem(problem)).thenReturn(List.of(
                ProblemTestCase.builder().input("apple").output("elppa").build(),
                ProblemTestCase.builder().input("hello").output("olleh").build()));
    }

    @Test
    void 출력이_정답과_같으면_SUCCESS_다르면_FAIL이다() {
        when(codeExecutor.execute(any())).thenReturn(new ExecutionResult(ExecutionStatus.OK,
                List.of(new CaseResult("elppa", null, 1), new CaseResult("hello", null, 1)), null, 10));

        List<ProblemTestResult> results = problemService.compile(answer, problem, member).testResults();

        assertThat(results).extracting(ProblemTestResult::getStatus).containsExactly("SUCCESS", "FAIL");
    }

    @Test
    void 실행기에는_입력만_넘기고_기대_출력은_넘기지_않는다() {
        when(codeExecutor.execute(any())).thenReturn(ExecutionResult.of(ExecutionStatus.TIME_LIMIT_EXCEEDED, "시간 초과", 10));

        problemService.compile(answer, problem, member);

        ArgumentCaptor<ExecutionRequest> captor = ArgumentCaptor.forClass(ExecutionRequest.class);
        verify(codeExecutor).execute(captor.capture());
        assertThat(captor.getValue().inputs()).containsExactly("apple", "hello");
    }

    @Test
    void 시간_초과면_모든_케이스가_FAIL이고_메시지가_남는다() {
        when(codeExecutor.execute(any())).thenReturn(ExecutionResult.of(ExecutionStatus.TIME_LIMIT_EXCEEDED, "시간 초과", 10));

        List<ProblemTestResult> results = problemService.compile(answer, problem, member).testResults();

        assertThat(results).extracting(ProblemTestResult::getStatus).containsExactly("FAIL", "FAIL");
        assertThat(results).extracting(ProblemTestResult::getMessage).containsOnly("시간 초과");
    }

    @Test
    void 컴파일_에러는_예외로_알린다() {
        when(codeExecutor.execute(any())).thenReturn(ExecutionResult.of(ExecutionStatus.COMPILE_ERROR, "';' expected", 10));

        assertThatThrownBy(() -> problemService.compile(answer, problem, member))
                .isInstanceOf(CompileErrorException.class)
                .hasMessageContaining("';' expected");
    }

    @Test
    void 모두_맞으면_ACCEPTED고_틀린_케이스는_없다() {
        JudgeFeedback feedback = judge(ExecutionStatus.OK, ok("elppa"), ok("olleh"));

        assertThat(feedback).isEqualTo(new JudgeFeedback(1L, ProblemLanguage.PYTHON, JudgeStatus.ACCEPTED, null, null, 10));
    }

    @Test
    void 오답이면_처음_틀린_케이스를_담는다() {
        JudgeFeedback feedback = judge(ExecutionStatus.OK, ok("elppa"), ok("hello"));

        assertThat(feedback.status()).isEqualTo(JudgeStatus.WRONG_ANSWER);
        assertThat(feedback.firstFailedCase()).isEqualTo(
                new JudgeFeedback.FirstFailedCase(2, "hello", "olleh", "hello", false, false, false));
    }

    @Test
    void 뒤_케이스가_런타임_오류여도_판정은_처음_틀린_케이스를_따른다() {
        JudgeFeedback feedback = judge(ExecutionStatus.RUNTIME_ERROR, ok("wrong"), new CaseResult(null, "boom", 1));

        assertThat(feedback.status()).isEqualTo(JudgeStatus.WRONG_ANSWER);
        assertThat(feedback.firstFailedCase().no()).isEqualTo(1);
    }

    @Test
    void 런타임_오류면_실제_출력은_비어_있다() {
        JudgeFeedback feedback = judge(ExecutionStatus.RUNTIME_ERROR, ok("elppa"), new CaseResult(null, "boom", 1));

        assertThat(feedback.status()).isEqualTo(JudgeStatus.RUNTIME_ERROR);
        assertThat(feedback.firstFailedCase().no()).isEqualTo(2);
        assertThat(feedback.firstFailedCase().actual()).isNull();
    }

    @Test
    void 케이스에서_메모리가_모자라면_메모리_초과다() {
        JudgeFeedback feedback = judge(ExecutionStatus.MEMORY_LIMIT_EXCEEDED,
                new CaseResult(null, "MemoryError", 1, ExecutionStatus.MEMORY_LIMIT_EXCEEDED), ok("olleh"));

        assertThat(feedback.status()).isEqualTo(JudgeStatus.MEMORY_LIMIT_EXCEEDED);
        assertThat(feedback.firstFailedCase().no()).isEqualTo(1);
    }

    @ParameterizedTest
    @EnumSource(value = ExecutionStatus.class, names = {"TIME_LIMIT_EXCEEDED", "MEMORY_LIMIT_EXCEEDED", "OUTPUT_LIMIT_EXCEEDED", "RUNTIME_ERROR"})
    void 도중에_끊기면_결과가_없는_첫_케이스를_가리킨다(ExecutionStatus status) {
        JudgeFeedback feedback = judge(status, ok("elppa"));

        assertThat(feedback.status().name()).isEqualTo(status.name());
        assertThat(feedback.firstFailedCase().no()).isEqualTo(2);
        assertThat(feedback.firstFailedCase().actual()).isNull();
    }

    @Test
    void 컴파일_오류는_줄_번호를_담고_틀린_케이스는_비운다() {
        when(codeExecutor.execute(any())).thenReturn(
                ExecutionResult.of(ExecutionStatus.COMPILE_ERROR, "Solution.java:3: error: ';' expected", 10));

        CompileErrorException e = catchThrowableOfType(CompileErrorException.class, () -> problemService.compile(answer, problem, member));

        assertThat(e.getFeedback()).isEqualTo(new JudgeFeedback(1L, ProblemLanguage.PYTHON, JudgeStatus.COMPILE_ERROR, null, 3, 10));
    }

    @Test
    void 긴_입력과_출력은_앞부분만_보내고_잘렸다고_표시한다() {
        String input = "1".repeat(27_000);
        String expected = "2".repeat(1_001);
        when(problemRepository.findAllProblemTestCasesByProblem(problem)).thenReturn(List.of(
                ProblemTestCase.builder().input(input).output(expected).build()));
        when(codeExecutor.execute(any())).thenReturn(new ExecutionResult(ExecutionStatus.OK, List.of(ok("3".repeat(1_000))), null, 10));

        var result = problemService.compile(answer, problem, member);

        assertThat(result.feedback().firstFailedCase()).isEqualTo(new JudgeFeedback.FirstFailedCase(
                1, "1".repeat(1_000), "2".repeat(1_000), "3".repeat(1_000), true, true, false));
        ProblemTestResult row = result.testResults().get(0);
        assertThat(row.getInput()).hasSize(1_000);
        assertThat(row.isInputTruncated()).isTrue();
        assertThat(row.isExpectedOutputTruncated()).isTrue();
        assertThat(row.isActualOutputTruncated()).isFalse();
    }

    @Test
    void 비교는_자르기_전_값으로_한다() {
        String expected = "2".repeat(1_500);
        when(problemRepository.findAllProblemTestCasesByProblem(problem)).thenReturn(List.of(
                ProblemTestCase.builder().input("x").output(expected).build()));

        assertThat(judge(ExecutionStatus.OK, ok(expected)).status()).isEqualTo(JudgeStatus.ACCEPTED);
        assertThat(judge(ExecutionStatus.OK, ok("2".repeat(1_400))).status()).isEqualTo(JudgeStatus.WRONG_ANSWER);
    }

    @Test
    void 이모지_가운데를_자르지_않는다() {
        when(problemRepository.findAllProblemTestCasesByProblem(problem)).thenReturn(List.of(
                ProblemTestCase.builder().input("a".repeat(999) + "\uD83D\uDE00").output("x").build()));

        assertThat(judge(ExecutionStatus.OK, ok("y")).firstFailedCase().input()).isEqualTo("a".repeat(999));
    }

    @Test
    void 끝까지_못_간_실행은_출력이_다_맞아도_제출을_실패로_남긴다() {
        ProblemAnswer saved = ProblemAnswer.builder().language(ProblemLanguage.PYTHON).code("old").problem(problem).build();
        when(problemRepository.findProblemAnswerByProblemAndLanguageAndMember(problem, ProblemLanguage.PYTHON, member)).thenReturn(List.of(saved));

        JudgeFeedback feedback = judge(ExecutionStatus.RUNTIME_ERROR, ok("elppa"), ok("olleh"));

        assertThat(feedback.status()).isEqualTo(JudgeStatus.RUNTIME_ERROR);
        ArgumentCaptor<ProblemAnswerSubmit> captor = ArgumentCaptor.forClass(ProblemAnswerSubmit.class);
        verify(problemRepository).saveProblemAnswerSubmit(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(ProblemStatus.FAIL);
    }

    private static CaseResult ok(String output) {
        return new CaseResult(output, null, 1);
    }

    private JudgeFeedback judge(ExecutionStatus status, CaseResult... cases) {
        when(codeExecutor.execute(any())).thenReturn(new ExecutionResult(status, List.of(cases), null, 10));
        return problemService.compile(answer, problem, member).feedback();
    }
}
