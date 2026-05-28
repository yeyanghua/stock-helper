package com.das.stockhelper.llm.client;


import com.alibaba.cloud.ai.dashscope.api.DashScopeApi;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatOptions;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class DashScopeClient implements LlmClient {

    private ChatModel chatModel;

    @PostConstruct
    public void init() {
        DashScopeApi dashScopeApi = DashScopeApi.builder()
                .apiKey("sk-2fb8f81e3bb4446b8919c3982ce3d8c4")
                .build();
        chatModel = DashScopeChatModel.builder()
                .defaultOptions(DashScopeChatOptions.builder()
                        .model("qwen3.6-plus")
                        .multiModel(true)
                        .build())
                .dashScopeApi(dashScopeApi)
                .build();
    }

    @Override
    public String chat(String prompt) {
        if (chatModel == null) {
            log.warn("ChatModel not initialized");
            return "LLM未初始化";
        }

        try {
            String result = chatModel.call(prompt);
            return result != null ? result : "LLM返回空结果";
        } catch (Exception e) {
            log.error("DashScope API调用失败", e);
            return "LLM调用失败: " + e.getMessage();
        }
    }

    @Override
    public String getName() {
        return "dashScope";
    }
}
