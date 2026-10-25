package com.replywise.controller;

import com.replywise.ai.AiClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Separate class (own limit of 2/min) so it cannot interfere with the other integration tests. */
@SpringBootTest(properties = "ratelimit.requests-per-minute=2")
@AutoConfigureMockMvc
class RateLimitIntegrationTest {

    @Autowired MockMvc mockMvc;
    @MockBean AiClient aiClient;

    private ResultActions postFrom(String ip) throws Exception {
        return mockMvc.perform(post("/api/replies")
                .header("X-Forwarded-For", ip)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"emailContent\":\"Hi\"}"));
    }

    @Test
    void thirdRequestInAMinuteIsRejectedWith429() throws Exception {
        when(aiClient.generate(anyString(), anyString())).thenReturn("ok");

        postFrom("10.0.0.1").andExpect(status().isOk());
        postFrom("10.0.0.1").andExpect(status().isOk());
        postFrom("10.0.0.1").andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "60"));
    }

    @Test
    void anotherClientIpHasItsOwnQuota() throws Exception {
        when(aiClient.generate(anyString(), anyString())).thenReturn("ok");

        postFrom("10.0.0.2").andExpect(status().isOk());
        postFrom("10.0.0.2").andExpect(status().isOk());
        postFrom("10.0.0.2").andExpect(status().isTooManyRequests());

        postFrom("10.0.0.3").andExpect(status().isOk());
    }

    @Test
    void onlyTheAiEndpointIsLimited() throws Exception {
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(get("/api/tones")).andExpect(status().isOk());
        }
    }
}
