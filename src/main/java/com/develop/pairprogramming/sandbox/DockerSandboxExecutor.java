package com.develop.pairprogramming.sandbox;

import com.develop.pairprogramming.model.ProblemLanguage;
import com.github.dockerjava.api.DockerClient;
import com.github.dockerjava.api.async.ResultCallback;
import com.github.dockerjava.api.command.InspectContainerResponse;
import com.github.dockerjava.api.command.WaitContainerResultCallback;
import com.github.dockerjava.api.exception.DockerClientException;
import com.github.dockerjava.api.exception.NotFoundException;
import com.github.dockerjava.api.model.Capability;
import com.github.dockerjava.api.model.Container;
import com.github.dockerjava.api.model.Frame;
import com.github.dockerjava.api.model.HostConfig;
import com.github.dockerjava.api.model.LogConfig;
import com.github.dockerjava.api.model.StreamType;
import com.github.dockerjava.api.model.Ulimit;
import lombok.extern.slf4j.Slf4j;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 제출마다 일회용 컨테이너를 띄워 사용자 코드를 실행한다.
 * 네트워크 없음, 메모리·CPU·프로세스 수 제한, 읽기 전용 루트 파일 시스템, nobody 사용자, capability 전부 제거.
 * 자세한 이유는 docs/adr/0001-sandbox-code-execution.md 참고.
 */
@Slf4j
public class DockerSandboxExecutor implements CodeExecutor {
    static final String LABEL = "pairprogramming.sandbox";

    private final DockerClient docker;
    private final SandboxProperties properties;
    private final Semaphore slots;

    public DockerSandboxExecutor(DockerClient docker, SandboxProperties properties) {
        this.docker = docker;
        this.properties = properties;
        this.slots = new Semaphore(properties.getMaxConcurrent());
    }

    @Override
    public ExecutionResult execute(ExecutionRequest request) {
        long start = System.currentTimeMillis();
        String rejected = validate(request);
        if (rejected != null) {
            return ExecutionResult.of(ExecutionStatus.SYSTEM_ERROR, rejected, 0);
        }

        boolean acquired = false;
        try {
            acquired = slots.tryAcquire(properties.getAcquireTimeout().toMillis(), TimeUnit.MILLISECONDS);
            if (!acquired) {
                return ExecutionResult.of(ExecutionStatus.SYSTEM_ERROR, "실행 중인 코드가 많습니다. 잠시 후 다시 실행해 주세요.", 0);
            }
            return runInContainer(request, start);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return ExecutionResult.of(ExecutionStatus.SYSTEM_ERROR, "실행이 중단되었습니다.", elapsed(start));
        } catch (RuntimeException e) {
            log.error("샌드박스 실행 실패", e);
            return ExecutionResult.of(ExecutionStatus.SYSTEM_ERROR, "코드 실행 환경에 문제가 있습니다.", elapsed(start));
        } finally {
            if (acquired) {
                slots.release();
            }
        }
    }

    /**
     * 서버가 실행 도중 죽으면 컨테이너가 지워지지 않고 남는다. 서버를 시작할 때 라벨로 찾아서 지운다.
     *
     * @return 지운 컨테이너 수
     */
    public int removeLeftovers() {
        List<Container> leftovers = docker.listContainersCmd()
                .withShowAll(true)
                .withLabelFilter(List.of(LABEL))
                .exec();
        leftovers.forEach(container -> remove(container.getId()));
        if (!leftovers.isEmpty()) {
            log.warn("남아 있던 샌드박스 컨테이너 {}개를 지웠습니다.", leftovers.size());
        }
        return leftovers.size();
    }

    /**
     * 이미지 내려받기와 첫 컨테이너 기동은 느려서, 첫 제출이 시간 제한에 걸리지 않도록 미리 한 번씩 실행해 둔다.
     */
    public void warmUp() {
        execute(new ExecutionRequest(ProblemLanguage.JAVA,
                "public class Solution { public static String solution(String input) { return input; } }", List.of("warm-up")));
        execute(new ExecutionRequest(ProblemLanguage.PYTHON,
                "def solution(input):\n    return input\n", List.of("warm-up")));
    }

