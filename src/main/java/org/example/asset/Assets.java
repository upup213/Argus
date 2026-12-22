package org.example.asset;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import javax.sql.DataSource;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;

import static org.springframework.http.HttpStatus.*;

@Service
@org.springframework.context.annotation.DependsOn("alertingSchemaInitializer")
@ConditionalOnProperty(name="alerting.enabled", havingValue="true")
public class Assets {
    public enum Kind { HOST, SERVICE, DEPLOYMENT, DEPENDENCY }
    public record Labels(String job, String instance, String serviceName) {}
    public record Asset(String id, Kind kind, String name, boolean active, Set<String> aliases,
                        String host, String service, Labels prometheus, Labels loki, String targetService) {
        public Asset(String id, Kind kind, String name, boolean active, Set<String> aliases,
                     String host, String service, Labels prometheus, Labels loki) {
            this(id, kind, name, active, aliases, host, service, prometheus, loki, null);
        }
    }
    public record Version(long revision, Instant since, Asset asset) {}
    public record Match(String environment, Asset service, Asset deployment, Asset host, List<String> missing) {}
    public record Result(String status, List<String> candidates, List<Match> deployments) {}
    public record Dependency(String id, String name, String source, String target, Result targetDeployment) {}
    public record Draft(String source, long expected, Asset asset) {}
    public record Candidate(UUID id, String source, String actor, Instant submittedAt, long expected,
                            Asset asset, String decision, String reviewer, Instant reviewedAt, Long appliedRevision) {}
    public record History(long revision, Instant changedAt, String actor, Asset previous, Asset asset) {}

    private final JdbcTemplate db;
    private final ObjectMapper json;

    public Assets(DataSource source, ObjectMapper json) {
        this.db = new JdbcTemplate(source);
        this.json = json;
    }

    private Asset decode(String body) {
        try { return json.readValue(body, Asset.class); }
        catch (Exception e) { throw new IllegalStateException("Invalid asset revision", e); }
    }

    public Map<String, Version> list(String env, Instant at) {
        Map<String, Version> rows = new LinkedHashMap<>();
        db.query("""
                SELECT DISTINCT ON (id) id,revision,changed_at,body FROM asset_revision
                WHERE environment=? AND changed_at <= COALESCE(?::timestamptz, 'infinity'::timestamptz)
                ORDER BY id,revision DESC
                """, rs -> {
            rows.put(rs.getString(1), new Version(rs.getLong(2), rs.getTimestamp(3).toInstant(),
                    decode(rs.getString(4))));
        }, env, at == null ? null : Timestamp.from(at));
        return rows;
    }

    static boolean validId(String id) {
        return id != null && id.matches("[a-zA-Z0-9_.-]{1,64}");
    }

    public record ErrorEntry(int code, String symbol, String message, int httpStatus, int line) {}
    public record ErrorDictionary(String repository, String commit, String path, List<ErrorEntry> entries) {}
    public record ErrorLookup(String service, String deployment, long revision, String repository,
                              String commit, String path, ErrorEntry definition) {}
    public record ErrorSync(long revision, String artifactSha256, ErrorDictionary dictionary) {}
    public record ErrorCandidate(UUID id, String deployment, long revision, String artifactSha256,
                                 String submitter, Instant submittedAt, String decision, String reviewer,
                                 Instant reviewedAt, ErrorDictionary dictionary) {}
    public record ErrorRevocation(String actor, String reason, Instant revokedAt) {}

    @Transactional(transactionManager="alertingTransactionManager")
    public void importErrors(String env, String deployment, String actor, long revision, ErrorDictionary dictionary) {
        db.execute("LOCK TABLE asset_revision IN SHARE ROW EXCLUSIVE MODE");
        Version current = requireDeployment(list(env, null), deployment);
        if (current.revision() != revision) {
            throw new ResponseStatusException(CONFLICT, "Deployment revision changed");
        }
        publishErrors(revision, actor, encodeDictionary(dictionary));
    }

