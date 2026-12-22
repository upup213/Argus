package org.example.service;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.milvus.client.MilvusServiceClient;
import io.milvus.param.dml.InsertParam;
import org.example.client.MilvusClientFactory;
import org.example.config.MilvusProperties;
import org.example.constant.MilvusConstants;
import org.example.dto.DocumentChunk;
import org.example.repository.VectorRepository;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Standalone acceptance probe. The Milvus instance and storage must be disposable. */
public class UploadVersionMilvusProbe {
    private static final List<Float> VECTOR=new ArrayList<>(java.util.Collections.nCopies(MilvusConstants.VECTOR_DIM,0f));
    static { VECTOR.set(0,1f); }

    public static void main(String[] args) throws Exception {
        var config=new MilvusProperties();
        config.setUri(args[0]);
        config.setCollectionName("upload_version_fixture");
        var factory=new MilvusClientFactory();
        wire(factory,MilvusClientFactory.class,"milvusProperties",config);
        MilvusServiceClient client=factory.createClient();
        Path root=Path.of(args[1]);
        var props=new UploadVersions(root.resolve("versions").toString(),root.resolve("legacy").toString(),config);
        props.open();
        var meters=new SimpleMeterRegistry();
        try {
            var repo=new ObservedRepository();
            wire(repo,VectorRepository.class,"client",client);
            wire(repo,VectorRepository.class,"meterRegistry",meters);
            wire(repo,VectorRepository.class,"milvusProperties",config);
            var embed=new VectorEmbeddingService() {
                @Override public List<List<Float>> generateEmbeddings(List<String> inputs) {
                    return inputs.stream().map(x -> VECTOR).toList();
                }
                @Override public List<Float> generateQueryVector(String query) { return VECTOR; }
            };
            var search=new VectorSearchService();
            wire(search,VectorSearchService.class,"vectorRepository",repo);
            wire(search,VectorSearchService.class,"embeddingService",embed);
            wire(search,VectorSearchService.class,"milvusProperties",config);
            wire(search,VectorSearchService.class,"uploadVersions",props);
            wire(search,VectorSearchService.class,"nprobe",16);
            var writer=new VectorIndexService();
            wire(writer,VectorIndexService.class,"vectorRepository",repo);
            wire(writer,VectorIndexService.class,"embeddingService",embed);
            wire(writer,VectorIndexService.class,"milvusProperties",config);
            wire(writer,VectorIndexService.class,"uploadVersions",props);
            wire(writer,VectorIndexService.class,"insertBatchSizeOverride",1);
            wire(writer,VectorIndexService.class,"uploadPath",root.resolve("legacy").toString());
            wire(writer,VectorIndexService.class,"chunkService",new DocumentChunkService() {
                @Override public List<DocumentChunk> chunkDocument(String text,String file) {
                    return List.of(chunk(text+" A"),chunk(text+" B"));
                }
            });
            var old=props.stage("fixture.md",text("OLD"));
            writer.indexUpload(old.name(),old.taskId());
            check(search,"OLD");
            var next=props.stage("fixture.md",text("NEW"));
            repo.afterInsert=() -> check(search,"OLD");
            writer.indexUpload(next.name(),next.taskId());
            repo.afterInsert=null;
            check(search,"NEW");
            props.close();
            var reopened=new UploadVersions(root.resolve("versions").toString(),root.resolve("legacy").toString(),config);
            reopened.open();
            try {
                wire(search,VectorSearchService.class,"uploadVersions",reopened);
                check(search,"NEW");
            } finally { reopened.close(); }
            System.out.println("UPLOAD_VERSION_PROBE_PASSED");
        } finally { props.close(); client.close(); meters.close(); }
    }

    private static void check(VectorSearchService search,String expected) {
        var hits=search.searchSimilarDocuments("fixture",10);
        if (hits.size()!=2 || hits.stream().anyMatch(x -> !x.getContent().startsWith(expected+" ")))
            throw new AssertionError("Unexpected visible version, expecting "+expected+", count="+hits.size());
    }

    private static DocumentChunk chunk(String content) {
        var chunk=new DocumentChunk(); chunk.setContent(content); return chunk;
    }

    private static ByteArrayInputStream text(String s) { return new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8)); }

    private static void wire(Object target,Class<?> declaring,String name,Object value) throws Exception {
        var field=declaring.getDeclaredField(name); field.setAccessible(true); field.set(target,value);
    }

    private static class ObservedRepository extends VectorRepository {
        Runnable afterInsert;
        @Override public long insertBatch(String collection,List<InsertParam.Field> fields) {
            long result=super.insertBatch(collection,fields);
            if (afterInsert!=null) afterInsert.run();
            return result;
        }
    }
}
