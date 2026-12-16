package com.develop.pairprogramming.sandbox;

/**
 * 테스트 케이스 하나의 실행 결과. error가 null이면 정상 실행이다.
 */
public record CaseResult(String output, String error, long elapsedMillis) {
    public boolean isError() {
        return error != null;
    }
}
