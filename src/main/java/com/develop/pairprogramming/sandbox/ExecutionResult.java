package com.develop.pairprogramming.sandbox;

import java.util.List;

/**
 * @param diagnostics 판정 근거(종료 코드, OOMKilled, 출력 끝부분). 사용자에게는 보여 주지 않고 로그와 테스트 실패 메시지에만 쓴다.
 */
public record ExecutionResult(ExecutionStatus status, List<CaseResult> cases, String message, long elapsedMillis,
                              String diagnostics) {
    public ExecutionResult {
        cases = List.copyOf(cases);
    }

    public ExecutionResult(ExecutionStatus status, List<CaseResult> cases, String message, long elapsedMillis) {
        this(status, cases, message, elapsedMillis, null);
    }

    public static ExecutionResult of(ExecutionStatus status, String message, long elapsedMillis) {
        return new ExecutionResult(status, List.of(), message, elapsedMillis);
    }

    public String firstOutput() {
        return cases.isEmpty() ? null : cases.get(0).output();
    }
}
