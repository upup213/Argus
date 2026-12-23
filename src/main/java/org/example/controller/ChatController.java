package org.example.controller;

import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import com.alibaba.cloud.ai.graph.NodeOutput;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.streaming.OutputType;
import com.alibaba.cloud.ai.graph.streaming.StreamingOutput;
import lombok.Getter;
import lombok.Setter;
import org.example.agent.aiops.AiOpsReportResult;
import org.example.asset.DeploymentInvestigation;
import org.example.asset.ManualSearchTool;
import org.example.asset.AssetApi;
import org.example.asset.Assets;
import java.util.function.Supplier;
import org.example.common.ApiResponse;
import org.example.common.BizException;
import org.example.common.ErrorCode;
import org.example.common.session.SessionStore;
import org.example.service.AiOpsService;
import org.example.service.ChatService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import reactor.core.publisher.Flux;

import jakarta.annotation.PostConstruct;

import java.io.IOException;
import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import org.example.common.RequestEvidence;
import org.example.asset.OperationTask;
import org.example.asset.OperationTask.Scope;
import org.example.asset.OperationTask.Intent;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 统一 API 控制器
 * 适配前端接口需求
 */
@RestController
@RequestMapping("/api")
public class ChatController {
    @Autowired(required = false)
    private AssetApi assetApi;
    @Autowired(required=false)
    private WebInvestigation investigations;
    @Autowired(required=false)
    private HybridChat hybridChat;
    @Value("${argus.chat.hybrid:true}")
    private boolean hybridEnabled;
    @Autowired(required = false)
    private org.example.alert.IncidentService incidentService;
    @Autowired
    private WebFocus webFocus;
    @Autowired
    private WebIntentClassifier intentClassifier;
    @Value("${argus.chat.model-intent:false}")
    private boolean modelIntent;
    @Autowired(required = false)
    private org.example.asset.ManualApi manualApi;

    @Autowired
    private org.example.agent.tool.OfficialDocsSearchTool officialDocs;

    private static final java.util.regex.Pattern MANUAL_QUESTION = java.util.regex.Pattern.compile(
            "^查手册(?:\\s+环境=([A-Za-z0-9_.-]{1,64}))?(?:\\s+(.+))?$", java.util.regex.Pattern.DOTALL);

    @Autowired(required = false)
    private DeploymentInvestigation investigation;

    private Supplier<String> manualAnswer(String session, String environment, String query, boolean consult) {
        RequestEvidence.route(consult ? "CONSULT" : "MANUAL");
        if (manualApi == null) return () -> "托管手册检索未启用。";
        try {
            return manualAnswer(manualApi.searchTool(), session, environment, query, consult);
        } catch (org.springframework.web.server.ResponseStatusException e) {
            RequestEvidence.route("DENIED");
            return () -> "请检查手册环境权限。";
        }
    }

    private Supplier<String> manualAnswer(ManualSearchTool tool, String session, String environment, String query, boolean consult) {
        var task = OperationTask.web(tool.actor(), session, Intent.CONSULT, environment, null, null, null);
        return () -> {
        try {
            task.require(Scope.MANUAL_READ);
            var result = consult ? tool.consult(task.environment(), query) : tool.search(task.environment(), query);
            if (result.status().equals("FORBIDDEN")) RequestEvidence.route("DENIED");
            return switch (result.status()) {
                case "FOUND" -> String.join("\n\n", result.hits().stream().map(hit ->
                        "%s（%s，版本 %d，分片 %d）\n%s".formatted(
                                hit.title(), hit.id(), hit.version(), hit.chunk(), hit.content())).toList());
                case "ENVIRONMENT_REQUIRED" -> "请明确指定环境，例如：查手册 环境=prod 连接池";
                case "FORBIDDEN" -> "请检查手册环境权限。";
                case "NO_MATCH" -> "当前环境的生效手册没有匹配内容。";
                default -> "请输入有效的手册检索关键词。";
            };
        } catch (RuntimeException e) {
            logger.warn("托管手册检索失败 {}", e.getClass().getSimpleName());
            return "托管手册检索暂不可用。";
        }
        };
    }

    // A standalone numeric lookup has no trustworthy service name in the question itself.
    private static final java.util.regex.Pattern CODE_ONLY = java.util.regex.Pattern.compile(
            "^(?:错误码\\s*)?([0-9]{1,20})\\s*(?:是)?什么(?:意思)?[？?]?$");
    private static final java.util.regex.Pattern ERROR_CODE_QUESTION = java.util.regex.Pattern.compile(
            "^(.{1,160}?)(?:的\\s*|\\s+)(?:错误码\\s*)?([0-9]{1,20})\\s*(?:是)?什么(?:意思)?[？?]?"
            + "(?:\\s+环境=([A-Za-z0-9_.-]{1,64}))?(?:\\s+部署=([A-Za-z0-9_.-]{1,64}))?[？?]?$");

    /** Shared routing and authorization for Web chat. Prepare on the request thread. */
    private Supplier<String> prepareAnswer(String question, String session, IntentContext context) {
        String text = question.strip();
        if (text.startsWith("查官方文档")) {
            RequestEvidence.route("OFFICIAL_DOCS");
            return () -> officialDocs.answer(text);
        }
        var manual = MANUAL_QUESTION.matcher(text);
        if (manual.matches()) return manualAnswer(session, manual.group(1), manual.group(2), false);
        var codeOnly = CODE_ONLY.matcher(text);
        if (codeOnly.matches())
            return immediate(errorCodeAnswer(null, codeOnly.group(1), null, null, session, context));
        var errorCode = ERROR_CODE_QUESTION.matcher(text);
        if (errorCode.matches()) return immediate(errorCodeAnswer(errorCode.group(1).strip(), errorCode.group(2),
                errorCode.group(3), errorCode.group(4), session, context));
        var intent = ChatIntent.parse(text);
        if (modelIntent && intent.kind() != ChatIntent.Kind.ASSET && intent.kind() != ChatIntent.Kind.INVESTIGATE)
            return null;
        return switch (intent.kind()) {
            case CONSULT -> manualAnswer(session, intent.environment(), intent.target(), true);
            case ASSET -> {
                String result = deploymentAnswer(context == null ? captureAccess() : context.assets(), intent.target(), null, null, session, modelIntent, context);
                yield result == null ? null : immediate(result);
            }
            case INVESTIGATE -> prepareInvestigation(intent, context == null ? captureAccess() : context.assets(), null, session, context);
            case CLARIFY -> {
                RequestEvidence.route("CLARIFY");
                yield () -> "没有发起现场查询。若需要查询，请明确服务、环境和时间范围，例如：查 Redis 最近10分钟 环境=test。";
            }
            case GENERAL -> {
                RequestEvidence.route("GENERAL");
                yield null;
            }
        };
    }