    private String encodeDictionary(ErrorDictionary dictionary) {
        if (dictionary == null || !validId(dictionary.repository()) || dictionary.commit() == null ||
                !dictionary.commit().matches("(?:[a-f0-9]{40}|[a-f0-9]{64})") ||
                dictionary.path() == null || !dictionary.path().matches("(?:[A-Za-z0-9_-][A-Za-z0-9_.-]*/)*[A-Za-z0-9_-][A-Za-z0-9_.-]*\\.java") ||
                dictionary.path().length() > 512 || dictionary.entries() == null ||
                dictionary.entries().isEmpty() || dictionary.entries().size() > 2000) {
            throw new ResponseStatusException(BAD_REQUEST, "Invalid error dictionary");
        }
        Set<Integer> codes = new HashSet<>();
        Set<String> symbols = new HashSet<>();
        for (ErrorEntry entry : dictionary.entries()) {
            if (entry == null || entry.code() < 0 || !validId(entry.symbol()) || entry.message() == null ||
                    entry.message().isBlank() || entry.message().length() > 512 || entry.httpStatus() < 100 ||
                    entry.httpStatus() > 599 || entry.line() < 1 || !codes.add(entry.code()) || !symbols.add(entry.symbol())) {
                throw new ResponseStatusException(BAD_REQUEST, "Invalid or duplicate error definition");
            }
        }
        try {
            return json.writeValueAsString(new ErrorDictionary(dictionary.repository(), dictionary.commit(),
                    dictionary.path(), dictionary.entries().stream().sorted(Comparator.comparingInt(ErrorEntry::code)).toList()));
        } catch (Exception e) { throw new IllegalStateException("Cannot encode dictionary", e); }
    }

    private void publishErrors(long revision, String actor, String body) {
        if (db.queryForObject("SELECT EXISTS (SELECT 1 FROM asset_error_revocation WHERE asset_revision=?)",
                Boolean.class, revision)) throw new ResponseStatusException(CONFLICT, "Dictionary revoked");
        db.update("""
                INSERT INTO asset_error_dictionary (asset_revision,actor,body) VALUES (?,?,?::jsonb)
                ON CONFLICT (asset_revision) DO NOTHING
                """, revision, actor, body);
        if (!Boolean.TRUE.equals(db.queryForObject("""
                SELECT body = ?::jsonb FROM asset_error_dictionary WHERE asset_revision=?
                """, Boolean.class, body, revision))) {
            throw new ResponseStatusException(CONFLICT, "Dictionary already pinned to this revision");
        }
    }

    @Transactional(transactionManager="alertingTransactionManager")
    public ErrorRevocation revokeErrors(String env, String deployment, long revision, String actor, String reason) {
        check(reason != null && !reason.isBlank() && reason.length() <= 512);
        db.execute("LOCK TABLE asset_revision IN SHARE ROW EXCLUSIVE MODE");
        db.update("""
                INSERT INTO asset_error_revocation (asset_revision,actor,reason)
                SELECT a.revision,?,? FROM asset_revision a JOIN asset_error_dictionary d ON d.asset_revision=a.revision
                WHERE a.environment=? AND a.id=? AND a.revision=?
                ON CONFLICT (asset_revision) DO NOTHING
                """, actor, reason.strip(), env, deployment, revision);
        var rows = db.query("""
                SELECT r.actor,r.reason,r.revoked_at FROM asset_error_revocation r
                JOIN asset_revision a ON a.revision=r.asset_revision
                WHERE a.environment=? AND a.id=? AND a.revision=?
                """, (rs, n) -> new ErrorRevocation(rs.getString(1), rs.getString(2), rs.getTimestamp(3).toInstant()),
                env, deployment, revision);
        if (rows.isEmpty()) throw new ResponseStatusException(NOT_FOUND, "Dictionary not found");
        return rows.get(0);
    }

