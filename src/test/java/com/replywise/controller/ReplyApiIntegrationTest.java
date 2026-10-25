package com.replywise.controller;

import com.replywise.ai.AiClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Whole app (controller + validation + error handling) with the AI call replaced by a fake. */
@SpringBootTest(properties = "ratelimit.requests-per-minute=1000")
@AutoConfigureMockMvc
class ReplyApiIntegrationTest {

    @Autowired MockMvc mockMvc;
    @MockBean AiClient aiClient;

    private org.springframework.test.web.servlet.ResultActions postReply(String json) throws Exception {
        return mockMvc.perform(post("/api/replies").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void validRequestReturnsReply() throws Exception {
        when(aiClient.generate(anyString(), anyString())).thenReturn("Hello!");

        postReply("{\"emailContent\":\"Can we meet?\",\"tone\":\"FRIENDLY\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reply").value("Hello!"))
                .andExpect(jsonPath("$.tone").value("FRIENDLY"));
    }

    @Test
    void toneIsCaseInsensitiveAndOptional() throws Exception {
        when(aiClient.generate(anyString(), anyString())).thenReturn("Hello!");

        postReply("{\"emailContent\":\"Hi\",\"tone\":\"formal\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tone").value("FORMAL"));

        postReply("{\"emailContent\":\"Hi\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tone").value("PROFESSIONAL"));
    }

    @Test
    void blankEmailReturns400() throws Exception {
        postReply("{\"emailContent\":\"   \",\"tone\":\"FORMAL\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").isNotEmpty());
    }

    @Test
    void tooLongEmailReturns400() throws Exception {
        String longEmail = "a".repeat(5001);

        postReply("{\"emailContent\":\"" + longEmail + "\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").isNotEmpty());
    }

    @Test
    void emailOfExactlyMaxLengthIsAccepted() throws Exception {
        when(aiClient.generate(anyString(), anyString())).thenReturn("ok");

        postReply("{\"emailContent\":\"" + "a".repeat(5000) + "\"}").andExpect(status().isOk());
    }

    @Test
    void unknownToneReturns400() throws Exception {
        postReply("{\"emailContent\":\"Hi\",\"tone\":\"ANGRY\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").isNotEmpty());
    }

    @Test
    void malformedJsonReturns400() throws Exception {
        postReply("{not json").andExpect(status().isBadRequest());
    }

    @Test
    void aiFailureIsReturnedAsCleanJsonError() throws Exception {
        when(aiClient.generate(anyString(), anyString()))
                .thenThrow(new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The AI service is not available right now."));

        postReply("{\"emailContent\":\"Hi\"}")
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.error").value("The AI service is not available right now."));
    }

    @Test
    void tonesEndpointListsAllTones() throws Exception {
        mockMvc.perform(get("/api/tones"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[0].id").value("PROFESSIONAL"));
    }

    @Test
    void healthEndpointIsUp() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }
}
