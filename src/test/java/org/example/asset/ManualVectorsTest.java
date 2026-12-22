package org.example.asset;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import static org.junit.jupiter.api.Assertions.*;

class ManualVectorsTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String HOST = "dashscope.aliyuncs.com";

    @Test
    void providerSwitchInvalidatesCloudIndexWithoutChangingExistingOllamaKey() {
        var local = new ManualVectors(JSON,"lab",11434,"text-embedding-v4","r1",64,.35,"ollama",HOST,"");
        var cloud = dashScope(HOST,"fixture");
        assertEquals("text-embedding-v4|r1|64",local.indexKey());
        assertNotEquals(local.indexKey(),cloud.indexKey());
        assertNotEquals(cloud.indexKey(),dashScope("cn-hongkong.dashscope.aliyuncs.com","fixture").indexKey());
        assertTrue(cloud.enabled("lab"));
        assertFalse(cloud.enabled("prod"));
    }

    @Test
    void cloudRequiresExplicitEnvironmentAndTrustedHostAndKey() {
        assertThrows(IllegalArgumentException.class, () -> dashScope(HOST,""));
        assertThrows(IllegalArgumentException.class, () -> dashScope(HOST+".example.org","fixture"));
        assertThrows(IllegalArgumentException.class, () -> dashScope(HOST+"@example.org","fixture"));
        assertThrows(IllegalArgumentException.class, () -> dashScope(HOST,"bad\r\nvalue"));
        var disabled = new ManualVectors(JSON,"",11434,"","",768,.35,"dashscope",HOST,"");
        assertFalse(disabled.enabled("lab"));
    }

    @Test
    void cloudUsesResponseIndexesAndRejectsDuplicateOrMalformedData() throws Exception {
        var cloud = dashScope(HOST,"fixture");
        String vector = "[1,"+String.join(",",Collections.nCopies(63,"0"))+"]";
        String other = vector.replaceFirst("1","-1");
        var response = JSON.readTree("{\"data\":[{\"index\":1,\"embedding\":"+other
                +"},{\"index\":0,\"embedding\":"+vector+"}]}");
        var rows=cloud.decode(response,2);
        assertEquals(1f,ByteBuffer.wrap(rows.get(0)).getFloat());
        assertEquals(-1f,ByteBuffer.wrap(rows.get(rows.size()-1)).getFloat());
        for (String invalid : List.of(response.toString().replace("\"index\":1","\"index\":0"),
                response.toString().replace("\"index\":1","\"index\":\"1\""),
                response.toString().replace("\"index\":1,\"embedding\":"+other,"\"index\":1,\"embedding\":[1]"))) {
            assertThrows(IOException.class, () -> cloud.decode(JSON.readTree(invalid),2));
        }
    }

    @Test
    void ollamaResponseKeepsArrayOrderAndNormalizesVectors() throws Exception {
        var local = new ManualVectors(JSON,"lab",11434,"model","r1",2,.35,"ollama",HOST,"");
        var rows = local.decode(JSON.readTree("{\"embeddings\":[[3,4],[-4,3]]}"),2);
        assertEquals(.6f,ByteBuffer.wrap(rows.get(0)).getFloat(),.00001f);
        assertEquals(-.8f,ByteBuffer.wrap(rows.get(1)).getFloat(),.00001f);
        assertEquals(0,local.cosine(rows.get(0),rows.get(1)),.00001);
    }

    @Test
    @EnabledIfEnvironmentVariable(named="ARGUS_MANUAL_DASHSCOPE_SMOKE",matches="true")
    void realCloudAcceptsSyntheticChineseTextsAndHandlesMultipleBatches() {
        String host=System.getenv().getOrDefault("ARGUS_MANUAL_VECTOR_DASHSCOPE_HOST",HOST);
        var cloud = new ManualVectors(JSON,"lab",11434,"","r1",1024,.35,"dashscope",host,
                System.getenv().getOrDefault("DASHSCOPE_API_KEY",""));
        var texts = new java.util.ArrayList<>(Collections.nCopies(10,"合成手册：珊瑚环境的样例队列达到上限后，暂停新任务。"));
        texts.add("合成手册：在水族箱里种植水草。");
        var rows=cloud.embed(texts);
        assertEquals(11,rows.size());
        assertEquals(1024*Float.BYTES,rows.get(0).length);
        assertTrue(cloud.cosine(rows.get(0),rows.get(1)) > .99);
        assertTrue(cloud.cosine(rows.get(0),rows.get(rows.size()-1)) < .99);
    }

    private ManualVectors dashScope(String host,String key) {
        return new ManualVectors(JSON,"lab",11434,"","r1",64,.35,"dashscope",host,key);
    }
}
