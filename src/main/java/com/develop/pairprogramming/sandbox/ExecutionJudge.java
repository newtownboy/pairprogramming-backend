package com.develop.pairprogramming.sandbox;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;

/**
 * 끝난 컨테이너의 상태와 러너 출력으로 실행 결과를 판정한다. Docker 없이 단위 테스트할 수 있게 실행기와 나눴다.
 */
final class ExecutionJudge {
    /** 진단 문자열에 남길 출력 끝부분 길이. */
    private static final int STDOUT_TAIL = 300;

    /**
     * @param exitCode  컨테이너 종료 코드. 모르면 null
     * @param oomKilled Docker가 알려 준 OOMKilled 값
     */
    record ContainerExit(Long exitCode, boolean oomKilled) {
    }

    private ExecutionJudge() {
    }

    static ExecutionResult judge(ContainerExit exit, String stdout, boolean truncated, int caseCount, long elapsed) {
        Verdict verdict = verdict(exit, stdout, truncated, caseCount);
        String diagnostics = "exit=" + exit.exitCode() + " oomKilled=" + exit.oomKilled()
                + " cases=" + verdict.cases.size() + "/" + caseCount + " done=" + verdict.done
                + " stdout=" + tail(stdout);
        return new ExecutionResult(verdict.status, verdict.cases, verdict.message, elapsed, diagnostics);
    }

    static ExecutionResult timedOut(String stdout, int caseCount, String message, long elapsed, String diagnostics) {
        return new ExecutionResult(ExecutionStatus.TIME_LIMIT_EXCEEDED, finishedCases(stdout, caseCount), message, elapsed, diagnostics);
    }

    private record Verdict(ExecutionStatus status, List<CaseResult> cases, String message, boolean done) {
    }

    private static Verdict verdict(ContainerExit exit, String stdout, boolean truncated, int caseCount) {
        // Docker의 OOMKilled는 PID 1이 OOM kill될 때 가끔 빠진다. 컨테이너 안 셸이 남긴 cgroup 기록도 같이 본다.
        if (exit.oomKilled() || hasOomMarker(stdout)) {
            return new Verdict(ExecutionStatus.MEMORY_LIMIT_EXCEEDED, finishedCases(stdout, caseCount), "메모리 제한을 넘었습니다.", false);
        }
        if (truncated) {
            return new Verdict(ExecutionStatus.OUTPUT_LIMIT_EXCEEDED, finishedCases(stdout, caseCount), "출력이 너무 깁니다.", false);
        }

        List<CaseResult> cases = new ArrayList<>();
        ExecutionStatus status = ExecutionStatus.OK;
        boolean done = false;
        String message = null;
        String[] lines = stdout.split("\n");
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            if (!line.startsWith(SandboxScripts.MARKER)) {
                continue;
            }
            String[] parts = line.substring(SandboxScripts.MARKER.length()).trim().split(" ", 4);
            switch (parts[0]) {
                case "COMPILE_ERROR" -> {
                    String detail = String.join("\n", Arrays.copyOfRange(lines, i + 1, lines.length));
                    return new Verdict(ExecutionStatus.COMPILE_ERROR, List.of(), detail.strip(), false);
                }
                case "CASE" -> {
                    CaseResult caseResult = parseCase(parts);
                    cases.add(caseResult);
                    if (caseResult.isError()) {
                        status = worse(status, caseResult.status());
                    }
                }
                case "DONE" -> done = true;
                case "FATAL" -> {
                    status = worse(status, ExecutionStatus.RUNTIME_ERROR);
                    message = parts.length > 1 ? decode(parts[1]) : null;
                }
                default -> {
                }
            }
        }

        if (!done && status == ExecutionStatus.OK) {
            status = ExecutionStatus.RUNTIME_ERROR;
            message = "실행이 비정상 종료되었습니다. (exit " + exit.exitCode() + ")";
        }
        if (cases.size() != caseCount && status == ExecutionStatus.OK) {
            status = ExecutionStatus.RUNTIME_ERROR;
        }
        return new Verdict(status, cases, message, done);
    }

    private static CaseResult parseCase(String[] parts) {
        String kind = parts[1];
        long millis = Long.parseLong(parts[2]);
        String body = parts.length > 3 ? decode(parts[3]) : "";
        return switch (kind) {
            case "OK" -> new CaseResult(body, null, millis);
            case "MLE" -> new CaseResult(null, body, millis, ExecutionStatus.MEMORY_LIMIT_EXCEEDED);
            default -> new CaseResult(null, body, millis);
        };
    }

    /**
     * 도중에 끊긴 실행에서 끊기기 전에 끝난 케이스만 모은다. 줄바꿈까지 나온 줄만 믿는다.
     * 결과가 다 나왔어도 실행이 끝까지 가지 못했으니 마지막 케이스는 결과가 없는 것으로 둔다.
     */
    private static List<CaseResult> finishedCases(String stdout, int caseCount) {
        List<CaseResult> cases = new ArrayList<>();
        String prefix = SandboxScripts.MARKER + "CASE ";
        String complete = stdout.substring(0, stdout.lastIndexOf('\n') + 1);
        for (String line : complete.split("\n")) {
            if (cases.size() >= caseCount - 1) {
                break;
            }
            if (!line.startsWith(prefix)) {
                continue;
            }
            try {
                cases.add(parseCase(line.substring(SandboxScripts.MARKER.length()).trim().split(" ", 4)));
            } catch (RuntimeException e) {
                // 사용자 코드가 러너 출력을 흉내 낸 깨진 줄. 여기까지만 쓴다.
                break;
            }
        }
        return cases;
    }

    private static boolean hasOomMarker(String stdout) {
        return stdout.lines().anyMatch(line -> line.equals(SandboxScripts.OOM_MARKER));
    }

    private static ExecutionStatus worse(ExecutionStatus current, ExecutionStatus next) {
        if (current == ExecutionStatus.MEMORY_LIMIT_EXCEEDED || next == ExecutionStatus.MEMORY_LIMIT_EXCEEDED) {
            return ExecutionStatus.MEMORY_LIMIT_EXCEEDED;
        }
        return next;
    }

    private static String tail(String stdout) {
        String flat = stdout.replace("\n", "\\n");
        return flat.length() <= STDOUT_TAIL ? flat : "..." + flat.substring(flat.length() - STDOUT_TAIL);
    }

    private static String decode(String value) {
        return new String(Base64.getDecoder().decode(value.trim()), StandardCharsets.UTF_8);
    }
}
