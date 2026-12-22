package org.example.alert;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lark.oapi.event.EventDispatcher;
import com.lark.oapi.service.im.ImService;
import com.lark.oapi.service.im.v1.model.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.*;

@Component
@org.springframework.context.annotation.Lazy(false)
@ConditionalOnProperty(name={"alerting.enabled","feishu.enabled"},havingValue="true")
public class FeishuBot {
    private static final org.slf4j.Logger log=org.slf4j.LoggerFactory.getLogger(FeishuBot.class);
    private final ScheduledExecutorService sender=Executors.newSingleThreadScheduledExecutor();
    private final ExecutorService receiver=Executors.newSingleThreadExecutor();
    private final FeishuQueue queue;
    private final ObjectMapper json;
    private final com.lark.oapi.Client client;
    private final com.lark.oapi.ws.Client socket;

    public FeishuBot(FeishuQueue queue, ObjectMapper json, @Value("${feishu.app-id:}") String id,
                     @Value("${feishu.app-secret:}") String secret) {
        if (id.isBlank() || secret.isBlank() || !queue.chat.matches("oc_[a-zA-Z0-9_-]+"))
            throw new IllegalStateException("Missing Feishu credentials or group ID");
        this.queue=queue;
        this.json=json;
        client=com.lark.oapi.Client.newBuilder(id,secret).requestTimeout(6,TimeUnit.SECONDS)
                .logReqAtDebug(false).build();
        var dispatcher=EventDispatcher.newBuilder("","")
                .onP2MessageReceiveV1(new ImService.P2MessageReceiveV1Handler() {
                    @Override public void handle(P2MessageReceiveV1 event) throws Exception {
                        var data=event.getEvent();
                        var msg=data.getMessage();
                        var user=data.getSender();
                        if (!"user".equals(user.getSenderType()) || !"text".equals(msg.getMessageType())
                                || !"group".equals(msg.getChatType())) return;
                        String text=json.readTree(msg.getContent()).path("text").asText()
                                .replaceFirst("^\\s*@_user_\\d+\\s*","").strip();
                        if (text.startsWith("argus "))
                            queue.handle(msg.getChatId(),user.getSenderId().getOpenId(),msg.getMessageId(),text);
                    }
                }).build();
        socket=new com.lark.oapi.ws.Client.Builder(id,secret).eventHandler(dispatcher).build();
    }

    @jakarta.annotation.PostConstruct
    void start() {
        queue.register();
        sender.scheduleWithFixedDelay(() -> {
            try { queue.tick(this::send); }
            catch (Exception ex) { log.warn("Feishu delivery deferred: {}",ex.getClass().getSimpleName()); }
        },1,2,TimeUnit.SECONDS);
        receiver.submit(() -> {
            try { socket.start(); }
            catch (Exception ex) { log.warn("Feishu listener unavailable: {}",ex.getClass().getSimpleName()); }
        });
    }

    private boolean send(String uuid,String body) throws Exception {
        var payload=CreateMessageReqBody.newBuilder().receiveId(queue.chat).msgType("text")
                .content(json.writeValueAsString(Map.of("text",body))).uuid(uuid).build();
        var request=CreateMessageReq.newBuilder().receiveIdType("chat_id").createMessageReqBody(payload).build();
        var response=client.im().v1().message().create(request);
        if (!response.success()) log.warn("Feishu delivery rejected: code={}",response.getCode());
        return response.success();
    }

    @jakarta.annotation.PreDestroy
    void close() {
        sender.shutdownNow();
        receiver.shutdownNow();
        socket.close();
    }
}
