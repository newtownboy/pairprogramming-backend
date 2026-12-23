package com.develop.pairprogramming.controller;

import com.develop.pairprogramming.sandbox.CaseResult;
import com.develop.pairprogramming.sandbox.DockerSandboxExecutor;
import com.develop.pairprogramming.sandbox.ExecutionRequest;
import com.develop.pairprogramming.sandbox.ExecutionResult;
import com.develop.pairprogramming.sandbox.ExecutionStatus;
import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/** POST /api/problems/compile의 응답 JSON. 화면이 쓰는 기존 필드가 그대로인지도 같이 본다. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "sandbox.prepare-on-startup=false")
class ProblemCompileApiTest {
    private static final String DIAGNOSTICS = "exit=1 oomKilled=false secret-diagnostics";

    @LocalServerPort
    int port;

    @MockitoBean
    DockerSandboxExecutor codeExecutor;

    private final HttpClient client = HttpClient.newHttpClient();
    private String token;

    @BeforeEach
    void signIn() throws Exception {
        String member = "{\"email\":\"" + UUID.randomUUID() + "@example.com\",\"password\":\"password1!\",\"name\":\"채점\"}";
        post("/api/members/signup", member);
        token = JsonPath.parse(post("/api/members/signin", member)).read("$.data.accessToken");
    }

    @Test
    void 오답이면_기존_배열은_그대로고_judge가_추가된다() throws Exception {
        when(codeExecutor.execute(any())).thenAnswer(call -> {
            List<String> inputs = call.<ExecutionRequest>getArgument(0).inputs();
            return new ExecutionResult(ExecutionStatus.OK,
                    inputs.stream().map(input -> new CaseResult(input, null, 1)).toList(), null, 812, DIAGNOSTICS);
        });

        String body = compile();
        DocumentContext json = JsonPath.parse(body);

        assertThat(json.<String>read("$.status")).isEqualTo("SUCCESS");
        assertThat(json.<Map<String, Object>>read("$.data[0]")).containsKeys(
                "problemTestCaseNo", "input", "expectedOutput", "actualOutput", "message", "status");
        assertThat(json.<Map<String, Object>>read("$.judge")).containsOnlyKeys(
                "problemId", "language", "status", "firstFailedCase", "compileErrorLine", "elapsedMillis");
        assertThat(json.<String>read("$.judge.status")).isEqualTo("WRONG_ANSWER");
        assertThat(json.<Integer>read("$.judge.problemId")).isEqualTo(1);
        assertThat(json.<String>read("$.judge.language")).isEqualTo("PYTHON");
        assertThat(json.<Integer>read("$.judge.elapsedMillis")).isEqualTo(812);
        assertThat(json.<Map<String, Object>>read("$.judge.firstFailedCase")).containsOnlyKeys(
                "no", "input", "expected", "actual", "inputTruncated", "expectedTruncated", "actualTruncated");
        assertThat(body).doesNotContain("diagnostics");
    }

    @Test
    void 컴파일_오류는_기존처럼_ERROR와_message로_오고_judge에_줄_번호가_있다() throws Exception {
        when(codeExecutor.execute(any())).thenReturn(new ExecutionResult(ExecutionStatus.COMPILE_ERROR, List.of(),
                "expected ':' (solution.py, line 1)", 300, DIAGNOSTICS));

        String body = compile();
        DocumentContext json = JsonPath.parse(body);

        assertThat(json.<String>read("$.status")).isEqualTo("ERROR");
        assertThat(json.<String>read("$.message")).isEqualTo("expected ':' (solution.py, line 1)");
        assertThat(json.<Object>read("$.data")).isNull();
        assertThat(json.<String>read("$.judge.status")).isEqualTo("COMPILE_ERROR");
        assertThat(json.<Integer>read("$.judge.compileErrorLine")).isEqualTo(1);
        assertThat(json.<Object>read("$.judge.firstFailedCase")).isNull();
        assertThat(body).doesNotContain("diagnostics");
    }

    private String compile() throws Exception {
        return post("/api/problems/compile", "{\"problemId\":1,\"language\":\"PYTHON\",\"code\":\"code\"}");
    }

    private String post(String path, String json) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json));
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString()).body();
    }
}
