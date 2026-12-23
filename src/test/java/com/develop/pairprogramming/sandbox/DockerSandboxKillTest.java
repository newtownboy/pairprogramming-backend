package com.develop.pairprogramming.sandbox;

import com.develop.pairprogramming.model.ProblemLanguage;
import com.github.dockerjava.api.DockerClient;
import com.github.dockerjava.api.async.ResultCallback;
import com.github.dockerjava.api.command.CreateContainerCmd;
import com.github.dockerjava.api.command.CreateContainerResponse;
import com.github.dockerjava.api.command.KillContainerCmd;
import com.github.dockerjava.api.command.LogContainerCmd;
import com.github.dockerjava.api.command.RemoveContainerCmd;
import com.github.dockerjava.api.command.WaitContainerCmd;
import com.github.dockerjava.api.exception.ConflictException;
import com.github.dockerjava.api.exception.InternalServerErrorException;
import com.github.dockerjava.api.model.Frame;
import com.github.dockerjava.api.model.StreamType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 제한 시간이 지나 컨테이너를 kill할 때의 판정. 타이밍을 맞추기 어려워 Docker 응답을 가짜로 만든다. */
class DockerSandboxKillTest {
    private static final String ID = "container-1";

    private final DockerClient docker = mock(DockerClient.class, RETURNS_DEEP_STUBS);
    private final KillContainerCmd kill = mock(KillContainerCmd.class);
    private final RemoveContainerCmd remove = mock(RemoveContainerCmd.class, RETURNS_SELF);
    private DockerSandboxExecutor executor;

    @BeforeEach
    void setUp() {
        CreateContainerCmd create = mock(CreateContainerCmd.class, RETURNS_SELF);
        CreateContainerResponse created = new CreateContainerResponse();
        created.setId(ID);
        doReturn(created).when(create).exec();
        when(docker.createContainerCmd(any())).thenReturn(create);

        // 응답을 주지 않아서 제한 시간이 그대로 지나간다
        WaitContainerCmd wait = mock(WaitContainerCmd.class);
        doAnswer(call -> call.getArgument(0)).when(wait).exec(any());
        when(docker.waitContainerCmd(ID)).thenReturn(wait);

        when(docker.killContainerCmd(ID)).thenReturn(kill);
        when(docker.removeContainerCmd(ID)).thenReturn(remove);

        SandboxProperties properties = new SandboxProperties();
        properties.setTimeLimit(Duration.ofMillis(50));
        executor = new DockerSandboxExecutor(docker, properties);
    }

    private void containerPrinted(String stdout) {
        LogContainerCmd logs = mock(LogContainerCmd.class, RETURNS_SELF);
        doAnswer(call -> {
            ResultCallback<Frame> callback = call.getArgument(0);
            callback.onNext(new Frame(StreamType.STDOUT, stdout.getBytes(StandardCharsets.UTF_8)));
            callback.onComplete();
            return callback;
        }).when(logs).exec(any());
        when(docker.logContainerCmd(ID)).thenReturn(logs);
    }

    private ExecutionResult run() {
        return executor.execute(new ExecutionRequest(ProblemLanguage.PYTHON, "code", List.of("a", "b")));
    }

    @Test
    void kill하기_직전에_끝난_컨테이너도_시간_초과다() {
        // 결과가 다 나왔어도 제한 시간을 넘겼으므로 통과로 바뀌면 안 된다
        containerPrinted("@@PP CASE OK 3 YQ==\n@@PP CASE OK 3 Yg==\n@@PP DONE\n");
        when(kill.exec()).thenThrow(new ConflictException("container " + ID + " is not running"));

        ExecutionResult result = run();

        assertThat(result.status()).as("%s", result).isEqualTo(ExecutionStatus.TIME_LIMIT_EXCEEDED);
        assertThat(result.cases()).extracting(CaseResult::output).containsExactly("a");
        assertThat(result.diagnostics()).contains("already stopped");
        verify(remove).exec();
    }

    @Test
    void Docker가_409가_아닌_오류를_주면_시스템_오류다() {
        containerPrinted("");
        when(kill.exec()).thenThrow(new InternalServerErrorException("cannot kill container"));

        assertThat(run().status()).isEqualTo(ExecutionStatus.SYSTEM_ERROR);
        verify(remove).exec();
    }

    @Test
    void kill할_때_Docker_연결이_끊기면_시스템_오류다() {
        containerPrinted("");
        when(kill.exec()).thenThrow(new RuntimeException(new SocketException("Connection reset")));

        assertThat(run().status()).isEqualTo(ExecutionStatus.SYSTEM_ERROR);
        verify(remove).exec();
    }
}
