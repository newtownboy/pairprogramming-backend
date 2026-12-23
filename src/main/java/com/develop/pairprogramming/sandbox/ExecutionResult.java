package com.develop.pairprogramming.sandbox;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * @param diagnostics 판정 근거(종료 코드, OOMKilled, 출력 끝부분). 사용자에게는 보여 주지 않고 로그와 테스트 실패 메시지에만 쓴다.
 */
public record ExecutionResult(ExecutionStatus status, List<CaseResult> cases, String message, long elapsedMillis,
                              String diagnostics) {
    /** javac는 "Solution.java:3: error: ...", 파이썬은 "... (solution.py, line 3)" 형식이다. */
    private static final Pattern COMPILE_ERROR_LINE =
            Pattern.compile("^Solution\\.java:(\\d+): error:|\\(solution\\.py, line (\\d+)\\)$", Pattern.MULTILINE);

    public ExecutionResult {
        cases = List.copyOf(cases);
    }

    public ExecutionResult(ExecutionStatus status, List<CaseResult> cases, String message, long elapsedMillis) {
        this(status, cases, message, elapsedMillis, null);
    }

    public static ExecutionResult of(ExecutionStatus status, String message, long elapsedMillis) {
        return new ExecutionResult(status, List.of(), message, elapsedMillis);
    }

    /**
     * 컴파일 메시지에서 첫 오류의 줄 번호를 찾는다. 컴파일러에는 사용자 코드를 그대로 넘기므로 사용자가 쓴 코드의 줄과 같다.
     *
     * @return 줄 번호(1부터). 컴파일 오류가 아니거나 사용자 코드의 줄을 알 수 없으면 null
     */
    public Integer compileErrorLine() {
        if (status != ExecutionStatus.COMPILE_ERROR || message == null) {
            return null;
        }
        Matcher matcher = COMPILE_ERROR_LINE.matcher(message);
        if (!matcher.find()) {
            return null;
        }
        return Integer.valueOf(matcher.group(1) != null ? matcher.group(1) : matcher.group(2));
    }

    public String firstOutput() {
        return cases.isEmpty() ? null : cases.get(0).output();
    }
}
