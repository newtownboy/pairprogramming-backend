package com.develop.pairprogramming.service;

import com.develop.pairprogramming.exception.CompileErrorException;
import com.develop.pairprogramming.model.Member;
import com.develop.pairprogramming.model.Problem;
import com.develop.pairprogramming.model.ProblemAnswer;
import com.develop.pairprogramming.model.ProblemLanguage;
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
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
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

        List<ProblemTestResult> results = problemService.compile(answer, problem, member);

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

        List<ProblemTestResult> results = problemService.compile(answer, problem, member);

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
}
