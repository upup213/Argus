package org.example.asset;

import javax.sql.DataSource;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.DependsOn;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.example.service.Bm25Index;
import org.example.service.DocumentChunkService;
import org.springframework.dao.DataAccessException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import static org.springframework.http.HttpStatus.*;

@Service
@DependsOn("alertingSchemaInitializer")
@ConditionalOnProperty(name="alerting.enabled", havingValue="true")
public class ManualCatalog {
    private final JdbcTemplate db;
    private final DocumentChunkService chunker;
    private final ManualVectors vectors;
    public ManualCatalog(DataSource source, DocumentChunkService chunker) {
        this(source,chunker,null);
    }
    @org.springframework.beans.factory.annotation.Autowired
    ManualCatalog(DataSource source, DocumentChunkService chunker, ManualVectors vectors) {
        this.db = new JdbcTemplate(source);
        this.chunker = chunker;
        this.vectors = vectors;
    }

    public record GitSource(String repository, String commit, String path) {}
    public record Draft(String title, String markdown, GitSource source) {
        public Draft(String title, String markdown) { this(title,markdown,null); }
    }
    public record State(String id, long generation, Long activeVersion) {}
    public record Version(long version, String title, String markdown, String author) {}
    public record Revision(long version, String title, String author, java.time.Instant createdAt, GitSource source) {}
    public record Hit(String id, long version, String title, int chunk, String content, double score) {}
    private record IndexedChunk(String id, long version, String title, int ordinal, String content) {}
    private record SearchIndex(List<Long> versions, List<IndexedChunk> chunks, Bm25Index index) {}
    private record Rank(int document, double score) {}
    private final LinkedHashMap<String, SearchIndex> searchCache = new LinkedHashMap<>(16, .75f, true);

    @Transactional(transactionManager="alertingTransactionManager")
    public long draft(String env, String id, String actor, Draft draft) {
        validate(env, id);
        if (draft == null || draft.title() == null || draft.title().isBlank() || draft.title().length() > 200 ||
                draft.markdown() == null || draft.markdown().isBlank() || draft.markdown().length() > 65536)
            throw new ResponseStatusException(BAD_REQUEST);
        var source = draft.source();
        if (source != null) validateSource(source);
        db.update("INSERT INTO knowledge_manual(environment,id) VALUES (?,?) ON CONFLICT DO NOTHING",env,id);
        long version = db.queryForObject("""
                INSERT INTO knowledge_manual_version(environment,id,title,markdown,actor) VALUES (?,?,?,?,?)
                RETURNING version
                """, Long.class,env,id,draft.title().strip(),draft.markdown(),actor);
        if (source != null) db.update("""
                INSERT INTO knowledge_manual_git_source(version,repository,commit_sha,path) VALUES (?,?,?,?)
                """,version,source.repository(),source.commit(),source.path());
        return version;
    }

    private void validateSource(GitSource source) {
        if (source.repository()==null || !source.repository().matches("[a-zA-Z0-9][a-zA-Z0-9_.-]{0,127}")
                || source.commit()==null || !source.commit().matches("[0-9a-f]{40}|[0-9a-f]{64}")
                || source.path()==null || source.path().isBlank() || source.path().length()>512
                || source.path().contains("\\") || source.path().contains(":")
                || source.path().chars().anyMatch(Character::isISOControl)
                || java.util.Arrays.stream(source.path().split("/",-1))
                        .anyMatch(part -> part.isBlank() || ".".equals(part) || "..".equals(part))
                || !source.path().toLowerCase(java.util.Locale.ROOT).endsWith(".md"))
            throw new ResponseStatusException(BAD_REQUEST,"Invalid Git source");
    }

