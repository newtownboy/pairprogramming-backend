package com.develop.pairprogramming.sandbox;

/**
 * 테스트 케이스 하나의 실행 결과. error가 null이면 정상 실행이다.
 *
 * @param status 정상 실행이면 OK, 아니면 RUNTIME_ERROR나 MEMORY_LIMIT_EXCEEDED
 */
public record CaseResult(String output, String error, long elapsedMillis, ExecutionStatus status) {
    public CaseResult(String output, String error, long elapsedMillis) {
        this(output, error, elapsedMillis, error == null ? ExecutionStatus.OK : ExecutionStatus.RUNTIME_ERROR);
    }

    public boolean isError() {
        return error != null;
    }
}
