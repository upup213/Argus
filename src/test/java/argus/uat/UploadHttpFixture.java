package argus.uat;

import org.example.Main;
import org.example.service.RetrievalService;
import org.example.service.VectorEmbeddingService;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

/** Test launcher only. This class is never packaged in the application JAR. */
@Configuration(proxyBeanMethods = false)
public class UploadHttpFixture {
    private static final Path CONTROL=Path.of("/state/control");
    private static final List<Float> VECTOR;
    static {
        var vector=new ArrayList<>(Collections.nCopies(1024,0f));
        vector.set(0,1f);
        VECTOR=List.copyOf(vector);
    }

    public static void main(String[] args) {
        new SpringApplication(Main.class,UploadHttpFixture.class).run(args);
    }

    @Bean @Primary
    VectorEmbeddingService fixtureEmbeddings() {
        return new VectorEmbeddingService() {
            @Override public void init() { }
            @Override public List<Float> generateQueryVector(String query) { return VECTOR; }
            @Override public List<List<Float>> generateEmbeddings(List<String> text) {
                return text.stream().map(ignored -> VECTOR).toList();
            }
        };
    }

    @Bean
    static BeanPostProcessor fixtureQueueControl() {
        return new BeanPostProcessor() {
            @Override public Object postProcessAfterInitialization(Object bean,String name) {
                if (!name.equals("indexExecutor")) return bean;
                Executor delegate=(Executor)bean;
                return (Executor) task -> {
                    if (Files.exists(CONTROL.resolve("pause"))) throw new RejectedExecutionException("Fixture queue paused");
                    delegate.execute(task);
                };
            }
        };
    }

    @RestController
    public record Probe(RetrievalService retrieval) {
        @GetMapping("/api/uat/upload-retrieval")
        public List<String> read() {
            return retrieval.retrieve("fixture query",10,RetrievalService.MODE_VECTOR).stream()
                    .map(result -> result.getContent()).toList();
        }
    }
}
