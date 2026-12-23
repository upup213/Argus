package org.example.controller;

import com.fasterxml.jackson.annotation.JsonIgnore;
import org.springframework.ai.chat.model.ChatModel;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Only server-created state is stored in the single-use wait row. No principal credentials. */
final class HybridState {
    record Fact(String tool,String target,String text) {}
    public UUID id=UUID.randomUUID();
    public String goal,env;
    public WebIntentClassifier.Choice intent;
    public List<Fact> facts=new ArrayList<>();
    public List<Integer> sources=List.of();
    public List<String> path=new ArrayList<>();
    public Set<String> seen=new LinkedHashSet<>();
    public Set<String> discovered=new LinkedHashSet<>();
    public Set<String> downstream=new LinkedHashSet<>();
    public List<InvestigationScope.Target> bindings=new ArrayList<>();
    public String pendingTool,pendingTarget;
    public int millis=60000,rounds,tools,models,tokens,unknownUsage,pauses,stalls;
    @JsonIgnore private long started=System.nanoTime();

    int minutes() { return intent.minutes()==null ? 15 : intent.minutes(); }

    int remaining() {
        return Math.max(0,millis-(int)TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-started));
    }

    void suspend() { millis=remaining(); started=System.nanoTime(); }
    void restart() { started=System.nanoTime(); check(); }
    void check() {
        if (remaining()<1 || tokens>=32000 || Thread.currentThread().isInterrupted())
            throw new Limit();
    }
    static final class Limit extends RuntimeException {}

    boolean reserve(String tool,String target) {
        check();
        if (!seen.add(tool+"/"+target)) return false;
        charge();
        return true;
    }

    synchronized void charge() {
        check();
        if (tools>=20) throw new Limit();
        tools++;
    }

    ChatModel metered(ChatModel delegate) {
        return prompt -> {
            synchronized (this) {
                check();
                if (models>=24) throw new Limit();
                models++;
            }
            var response=delegate.call(prompt);
            var usage=response.getMetadata()==null ? null : response.getMetadata().getUsage();
            synchronized (this) {
                if (usage!=null && usage.getPromptTokens()!=null && usage.getPromptTokens()>0)
                    tokens+=usage.getPromptTokens()+Objects.requireNonNullElse(usage.getCompletionTokens(),0);
                else unknownUsage++;
            }
            return response;
        };
    }
}
