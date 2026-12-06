package org.example.service;

import org.example.common.BizException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * RetrievalService（P1 阶段 0）单测：
 * - vector 模式严格委托存量 VectorSearchService，保证改造前后行为一致；
 * - 未实现/未知模式显式报错，避免“开了配置却悄悄回退”导致评测失真。
 */
@ExtendWith(MockitoExtension.class)
class RetrievalServiceTest {

    @Mock
    private VectorSearchService vectorSearchService;

    @Mock
    private Bm25IndexService bm25IndexService;

    @Mock
    private RerankService rerankService;

    @InjectMocks
    private RetrievalService retrievalService;

    @Test
    void vectorMode_delegatesToVectorSearch() {
        List<VectorSearchService.SearchResult> expected = List.of(new VectorSearchService.SearchResult());
        when(vectorSearchService.searchSimilarDocuments("q", 5)).thenReturn(expected);

        List<VectorSearchService.SearchResult> actual = retrievalService.retrieve("q", 5, "vector");

        assertThat(actual).isSameAs(expected);
        verify(vectorSearchService).searchSimilarDocuments("q", 5);
    }

    @Test
    void hybridMode_rrfFusesBothSources() {
        ReflectionTestUtils.setField(retrievalService, "candidateK", 20);
        VectorSearchService.SearchResult a = res("A");
        VectorSearchService.SearchResult b = res("B");
        VectorSearchService.SearchResult c = res("C");
        when(vectorSearchService.searchSimilarDocuments("q", 20)).thenReturn(List.of(a, b));
        when(bm25IndexService.searchTopN("q", 20)).thenReturn(List.of(b, c));

        List<VectorSearchService.SearchResult> out = retrievalService.retrieve("q", 3, "hybrid");

        // B 同时出现在两路 → RRF 分数最高；随后 A、C
        assertThat(out).extracting(VectorSearchService.SearchResult::getRef)
                .containsExactly("B", "A", "C");
        verify(bm25IndexService).searchTopN("q", 20);
    }

    private static VectorSearchService.SearchResult res(String ref) {
        VectorSearchService.SearchResult r = new VectorSearchService.SearchResult();
        r.setRef(ref);
        return r;
    }

    @Test
    void bm25Mode_delegatesToBm25Index() {
        List<VectorSearchService.SearchResult> expected = List.of(new VectorSearchService.SearchResult());
        when(bm25IndexService.searchTopN("q", 5)).thenReturn(expected);

        List<VectorSearchService.SearchResult> actual = retrievalService.retrieve("q", 5, "bm25");

        assertThat(actual).isSameAs(expected);
        verify(bm25IndexService).searchTopN("q", 5);
    }

    @Test
    void hybridRerank_success_reordersByRerankScore() {
        ReflectionTestUtils.setField(retrievalService, "candidateK", 20);
        VectorSearchService.SearchResult a = res("A");
        VectorSearchService.SearchResult b = res("B");
        VectorSearchService.SearchResult c = res("C");
        when(vectorSearchService.searchSimilarDocuments("q", 20)).thenReturn(List.of(a, b));
        when(bm25IndexService.searchTopN("q", 20)).thenReturn(List.of(b, c));
        // 候选顺序 [B, A, C]；重排把 C(2) 排第一、B(0) 第二
        when(rerankService.rerank(eq("q"), anyList(), eq(20)))
                .thenReturn(List.of(new RerankService.Scored(2, 0.9), new RerankService.Scored(0, 0.5)));

        List<VectorSearchService.SearchResult> out = retrievalService.retrieve("q", 2, "hybrid+rerank");

        assertThat(out).extracting(VectorSearchService.SearchResult::getRef).containsExactly("C", "B");
        assertThat(out.get(0).getRerankScore()).isNotNull();
    }

    @Test
    void hybridRerank_degradeOnRerankFailure() {
        ReflectionTestUtils.setField(retrievalService, "candidateK", 20);
        VectorSearchService.SearchResult a = res("A");
        VectorSearchService.SearchResult b = res("B");
        VectorSearchService.SearchResult c = res("C");
        when(vectorSearchService.searchSimilarDocuments("q", 20)).thenReturn(List.of(a, b));
        when(bm25IndexService.searchTopN("q", 20)).thenReturn(List.of(b, c));
        when(rerankService.rerank(eq("q"), anyList(), eq(20)))
                .thenThrow(new RerankService.RerankException("timeout"));

        List<VectorSearchService.SearchResult> out = retrievalService.retrieve("q", 2, "hybrid+rerank");

        // 重排失败 → 回退 RRF 顺序 [B, A]
        assertThat(out).extracting(VectorSearchService.SearchResult::getRef).containsExactly("B", "A");
        assertThat(out.get(0).getRerankScore()).isNull();
    }

    @Test
    void unknownMode_throws() {
        assertThatThrownBy(() -> retrievalService.retrieve("q", 5, "bogus"))
                .isInstanceOf(BizException.class);
    }
}
