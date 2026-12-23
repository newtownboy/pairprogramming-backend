package com.develop.pairprogramming.sandbox;

import com.develop.pairprogramming.model.ProblemLanguage;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/**
 * 언어별로 컨테이너 안에서 실행할 셸 스크립트와 러너 소스를 만든다.
 * 코드와 러너는 base64로 환경 변수에 실어 보내고, 컨테이너 안의 tmpfs(/tmp)에 풀어서 실행한다.
 */
final class SandboxScripts {
    static final String MARKER = "@@PP ";
    /** 사용자 프로세스가 끝난 뒤 cgroup에 OOM kill 기록이 있으면 셸이 남기는 줄. */
    static final String OOM_MARKER = MARKER + "OOM";

    /**
     * 사용자 프로세스를 exec로 PID 1에 두면, 그 프로세스가 OOM kill될 때 Docker가 OOMKilled를 놓치는 경우가 있다.
     * 셸을 PID 1로 남겨 자식으로 실행하고, 끝난 뒤 cgroup v2의 memory.events에서 oom_kill 횟수를 직접 확인한다.
     */
    private static final String RUN_AND_CHECK_OOM = """
            %s
            rc=$?
            if grep -qs '^oom_kill [1-9]' /sys/fs/cgroup/memory.events; then echo '@@PP OOM'; fi
            exit $rc
            """;

    private static final String JAVA_RUNNER = load("sandbox/PpRunner.java");
    private static final String PYTHON_RUNNER = load("sandbox/runner.py");

    private static final String JVM_OPTIONS = "-Xmx128m -Xss16m -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:-UsePerfData";

    private SandboxScripts() {
    }

    static String runner(ProblemLanguage language) {
        return switch (language) {
            case JAVA -> JAVA_RUNNER;
            case PYTHON -> PYTHON_RUNNER;
        };
    }

    static String command(ProblemLanguage language) {
        return switch (language) {
            case JAVA -> """
                    cd /tmp && mkdir src out \
                    && printf '%s' "$PP_CODE" | base64 -d > src/Solution.java \
                    && printf '%s' "$PP_RUNNER" | base64 -d > src/PpRunner.java \
                    && unset PP_CODE PP_RUNNER \
                    || exit 2
                    if ! (cd src && javac -J-Xmx128m -J-XX:+UseSerialGC -J-XX:TieredStopAtLevel=1 -J-XX:-UsePerfData \
                        -encoding UTF-8 -nowarn -d ../out Solution.java PpRunner.java) > compile.txt 2>&1; then
                        echo '@@PP COMPILE_ERROR'
                        head -c 8000 compile.txt
                        exit 0
                    fi
                    """ + RUN_AND_CHECK_OOM.formatted("java " + JVM_OPTIONS + " -cp out PpRunner");
            case PYTHON -> """
                    cd /tmp \
                    && printf '%s' "$PP_CODE" | base64 -d > solution.py \
                    && printf '%s' "$PP_RUNNER" | base64 -d > runner.py \
                    && unset PP_CODE PP_RUNNER \
                    || exit 2
                    """ + RUN_AND_CHECK_OOM.formatted("python3 -I -B runner.py");
        };
    }

    private static String load(String path) {
        try {
            return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