    private Supplier<String> immediate(String answer) {
        return () -> answer;
    }

    private String errorCodeAnswer(String service, String number, String environment, String deployment,
                                   String session, IntentContext context) {
        RequestEvidence.route("ERROR_CODE");
        if (assetApi == null) return "错误码查询未启用。";
        try {
            if (service == null) {
                var access = context == null ? null : context.assets();
                var snapshot = context == null ? null : context.focus();
                if (access == null || snapshot == null || snapshot.target() == null
                        || !webFocus.current(access.actor(), session, snapshot))
                    return "请提供错误码对应的服务名称和环境。如果有多个版本，请同时指定部署。";
                var prior = snapshot.target();
                var match = access.pinned(prior.environment(), prior.serviceId(), prior.deploymentId(), false);
                if (match == null) return "会话里的部署已失效。请重新指定服务和部署。";
                service = match.service().name();
                environment = prior.environment();
                deployment = prior.deploymentId();
            }
            var result = assetApi.errorCodeTool().lookup(service, Integer.parseInt(number), environment, deployment, null);
            return switch (result.status()) {
                case "FOUND" -> {
                    var value = result.definition();
                    var code = value.definition();
                    yield "%d %s（%s），HTTP %d。环境 %s，部署 %s，修订 %d。来源 %s %s %s:%d。"
                            .formatted(code.code(), code.symbol(), code.message(), code.httpStatus(),
                                    result.environment(), value.deployment(), value.revision(), value.repository(),
                                    value.commit(), value.path(), code.line());
                }
                case "AMBIGUOUS_SERVICE" -> "找到多个匹配服务，请指定环境或使用准确的服务名。";
                case "AMBIGUOUS_DEPLOYMENT" -> "请指定部署：" + String.join("、", result.choices().stream()
                        .map(c -> "环境=" + c.environment() + " 部署=" + c.deployment()).toList());
                case "FORBIDDEN" -> "请检查资产查询权限。";
                case "UNKNOWN" -> "可见范围内未找到该服务。";
                case "NO_DEPLOYMENT" -> "可见范围内未找到该服务的有效部署。";
                case "CODE_OR_DICTIONARY_NOT_FOUND" -> "该部署修订未登记此错误码或词典。";
                default -> "请检查服务名称和错误码格式。";
            };
        } catch (org.springframework.web.server.ResponseStatusException e) {
            return "请检查资产查询权限。";
        } catch (NumberFormatException e) {
            return "错误码超出支持范围。";
        } catch (RuntimeException e) {
            logger.warn("错误码查询失败 {}", e.getClass().getSimpleName());
            return "错误码查询暂不可用。";
        }
    }

    private AssetApi.ChatAccess captureAccess() {
        if (assetApi == null) return null;
        try { return assetApi.chatAccess(); }
        catch (org.springframework.web.server.ResponseStatusException e) { return null; }
    }

    private record IntentContext(AssetApi.ChatAccess assets, ManualSearchTool manuals, WebFocus.Snapshot focus) {}

    private IntentContext captureIntentContext(String session) {
        var assets = captureAccess();
        ManualSearchTool manuals = null;
        if (manualApi != null && assets != null) {
            try { manuals = manualApi.searchTool(); }
            catch (org.springframework.web.server.ResponseStatusException ignored) { }
        }
        return new IntentContext(assets, manuals, assets == null ? null : webFocus.read(assets.actor(), session));
    }

    /** A model request may only replace the focus it observed on arrival. */
    private WebFocus.Snapshot beginFocus(AssetApi.ChatAccess access, String session, IntentContext context) {
        if (!modelIntent || webFocus == null || access == null) return null;
        return context == null ? webFocus.begin(access.actor(), session)
                : webFocus.beginIfUnchanged(access.actor(), session, context.focus());
    }

    private void confirmFocus(AssetApi.ChatAccess access, String session, WebFocus.Snapshot ticket, Assets.Match match) {
        if (ticket != null) webFocus.confirm(access.actor(), session, ticket, WebFocus.Target.from(match));
    }

    private String deploymentAnswer(AssetApi.ChatAccess access, String target, String env, String deployment,
                                    String session, boolean fallbackOnUnknown, IntentContext context) {
        RequestEvidence.route("ASSET");
        if (assetApi == null) return "资产查询未启用。";
        if (access == null) return "请检查资产查询权限和服务名称。";
        // Capture an invalidation ticket before reading assets, except when a legacy-shaped
        // question may fall through to the classifier which will acquire its own ticket.
        var ticket = fallbackOnUnknown ? null : beginFocus(access, session, context);
        try {
            var task = OperationTask.web(access.actor(), session, Intent.ASSET, env, target, deployment, null);
            task.require(Scope.ASSET_READ);
            var result = access.find(task.service(), task.environment(), false);
            if (fallbackOnUnknown && "UNKNOWN".equals(result.status())) return null;
            if (fallbackOnUnknown) ticket = beginFocus(access, session, context);
            if (deployment != null && "OK".equals(result.status())) {
                var selected = result.deployments().stream().filter(m -> deployment.equals(m.deployment().id())).toList();
                if (selected.isEmpty()) return "可见范围内未找到该部署。";
                result = new Assets.Result("OK", result.candidates(), selected);
            }
            if (result.deployments().size() == 1) confirmFocus(access, session, ticket, result.deployments().get(0));
            return assetApi.formatDeployment(result);
        } catch (org.springframework.web.server.ResponseStatusException e) {
            return "请检查资产查询权限和服务名称。";
        } catch (RuntimeException e) {
            logger.warn("资产查询失败 {}", e.getClass().getSimpleName());
            return "资产查询暂不可用。";
        }
    }

