package org.example.alert;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.ai.chat.messages.*;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;

import java.io.IOException;
import java.util.*;

/** Preserve agent turns and tool results. Only the agent may execute callbacks. */
final class InvestigationProtocol {
    private final List<Object> messages=new ArrayList<>();
    private final Map<String,Object> tools=new LinkedHashMap<>();
    private final ObjectMapper mapper;

    InvestigationProtocol(ObjectMapper mapper,Prompt prompt) {
        this.mapper=mapper;
        for (var m:prompt.getInstructions()) {
            if (m instanceof ToolResponseMessage tool) {
                for (var r:tool.getResponses())
                    messages.add(Map.of("role","tool","tool_call_id",r.id(),"content",r.responseData()));
                continue;
            }
            var item=new LinkedHashMap<String,Object>();
            item.put("role",m.getMessageType().getValue());
            item.put("content",Objects.toString(m.getText(),""));
            if (m instanceof AssistantMessage assistant && assistant.hasToolCalls())
                item.put("tool_calls",assistant.getToolCalls().stream().map(c -> Map.of(
                        "id",c.id(),"type","function","function",Map.of("name",c.name(),"arguments",c.arguments()))).toList());
            messages.add(item);
        }
        if (prompt.getOptions() instanceof ToolCallingChatOptions options) {
            for (var cb:options.getToolCallbacks()) {
                var d=cb.getToolDefinition();
                try {
                    tools.put(d.name(),Map.of("type","function","function",Map.of("name",d.name(),
                            "description",d.description(),"parameters",mapper.readTree(d.inputSchema()))));
                } catch (IOException e) { throw new IllegalArgumentException("Invalid agent tool schema",e); }
            }
        }
    }

    Map<String,Object> body(String model) {
        var body=new LinkedHashMap<String,Object>();
        body.put("messages",messages);
        body.put("model",model);
        body.put("stream",false);
        if (!tools.isEmpty()) body.put("tools",tools.values());
        return body;
    }

    ChatResponse response(JsonNode json) throws IOException {
        var choice=json.path("choices").path(0);
        if ("length".equals(choice.path("finish_reason").asText())) return null;
        var message=choice.path("message");
        String text=message.path("content").asText("");
        var calls=new ArrayList<AssistantMessage.ToolCall>();
        for (var call:message.path("tool_calls")) {
            var fn=call.path("function");
            String name=fn.path("name").asText("");
            String id=call.path("id").asText("");
            String args=fn.path("arguments").asText("");
            if (!tools.containsKey(name) || id.isBlank() || !calls.isEmpty()
                    || args.isBlank() || !mapper.readTree(args).isObject()) return null;
            calls.add(new AssistantMessage.ToolCall(id,"function",name,args));
        }
        if (calls.isEmpty() && text.isBlank()) return null;
        var usage=json.path("usage");
        var metadata=ChatResponseMetadata.builder().model(json.path("model").asText(""))
                .usage(new DefaultUsage(usage.path("prompt_tokens").asInt(),usage.path("completion_tokens").asInt())).build();
        return new ChatResponse(List.of(new Generation(AssistantMessage.builder()
                .content(text).toolCalls(calls).build())),metadata);
    }
}
