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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * data.sql의 문제마다 정답 코드(src/test/resources/solutions)가 모든 테스트 케이스를 통과하는지 확인한다.
 * 문제 설명과 테스트 케이스가 서로 맞지 않으면 여기서 걸린다.
 */
@Tag("docker")
@SpringBootTest(properties = "sandbox.prepare-on-startup=false")
class SeedProblemSolutionTest {
    @Autowired
    ProblemRepository problemRepository;

    @Autowired
    DockerSandboxExecutor codeExecutor;

    // 테스트 설정은 시작할 때 워밍업을 하지 않아서, 첫 javac가 시간 제한에 걸리지 않게 여기서 한 번 돌린다.
    @BeforeEach
    void warmUp() {
        codeExecutor.warmUp();
    }

    @Test
    void 모든_문제의_정답_코드가_테스트_케이스를_통과한다() throws Exception {
        List<Problem> problems = problemRepository.findAllProblems(1, 100);
        assertThat(problems).hasSize(6);

        for (Problem problem : problems) {
            List<ProblemTestCase> testCases = problemRepository.findAllProblemTestCasesByProblem(problem);
            assertThat(testCases).as("문제 %d 테스트 케이스", problem.getProblemId()).hasSizeGreaterThanOrEqualTo(4);
            assertThat(testCases).extracting(ProblemTestCase::getProblemTestCaseId)
                    .as("문제 %d 테스트 케이스 순서", problem.getProblemId()).isSorted();

            for (ProblemLanguage language : ProblemLanguage.values()) {
                assertThat(problemRepository.findProblemFormatByProblemAndLanguage(problem, language))
                        .as("문제 %d %s 템플릿", problem.getProblemId(), language).isNotNull();

                String extension = language == ProblemLanguage.JAVA ? "java" : "py";
                String solution = new ClassPathResource("solutions/" + problem.getProblemId() + "." + extension)
                        .getContentAsString(StandardCharsets.UTF_8);
                ExecutionResult result = codeExecutor.execute(new ExecutionRequest(language, solution,
                        testCases.stream().map(ProblemTestCase::getInput).toList()));

                assertThat(result.status()).as("문제 %d %s: %s", problem.getProblemId(), language, result.message())
                        .isEqualTo(ExecutionStatus.OK);
                assertThat(result.cases()).extracting(CaseResult::output)
                        .as("문제 %d %s", problem.getProblemId(), language)
                        .containsExactlyElementsOf(testCases.stream().map(ProblemTestCase::getOutput).toList());
            }
        }
    }
}