    @Autowired(required=false)
    private RegistryDisable registryDisable;

    private static final class Turn {
        RegistryDisable.Preview change;
        WebInvestigation.Result result;
        HybridState state;
        HybridChat.Report report;
        boolean precise;
    }

    private Supplier<String> hybrid(Turn turn,IntentContext ctx,String session,WebFocus.Target prior,Supplier<String> seed) {
        if (turn.state==null) return seed;
        return () -> {
            var response=hybridChat.run(turn.precise ? aiOpsChatModel : standardChatModel,
                    new HybridTools.Context(ctx.assets(),session,ctx.focus(),ctx.manuals()),turn.state,prior,
                    seed==null ? null : seed.get());
            turn.result=response.result();
            turn.report=response.report();
            return turn.result.text();
        };
    }

    private Supplier<String> investigate(Turn turn, IntentContext context, String session, String question,
                                          WebIntentClassifier.Choice choice, WebFocus.Target prior, WebInvestigation.Reply reply) {
        if (investigations==null || context==null) return immediate("现场调查未启用。");
        return () -> {
            turn.result=investigations.run(context.assets(),session,question,choice,prior,reply,context.focus());
            if (reply!=null && turn.result.continuation()!=null && hybridEnabled) {
                turn.state=turn.result.continuation();
                return hybrid(turn,context,session,null,immediate(turn.result.text())).get();
            }
            return turn.result.text();
        };
    }

    private Supplier<String> direct(ChatRequest request, String session, IntentContext context, Turn turn) {
        turn.precise="precise".equals(request.getPreset());
        if (request.getDecision()!=null) {
            if (registryDisable==null || context==null || context.assets()==null || request.getReply()!=null)
                return immediate("无可用变更授权。");
            return () -> registryDisable.decide(context.assets(),session,request.getDecision());
        }
        if (request.getReply()!=null)
            return investigate(turn,context,session,null,null,null,request.getReply());
        if (request.isHybrid() && hybridEnabled && hybridChat!=null && context!=null && context.assets()!=null) {
            var text=request.getQuestion().strip();
            turn.state=new HybridState();
            turn.state.goal=text;
            if (CODE_ONLY.matcher(text).matches() || ERROR_CODE_QUESTION.matcher(text).matches()
                    || MANUAL_QUESTION.matcher(text).matches() || text.startsWith("查官方文档")) {
                turn.state.intent=new WebIntentClassifier.Choice(WebIntentClassifier.Kind.CONSULT,
                        WebIntentClassifier.Target.NONE,null,null,null,null,null,null);
                return hybrid(turn,context,session,null,prepareAnswer(text,session,context));
            }
            return null;
        }
        return prepareAnswer(request.getQuestion(),session,context);
    }

