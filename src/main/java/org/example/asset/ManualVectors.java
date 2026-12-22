package org.example.asset;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.ProxySelector;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Dedicated managed-manual embeddings, with no shared cache or provider fallback. */
@Component
@ConditionalOnProperty(name="alerting.enabled",havingValue="true")
public class ManualVectors {
    private final Set<String> environments;
    private final ObjectMapper json;
    private final URI endpoint;
    private final String model;
    private final String indexKey;
    private final int dimension;
    private final double minimum;
    private final HttpClient client;
    private final boolean cloud;
    private final String apiKey;
    private static final int MAX_RESPONSE_BYTES = 2_000_000;

    ManualVectors(ObjectMapper json,
                  @Value("${argus.manuals.vector.environments:}") String environments,
                  @Value("${argus.manuals.vector.port:11434}") int port,
                  @Value("${argus.manuals.vector.model:}") String model,
                  @Value("${argus.manuals.vector.revision:}") String revision,
                  @Value("${argus.manuals.vector.dimension:768}") int dimension,
                  @Value("${argus.manuals.vector.minimum-cosine:0.35}") double minimum,
                  @Value("${argus.manuals.vector.provider:ollama}") String provider,
                  @Value("${argus.manuals.vector.dashscope-host:dashscope.aliyuncs.com}") String host,
                  @Value("${DASHSCOPE_API_KEY:}") String apiKey) {
        this.json = json;
        this.environments = Arrays.stream(environments.split(",")).map(String::strip).filter(s -> !s.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
        this.cloud = "dashscope".equals(provider);
        this.model = cloud && model.isBlank() ? "text-embedding-v4" : model;
        this.apiKey = cloud ? apiKey : "";
        this.dimension = dimension;
        this.minimum = minimum;
        if (!this.environments.isEmpty() && (this.environments.stream().anyMatch(env -> !Assets.validId(env))
                || !("ollama".equals(provider) || cloud)
                || (!cloud && (port<1 || port>65535 || model.toLowerCase(Locale.ROOT).contains("cloud")))
                || (cloud && (!trustedHost(host) || !apiKey.matches("[!-~]+")
                        || !"text-embedding-v4".equals(this.model)
                        || !Set.of(64,128,256,512,768,1024,1536,2048).contains(dimension)))
                || !this.model.matches("[A-Za-z0-9_./:-]{1,120}")
                || !revision.matches("[A-Za-z0-9_.-]{1,80}") || dimension<1 || dimension>2048
                || !Double.isFinite(minimum) || minimum<=0 || minimum>1)) {
            throw new IllegalArgumentException("Invalid managed manual vector configuration");
        }
        // Keep existing Ollama keys valid. Cloud vectors include their provider and service host.
        indexKey = (cloud ? "dashscope|"+host+"|" : "")+this.model+"|"+revision+"|"+dimension;
        endpoint = this.environments.isEmpty() ? null : cloud
                ? URI.create("https://"+host+"/compatible-mode/v1/embeddings")
                : URI.create("http://127.0.0.1:"+port+"/api/embed");
        client = this.environments.isEmpty() ? null : HttpClient.newBuilder()
                .proxy(ProxySelector.of(null)).followRedirects(HttpClient.Redirect.NEVER)
                .connectTimeout(Duration.ofSeconds(2)).build();
    }

    private static boolean trustedHost(String host) {
        return Set.of("dashscope.aliyuncs.com","dashscope-intl.aliyuncs.com",
                "cn-hongkong.dashscope.aliyuncs.com").contains(host)
                || host.matches("[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.(cn-beijing|ap-southeast-1|cn-hongkong)\\.maas\\.aliyuncs\\.com");
    }

    boolean enabled(String env) { return environments.contains(env); }
    String indexKey() { return indexKey; }
    double minimum() { return minimum; }

    List<byte[]> embed(List<String> texts) {
        var vectors = new ArrayList<byte[]>(texts.size());
        long deadline = System.nanoTime()+Duration.ofSeconds(10).toNanos();
        try {
            int batchSize=cloud ? 10 : 16;
            for (int start=0; start<texts.size(); start+=batchSize) {
                var batch=texts.subList(start,Math.min(start+batchSize,texts.size()));
                long remaining=deadline-System.nanoTime();
                if (remaining<=0) throw new IOException("Embedding timeout");
                var request=HttpRequest.newBuilder(endpoint).timeout(Duration.ofNanos(remaining))
                        .header("Content-Type","application/json");
                if (cloud) request.header("Authorization","Bearer "+apiKey);
                var payload=cloud ? Map.of("model",model,"input",batch,"dimensions",dimension,"encoding_format","float")
                        : Map.of("model",model,"input",batch,"truncate",false);
                var response=client.send(request.POST(HttpRequest.BodyPublishers.ofByteArray(
                        json.writeValueAsBytes(payload))).build(),HttpResponse.BodyHandlers.ofByteArray());
                if (response.statusCode()!=200 || response.body().length>MAX_RESPONSE_BYTES)
                    throw new IOException("Embedding response rejected");
                vectors.addAll(decode(json.readTree(response.body()),batch.size()));
            }
            return vectors;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Managed manual embedding interrupted");
        } catch (IOException | RuntimeException e) {
            throw new IllegalStateException("Managed manual embedding unavailable");
        }
    }

    List<byte[]> decode(JsonNode body, int size) throws IOException {
        var items=body.path(cloud ? "data" : "embeddings");
        if (!items.isArray() || items.size()!=size) throw new IOException("Invalid embedding count");
        var ordered=new byte[size][];
        for (int i=0;i<size;i++) {
            var item=items.get(i);
            var index=item.path("index");
            if (cloud && (!index.isIntegralNumber() || !index.canConvertToInt()))
                throw new IOException("Invalid embedding index");
            int position=cloud ? index.intValue() : i;
            if (position<0 || position>=size || ordered[position]!=null)
                throw new IOException("Invalid embedding index");
            ordered[position]=normalize(cloud ? item.path("embedding") : item);
        }
        return Arrays.asList(ordered);
    }

    private byte[] normalize(JsonNode row) throws IOException {
        if (!row.isArray() || row.size()!=dimension) throw new IOException("Invalid embedding dimension");
        double norm=0;
        var magnitudes=new float[dimension];
        for (int i=0;i<dimension;i++) {
            if (!row.get(i).isNumber()) throw new IOException("Invalid embedding value");
            float element=row.get(i).floatValue();
            if (!Float.isFinite(element)) throw new IOException("Invalid embedding value");
            magnitudes[i]=element;
            norm+=(double)element*element;
        }
        if (norm==0) throw new IOException("Zero embedding");
        var output=ByteBuffer.allocate(dimension*Float.BYTES);
        var scale=Math.sqrt(norm);
        for (float element:magnitudes) output.putFloat((float)(element/scale));
        return output.array();
    }

    double cosine(byte[] left, byte[] right) {
        if (left.length!=dimension*Float.BYTES || right.length!=left.length)
            throw new IllegalStateException("Invalid stored embedding dimension");
        var a=ByteBuffer.wrap(left);
        var b=ByteBuffer.wrap(right);
        double dot=0;
        for (int i=0;i<dimension;i++) dot+=(double)a.getFloat()*b.getFloat();
        return Math.max(-1,Math.min(1,dot));
    }
}
