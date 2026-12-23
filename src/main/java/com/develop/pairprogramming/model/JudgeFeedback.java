package com.develop.pairprogramming.model;

/**
 * 채점 결과에서 서버가 뽑아낸 사실.
 *
 * @param status           처음 틀린 케이스의 판정. 모두 맞으면 ACCEPTED
 * @param firstFailedCase  처음 틀린 케이스. 모두 맞았거나 컴파일 오류면 null
 * @param compileErrorLine 사용자가 쓴 코드 기준 줄 번호(1부터). 컴파일 오류가 아니거나 줄을 모르면 null
 * @param elapsedMillis    컴파일을 포함한 전체 실행 시간
 */
public record JudgeFeedback(Long problemId, ProblemLanguage language, JudgeStatus status,
                            FirstFailedCase firstFailedCase, Integer compileErrorLine, long elapsedMillis) {

    /** 긴 값은 앞부분만 담고 ...Truncated를 true로 둔다. 결과 없이 끝난 케이스는 actual이 null이다. */
    public record FirstFailedCase(long no, String input, String expected, String actual,
                                  boolean inputTruncated, boolean expectedTruncated, boolean actualTruncated) {
    }
}