    private Supplier<String> interpret(String question, String session, IntentContext context, Turn turn) {
        if (context == null) return null;
        var choice = turn.state==null ? intentClassifier.classify(standardChatModel,question)
                : hybridChat.classify(intentClassifier,standardChatModel,turn.state);
        if (choice==null) {
            RequestEvidence.route("CLASSIFIER_UNAVAILABLE");
            return immediate("意图识别暂不可用，未执行查询。请稍后再试。");
        }
        if (turn.state!=null) turn.state.intent=choice;
        var access = context.assets();
        if (choice.kind() == WebIntentClassifier.Kind.CHANGE) {
            OperationTask.web(access == null ? null : access.actor(), session, Intent.CHANGE, null, null, null, null)
                    .require(Scope.NONE);
            RequestEvidence.route("CHANGE_DECLINED");
            return immediate("聊天入口没有执行变更。请通过已授权的变更流程处理。");
        }
        if (choice.kind() == WebIntentClassifier.Kind.REVIEW) {
            if (choice.eventId() == null) return clarification("请提供要查看的事件 UUID。");
            if (access == null || incidentService == null) {
                RequestEvidence.route("DENIED");
                return immediate("没有权限查看该复盘。");
            }
            try {
                var task = OperationTask.web(access.actor(), session, Intent.REVIEW, null, null, null, UUID.fromString(choice.eventId()));
                task.require(Scope.EVENT_READ);
                var result = incidentService.webReview(task.eventId(), access);
                RequestEvidence.route("REVIEW");
                return hybrid(turn,context,session,null,immediate(result));
            } catch (org.springframework.web.server.ResponseStatusException denied) {
                RequestEvidence.route("DENIED");
                return immediate("没有权限查看该复盘。");
            }
        }
        var snapshot = choice.target() == WebIntentClassifier.Target.PREVIOUS
                || (choice.kind()==WebIntentClassifier.Kind.RCA && choice.target()==WebIntentClassifier.Target.NONE
                    && choice.deployment()==null && choice.eventId()==null) ? context.focus() : null;
        var prior = snapshot == null ? null : snapshot.target();
        if (choice.kind() == WebIntentClassifier.Kind.DECLINE) {
            RequestEvidence.route("DECLINED");
            return immediate("没有发起现场查询。");
        }
        if (choice.kind() == WebIntentClassifier.Kind.GENERAL) {
            RequestEvidence.route("GENERAL");
            return null;
        }
        if (choice.kind() == WebIntentClassifier.Kind.CLARIFY) return clarification("暂时无法确认查询目标或时间范围。可以指定一个服务和操作，例如“检查 Redis 的状态”。现场查询支持最近 1 至 60 分钟。");
        if (choice.kind()!=WebIntentClassifier.Kind.RCA && choice.target() == WebIntentClassifier.Target.PREVIOUS && prior == null)
            return clarification("本会话没有已确认的唯一部署。请明确服务和环境。");
        if (prior != null && !webFocus.current(access.actor(), session, snapshot))
            return clarification("会话目标已变化。请明确服务和环境。");
        if (prior != null && ((choice.environment() != null && !choice.environment().equals(prior.environment()))
                || (choice.deployment() != null && !choice.deployment().equals(prior.deploymentId()))))
            return clarification("指定范围与会话里的部署不同。请明确你要查询的部署。");
        if (choice.kind()==WebIntentClassifier.Kind.DEACTIVATE) {
            RequestEvidence.route("DISABLE_REJECTED");
            if (registryDisable==null || access==null) return immediate("需要资产写入权限。");
            try {
                turn.change = registryDisable.preview(access,session,context.focus(),
                        prior==null ? choice.environment() : prior.environment(),
                        prior==null ? choice.deployment() : prior.deploymentId(),prior==null ? null : prior.serviceId());
                if (turn.change==null) return immediate("无法确认有效部署，请重新查询并指定唯一的部署 ID。");
                return immediate("请核对停用预览。确认后仅停用资产登记，不会停止实际服务。");
            } catch (org.springframework.web.server.ResponseStatusException denied) {
                return immediate("请核对环境和资产写入权限。");
            }
        }
        if (turn.state!=null && Set.of(WebIntentClassifier.Kind.RCA,WebIntentClassifier.Kind.STATUS,
                WebIntentClassifier.Kind.EXPLORE,WebIntentClassifier.Kind.COMPOSITE).contains(choice.kind()))
            return hybrid(turn,context,session,prior,null);
        if (choice.kind()==WebIntentClassifier.Kind.RCA || choice.kind()==WebIntentClassifier.Kind.STATUS)
            return investigate(turn,context,session,question,choice,prior,null);
        String env = prior == null ? choice.environment() : prior.environment();
        if (choice.kind() == WebIntentClassifier.Kind.INVESTIGATE) {
            try { if (access != null) env = access.investigationEnvironment(env); }
            catch (org.springframework.web.server.ResponseStatusException e) { return investigationStatus(e); }
            return hybrid(turn,context,session,prior,prepareInvestigation(new ChatIntent(ChatIntent.Kind.INVESTIGATE, choice.service(), env,
                    choice.deployment(), Duration.ofMinutes(choice.minutes()==null ? 15 : choice.minutes())), access, prior, session, context));
        }
        if (choice.kind() == WebIntentClassifier.Kind.ASSET && prior == null) {
            if (choice.service() == null) return clarification("请明确服务名称。");
            return hybrid(turn,context,session,null,immediate(deploymentAnswer(access, choice.service(), env, choice.deployment(), session, false, context)));
        }
        try {
            Assets.Match match = null;
            if (prior != null) {
                var task = OperationTask.web(access.actor(), session, Intent.ASSET, prior.environment(), prior.serviceId(), prior.deploymentId(), null);
                task.require(Scope.ASSET_READ);
                match = access.pinned(task.environment(), task.service(), task.deployment(), false);
            }
            if (prior != null && match == null) {
                webFocus.beginIfUnchanged(access.actor(), session, snapshot);
                return clarification("会话里的部署已失效。请重新指定服务和部署。");
            }
            if (choice.kind() == WebIntentClassifier.Kind.ASSET) {
                RequestEvidence.route("ASSET");
                return hybrid(turn,context,session,prior,immediate(assetApi.formatDeployment(new Assets.Result("OK", List.of(), List.of(match)))));
            }
            if (context.manuals() == null) {
                RequestEvidence.route("DENIED");
                return immediate("请检查手册环境权限。");
            }
            RequestEvidence.route("CONSULT");
            String query = match == null ? question : match.service().name() + " " + question;
            return hybrid(turn,context,session,prior,manualAnswer(context.manuals(), session, env, query, true));
        } catch (org.springframework.web.server.ResponseStatusException e) {
            RequestEvidence.route("DENIED");
            return immediate("请检查环境权限。");
        }
    }

    private Supplier<String> prepareInvestigation(ChatIntent intent, AssetApi.ChatAccess access, WebFocus.Target prior,
                                                   String session, IntentContext context) {
        RequestEvidence.route("INVESTIGATE");
        if (investigation == null) return immediate("现场只读查询未启用。");
        if (access == null) {
            RequestEvidence.route("DENIED");
            return immediate("没有该环境的现场查询权限。");
        }
        try {
            var task = prior == null
                    ? investigation.forName(access, DeploymentInvestigation.Source.WEB, session, intent.target(),
                            intent.environment(), intent.deployment(), intent.window())
                    : investigation.forWebFocus(access, session, new DeploymentInvestigation.Target(
                            prior.environment(), prior.serviceId(), prior.deploymentId()), intent.window());
            if (task == null) {
                webFocus.beginIfUnchanged(access.actor(), session, context.focus());
                return clarification("会话里的部署已失效。请重新指定服务和部署。");
            }
            var ticket = prior == null ? beginFocus(access, session, context) : null;
            return () -> {
                if (prior != null && !webFocus.current(access.actor(), session, context.focus())) {
                    RequestEvidence.route("CLARIFY");
                    return "会话目标已变化。请明确服务和环境。";
                }
                try {
                    var observation = investigation.execute(task);
                    if ("OK".equals(observation.result().status())) confirmFocus(access, session, ticket, observation.match());
                    return observation.result().answer();
                } catch (DeploymentInvestigation.Clarification e) {
                    return clarification(e.getMessage()).get();
                } catch (org.springframework.web.server.ResponseStatusException e) {
                    return investigationStatus(e).get();
                }
            };
        } catch (DeploymentInvestigation.Clarification e) {
            return clarification(e.getMessage());
        } catch (org.springframework.web.server.ResponseStatusException e) {
            return investigationStatus(e);
        } catch (RuntimeException e) {
            logger.warn("现场查询准备失败 {}", e.getClass().getSimpleName());
            return immediate("现场查询暂不可用。");
        }
    }

