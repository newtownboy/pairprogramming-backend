package com.develop.pairprogramming.service;

import com.develop.pairprogramming.exception.CodeExecutionException;
import com.develop.pairprogramming.exception.CompileErrorException;
import com.develop.pairprogramming.model.*;
import com.develop.pairprogramming.repository.MemberRepository;
import com.develop.pairprogramming.repository.ProblemRepository;
import com.develop.pairprogramming.sandbox.CaseResult;
import com.develop.pairprogramming.sandbox.CodeExecutor;
import com.develop.pairprogramming.sandbox.ExecutionRequest;
import com.develop.pairprogramming.sandbox.ExecutionResult;
import com.develop.pairprogramming.sandbox.ExecutionStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Transactional(readOnly = true)
@RequiredArgsConstructor
@Service
public class ProblemService {
    private final CodeExecutor codeExecutor;
    private final ProblemRepository problemRepository;
    private final MemberRepository memberRepository;

    /**
     * 전체 문제를 조회한다.
     *
     * @param pageNumber 페이지 번호
     * @param pageSize   페이지 크기
     * @return 전체 문제 목록을 반환한다.
     */
    public List<Problem> findAllProblems(int pageNumber, int pageSize) {
        return problemRepository.findAllProblems(pageNumber, pageSize);
    }

    /**
     * 제목으로 검색된 문제를 조회한다.
     *
     * @param searchInput 검색어
     * @param pageNumber  페이지 번호
     * @param pageSize    페이지 크기
     * @return 검색된 문제 목록을 반환한다.
     */
    public List<Problem> findProblemsByTitle(String searchInput, int pageNumber, int pageSize) {
        return problemRepository.findProblemsByTitle(searchInput, pageNumber, pageSize);
    }

    /**
     * 등급으로 검색된 문제를 조회한다.
     *
     * @param searchSelect 등급
     * @param pageNumber   페이지 번호
     * @param pageSize     페이지 크기
     * @return 검색된 문제 목록을 반환한다.
     */
    public List<Problem> findProblemsByRank(ProblemRank searchSelect, int pageNumber, int pageSize) {
        return problemRepository.findProblemsByRank(searchSelect, pageNumber, pageSize);
    }

    /**
     * 등급과 제목으로 검색된 문제를 조회한다.
     *
     * @param searchInput  검색어
     * @param searchSelect 등급
     * @param pageNumber   페이지 번호
     * @param pageSize     페이지 크기
     * @return 검색된 문제 목록을 반환한다.
     */
    public List<Problem> findProblemsByTitleAndRank(String searchInput, ProblemRank searchSelect, int pageNumber, int pageSize) {
        return problemRepository.findProblemsByTitleAndRank(searchInput, searchSelect, pageNumber, pageSize);
    }

    /**
     * 전체 문제 수를 반환한다.
     *
     * @return 전체 문제 수
     */
    public long countAllProblems() {
        return problemRepository.countAllProblems();
    }

    /**
     * 제목으로 검색된 문제 수를 반환한다.
     *
     * @param searchInput 검색어
     * @return 검색된 문제 수
     */
    public long countProblemsByTitle(String searchInput) {
        return problemRepository.countProblemsByTitle(searchInput);
    }

    /**
     * 등급으로 조회된 문제 수를 반환한다.
     *
     * @param searchSelect 등급
     * @return 조회된 문제 수
     */
    public long countProblemsByRank(ProblemRank searchSelect) {
        return problemRepository.countProblemsByRank(searchSelect);
    }

    /**
     * 등급과 제목으로 검색된 문제 수를 반환한다.
     *
     * @param searchInput  검색어
     * @param searchSelect 등급
     * @return 검색된 문제 수
     */
    public long countProblemsByTitleAndRank(String searchInput, ProblemRank searchSelect) {
        return problemRepository.countProblemsByTitleAndRank(searchInput, searchSelect);
    }

    /**
     * 주어진 문제 ID에 해당하는 문제를 찾아 반환하는 메서드
     *
     * @param problemId 문제 ID
     * @return 해당 문제 객체
     */
    public Problem findProblemById(Long problemId) {
        return problemRepository.findProblemById(problemId);
    }

    /**
     * 주어진 문제 표준 형식 ID와 언어 유형에 해당하는 문제 표준 형식을 반환하는 메서드
     *
     * @param problem 문제 객체
     * @param language 언어 유형
     * @return 주어진 문제 표준 형식 ID와 언어 유형에 해당하는 문제 표준 형식 객체
     */
    public ProblemFormat findProblemFormatByProblemAndLanguage(Problem problem, ProblemLanguage language) {
        return problemRepository.findProblemFormatByProblemAndLanguage(problem, language);
    }

    @Transactional
    public void initProblemAnswer(Problem problem, ProblemLanguage language, Member member) {
        ProblemFormat problemFormat = problemRepository.findProblemFormatByProblemAndLanguage(problem, language);
        ProblemAnswer initProblemAnswer = ProblemAnswer.builder()
                .language(language)
                .code(problemFormat.getCode())
                .uuid(member.getUuid())
                .member(member)
                .problem(problem)
                .build();

        problemRepository.saveProblemAnswer(initProblemAnswer);
    }

    @Transactional
    public void modifyProblemAnswer(Problem problem, Member member, ProblemAnswer problemAnswer) {
        List<ProblemAnswer> foundProblemAnswers = problemRepository.findProblemAnswerByProblemAndLanguageAndMember(problem, problemAnswer.getLanguage(), member);
        if (!foundProblemAnswers.isEmpty()) {
            ProblemAnswer foundProblemAnswer = foundProblemAnswers.get(0);
            foundProblemAnswer.modifyCode(problemAnswer.getCode());
        }
    }

