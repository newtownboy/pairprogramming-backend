package com.develop.pairprogramming.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "sandbox.prepare-on-startup=false")
class H2ConsoleDisabledTest {
    @LocalServerPort
    int port;

    @Test
    void H2_콘솔은_열려_있지_않다() throws Exception {
        HttpResponse<String> response = HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/h2-console/")).build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(response.body()).doesNotContain("H2 Console");
    }
}