    @Transactional(transactionManager="alertingTransactionManager")
    public State setActive(String env, String id, String actor, long expected, Long version) {
        validate(env, id);
        var current = db.query("""
                SELECT id,generation,active_version FROM knowledge_manual WHERE environment=? AND id=? FOR UPDATE
                """,(r,n)->new State(r.getString(1),r.getLong(2),r.getObject(3,Long.class)),env,id)
                .stream().findFirst().orElseThrow(()->new ResponseStatusException(NOT_FOUND));
        if (current.generation()!=expected) throw new ResponseStatusException(CONFLICT,"Manual state changed");
        if (version != null) {
            prepareIndex(id,readVersion(env,id,version));
            if (vectors!=null && vectors.enabled(env)) prepareVectors(version);
        }
        if (java.util.Objects.equals(current.activeVersion(),version)) return current;
        long next = expected+1;
        db.update("UPDATE knowledge_manual SET generation=?,active_version=? WHERE environment=? AND id=?",
                next,version,env,id);
        db.update("""
                INSERT INTO knowledge_manual_audit(environment,id,generation,previous_version,active_version,actor)
                VALUES (?,?,?,?,?,?)
                """,env,id,next,current.activeVersion(),version,actor);
        if (current.activeVersion()!=null)
            db.update("DELETE FROM knowledge_manual_chunk WHERE version=?",current.activeVersion());
        if (org.springframework.transaction.support.TransactionSynchronizationManager.isSynchronizationActive())
            org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                    new org.springframework.transaction.support.TransactionSynchronization() {
                        @Override public void afterCommit() {
                            synchronized (searchCache) { searchCache.remove(env); }
                        }
                    });
        return new State(id,next,version);
    }

    private void prepareVectors(long version) {
        var rows=db.query("""
                SELECT c.ordinal,c.content,v.index_key FROM knowledge_manual_chunk c
                LEFT JOIN knowledge_manual_vector v ON v.version=c.version AND v.ordinal=c.ordinal
                WHERE c.version=? ORDER BY c.ordinal
                """,(r,n)->new Object[]{r.getInt(1),r.getString(2),r.getString(3)},version);
        if (rows.stream().allMatch(row -> vectors.indexKey().equals(row[2]))) return;
        var encoded=embed(rows.stream().map(row -> (String) row[1]).toList());
        var batch=new ArrayList<Object[]>();
        for (int i=0;i<rows.size();i++) batch.add(new Object[]{version,rows.get(i)[0],vectors.indexKey(),encoded.get(i)});
        db.batchUpdate("""
                INSERT INTO knowledge_manual_vector(version,ordinal,index_key,embedding) VALUES (?,?,?,?)
                ON CONFLICT (version,ordinal) DO UPDATE SET index_key=EXCLUDED.index_key, embedding=EXCLUDED.embedding
                """,batch);
    }

    private List<byte[]> embed(List<String> texts) {
        try {
            return vectors.embed(texts);
        } catch (IllegalStateException e) {
            throw new ResponseStatusException(SERVICE_UNAVAILABLE,"Manual embedding unavailable");
        }
    }

    private void prepareIndex(String id, Version version) {
        if (Boolean.TRUE.equals(db.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM knowledge_manual_chunk WHERE version=?)
                """, Boolean.class,version.version()))) return;
        try {
            var chunks = chunker.chunkDocument(version.markdown(), "manual-" + id + ".md");
            if (chunks.isEmpty() || chunks.size()>512) throw new IllegalArgumentException("Invalid manual chunk count");
            var inputs = new ArrayList<Bm25Index.DocInput>();
            var rows = new ArrayList<Object[]>();
            for (int i=0;i<chunks.size();i++) {
                var content = chunks.get(i).getContent();
                if (content == null || content.isBlank()) throw new IllegalArgumentException("Empty manual chunk");
                inputs.add(new Bm25Index.DocInput(id+"#"+i,content,"{}"));
                rows.add(new Object[]{version.version(),i,content});
            }
            new Bm25Index(inputs);
            db.batchUpdate("INSERT INTO knowledge_manual_chunk(version,ordinal,content) VALUES (?,?,?)",rows);
        } catch (DataAccessException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new ResponseStatusException(UNPROCESSABLE_ENTITY,"Manual index build failed");
        }
    }

    @Transactional(transactionManager="alertingTransactionManager", readOnly=true,
            isolation=org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public List<Hit> search(String env, String query, int limit) {
        validateSearch(env,query,limit);
        return keyword(snapshot(env),query,limit);
    }

    @Transactional(transactionManager="alertingTransactionManager", readOnly=true,
            isolation=org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public List<Hit> searchRanked(String env, String query, int limit, String mode) {
        validateSearch(env,query,limit);
        if ("bm25".equals(mode)) return keyword(snapshot(env),query,limit);
        if (!"vector".equals(mode) && !"hybrid".equals(mode))
            throw new ResponseStatusException(BAD_REQUEST,"Unknown manual retrieval mode");
        if (vectors==null || !vectors.enabled(env))
            throw new ResponseStatusException(SERVICE_UNAVAILABLE,"Manual vector retrieval is disabled");
        var current=snapshot(env);
        if (current.chunks().isEmpty()) return List.of();
        int candidates=Math.max(limit,30);
        var semantic=vectorRanks(env,current,query,candidates);
        if ("vector".equals(mode)) return asHits(current,semantic,limit);
        var scores=new java.util.HashMap<Integer,Double>();
        addRanks(scores,semantic);
        addRanks(scores,current.index().search(query,candidates).stream()
                .map(hit -> new Rank(hit.docId,hit.score)).toList());
        return asHits(current,ordered(scores.entrySet().stream().map(e -> new Rank(e.getKey(),e.getValue()))),limit);
    }

    private List<Rank> vectorRanks(String env, SearchIndex current, String query, int limit) {
        var rows=db.query("""
                SELECT c.version,c.ordinal,v.embedding FROM knowledge_manual m
                JOIN knowledge_manual_chunk c ON c.version=m.active_version
                LEFT JOIN knowledge_manual_vector v ON v.version=c.version AND v.ordinal=c.ordinal AND v.index_key=?
                WHERE m.environment=? ORDER BY m.id,c.ordinal LIMIT 2001
                """,(r,n)->new VectorRow(r.getLong(1),r.getInt(2),r.getBytes(3)),vectors.indexKey(),env);
        if (rows.size()!=current.chunks().size())
            throw new ResponseStatusException(CONFLICT,"Manual vector index is incomplete");
        for (int i=0;i<rows.size();i++) {
            var row=rows.get(i);
            var chunk=current.chunks().get(i);
            if (row.embedding()==null || row.version()!=chunk.version() || row.ordinal()!=chunk.ordinal())
                throw new ResponseStatusException(CONFLICT,"Manual vector index is incomplete");
        }
        var encoded=embed(List.of(query)).get(0);
        var ranks=new ArrayList<Rank>();
        for (int i=0;i<rows.size();i++) {
            double score=vectors.cosine(encoded,rows.get(i).embedding());
            if (score>=vectors.minimum()) ranks.add(new Rank(i,score));
        }
        return ordered(ranks.stream()).stream().limit(limit).toList();
    }

    private record VectorRow(long version,int ordinal,byte[] embedding) {}

    private List<Rank> ordered(java.util.stream.Stream<Rank> ranks) {
        return ranks.sorted(java.util.Comparator.comparingDouble(Rank::score).reversed()
                .thenComparingInt(Rank::document)).toList();
    }

    private void addRanks(java.util.Map<Integer,Double> scores,List<Rank> ranks) {
        for (int i=0;i<ranks.size();i++) scores.merge(ranks.get(i).document(),1.0/(61+i),Double::sum);
    }

    private List<Hit> asHits(SearchIndex index,List<Rank> ranks,int limit) {
        return ranks.stream().limit(limit).map(rank -> hit(index,rank.document(),rank.score())).toList();
    }

    private List<Hit> keyword(SearchIndex selected,String query,int limit) {
        return selected.index().search(query,limit).stream().map(match ->
                hit(selected,match.docId,match.score)).toList();
    }

    private Hit hit(SearchIndex index,int document,double score) {
        var c=index.chunks().get(document);
        return new Hit(c.id(),c.version(),c.title(),c.ordinal(),c.content(),score);
    }

    private void validateSearch(String env,String query,int limit) {
        if (!Assets.validId(env) || query == null || query.isBlank() || query.length()>512 || limit<1 || limit>20)
            throw new ResponseStatusException(BAD_REQUEST);
    }

    private SearchIndex snapshot(String env) {
        // Only indexed active versions participate. The snapshot also covers the chunk load on a miss.
        var versions = db.queryForList("""
                SELECT m.active_version FROM knowledge_manual m WHERE m.environment=?
                AND EXISTS (SELECT 1 FROM knowledge_manual_chunk c WHERE c.version=m.active_version)
                ORDER BY m.id
                """,Long.class,env);
        SearchIndex snapshot;
        synchronized (searchCache) { snapshot = searchCache.get(env); }
        if (snapshot == null || !snapshot.versions().equals(versions)) {
            snapshot = buildSearchIndex(env, versions);
            synchronized (searchCache) {
                searchCache.put(env, snapshot);
                while (searchCache.size() > 8) searchCache.remove(searchCache.keySet().iterator().next());
            }
        }
        return snapshot;
    }

    private SearchIndex buildSearchIndex(String env, List<Long> versions) {
        var chunks = db.query("""
                SELECT m.id,v.version,v.title,c.ordinal,c.content FROM knowledge_manual m
                JOIN knowledge_manual_version v ON v.environment=m.environment AND v.id=m.id AND v.version=m.active_version
                JOIN knowledge_manual_chunk c ON c.version=v.version
                WHERE m.environment=? ORDER BY m.id,c.ordinal LIMIT 2001
                """,(r,n)->new IndexedChunk(r.getString(1),r.getLong(2),r.getString(3),r.getInt(4),r.getString(5)),env);
        if (chunks.size()>2000) throw new ResponseStatusException(SERVICE_UNAVAILABLE,"Manual search capacity exceeded");
        var index = new Bm25Index(chunks.stream().map(c -> new Bm25Index.DocInput(
                c.id()+"@"+c.version()+"#"+c.ordinal(),c.content(),"{}")).toList());
        return new SearchIndex(List.copyOf(versions),List.copyOf(chunks),index);
    }

    public List<State> list(String env) {
        return db.query("SELECT id,generation,active_version FROM knowledge_manual WHERE environment=? ORDER BY id",
                (r,n)->new State(r.getString(1),r.getLong(2),r.getObject(3,Long.class)),env);
    }

    public Version readVersion(String env, String id, long version) {
        validate(env,id);
        return db.query("""
                SELECT version,title,markdown,actor FROM knowledge_manual_version WHERE environment=? AND id=? AND version=?
                """, (r,n)->new Version(r.getLong(1),r.getString(2),r.getString(3),r.getString(4)),env,id,version)
                .stream().findFirst().orElseThrow(()->new ResponseStatusException(NOT_FOUND));
    }

    public List<Revision> history(String env, String id, long before, int limit) {
        validate(env,id);
        if (before < 1 || limit < 1 || limit > 100) throw new ResponseStatusException(BAD_REQUEST);
        return db.query("""
                SELECT v.version,v.title,v.actor,v.created_at,s.repository,s.commit_sha,s.path
                FROM knowledge_manual_version v LEFT JOIN knowledge_manual_git_source s ON s.version=v.version
                WHERE v.environment=? AND v.id=? AND v.version<? ORDER BY v.version DESC LIMIT ?
                """, (r,n)->new Revision(r.getLong(1),r.getString(2),r.getString(3),r.getTimestamp(4).toInstant(),
                        r.getString(5)==null?null:new GitSource(r.getString(5),r.getString(6),r.getString(7))),
                env,id,before,limit);
    }

    public Version active(String env, String id) {
        validate(env,id);
        return db.query("""
                SELECT v.version,v.title,v.markdown,v.actor FROM knowledge_manual m
                JOIN knowledge_manual_version v ON v.environment=m.environment AND v.id=m.id AND v.version=m.active_version
                WHERE m.environment=? AND m.id=?
                """, (r,n)->new Version(r.getLong(1),r.getString(2),r.getString(3),r.getString(4)),env,id)
                .stream().findFirst().orElseThrow(()->new ResponseStatusException(NOT_FOUND));
    }

    private void validate(String env,String id) {
        if (!Assets.validId(env) || !Assets.validId(id)) throw new ResponseStatusException(BAD_REQUEST);
    }
}
