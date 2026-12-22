package org.example.service;

import io.milvus.client.MilvusServiceClient;
import io.milvus.param.R;
import io.milvus.param.RpcStatus;
import io.milvus.param.collection.CreateCollectionParam;
import io.milvus.param.index.CreateIndexParam;
import org.example.client.MilvusClientFactory;
import org.example.config.MilvusProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.util.ReflectionTestUtils.setField;

class MilvusMigrationServiceTest {
    private final MilvusClientFactory factory = mock(MilvusClientFactory.class);
    private final MilvusServiceClient client = mock(MilvusServiceClient.class);
    private final MilvusMigrationService service = new MilvusMigrationService();

    @BeforeEach void setup() {
        var properties = new MilvusProperties();
        properties.setCollectionName("isolated_docs");
        setField(service, "properties", properties);
        setField(service, "milvusClientFactory", factory);
        when(factory.createClient()).thenReturn(client);
    }

    @Test void existingCollectionIsNotRecreated() {
        when(factory.collectionExists(client, "isolated_docs")).thenReturn(true);
        service.ensureCollectionExists();
        verify(client, never()).createCollection(any(CreateCollectionParam.class));
        verify(client, never()).createIndex(any());
        verify(client).close();
    }

    @Test void createsBothIndexesForConfiguredCollection() {
        when(client.createCollection(any(CreateCollectionParam.class))).thenReturn(R.success(new RpcStatus("OK")));
        when(client.createIndex(any())).thenReturn(R.success(new RpcStatus("OK")));
        service.ensureCollectionExists();
        var collection = ArgumentCaptor.forClass(CreateCollectionParam.class);
        var indexes = ArgumentCaptor.forClass(CreateIndexParam.class);
        var order = inOrder(client);
        order.verify(client).createCollection(collection.capture());
        order.verify(client, times(2)).createIndex(indexes.capture());
        order.verify(client).close();
        assertThat(collection.getValue().getCollectionName()).isEqualTo("isolated_docs");
        assertThat(indexes.getAllValues()).extracting(CreateIndexParam::getFieldName)
                .containsExactly("vector", "source");
        assertThat(indexes.getAllValues()).extracting(CreateIndexParam::getCollectionName)
                .containsOnly("isolated_docs");
    }

    @ParameterizedTest @ValueSource(ints = {0, 1, 2})
    void stopsAtFirstFailureAndClosesClient(int stage) {
        R<RpcStatus> ok = R.success(new RpcStatus("OK"));
        R<RpcStatus> failed = R.failed(new IllegalStateException("fixture failure"));
        when(client.createCollection(any(CreateCollectionParam.class))).thenReturn(stage == 0 ? failed : ok);
        when(client.createIndex(any())).thenReturn(stage == 1 ? failed : ok).thenReturn(failed);
        assertThatThrownBy(service::ensureCollectionExists).hasMessageContaining("fixture failure");
        verify(client, times(stage)).createIndex(any());
        verify(client).close();
    }
}
