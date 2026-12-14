package com.develop.pairprogramming.sandbox;

import java.util.List;

public record ExecutionResult(ExecutionStatus status, List<CaseResult> cases, String message, long elapsedMillis) {
    public ExecutionResult {
        cases = List.copyOf(cases);
    }

    public static ExecutionResult of(ExecutionStatus status, String message, long elapsedMillis) {
        return new ExecutionResult(status, List.of(), message, elapsedMillis);
    }

    public String firstOutput() {
        return cases.isEmpty() ? null : cases.get(0).output();
    }
}
