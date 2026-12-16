package com.develop.pairprogramming.controller;

import com.develop.pairprogramming.model.Member;
import com.develop.pairprogramming.repository.MemberRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "sandbox.prepare-on-startup=false")
class MemberApiControllerTest {
    private static final String BCRYPT_PATTERN = "^\\$2[aby]\\$\\d{2}\\$[./A-Za-z0-9]{53}$";

    @LocalServerPort
    int port;

    @Autowired
    MemberRepository memberRepository;

    private final HttpClient client = HttpClient.newHttpClient();

    @Test
    void 회원가입하면_비밀번호가_BCrypt_형식으로_저장된다() throws Exception {
        String email = newEmail();

        HttpResponse<String> response = post("/api/members/signup", body(email, "password1!", "가입자"));

        assertThat(response.body()).contains("\"status\":\"SUCCESS\"").doesNotContain("password1!");
        List<Member> saved = memberRepository.findMemberByEmail(email);
        assertThat(saved).hasSize(1);
        assertThat(saved.get(0).getPassword()).matches(BCRYPT_PATTERN);
    }

    @Test
    void 같은_비밀번호라도_회원마다_저장값이_다르다() throws Exception {
        String first = newEmail();
        String second = newEmail();

        post("/api/members/signup", body(first, "same-password", "하나"));
        post("/api/members/signup", body(second, "same-password", "둘"));

        String firstHash = memberRepository.findMemberByEmail(first).get(0).getPassword();
        String secondHash = memberRepository.findMemberByEmail(second).get(0).getPassword();
        assertThat(firstHash).isNotEqualTo(secondHash);
    }

    @Test
    void 가입한_비밀번호로_로그인하면_토큰을_받는다() throws Exception {
        String email = newEmail();
        post("/api/members/signup", body(email, "password1!", "로그인"));

        HttpResponse<String> response = post("/api/members/signin", body(email, "password1!", null));

        assertThat(response.body()).contains("\"status\":\"SUCCESS\"").contains("accessToken");
    }

    @Test
    void 틀린_비밀번호로_로그인하면_실패한다() throws Exception {
        String email = newEmail();
        post("/api/members/signup", body(email, "password1!", "실패"));

        HttpResponse<String> response = post("/api/members/signin", body(email, "wrong-password", null));

        assertThat(response.body()).contains("\"status\":\"ERROR\"").doesNotContain("accessToken");
    }

    @Test
    void 없는_이메일로_로그인하면_실패한다() throws Exception {
        HttpResponse<String> response = post("/api/members/signin", body(newEmail(), "password1!", null));

        assertThat(response.body()).contains("\"status\":\"ERROR\"").doesNotContain("accessToken");
    }

    @Test
    void 없는_이메일과_틀린_비밀번호는_같은_메시지로_실패한다() throws Exception {
        String email = newEmail();
        post("/api/members/signup", body(email, "password1!", "메시지"));

        HttpResponse<String> wrongPassword = post("/api/members/signin", body(email, "wrong-password", null));
        HttpResponse<String> unknownEmail = post("/api/members/signin", body(newEmail(), "password1!", null));

        assertThat(wrongPassword.body()).isEqualTo(unknownEmail.body());
    }

    @Test
    void 비밀번호가_72바이트를_넘으면_가입되지_않는다() throws Exception {
        String email = newEmail();
        String longPassword = "가".repeat(25); // UTF-8 75바이트

        HttpResponse<String> response = post("/api/members/signup", body(email, longPassword, "긴비번"));

        assertThat(response.body()).contains("\"status\":\"ERROR\"").contains("72바이트").doesNotContain("cannot be more than");
        assertThat(memberRepository.findMemberByEmail(email)).isEmpty();
    }

    @Test
    void 비밀번호가_딱_72바이트면_가입하고_로그인할_수_있다() throws Exception {
        String email = newEmail();
        String password = "가".repeat(24); // UTF-8 72바이트

        post("/api/members/signup", body(email, password, "경계값"));
        HttpResponse<String> response = post("/api/members/signin", body(email, password, null));

        assertThat(response.body()).contains("\"status\":\"SUCCESS\"").contains("accessToken");
    }

    @Test
    void 로그인에_72바이트를_넘는_비밀번호가_오면_일반_실패로_응답한다() throws Exception {
        String email = newEmail();
        post("/api/members/signup", body(email, "password1!", "긴로그인"));

        HttpResponse<String> longPassword = post("/api/members/signin", body(email, "가".repeat(25), null));
        HttpResponse<String> unknownEmail = post("/api/members/signin", body(newEmail(), "password1!", null));

        assertThat(longPassword.body()).isEqualTo(unknownEmail.body());
    }

    private String newEmail() {
        return UUID.randomUUID() + "@example.com";
    }

    private String body(String email, String password, String name) {
        String nameField = name == null ? "" : ",\"name\":\"" + name + "\"";
        return "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"" + nameField + "}";
    }

    private HttpResponse<String> post(String path, String json) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
