package com.replywise.ai;

/** Anything that can turn a system prompt + user prompt into text. Gemini today, something else tomorrow. */
public interface AiClient {
    String generate(String systemPrompt, String userPrompt);
}
