package com.replywise.dto;

import com.replywise.model.Tone;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class Dtos {

    private Dtos() {
    }

    public record ReplyRequest(
            @NotBlank(message = "Email content is required")
            @Size(max = 5000, message = "Email is too long (max 5000 characters)")
            String emailContent,
            Tone tone,                       // optional, defaults to PROFESSIONAL
            @Size(max = 300, message = "Instructions are too long (max 300 characters)")
            String instructions) {           // optional, e.g. "decline politely and suggest next week"
    }

    public record ReplyResponse(String reply, Tone tone) {
    }

    public record ToneInfo(String id, String label) {
    }
}