    @Transactional(transactionManager="alertingTransactionManager")
    public UUID submitErrors(String env, String deployment, String actor, ErrorSync sync) {
        check(sync.artifactSha256() != null && sync.artifactSha256().matches("[a-f0-9]{64}"));
        String body = encodeDictionary(sync.dictionary());
        String fingerprint;
        try {
            fingerprint = HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                    .digest((sync.artifactSha256() + body).getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
        db.execute("LOCK TABLE asset_revision IN SHARE ROW EXCLUSIVE MODE");
        Version current = requireDeployment(list(env, null), deployment);
        if (current.revision() != sync.revision()) throw new ResponseStatusException(CONFLICT, "Deployment revision changed");
        db.update("""
                INSERT INTO asset_error_candidate (id,asset_revision,fingerprint,artifact_sha256,body,submitter)
                VALUES (?,?,?,?,?::jsonb,?) ON CONFLICT (asset_revision,fingerprint) DO NOTHING
                """, UUID.randomUUID(), sync.revision(), fingerprint, sync.artifactSha256(), body, actor);
        return db.queryForObject("SELECT id FROM asset_error_candidate WHERE asset_revision=? AND fingerprint=?",
                UUID.class, sync.revision(), fingerprint);
    }

    public List<ErrorCandidate> errorCandidates(String env, String deployment) {
        return db.query("""
                SELECT c.*,a.id AS deployment FROM asset_error_candidate c JOIN asset_revision a ON a.revision=c.asset_revision
                WHERE a.environment=? AND a.id=? ORDER BY c.submitted_at DESC,c.id LIMIT 100
                """, (rs, n) -> {
            var reviewed = rs.getTimestamp("reviewed_at");
            return new ErrorCandidate(rs.getObject("id", UUID.class), rs.getString("deployment"),
                    rs.getLong("asset_revision"), rs.getString("artifact_sha256"), rs.getString("submitter"),
                    rs.getTimestamp("submitted_at").toInstant(), rs.getString("decision"), rs.getString("reviewer"),
                    reviewed == null ? null : reviewed.toInstant(), decodeDictionary(rs.getString("body")));
        }, env, deployment);
    }

    @Transactional(transactionManager="alertingTransactionManager")
    public void reviewErrors(String env, UUID id, String actor, boolean approve) {
        db.execute("LOCK TABLE asset_revision IN SHARE ROW EXCLUSIVE MODE");
        var rows = db.queryForList("""
                SELECT c.asset_revision,c.decision,c.body::text AS body,a.id AS deployment
                FROM asset_error_candidate c JOIN asset_revision a ON a.revision=c.asset_revision
                WHERE a.environment=? AND c.id=? FOR UPDATE OF c
                """, env, id);
        if (rows.isEmpty()) throw new ResponseStatusException(NOT_FOUND);
        var row = rows.get(0);
        String decision = approve ? "APPROVED" : "REJECTED";
        if (decision.equals(row.get("decision"))) return;
        if (!"PENDING".equals(row.get("decision"))) throw new ResponseStatusException(CONFLICT, "Candidate already reviewed");
        if (approve) {
            long revision = ((Number) row.get("asset_revision")).longValue();
            var current = requireDeployment(list(env, null), (String) row.get("deployment"));
            if (current.revision() != revision) throw new ResponseStatusException(CONFLICT, "Deployment revision changed");
            publishErrors(revision, actor, (String) row.get("body"));
        }
        db.update("UPDATE asset_error_candidate SET decision=?,reviewer=?,reviewed_at=clock_timestamp() WHERE id=?",
                decision, actor, id);
    }

    private ErrorDictionary decodeDictionary(String body) {
        try { return json.readValue(body, ErrorDictionary.class); }
        catch (Exception e) { throw new IllegalStateException("Invalid stored error dictionary", e); }
    }

    public ErrorLookup lookupError(String env, String deployment, Instant at, int code) {
        if (code < 0) throw new ResponseStatusException(BAD_REQUEST, "Invalid error code");
        Version version = requireDeployment(list(env, at), deployment);
        var rows = db.queryForList("""
                SELECT d.body::text FROM asset_error_dictionary d WHERE d.asset_revision=?
                AND NOT EXISTS (SELECT 1 FROM asset_error_revocation r WHERE r.asset_revision=d.asset_revision)
                """,
                String.class, version.revision());
        if (rows.isEmpty()) throw new ResponseStatusException(NOT_FOUND, "Deployment revision has no dictionary");
        var dictionary = decodeDictionary(rows.get(0));
        var entry = dictionary.entries().stream().filter(e -> e.code() == code).findFirst()
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Code not found in deployment revision"));
        return new ErrorLookup(version.asset().service(), deployment, version.revision(), dictionary.repository(),
                dictionary.commit(), dictionary.path(), entry);
    }

    @Transactional(transactionManager="alertingTransactionManager", readOnly=true,
            isolation=org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public ErrorCodeTool.Lookup lookupErrorForService(Set<String> environments, String service, String deployment,
                                                      Instant at, int code) {
        if (!named(service)) return ErrorCodeTool.status("INVALID_INPUT");
        var result = resolve(environments, service, at);
        if ("AMBIGUOUS".equals(result.status())) return ErrorCodeTool.status("AMBIGUOUS_SERVICE");
        if (!"OK".equals(result.status())) return ErrorCodeTool.status(result.status());
        var choices = result.deployments().stream()
                .map(m -> new ErrorCodeTool.Choice(m.environment(), m.deployment().id()))
                .toList();
        var matches = choices.stream().filter(c -> deployment == null || deployment.equals(c.deployment())).toList();
        if (matches.isEmpty()) return ErrorCodeTool.status("NO_DEPLOYMENT");
        if (matches.size() > 1) return new ErrorCodeTool.Lookup("AMBIGUOUS_DEPLOYMENT", null, matches, null);
        var choice = matches.get(0);
        try {
            return new ErrorCodeTool.Lookup("FOUND", choice.environment(), List.of(),
                    lookupError(choice.environment(), choice.deployment(), at, code));
        } catch (ResponseStatusException e) {
            if (e.getStatusCode() != NOT_FOUND) throw e;
            return ErrorCodeTool.status("CODE_OR_DICTIONARY_NOT_FOUND");
        }
    }

    private Version requireDeployment(Map<String, Version> versions, String id) {
        Version v = versions.get(id);
        if (v == null || v.asset().kind() != Kind.DEPLOYMENT || !v.asset().active()
                || !active(versions.get(v.asset().service())) || !active(versions.get(v.asset().host()))) {
            throw new ResponseStatusException(NOT_FOUND, "Deployment not found");
        }
        return v;
    }

    private boolean active(Version v) {
        return v != null && v.asset().active();
    }

    static boolean validSource(String source) {
        return source != null && source.matches("[A-Za-z0-9_./:-]{1,200}") && !source.contains("://");
    }

    private static boolean named(String name) {
        return name != null && !name.isBlank() && name.equals(name.strip()) && name.length() <= 128;
    }

    private static void check(boolean ok) {
        if (!ok) throw new ResponseStatusException(BAD_REQUEST);
    }

    private static void validate(Labels l, boolean logs) {
        if (l == null) return;
        check(validId(l.job) && l.instance != null && l.instance.matches("[A-Za-z0-9_.:-]{1,100}")
                && (logs ? validId(l.serviceName) : l.serviceName == null));
    }

    @Transactional(transactionManager="alertingTransactionManager")
    public long save(String env, String actor, long expected, Asset a) throws Exception {
        check(validId(env) && validId(a.id) && named(a.name) && a.kind != null);
        check(a.aliases == null || (a.kind == Kind.SERVICE && a.aliases.stream().allMatch(Assets::named)));
        db.execute("LOCK TABLE asset_revision IN SHARE ROW EXCLUSIVE MODE");
        var rows = list(env, null);
        Version old = rows.get(a.id);
        if (expected != (old == null ? 0 : old.revision)) throw new ResponseStatusException(CONFLICT);
        check(old == null || old.asset.kind == a.kind);
        if (a.kind == Kind.DEPENDENCY) {
            check(a.host == null && a.prometheus == null && a.loki == null);
            check(validId(a.service) && validId(a.targetService) && !a.service.equals(a.targetService));
            check(rows.containsKey(a.service) && rows.get(a.service).asset.kind == Kind.SERVICE);
            check(rows.containsKey(a.targetService) && rows.get(a.targetService).asset.kind == Kind.SERVICE);
            check(old == null || (a.service.equals(old.asset.service) && a.targetService.equals(old.asset.targetService)));
        } else if (a.kind == Kind.DEPLOYMENT) {
            check(rows.containsKey(a.host) && rows.get(a.host).asset.kind == Kind.HOST);
            check(rows.containsKey(a.service) && rows.get(a.service).asset.kind == Kind.SERVICE);
            validate(a.prometheus, false);
            validate(a.loki, true);
        } else check(a.host == null && a.service == null && a.prometheus == null && a.loki == null);
        check(a.kind == Kind.DEPENDENCY || a.targetService == null);
        return db.queryForObject("""
                INSERT INTO asset_revision(environment,id,actor,previous,body)
                VALUES (?,?,?,(SELECT body FROM asset_revision WHERE revision=?),?::jsonb)
                RETURNING revision
                """, Long.class, env, a.id, actor, expected, storageBody(a));
    }

    private String storageBody(Asset asset) throws Exception {
        var node = (com.fasterxml.jackson.databind.node.ObjectNode) json.valueToTree(asset);
        if (asset.targetService == null) node.remove("targetService");
        return json.writeValueAsString(node);
    }

    @Transactional(transactionManager="alertingTransactionManager", readOnly=true,
            isolation=org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public Result resolve(Set<String> environments, String name, Instant at) {
        check(named(name));
        List<String> candidates = new ArrayList<>();
        List<Match> matches = new ArrayList<>();
        for (String env : new TreeSet<>(environments)) {
            var rows = list(env, at);
            for (Version v : rows.values()) {
                Asset s = v.asset;
                if (!s.active || s.kind != Kind.SERVICE || !(s.name.equalsIgnoreCase(name)
                        || (s.aliases != null && s.aliases.stream().anyMatch(name::equalsIgnoreCase)))) continue;
                candidates.add(env + "/" + s.id);
                for (Version item : rows.values()) {
                    Asset d = item.asset;
                    if (!d.active || d.kind != Kind.DEPLOYMENT || !s.id.equals(d.service)) continue;
                    Asset host = rows.get(d.host).asset;
                    if (!host.active) continue;
                    List<String> missing = new ArrayList<>();
                    if (d.prometheus == null) missing.add("Prometheus");
                    if (d.loki == null) missing.add("Loki");
                    matches.add(new Match(env, s, d, host, missing));
                }
            }
        }
        if (candidates.size() > 1) return new Result("AMBIGUOUS", candidates, List.of());
        return new Result(candidates.isEmpty() ? "UNKNOWN" : matches.isEmpty() ? "NO_DEPLOYMENT" : "OK",
                candidates, matches);
    }

    public List<Dependency> dependencies(String env, String service, Instant at) {
        check(validId(service));
        var rows = list(env, at);
        var source = rows.get(service);
        if (source == null || !source.asset.active || source.asset.kind != Kind.SERVICE) return List.of();
        List<Dependency> result = new ArrayList<>();
        for (Version row : rows.values()) {
            Asset edge = row.asset;
            if (edge.kind != Kind.DEPENDENCY || !edge.active || !service.equals(edge.service)) continue;
            Asset target = rows.get(edge.targetService).asset;
            if (!target.active) continue;
            List<Match> deployments = new ArrayList<>();
            for (Version item : rows.values()) {
                Asset d = item.asset;
                if (d.kind != Kind.DEPLOYMENT || !d.active || !target.id.equals(d.service)) continue;
                Asset h = rows.get(d.host).asset;
                if (!h.active) continue;
                List<String> missing = new ArrayList<>();
                if (d.prometheus == null) missing.add("Prometheus");
                if (d.loki == null) missing.add("Loki");
                deployments.add(new Match(env, target, d, h, missing));
            }
            result.add(new Dependency(edge.id, edge.name, service, target.id,
                    new Result(deployments.isEmpty() ? "NO_DEPLOYMENT" : "OK",
                            List.of(env + "/" + target.id), deployments)));
        }
        return result;
    }

    public UUID submit(String env, String actor, Draft draft) throws Exception {
        check(validId(env) && draft != null && draft.asset != null && draft.asset.kind != null
                && validId(draft.asset.id) && draft.expected >= 0
                && validSource(draft.source));
        UUID id = UUID.randomUUID();
        db.update("""
                INSERT INTO asset_candidate(id,environment,source,actor,expected,body) VALUES (?,?,?,?,?,?::jsonb)
                """, id, env, draft.source, actor, draft.expected, json.writeValueAsString(draft.asset));
        return id;
    }

    private List<Candidate> candidates(String env, UUID id, boolean lock) {
        String sql = """
                SELECT id,source,actor,submitted_at,expected,body,decision,reviewer,reviewed_at,applied_revision
                FROM asset_candidate WHERE environment=?
                """ + (id == null ? " ORDER BY submitted_at DESC,id LIMIT 200" : " AND id=?" + (lock ? " FOR UPDATE" : ""));
        return db.query(sql, (rs,i) -> new Candidate(rs.getObject(1, UUID.class), rs.getString(2), rs.getString(3),
                rs.getTimestamp(4).toInstant(), rs.getLong(5), decode(rs.getString(6)), rs.getString(7),
                rs.getString(8), rs.getTimestamp(9) == null ? null : rs.getTimestamp(9).toInstant(),
                rs.getObject(10, Long.class)), id == null ? new Object[]{env} : new Object[]{env,id});
    }

    public List<Candidate> candidates(String env) {
        return candidates(env, null, false);
    }

    public List<History> history(String env, String id, Long before) {
        check(validId(id) && (before == null || before > 0));
        return db.query("""
                SELECT revision,changed_at,actor,previous,body FROM asset_revision
                WHERE environment=? AND id=? AND revision < ?
                ORDER BY revision DESC LIMIT 100
                """, (rs,i) -> new History(rs.getLong(1),rs.getTimestamp(2).toInstant(),rs.getString(3),
                rs.getString(4) == null ? null : decode(rs.getString(4)),decode(rs.getString(5))),
                env,id,before == null ? Long.MAX_VALUE : before);
    }

    public Draft restoreDraft(String env, String id, long revision) {
        check(validId(id) && revision > 0);
        var current = list(env, null).get(id);
        if (current == null) throw new ResponseStatusException(NOT_FOUND);
        List<Asset> versions = db.query("""
                SELECT body FROM asset_revision WHERE environment=? AND id=? AND revision=?
                """, (rs,i) -> decode(rs.getString(1)), env,id,revision);
        if (versions.isEmpty()) throw new ResponseStatusException(NOT_FOUND);
        return new Draft("restore:" + revision,current.revision,versions.get(0));
    }

    @Transactional(transactionManager="alertingTransactionManager", rollbackFor=Exception.class)
    public List<UUID> submitBatch(String env, String actor, List<Draft> drafts) throws Exception {
        check(drafts != null && !drafts.isEmpty() && drafts.size() <= AssetImports.MAX_ROWS);
        Set<String> ids = new HashSet<>();
        var current = list(env, null);
        List<UUID> submitted = new ArrayList<>();
        for (Draft draft : drafts) {
            check(draft != null && draft.asset != null && ids.add(draft.asset.id));
            var old = current.get(draft.asset.id);
            if (draft.expected != (old == null ? 0 : old.revision)) throw new ResponseStatusException(CONFLICT);
            submitted.add(submit(env, actor, draft));
        }
        return submitted;
    }

    @Transactional(transactionManager="alertingTransactionManager", rollbackFor=Exception.class)
    public Map<UUID,Long> reviewBatch(String env, List<UUID> ids, String reviewer, boolean approve) throws Exception {
        check(ids != null && !ids.isEmpty() && ids.size() <= AssetImports.MAX_ROWS && ids.stream().noneMatch(Objects::isNull));
        var sorted = new TreeSet<>(ids);
        check(sorted.size() == ids.size());
        List<Candidate> batch = new ArrayList<>();
        Set<String> assetIds = new HashSet<>();
        for (UUID id : sorted) {
            Candidate candidate = pending(env,id);
            check(!approve || assetIds.add(candidate.asset.id));
            batch.add(candidate);
        }
        if (approve) batch.sort(Comparator.comparingInt(c -> switch (c.asset.kind) {
            case HOST, SERVICE -> 0;
            case DEPLOYMENT, DEPENDENCY -> 1;
        }));
        Map<UUID,Long> results = new LinkedHashMap<>();
        for (Candidate c : batch) results.put(c.id, applyReview(env,c,reviewer,approve));
        return results;
    }

    @Transactional(transactionManager="alertingTransactionManager", rollbackFor=Exception.class)
    public Long review(String env, UUID id, String reviewer, boolean approve) throws Exception {
        return applyReview(env,pending(env,id),reviewer,approve);
    }

    private Candidate pending(String env, UUID id) {
        Candidate c = candidates(env, id, true).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND));
        if (!"PENDING".equals(c.decision)) throw new ResponseStatusException(CONFLICT);
        return c;
    }

    private Long applyReview(String env, Candidate c, String reviewer, boolean approve) throws Exception {
        Long revision = approve ? save(env, reviewer, c.expected, c.asset) : null;
        db.update("""
                UPDATE asset_candidate SET decision=?, reviewer=?, reviewed_at=clock_timestamp(), applied_revision=?
                WHERE environment=? AND id=?
                """, approve ? "APPROVED" : "REJECTED", reviewer, revision, env, c.id);
        return revision;
    }
}