    private String validate(ExecutionRequest request) {
        if (request.code() == null || request.code().isBlank()) {
            return "코드가 비어 있습니다.";
        }
        if (request.code().getBytes(StandardCharsets.UTF_8).length > properties.getCodeLimitBytes()) {
            return "코드가 너무 깁니다.";
        }
        int inputBytes = request.inputs().stream().mapToInt(i -> i.getBytes(StandardCharsets.UTF_8).length).sum();
        if (inputBytes > properties.getInputLimitBytes()) {
            return "테스트 입력이 너무 깁니다.";
        }
        return null;
    }

    private ExecutionResult runInContainer(ExecutionRequest request, long start) throws InterruptedException {
        SandboxProperties.Language language = languageOf(request.language());
        ensureImage(language.getImage());

        String containerId = docker.createContainerCmd(language.getImage())
                .withUser(properties.getUser())
                .withWorkingDir("/tmp")
                .withNetworkDisabled(true)
                .withLabels(Map.of(LABEL, "true"))
                .withEnv(
                        "HOME=/tmp",
                        "PP_CODE=" + encode(request.code()),
                        "PP_RUNNER=" + encode(SandboxScripts.runner(request.language())),
                        "PP_INPUTS=" + request.inputs().stream().map(DockerSandboxExecutor::encode).collect(Collectors.joining(",")))
                .withEntrypoint("sh", "-c")
                .withCmd(SandboxScripts.command(request.language()))
                .withHostConfig(hostConfig(language))
                .exec()
                .getId();

        try {
            docker.startContainerCmd(containerId).exec();
            boolean finished = waitFor(containerId);
            if (!finished) {
                docker.killContainerCmd(containerId).exec();
                return new ExecutionResult(ExecutionStatus.TIME_LIMIT_EXCEEDED, List.of(),
                        "실행 시간 제한(" + properties.getTimeLimit().toSeconds() + "초)을 넘었습니다.", elapsed(start));
            }

            InspectContainerResponse.ContainerState state = docker.inspectContainerCmd(containerId).exec().getState();
            Logs logs = readLogs(containerId);
            return toResult(state, logs, request.inputs().size(), elapsed(start));
        } finally {
            remove(containerId);
        }
    }

    private HostConfig hostConfig(SandboxProperties.Language language) {
        long memory = language.getMemoryMb() * 1024 * 1024;
        return HostConfig.newHostConfig()
                .withNetworkMode("none")
                .withMemory(memory)
                .withMemorySwap(memory)
                .withNanoCPUs(properties.getNanoCpus())
                .withPidsLimit(properties.getPidsLimit())
                .withReadonlyRootfs(true)
                .withTmpFs(Map.of("/tmp", "rw,noexec,nosuid,nodev,size=" + properties.getTmpfsSize() + ",mode=1777"))
                .withCapDrop(Capability.values())
                .withSecurityOpts(List.of("no-new-privileges"))
                .withUlimits(List.of(new Ulimit("nofile", 256L, 256L), new Ulimit("fsize", 16L * 1024 * 1024, 16L * 1024 * 1024)))
                .withLogConfig(new LogConfig(LogConfig.LoggingType.JSON_FILE, Map.of("max-size", "1m", "max-file", "1")));
    }

    private boolean waitFor(String containerId) {
        try (WaitContainerResultCallback callback = docker.waitContainerCmd(containerId).exec(new WaitContainerResultCallback())) {
            callback.awaitStatusCode(properties.getTimeLimit().toMillis(), TimeUnit.MILLISECONDS);
            return true;
        } catch (DockerClientException e) {
            // awaitStatusCode는 시간 안에 끝나지 않으면 DockerClientException을 던진다
            return false;
        } catch (java.io.IOException e) {
            return true;
        }
    }