    private Supplier<String> investigationStatus(org.springframework.web.server.ResponseStatusException e) {
        if (e.getStatusCode().value() != 403) return clarification("请检查服务名称和环境。");
        RequestEvidence.route("DENIED");
        return immediate("没有该环境的现场查询权限。");
    }

    private Supplier<String> clarification(String answer) {
        RequestEvidence.route("CLARIFY");
        return immediate(answer);
    }

    private static final Logger logger = LoggerFactory.getLogger(ChatController.class);

    /** SSE 流式聊天超时（5分钟） */
    private static final long CHAT_STREAM_TIMEOUT_MS = 300000L;
    /** SSE 智能运维超时（10分钟） */
    private static final long AI_OPS_TIMEOUT_MS = 600000L;
    /** 告警报告分块大小 */
    private static final int REPORT_CHUNK_SIZE = 50;
    /** 最大历史消息窗口大小（成对计算：用户消息+AI回复=1对） */
    private static final int MAX_WINDOW_SIZE = 6;

    @Autowired
    private AiOpsService aiOpsService;

    @Autowired
    private ChatService chatService;

    @Autowired(required = false)
    private MeterRegistry meterRegistry;

    @Autowired
    private SessionStore sessionStore;

    /** 使用单例 ChatModel Bean，避免每次请求新建实例 */
    @Autowired
    private DashScopeChatModel standardChatModel;

    /** AI Ops 专用低温度 ChatModel Bean */
    @Autowired
    private DashScopeChatModel aiOpsChatModel;

    /** 有界线程池用于 SSE 流式请求，替代无界 cachedThreadPool */
    @Autowired
    @Qualifier("sseExecutor")
    private ThreadPoolTaskExecutor sseExecutor;

    // 本地跟踪活跃会话（仅用于 LRU 监控和 Prometheus Gauge），不参与实际存储
    private final Map<String, Long> activeSessions = new java.util.concurrent.ConcurrentHashMap<>();

    /** 活跃 SSE 流式会话计数（用于 Prometheus Gauge） */
    private final AtomicInteger sseActiveSessions = new AtomicInteger();

    /** 会话最大数量限制，超过时触发 LRU 淘汰 */
    @Value("${session.max-size:10000}")
    private int sessionMaxSize;

    /** 会话 TTL，用于本地跟踪条目的过期清理 */
    @Value("${session.ttl:24h}")
    private Duration sessionTtl;

    @PostConstruct
    public void initGauges() {
        if (meterRegistry != null) {
            Gauge.builder("argus.sse.sessions.active", sseActiveSessions::get).register(meterRegistry);
        }
    }

    /**
     * 普通对话接口（支持工具调用）
     */
    private static void sendCalls(SseEmitter emitter, RequestEvidence evidence) throws java.io.IOException {
        if (evidence != null) emitter.send(SseEmitter.event().name("message").data(
                java.util.Map.of("type","steps","data",evidence.calls()), MediaType.APPLICATION_JSON));
    }

    @PostMapping("/chat")
    public ResponseEntity<ApiResponse<ChatResponse>> chat(@RequestBody @jakarta.validation.Valid ChatRequest request) {
        try {
            logger.debug("收到对话请求");

            // 参数校验
            if (request.getQuestion() == null || request.getQuestion().trim().isEmpty()) {
                logger.warn("问题内容为空");
                return ResponseEntity.ok(ApiResponse.success(ChatResponse.error("问题内容不能为空")));
            }

            String sessionId = getOrCreateSession(request.getId());
            var context = modelIntent ? captureIntentContext(sessionId) : null;
            var turn = new Turn();
            var answer = direct(request,sessionId,context,turn);
            if (answer == null && modelIntent) answer = interpret(request.getQuestion(), sessionId, context,turn);
            if (answer != null) {
                var response=ChatResponse.success(answer.get(), sessionId,request.isIncludeSteps());
                response.setChange(turn.change);
                response.setReport(turn.report);
                if (turn.result!=null) {
                    response.setAsk(turn.result.ask());
                    response.setTaskId(turn.result.taskId());
                }
                return ResponseEntity.ok(ApiResponse.success(response));
            }

            // 获取历史消息
            List<SessionStore.MessageEntry> history = sessionStore.getMessages(sessionId);
            logger.info("会话历史消息对数: {}", history.size() / 2);

            // 使用注入的单例 ChatModel（标准温度参数）
            logger.info("开始 ReactAgent 对话（支持自动工具调用）");

            // 构建系统提示词（包含历史消息）
            String systemPrompt = chatService.buildSystemPrompt(history);

            // 创建 ReactAgent — 直接使用注入的 standardChatModel Bean
            ReactAgent agent = chatService.createReactAgent("precise".equals(request.getPreset()) ? aiOpsChatModel : standardChatModel, systemPrompt);

            // 执行对话
            String fullAnswer = chatService.executeChat(agent, request.getQuestion());

            // 更新会话历史
            sessionStore.addMessageToSession(sessionId, "user", request.getQuestion());
            sessionStore.addMessageToSession(sessionId, "assistant", fullAnswer);

            logger.info("已更新会话历史 - SessionId: {}, 当前消息对数: {}",
                    sessionId, sessionStore.getMessages(sessionId).size() / 2);

            return ResponseEntity.ok(ApiResponse.success(ChatResponse.success(fullAnswer, sessionId,request.isIncludeSteps())));

        } catch (Exception e) {
            logger.error("对话失败", e);
            throw new BizException(ErrorCode.INTERNAL_ERROR, "对话失败");
        }
    }

    /**
     * 清空会话历史
     */
    @PostMapping("/chat/clear")
    public ResponseEntity<ApiResponse<String>> clearChatHistory(@RequestBody ClearRequest request) {
        try {
            logger.info("收到清空会话历史请求 - SessionId: {}", request.getId());

            if (request.getId() == null || request.getId().isEmpty()) {
                throw new BizException(ErrorCode.BAD_REQUEST, "会话ID不能为空");
            }

            if (!sessionStore.exists(request.getId())) {
                throw new BizException(ErrorCode.NOT_FOUND, "会话不存在");
            }

            var access = captureAccess();
            if (webFocus != null && access != null) webFocus.clear(access.actor(), request.getId());
            if (investigations!=null && access!=null) investigations.clear(access.actor(),request.getId());
            sessionStore.clearSession(request.getId());
            activeSessions.remove(request.getId());
            return ResponseEntity.ok(ApiResponse.success("会话历史已清空"));

        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            logger.error("清空会话历史失败", e);
            throw new BizException(ErrorCode.INTERNAL_ERROR, "清空会话历史失败");
        }
    }

