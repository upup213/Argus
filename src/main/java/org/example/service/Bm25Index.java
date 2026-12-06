package org.example.service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * 内存 BM25 倒排索引（Okapi BM25，k1=1.2，b=0.75）。
 *
 * 只依赖 JDK：倒排表用原始 int 数组（docs/tfs 成对），避免装箱；构建一次、查询只读，线程安全。
 */
public class Bm25Index {

    public static final double K1 = 1.2;
    public static final double B = 0.75;

    /** 建索引入参：一条分片。 */
    public static class DocInput {
        public final String ref;
        public final String content;
        public final String metadata;

        public DocInput(String ref, String content, String metadata) {
            this.ref = ref;
            this.content = content;
            this.metadata = metadata;
        }
    }

    /** 查询命中：docId + BM25 分。 */
    public static class SearchHit {
        public final int docId;
        public final double score;

        public SearchHit(int docId, double score) {
            this.docId = docId;
            this.score = score;
        }
    }

    /** 变长 int 数组，存 (docId, tf) 交替序列。 */
    private static class Posting {
        int[] docs = new int[4];
        int[] tfs = new int[4];
        int size = 0;

        void add(int docId, int tf) {
            if (size == docs.length) {
                int n = docs.length * 2;
                docs = Arrays.copyOf(docs, n);
                tfs = Arrays.copyOf(tfs, n);
            }
            docs[size] = docId;
            tfs[size] = tf;
            size++;
        }
    }

    private final List<DocInput> docs;
    private final Map<String, Integer> vocab = new HashMap<>();
    private final List<Posting> postings = new ArrayList<>();
    private final int[] docLen;
    private final double avgdl;

    public Bm25Index(List<DocInput> inputs) {
        this.docs = inputs;
        int n = inputs.size();
        this.docLen = new int[n];
        long total = 0;
        for (int i = 0; i < n; i++) {
            List<String> tokens = Bm25Analyzer.tokenize(inputs.get(i).content);
            docLen[i] = tokens.size();
            total += tokens.size();

            Map<String, Integer> tf = new HashMap<>();
            for (String t : tokens) {
                tf.merge(t, 1, Integer::sum);
            }
            for (Map.Entry<String, Integer> e : tf.entrySet()) {
                Integer tid = vocab.get(e.getKey());
                if (tid == null) {
                    tid = postings.size();
                    vocab.put(e.getKey(), tid);
                    postings.add(new Posting());
                }
                postings.get(tid).add(i, e.getValue());
            }
        }
        this.avgdl = n == 0 ? 0 : (double) total / n;
    }

    public int size() {
        return docs.size();
    }

    public DocInput doc(int docId) {
        return docs.get(docId);
    }

    /**
     * 查询 topN；分数降序，同分按 docId 升序，保证同一查询多次结果一致。
     */
    public List<SearchHit> search(String query, int topN) {
        int n = docs.size();
        if (n == 0 || topN <= 0) {
            return List.of();
        }
        List<String> terms = Bm25Analyzer.tokenize(query);
        if (terms.isEmpty()) {
            return List.of();
        }
        double[] scores = new double[n];
        double avg = avgdl <= 0 ? 1 : avgdl;

        for (String term : terms) {
            Integer tid = vocab.get(term);
            if (tid == null) {
                continue;
            }
            Posting p = postings.get(tid);
            int df = p.size;
            if (df == 0) {
                continue;
            }
            double idf = Math.log(1.0 + (n - df + 0.5) / (df + 0.5));
            for (int k = 0; k < df; k++) {
                int d = p.docs[k];
                int tf = p.tfs[k];
                double denom = tf + K1 * (1 - B + B * docLen[d] / avg);
                scores[d] += idf * (tf * (K1 + 1)) / denom;
            }
        }

        PriorityQueue<Integer> pq = new PriorityQueue<>(
                (a, b) -> Double.compare(scores[a], scores[b]));
        for (int i = 0; i < n; i++) {
            if (scores[i] <= 0) {
                continue;
            }
            if (pq.size() < topN) {
                pq.add(i);
            } else if (scores[pq.peek()] < scores[i]) {
                pq.poll();
                pq.add(i);
            }
        }
        List<Integer> ids = new ArrayList<>(pq);
        ids.sort(Comparator.comparingDouble((Integer d) -> scores[d]).reversed()
                .thenComparingInt(d -> d));

        List<SearchHit> out = new ArrayList<>(ids.size());
        for (int id : ids) {
            out.add(new SearchHit(id, scores[id]));
        }
        return out;
    }
}
