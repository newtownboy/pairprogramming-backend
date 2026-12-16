package com.develop.pairprogramming.problem;

import com.develop.pairprogramming.model.Problem;
import com.develop.pairprogramming.model.ProblemLanguage;
import com.develop.pairprogramming.model.ProblemTestCase;
import com.develop.pairprogramming.repository.ProblemRepository;
import com.develop.pairprogramming.sandbox.CaseResult;
import com.develop.pairprogramming.sandbox.DockerSandboxExecutor;
import com.develop.pairprogramming.sandbox.ExecutionRequest;
import com.develop.pairprogramming.sandbox.ExecutionResult;
import com.develop.pairprogramming.sandbox.ExecutionStatus;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.stream.LongStream;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * data.sql의 문제마다 정답 코드(src/test/resources/solutions)가 모든 테스트 케이스를 통과하는지 확인한다.
 * 문제 설명과 테스트 케이스가 서로 맞지 않으면 여기서 걸린다.
 */
@Tag("docker")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@SpringBootTest(properties = "sandbox.prepare-on-startup=false")
class SeedProblemSolutionTest {
    private static final long PROBLEM_COUNT = 6;

    @Autowired
    ProblemRepository problemRepository;

    @Autowired
    DockerSandboxExecutor codeExecutor;

    // 테스트 설정은 시작할 때 워밍업을 하지 않아서, 첫 javac가 시간 제한에 걸리지 않게 한 번만 미리 돌린다.
    @BeforeAll
    void warmUp() {
        codeExecutor.warmUp();
    }

    static Stream<Arguments> problemsAndLanguages() {
        return LongStream.rangeClosed(1, PROBLEM_COUNT).boxed()
                .flatMap(id -> Arrays.stream(ProblemLanguage.values()).map(language -> Arguments.of(id, language)));
    }

    @Test
    void 문제는_6개다() {
        assertThat(problemRepository.findAllProblems(1, 100))
                .extracting(Problem::getProblemId)
                .containsExactlyInAnyOrderElementsOf(LongStream.rangeClosed(1, PROBLEM_COUNT).boxed().toList());
    }

    @ParameterizedTest(name = "문제 {0} {1}")
    @MethodSource("problemsAndLanguages")
    void 정답_코드가_모든_테스트_케이스를_통과한다(long problemId, ProblemLanguage language) throws Exception {
        Problem problem = problemRepository.findProblemById(problemId);
        assertThat(problem).isNotNull();

        List<ProblemTestCase> testCases = problemRepository.findAllProblemTestCasesByProblem(problem);
        assertThat(testCases).hasSizeGreaterThanOrEqualTo(4);
        assertThat(testCases).extracting(ProblemTestCase::getProblemTestCaseId).as("테스트 케이스 순서").isSorted();
        assertThat(problemRepository.findProblemFormatByProblemAndLanguage(problem, language)).as("템플릿").isNotNull();

        String extension = language == ProblemLanguage.JAVA ? "java" : "py";
        String solution = new ClassPathResource("solutions/" + problemId + "." + extension)
                .getContentAsString(StandardCharsets.UTF_8);
        ExecutionResult result = codeExecutor.execute(new ExecutionRequest(language, solution,
                testCases.stream().map(ProblemTestCase::getInput).toList()));

        assertThat(result.status()).as(result.message()).isEqualTo(ExecutionStatus.OK);
        assertThat(result.cases()).extracting(CaseResult::output)
                .containsExactlyElementsOf(testCases.stream().map(ProblemTestCase::getOutput).toList());
    }
}