    @Transactional
    public void modifyProblemAnswerByUuid(Problem problem, UUID uuid, ProblemAnswer problemAnswer) {
        List<ProblemAnswer> foundProblemAnswers = problemRepository.findProblemAnswerByProblemAndLanguageAndUuid(problem, problemAnswer.getLanguage(), uuid);
        if (!foundProblemAnswers.isEmpty()) {
            ProblemAnswer foundProblemAnswer = foundProblemAnswers.get(0);
            foundProblemAnswer.modifyCode(problemAnswer.getCode());
        }
    }

    public List<ProblemAnswer> findProblemAnswerByProblemAndLanguageAndMember(Problem problem, ProblemLanguage language, Member member) {
        return problemRepository.findProblemAnswerByProblemAndLanguageAndMember(problem, language, member);
    }

    public List<ProblemAnswer> findProblemAnswerByProblemAndLanguageAndUuid(Problem problem, ProblemLanguage language, UUID uuid) {
        return problemRepository.findProblemAnswerByProblemAndLanguageAndUuid(problem, language, uuid);
    }

    /**
     * 문제에 대한 모든 테스트 케이스를 조회한다.
     *
     * @param problem 문제 객체
     * @return 문제에 대한 모든 테스트 케이스 리스트
     */
    public List<ProblemTestCase> findAllProblemTestCasesByProblem(Problem problem) {
        return problemRepository.findAllProblemTestCasesByProblem(problem);
    }

    /**
     * 문제와 회원에 대한 제출 내역을 조회한다.
     * 
     * @param problem 문제 객체
     * @param member 회원 객체
     * @return 문제와 회원에 대한 모든 제출 내역 리스트
     */
    public List<ProblemAnswer> findAllProblemAnswersByProblemAndMember(Problem problem, Member member) {
        return problemRepository.findAllProblemAnswersByProblemAndMember(problem, member);
    }

    public List<ProblemAnswerSubmit> findAllProblemAnswerSubmitsByProblemIdAndUuid(Long problemId, UUID uuid) {
        return problemRepository.findAllProblemAnswerSubmitsByProblemAndMember(problemId, uuid);
    }

    public List<ProblemAnswerSubmit> findAllProblemAnswerSubmitsByProblemAndUuid(Problem problem, UUID uuid) {
        return problemRepository.findAllProblemAnswerSubmitsByProblemAndUuid(problem, uuid);
    }

    /**
     * 제출한 코드를 샌드박스에서 실행하고 테스트 케이스마다 정답과 비교한다.
     * 사용자 코드에는 입력만 넘기고, 기대 출력과의 비교는 서버에서 한다.
     */
    @Transactional
    public List<ProblemTestResult> compile(ProblemAnswer problemAnswer, Problem problem, Member member) {
        List<ProblemTestCase> testCases = problemRepository.findAllProblemTestCasesByProblem(problem);
        ExecutionResult executionResult = codeExecutor.execute(new ExecutionRequest(
                problemAnswer.getLanguage(),
                problemAnswer.getCode(),
                testCases.stream().map(ProblemTestCase::getInput).toList()));

        if (executionResult.status() == ExecutionStatus.COMPILE_ERROR) {
            throw new CompileErrorException(executionResult.message());
        }
        if (executionResult.status() == ExecutionStatus.SYSTEM_ERROR) {
            throw new CodeExecutionException(executionResult.message());
        }

        List<ProblemTestResult> problemTestResults = grade(testCases, executionResult);
        boolean isSuccess = problemTestResults.stream().allMatch(result -> result.getStatus().equals("SUCCESS"));

        List<ProblemAnswer> foundProblemAnswers = problemRepository.findProblemAnswerByProblemAndLanguageAndMember(problem, problemAnswer.getLanguage(), member);
        if (!foundProblemAnswers.isEmpty()) {
            ProblemAnswer foundProblemAnswer = foundProblemAnswers.get(0);
            foundProblemAnswer.modifyCode(problemAnswer.getCode());

            ProblemAnswerSubmit problemAnswerSubmit = ProblemAnswerSubmit.builder()
                    .code(foundProblemAnswer.getCode())
                    .language(foundProblemAnswer.getLanguage())
                    .uuid(foundProblemAnswer.getUuid())
                    .status(isSuccess ? ProblemStatus.SUCCESS : ProblemStatus.FAIL)
                    .submitDate(new Timestamp(System.currentTimeMillis()))
                    .problemId(problem.getProblemId())
                    .problemAnswer(foundProblemAnswer)
                    .build();

            problemRepository.saveProblemAnswerSubmit(problemAnswerSubmit);
        }

        return problemTestResults;
    }

    private List<ProblemTestResult> grade(List<ProblemTestCase> testCases, ExecutionResult executionResult) {
        List<ProblemTestResult> problemTestResults = new ArrayList<>();
        for (int i = 0; i < testCases.size(); i++) {
            ProblemTestCase testCase = testCases.get(i);
            CaseResult caseResult = i < executionResult.cases().size() ? executionResult.cases().get(i) : null;

            boolean passed = caseResult != null && !caseResult.isError() && testCase.getOutput().equals(caseResult.output());
            String message;
            if (caseResult == null) {
                message = executionResult.message() != null ? executionResult.message() : executionResult.status().name();
            } else {
                message = caseResult.isError() ? caseResult.error() : "";
            }

            problemTestResults.add(ProblemTestResult.builder()
                    .problemTestCaseNo(i + 1L)
                    .input(testCase.getInput())
                    .expectedOutput(testCase.getOutput())
                    .actualOutput(caseResult == null ? null : caseResult.output())
                    .message(message)
                    .status(passed ? "SUCCESS" : "FAIL")
                    .build());
        }
        return problemTestResults;
    }
}