    /**
     * ReactAgent 对话接口（SSE 流式模式，支持多轮对话，支持自动工具调用）
     */
    @PostMapping(value = "/chat_stream", produces = "text/event-stream;charset=UTF-8")
    public SseEmitter chatStream(@RequestBody @jakarta.validation.Valid ChatRequest request) {
        SseEmitter emitter = new SseEmitter(CHAT_STREAM_TIMEOUT_MS);

        // 参数校验 — 不增加活跃计数
        if (request.getQuestion() == null || request.getQuestion().trim().isEmpty()) {
            logger.warn("问题内容为空");
            try {
                emitter.send(SseEmitter.event().name("message").data(SseMessage.error("问题内容不能为空"), MediaType.APPLICATION_JSON));
                emitter.complete();
            } catch (IOException e) {
                emitter.completeWithError(e);
            }
            return emitter;
        }

        String sessionId = getOrCreateSession(request.getId());
        var context = modelIntent ? captureIntentContext(sessionId) : null;
        var evidence = request.isIncludeSteps() ? RequestEvidence.capture() : null;
        if (evidence != null) evidence.onProgress(calls -> {
            try {
                emitter.send(SseEmitter.event().name("message").data(
                        java.util.Map.of("type","steps","data",calls), MediaType.APPLICATION_JSON));
            } catch (java.io.IOException failure) {
                evidence.onProgress(null);
            }
        });
        var turn = new Turn();
        var direct = direct(request,sessionId,context,turn);
        Runnable work = RequestEvidence.wrap(() -> {
            RequestEvidence.worker();
            sseActiveSessions.incrementAndGet();
            try {
                var answer = direct != null ? direct : interpret(request.getQuestion(), sessionId, context,turn);
                emitter.send(SseEmitter.event().name(answer == null ? "session" : "message")
                        .data(SseMessage.session(sessionId), MediaType.APPLICATION_JSON));
                if (answer != null) {
                    emitter.send(SseEmitter.event().name("message").data(SseMessage.content(answer.get()), MediaType.APPLICATION_JSON));
                    if (turn.report!=null)
                        emitter.send(SseEmitter.event().name("report").data(Map.of("type","report","data",turn.report),
                                MediaType.APPLICATION_JSON));
                    if (turn.change!=null)
                        emitter.send(SseEmitter.event().name("change").data(Map.of("type","change","data",turn.change),
                                MediaType.APPLICATION_JSON));
                    if (turn.result!=null && turn.result.taskId()!=null) {
                        var ask=turn.result.ask();
                        String type=ask==null ? "task" : "ask";
                        emitter.send(SseEmitter.event().name(type).data(Map.of("type",type,"data",
                                ask==null ? turn.result.taskId() : ask),MediaType.APPLICATION_JSON));
                    }
                    sendCalls(emitter, evidence);
                    emitter.send(SseEmitter.event().name("message").data(SseMessage.done(), MediaType.APPLICATION_JSON));
                    sseActiveSessions.decrementAndGet();
                    emitter.complete();
                    return;
                }

                // 获取历史消息
                List<SessionStore.MessageEntry> history = sessionStore.getMessages(sessionId);
                logger.info("ReactAgent 会话历史消息对数: {}", history.size() / 2);

                // 使用注入的单例 ChatModel（标准温度参数）
                logger.info("开始 ReactAgent 流式对话（支持自动工具调用）");

                // 构建系统提示词（包含历史消息）
                String systemPrompt = chatService.buildSystemPrompt(history);

                // 创建 ReactAgent — 直接使用注入的 standardChatModel Bean
                ReactAgent agent = chatService.createReactAgent("precise".equals(request.getPreset()) ? aiOpsChatModel : standardChatModel, systemPrompt);

                // 用于累积完整答案（StringBuffer 保证线程安全）
                StringBuffer fullAnswerBuilder = new StringBuffer();

                // 使用 agent.stream() 进行流式对话
                Flux<NodeOutput> stream = agent.stream(request.getQuestion());

                stream.subscribe(
                    output -> {
                        try {
                            if (output instanceof StreamingOutput streamingOutput) {
                                OutputType type = streamingOutput.getOutputType();

                                if (type == OutputType.AGENT_MODEL_STREAMING) {
                                    String chunk = streamingOutput.message().getText();
                                    if (chunk != null && !chunk.isEmpty()) {
                                        fullAnswerBuilder.append(chunk);
                                        emitter.send(SseEmitter.event()
                                                .name("message")
                                                .data(SseMessage.content(chunk), MediaType.APPLICATION_JSON));
                                    }
                                } else if (type == OutputType.AGENT_MODEL_FINISHED) {
                                    logger.info("模型输出完成");
                                } else if (type == OutputType.AGENT_TOOL_FINISHED) {
                                    logger.info("工具调用完成: {}", output.node());
                                } else if (type == OutputType.AGENT_HOOK_FINISHED) {
                                    logger.debug("Hook 执行完成: {}", output.node());
                                }
                            }
                        } catch (IOException e) {
                            logger.error("发送流式消息失败", e);
                            throw new RuntimeException(e);
                        }
                    },
                    error -> {
                        logger.error("ReactAgent 流式对话失败", error);
                        try {
                            emitter.send(SseEmitter.event()
                                    .name("message")
                                    .data(SseMessage.error(error.getMessage()), MediaType.APPLICATION_JSON));
                        } catch (IOException ex) {
                            logger.error("发送错误消息失败", ex);
                        }
                        emitter.completeWithError(error);
                        sseActiveSessions.decrementAndGet();
                    },
                    () -> {
                        try {
                            String fullAnswer = fullAnswerBuilder.toString();
                            logger.info("ReactAgent 流式对话完成 - SessionId: {}, 答案长度: {}",
                                    sessionId, fullAnswer.length());

                            // 更新会话历史
                            sessionStore.addMessageToSession(sessionId, "user", request.getQuestion());
                            sessionStore.addMessageToSession(sessionId, "assistant", fullAnswer);

                            logger.info("已更新会话历史 - SessionId: {}, 当前消息对数: {}",
                                    sessionId, sessionStore.getMessages(sessionId).size() / 2);

                            sendCalls(emitter, evidence);
                            emitter.send(SseEmitter.event()
                                    .name("message")
                                    .data(SseMessage.done(), MediaType.APPLICATION_JSON));
                            emitter.complete();
                        } catch (IOException e) {
                            logger.error("发送完成消息失败", e);
                            emitter.completeWithError(e);
                        } finally {
                            sseActiveSessions.decrementAndGet();
                        }
                    }
                );

            } catch (Exception e) {
                logger.error("ReactAgent 对话初始化失败", e);
                try {
                    emitter.send(SseEmitter.event()
                            .name("message")
                            .data(SseMessage.error(e.getMessage()), MediaType.APPLICATION_JSON));
                } catch (IOException ex) {
                    logger.error("发送错误消息失败", ex);
                }
                emitter.completeWithError(e);
                sseActiveSessions.decrementAndGet();
            }
        });
        try {
            if (sseExecutor == null) work.run();
            else CompletableFuture.runAsync(work, sseExecutor);
        } catch (java.util.concurrent.RejectedExecutionException busy) {
            emitter.completeWithError(new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE));
        }

