package com.das.stockhelper.llm.client;

public interface LlmClient {
    String chat(String prompt);
    String getName();
}
