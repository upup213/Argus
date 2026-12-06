package org.example.agent.aiops;

import com.alibaba.cloud.ai.graph.OverAllState;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;

/**
 * 测试替身：按脚本顺序返回固定执行结果，全程不访问模型与工具。
 */
public class ScriptedAiOpsRunner implements AiOpsRunner {

    private final Deque<Optional<OverAllState>> script = new ArrayDeque<>();
    private final List<AiOpsRequest> requests = new ArrayList<>();

    /**
     * 追加一条脚本结果；脚本耗尽后默认返回空结果。
     */
    public ScriptedAiOpsRunner thenReturn(Optional<OverAllState> result) {
        script.add(result);
        return this;
    }

    @Override
    public Optional<OverAllState> run(AiOpsRequest request) {
        requests.add(request);
        return script.isEmpty() ? Optional.empty() : script.poll();
    }

    public List<AiOpsRequest> requests() {
        return requests;
    }
}
