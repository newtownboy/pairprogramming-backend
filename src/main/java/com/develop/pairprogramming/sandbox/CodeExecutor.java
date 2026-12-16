package com.develop.pairprogramming.sandbox;

/**
 * 사용자 코드를 실행하고 테스트 케이스별 출력을 돌려준다.
 * 정답 비교는 호출하는 쪽에서 한다. 사용자 코드에는 기대 출력을 넘기지 않는다.
 */
public interface CodeExecutor {
    ExecutionResult execute(ExecutionRequest request);
}