        return emitter;
    }

    /**
     * AI 智能运维接口（SSE 流式模式）
     */
    @PostMapping(value = "/ai_ops", produces = "text/event-stream;charset=UTF-8")
    public SseEmitter aiOps() {
        SseEmitter emitter = new SseEmitter(AI_OPS_TIMEOUT_MS);

        CompletableFuture.runAsync(RequestEvidence.wrap(() -> {
            RequestEvidence.worker();
            sseActiveSessions.incrementAndGet();
            try {
                logger.info("收到 AI 智能运维请求 - 启动多 Agent 协作流程");

                // 使用注入的 AI Ops ChatModel Bean（低温度、大上下文）
                ToolCallback[] toolCallbacks = chatService.getToolCallbacks();

                emitter.send(SseEmitter.event().name("message").data(SseMessage.content("正在读取告警并拆解任务...\n")));

                Optional<OverAllState> overAllStateOptional = aiOpsService.executeAiOpsAnalysis(aiOpsChatModel, toolCallbacks);

                if (overAllStateOptional.isEmpty()) {
                    emitter.send(SseEmitter.event().name("message")
                            .data(SseMessage.error("多 Agent 编排未获取到有效结果"), MediaType.APPLICATION_JSON));
                    emitter.complete();
                    sseActiveSessions.decrementAndGet();
                    return;
                }

                OverAllState state = overAllStateOptional.get();
                logger.info("AI Ops 编排完成，开始提取最终报告...");

                AiOpsReportResult reportResult = aiOpsService.extractFinalReport(state);

                if (reportResult.isValid()) {
                    String finalReportText = reportResult.report();
                    logger.info("提取到最终报告，长度: {}", finalReportText.length());

                    emitter.send(SseEmitter.event().name("message")
                            .data(SseMessage.content("\n\n" + "=".repeat(60) + "\n"), MediaType.APPLICATION_JSON));

                    emitter.send(SseEmitter.event().name("message")
                            .data(SseMessage.content("📋 **告警分析报告**\n\n"), MediaType.APPLICATION_JSON));

                    for (int i = 0; i < finalReportText.length(); i += REPORT_CHUNK_SIZE) {
                        int end = Math.min(i + REPORT_CHUNK_SIZE, finalReportText.length());
                        String chunk = finalReportText.substring(i, end);

                        emitter.send(SseEmitter.event().name("message")
                                .data(SseMessage.content(chunk), MediaType.APPLICATION_JSON));
                    }

                    emitter.send(SseEmitter.event().name("message")
                            .data(SseMessage.content("\n" + "=".repeat(60) + "\n\n"), MediaType.APPLICATION_JSON));

                    logger.info("最终报告已完整输出");
                } else {
                    logger.warn("最终报告校验失败: code={}, message={}",
                            reportResult.errorCode(), reportResult.message());
                    emitter.send(SseEmitter.event().name("message")
                            .data(SseMessage.error("报告校验失败[" + reportResult.errorCode() + "]: "
                                    + reportResult.message()), MediaType.APPLICATION_JSON));
                }

                emitter.send(SseEmitter.event().name("message").data(SseMessage.done(), MediaType.APPLICATION_JSON));
                emitter.complete();
                logger.info("AI Ops 多 Agent 编排完成");
                sseActiveSessions.decrementAndGet();

            } catch (Exception e) {
                logger.error("AI Ops 多 Agent 协作失败", e);
                try {
                    emitter.send(SseEmitter.event().name("message")
                            .data(SseMessage.error("AI Ops 流程失败: " + e.getMessage()), MediaType.APPLICATION_JSON));
                } catch (IOException ex) {
                    logger.error("发送错误消息失败", ex);
                }
                emitter.completeWithError(e);
                sseActiveSessions.decrementAndGet();
            }
        }), sseExecutor);

        return emitter;
    }

    /**
     * 获取会话信息
     */
    @GetMapping("/chat/session/{sessionId}")
    public ResponseEntity<ApiResponse<SessionInfoResponse>> getSessionInfo(@PathVariable String sessionId) {
        try {
            logger.info("收到获取会话信息请求 - SessionId: {}", sessionId);

            if (sessionId == null || sessionId.isEmpty()) {
                throw new BizException(ErrorCode.BAD_REQUEST, "会话ID不能为空");
            }

            if (!sessionStore.exists(sessionId)) {
                throw new BizException(ErrorCode.NOT_FOUND, "会话不存在");
            }

            SessionInfoResponse response = new SessionInfoResponse();
            response.setSessionId(sessionId);

            // 从元数据获取创建时间
            sessionStore.getSession(sessionId).ifPresent(data ->
                    response.setCreateTime(data.getCreateTime()));

            // 从消息列表获取消息对数
            List<SessionStore.MessageEntry> messages = sessionStore.getMessages(sessionId);
            response.setMessagePairCount(messages.size() / 2);

            return ResponseEntity.ok(ApiResponse.success(response));

        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            logger.error("获取会话信息失败", e);
            throw new BizException(ErrorCode.INTERNAL_ERROR, "获取会话信息失败");
        }
    }

    // ==================== 辅助方法 ====================

    /**
     * 获取或创建会话 ID
     * 包含 LRU 淘汰保护
     */
    private String getOrCreateSession(String providedId) {
        String sessionId = (providedId != null && !providedId.isEmpty()) ? providedId : UUID.randomUUID().toString();

        // LRU 淘汰：当会话数已达上限时，移除最久未访问的会话
        if (activeSessions.size() >= sessionMaxSize) {
            String lruKey = activeSessions.entrySet().stream()
                    .min(Map.Entry.comparingByValue(Long::compareTo))
                    .map(Map.Entry::getKey).orElse(null);
            if (lruKey != null) {
                logger.info("会话数已达上限({})，淘汰最久未访问会话: {}", sessionMaxSize, lruKey);
                sessionStore.clearSession(lruKey);
                activeSessions.remove(lruKey);
            }
        }

        // 如果会话不存在，初始化它
        if (!sessionStore.exists(sessionId)) {
            SessionStore.SessionData meta = new SessionStore.SessionData();
            meta.setSessionId(sessionId);
            meta.setCreateTime(System.currentTimeMillis());
            sessionStore.saveSession(sessionId, meta);
            logger.info("创建新会话 - SessionId: {}", sessionId);
        }

        // 追踪活跃会话
        activeSessions.put(sessionId, System.currentTimeMillis());

        return sessionId;
    }

    /**
     * 定时清理过期的会话（每小时执行一次）
     * Redis 场景下主要清理本地跟踪的 stale 条目
     */
    @Scheduled(fixedRate = 3600000)
    public void cleanupExpiredSessions() {
        long cutoff = System.currentTimeMillis() - sessionTtl.toMillis();
        activeSessions.entrySet().removeIf(e -> e.getValue() < cutoff);
        if (!activeSessions.isEmpty()) {
            logger.info("清理过期会话 tracking 条目，剩余: {}", activeSessions.size());
        }
    }

    // ==================== 内部类 ====================

    /**
     * 聊天请求
     */
    @Setter
    @Getter
    public static class ChatRequest {
        @com.fasterxml.jackson.annotation.JsonProperty(value = "Id")
        @com.fasterxml.jackson.annotation.JsonAlias({"id", "ID"})
        @jakarta.validation.constraints.Size(max = 64, message = "会话ID过长")
        private String Id;
        private boolean includeSteps;
        private boolean hybrid;
        private WebInvestigation.Reply reply;
        private RegistryDisable.Decision decision;
        @jakarta.validation.constraints.Pattern(regexp="standard|precise")
        private String preset;

        @com.fasterxml.jackson.annotation.JsonProperty(value = "Question")
        @com.fasterxml.jackson.annotation.JsonAlias({"question", "QUESTION"})
        @jakarta.validation.constraints.NotBlank(message = "问题不能为空")
        @jakarta.validation.constraints.Size(max = 4096, message = "问题长度不能超过4096字符")
        private String Question;
    }

    /**
     * 清空会话请求
     */
    @Setter
    @Getter
    public static class ClearRequest {
        @com.fasterxml.jackson.annotation.JsonProperty(value = "Id")
        @com.fasterxml.jackson.annotation.JsonAlias({"id", "ID"})
        private String Id;
    }

    /**
     * 会话信息响应
     */
    @Setter
    @Getter
    public static class SessionInfoResponse {
        private String sessionId;
        private int messagePairCount;
        private long createTime;
    }

    /**
     * 统一聊天响应格式
     */
    @Setter
    @Getter
    public static class ChatResponse {
        private boolean success;
        private String answer;
        private String sessionId;
        private String errorMessage;
        @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
        private WebInvestigation.Ask ask;
        @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
        private RegistryDisable.Preview change;
        @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
        private HybridChat.Report report;
        @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
        private UUID taskId;
        @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
        private java.util.List<String> steps;

        public static ChatResponse success(String answer, String sessionId) {
            return success(answer,sessionId,false);
        }

        public static ChatResponse success(String answer, String sessionId,boolean includeSteps) {
            ChatResponse response = new ChatResponse();
            if (includeSteps && RequestEvidence.capture()!=null) response.steps=RequestEvidence.capture().calls();
            response.setSuccess(true);
            response.setAnswer(answer);
            response.setSessionId(sessionId);
            return response;
        }

        public static ChatResponse error(String errorMessage) {
            ChatResponse response = new ChatResponse();
            response.setSuccess(false);
            response.setErrorMessage(errorMessage);
            return response;
        }
    }

    /**
     * 统一 SSE 流式消息格式
     */
    @Setter
    @Getter
    public static class SseMessage {
        private String type;
        private String data;

        public static SseMessage content(String data) {
            SseMessage message = new SseMessage();
            message.setType("content");
            message.setData(data);
            return message;
        }

        public static SseMessage error(String errorMessage) {
            SseMessage message = new SseMessage();
            message.setType("error");
            message.setData(errorMessage);
            return message;
        }

        public static SseMessage done() {
            SseMessage message = new SseMessage();
            message.setType("done");
            message.setData(null);
            return message;
        }

        public static SseMessage session(String sessionId) {
            SseMessage message = new SseMessage();
            message.setType("session");
            message.setData(sessionId);
            return message;
        }
    }

}
