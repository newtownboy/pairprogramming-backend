package com.develop.pairprogramming.sandbox;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/**
 * 기존 실행 방식이 악성 코드에 뚫리는지 보여주는 레드 테스트.
 * 포크 폭탄·메모리 폭주가 들어 있으므로 PC에서 직접 돌리지 않는다.
 * scripts/run-legacy-red.sh로 자원 제한을 건 컨테이너 안에서만 실행한다.
 */
@Tag("legacy-red")
@EnabledIfEnvironmentVariable(named = "PP_RED_CONTAINER", matches = "1")
class LegacyInProcessMaliciousCodeTest extends MaliciousCodeContractTest {
    private final CodeExecutor executor = new LegacyInProcessExecutor();

    @Override
    protected CodeExecutor executor() {
        return executor;
    }
}