    private ExecutionResult toResult(InspectContainerResponse.ContainerState state, Logs logs, int caseCount, long elapsed) {
        if (Boolean.TRUE.equals(state.getOOMKilled())) {
            return new ExecutionResult(ExecutionStatus.MEMORY_LIMIT_EXCEEDED, List.of(), "메모리 제한을 넘었습니다.", elapsed);
        }
        if (logs.truncated()) {
            return new ExecutionResult(ExecutionStatus.OUTPUT_LIMIT_EXCEEDED, List.of(), "출력이 너무 깁니다.", elapsed);
        }

        List<CaseResult> cases = new ArrayList<>();
        ExecutionStatus status = ExecutionStatus.OK;
        boolean done = false;
        String message = null;
        String[] lines = logs.stdout().split("\n");
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            if (!line.startsWith(SandboxScripts.MARKER)) {
                continue;
            }
            String[] parts = line.substring(SandboxScripts.MARKER.length()).trim().split(" ", 4);
            switch (parts[0]) {
                case "COMPILE_ERROR" -> {
                    String detail = String.join("\n", java.util.Arrays.copyOfRange(lines, i + 1, lines.length));
                    return new ExecutionResult(ExecutionStatus.COMPILE_ERROR, List.of(), detail.strip(), elapsed);
                }
                case "CASE" -> {
                    String kind = parts[1];
                    long millis = Long.parseLong(parts[2]);
                    String body = parts.length > 3 ? decode(parts[3]) : "";
                    if (kind.equals("OK")) {
                        cases.add(new CaseResult(body, null, millis));
                    } else {
                        cases.add(new CaseResult(null, body, millis));
                        status = worse(status, kind.equals("MLE") ? ExecutionStatus.MEMORY_LIMIT_EXCEEDED : ExecutionStatus.RUNTIME_ERROR);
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
            message = "실행이 비정상 종료되었습니다. (exit " + state.getExitCodeLong() + ")";
        }
        if (cases.size() != caseCount && status == ExecutionStatus.OK) {
            status = ExecutionStatus.RUNTIME_ERROR;
        }
        return new ExecutionResult(status, cases, message, elapsed);
    }

    private static ExecutionStatus worse(ExecutionStatus current, ExecutionStatus next) {
        if (current == ExecutionStatus.MEMORY_LIMIT_EXCEEDED || next == ExecutionStatus.MEMORY_LIMIT_EXCEEDED) {
            return ExecutionStatus.MEMORY_LIMIT_EXCEEDED;
        }
        return next;
    }

    private record Logs(String stdout, boolean truncated) {
    }

    private Logs readLogs(String containerId) throws InterruptedException {
        int limit = properties.getOutputLimitBytes();
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        boolean[] truncated = {false};
        ResultCallback.Adapter<Frame> callback = new ResultCallback.Adapter<>() {
            @Override
            public void onNext(Frame frame) {
                if (frame.getStreamType() != StreamType.STDOUT) {
                    return;
                }
                byte[] payload = frame.getPayload();
                if (stdout.size() + payload.length > limit) {
                    truncated[0] = true;
                    return;
                }
                stdout.writeBytes(payload);
            }
        };
        docker.logContainerCmd(containerId).withStdOut(true).withStdErr(false).exec(callback)
                .awaitCompletion(10, TimeUnit.SECONDS);
        return new Logs(stdout.toString(StandardCharsets.UTF_8), truncated[0]);
    }

    private void ensureImage(String image) throws InterruptedException {
        try {
            docker.inspectImageCmd(image).exec();
        } catch (NotFoundException e) {
            log.info("샌드박스 이미지 내려받는 중: {}", image);
            docker.pullImageCmd(image).start().awaitCompletion(10, TimeUnit.MINUTES);
        }
    }

    private void remove(String containerId) {
        try {
            docker.removeContainerCmd(containerId).withForce(true).exec();
        } catch (RuntimeException e) {
            log.warn("샌드박스 컨테이너 삭제 실패: {}", containerId, e);
        }
    }

    private SandboxProperties.Language languageOf(ProblemLanguage language) {
        return switch (language) {
            case JAVA -> properties.getJava();
            case PYTHON -> properties.getPython();
        };
    }

    private static long elapsed(long start) {
        return System.currentTimeMillis() - start;
    }

    private static String encode(String value) {
        return Base64.getEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private static String decode(String value) {
        return new String(Base64.getDecoder().decode(value.trim()), StandardCharsets.UTF_8);
    }
}
