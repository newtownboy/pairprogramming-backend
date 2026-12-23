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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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

/** 답안 저장과 채점 뒤에 남는 제출 기록을 HTTP로 확인한다. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "sandbox.prepare-on-startup=false")
class ProblemAnswerSubmitApiTest {
    @LocalServerPort
    int port;

    @MockitoBean
    DockerSandboxExecutor codeExecutor;

    private final HttpClient client = HttpClient.newHttpClient();
    private String token;

    @BeforeEach
    void setUp() throws Exception {
        when(codeExecutor.execute(any())).thenAnswer(call -> {
            List<String> inputs = call.<ExecutionRequest>getArgument(0).inputs();
            return new ExecutionResult(ExecutionStatus.OK,
                    inputs.stream().map(input -> new CaseResult("wrong", null, 1)).toList(), null, 10);
        });
        token = signUpAndSignIn();
    }

    @Test
    void 제출_기록은_화면이_쓰는_값만_최신순으로_준다() throws Exception {
        String uuid = openProblem();
        compile("first");
        compile("second");
        compile("third");

        String body = submits("&uuid=" + uuid);
        DocumentContext json = JsonPath.parse(body);

        assertThat(json.<String>read("$.status")).isEqualTo("SUCCESS");
        assertThat(json.<List<String>>read("$.data[*].code")).containsExactly("third", "second", "first");
        assertThat(json.<List<Map<String, Object>>>read("$.data")).allSatisfy(row -> {
            assertThat(row).containsOnlyKeys("submitDate", "language", "status", "code");
            assertThat(row).containsEntry("language", "PYTHON").containsEntry("status", "FAIL");
            assertThat((String) row.get("submitDate")).matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}.*");
        });
        assertThat(body).doesNotContainIgnoringCase("password").doesNotContainIgnoringCase("email").doesNotContainIgnoringCase("member");
    }

    @Test
    void 다른_회원의_uuid를_보내도_내_기록만_나온다() throws Exception {
        String otherUuid = openProblem();
        compile("other");

        token = signUpAndSignIn();
        assertThat(codes(submits("&uuid=" + otherUuid))).isEmpty();

        openProblem();
        compile("mine");
        assertThat(codes(submits("&uuid=" + otherUuid))).containsExactly("mine");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "&uuid=", "&uuid=not-a-uuid"})
    void uuid가_없거나_이상해도_내_기록이_나온다(String uuidParameter) throws Exception {
        openProblem();
        compile("mine");

        assertThat(codes(submits(uuidParameter))).containsExactly("mine");
    }

    @Test
    void 저장할_답안이_없으면_만들어서_저장한다() throws Exception {
        String response = post("/api/problems/answer", answer(1, "saved"));

        assertThat(JsonPath.<String>read(response, "$.status")).isEqualTo("SUCCESS");
        assertThat(savedCode()).isEqualTo("saved");
    }

    @Test
    void 답안_없이_채점해도_답안과_제출_기록이_남는다() throws Exception {
        compile("judged");

        assertThat(codes(submits(""))).containsExactly("judged");
        assertThat(savedCode()).isEqualTo("judged");
    }

    @Test
    void 없는_문제에_저장하면_성공으로_응답하지_않는다() throws Exception {
        String response = post("/api/problems/answer", answer(999_999, "lost"));

        assertThat(JsonPath.<String>read(response, "$.status")).isEqualTo("ERROR");
    }

    /** 문제 화면을 처음 열 때처럼 기본 답안을 만들고 uuid를 받는다. */
    private String openProblem() throws Exception {
        return JsonPath.read(get("/api/problems/format?problemId=1&language=PYTHON"), "$.data.uuid");
    }

    private String savedCode() throws Exception {
        return JsonPath.read(get("/api/problems/format?problemId=1&language=PYTHON"), "$.data.code");
    }

    private void compile(String code) throws Exception {
        assertThat(JsonPath.<String>read(post("/api/problems/compile", answer(1, code)), "$.status")).isEqualTo("SUCCESS");
    }

    private String submits(String extraParameter) throws Exception {
        return get("/api/problems/answer/submit?problemId=1" + extraParameter);
    }

    private static List<String> codes(String submitsBody) {
        assertThat(JsonPath.<String>read(submitsBody, "$.status")).as(submitsBody).isEqualTo("SUCCESS");
        return JsonPath.read(submitsBody, "$.data[*].code");
    }

    private static String answer(long problemId, String code) {
        return "{\"problemId\":" + problemId + ",\"language\":\"PYTHON\",\"code\":\"" + code + "\"}";
    }

    private String signUpAndSignIn() throws Exception {
        String member = "{\"email\":\"" + UUID.randomUUID() + "@example.com\",\"password\":\"password1!\",\"name\":\"제출\"}";
        post("/api/members/signup", member);
        return JsonPath.read(post("/api/members/signin", member), "$.data.accessToken");
    }

    private String get(String path) throws Exception {
        return send(HttpRequest.newBuilder(uri(path)).GET());
    }

    private String post(String path, String json) throws Exception {
        return send(HttpRequest.newBuilder(uri(path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json)));
    }

    private URI uri(String path) {
        return URI.create("http://127.0.0.1:" + port + path);
    }

    private String send(HttpRequest.Builder request) throws Exception {
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString()).body();
    }
}
