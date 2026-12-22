package org.example.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.example.config.MilvusProperties;
import org.example.constant.SecurityConstants;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static java.nio.file.StandardCopyOption.ATOMIC_MOVE;
import static java.nio.file.StandardCopyOption.REPLACE_EXISTING;
import static java.nio.file.StandardOpenOption.CREATE;
import static java.nio.file.StandardOpenOption.WRITE;

/** Durable publication state for a single application instance and its Milvus collection. */
@Component
public class UploadVersions {
    public static final String SOURCE_PREFIX="argus-upload-version/";
    public record Entry(String taskId, String activeSource, String status) {}
    public record Job(String name, String taskId, String status) {}
    public record Visibility(List<String> activeSources,List<String> replacedLegacySources) {}
    private final ObjectMapper json=new ObjectMapper();
    private final Path directory;
    private final Path legacyRoot;
    private final String collection;
    private Map<String,Entry> records=Map.of();
    private final java.util.Set<String> writing=new java.util.HashSet<>();
    private final Map<String,Integer> readers=new java.util.HashMap<>();
    private FileChannel owner;
    private FileLock lock;

    public UploadVersions(@Value("${argus.upload-versions.directory:}") String directory,
                          @Value("${file.upload.path:./uploads}") String legacyRoot, MilvusProperties milvus) {
        this.directory=directory.isBlank() ? null : Path.of(directory).toAbsolutePath().normalize();
        this.legacyRoot=Path.of(legacyRoot).normalize();
        this.collection=milvus.getCollectionName();
    }

    @PostConstruct
    void open() throws IOException {
        if (!enabled()) return;
        Files.createDirectories(directory);
        if (Files.exists(legacyRoot) && directory.toRealPath().startsWith(legacyRoot.toRealPath())
                || directory.startsWith(legacyRoot.toAbsolutePath()))
            throw new IOException("Versioned uploads directory must be outside the legacy indexing directory");
        try {
            owner=FileChannel.open(directory.resolve("owner.lock"),CREATE,WRITE);
            lock=owner.tryLock();
            if (lock==null) throw new IOException("Versioned uploads directory already in use");
            Path binding=directory.resolve("collection.binding");
            if (Files.exists(binding) && !Files.readString(binding).equals(collection))
                throw new IOException("Versioned uploads directory belongs to another collection");
            if (!Files.exists(binding)) Files.writeString(binding,collection);
            Path state=directory.resolve("versions.json");
            if (Files.exists(state)) records=Map.copyOf(json.readValue(state.toFile(),new TypeReference<Map<String,Entry>>() {}));
        } catch (IOException | RuntimeException failed) {
            close();
            throw failed;
        }
    }

    @PreDestroy
    void close() throws IOException {
        if (owner!=null) owner.close();
    }

    public boolean enabled() { return directory!=null; }

    public synchronized Job stage(String name, InputStream content) throws IOException {
        if (!enabled() || !name.matches(SecurityConstants.SAFE_FILENAME_REGEX) || name.equals(".") || name.equals(".."))
            throw new IllegalArgumentException("Invalid upload name");
        String id=UUID.randomUUID().toString();
        Path file=draft(id);
        try {
            Files.copy(content,file);
            try (var channel=FileChannel.open(file,WRITE)) { channel.force(true); }
            var prior=records.get(name);
            replace(name,new Entry(id,prior==null ? null : prior.activeSource(),"PENDING"));
        } catch (IOException | RuntimeException failed) {
            Files.deleteIfExists(file);
            throw failed;
        }
        return new Job(name,id,"PENDING");
    }

    Path draft(String taskId) { return directory.resolve(UUID.fromString(taskId)+".draft"); }

    public synchronized List<Job> jobs() {
        return records.entrySet().stream().map(e -> new Job(e.getKey(),e.getValue().taskId(),e.getValue().status())).toList();
    }

    public synchronized boolean pending(String name,String taskId) {
        var entry=records.get(name);
        return entry!=null && entry.taskId().equals(taskId) && entry.status().equals("PENDING");
    }

    synchronized boolean publish(String name,String taskId,String source) throws IOException {
        if (!pending(name,taskId)) return false;
        String previous=records.get(name).activeSource();
        if (isVersionSource(previous)) recordAttempt(previous);
        replace(name,new Entry(taskId,source,"SUCCESS"));
        return true;
    }

    public synchronized void fail(String name,String taskId) throws IOException {
        if (pending(name,taskId)) replace(name,new Entry(taskId,records.get(name).activeSource(),"FAILED"));
    }

    public void removeDraft(String taskId) throws IOException { Files.deleteIfExists(draft(taskId)); }

    public synchronized Visibility visibility() {
        var active=new java.util.ArrayList<String>();
        var replaced=new java.util.LinkedHashSet<String>();
        records.forEach((name,entry) -> {
            if (entry.activeSource()!=null) {
                active.add(entry.activeSource());
                replaced.add(legacyRoot.resolve(name).toString().replace('\\','/'));
                replaced.add(legacyRoot.toAbsolutePath().resolve(name).toString().replace('\\','/'));
            }
        });
        return new Visibility(List.copyOf(active),List.copyOf(replaced));
    }

    synchronized String beginWrite() throws IOException {
        String source=SOURCE_PREFIX+UUID.randomUUID();
        recordAttempt(source);
        writing.add(source);
        return source;
    }

    synchronized void endWrite(String source) { writing.remove(source); }

    synchronized ReadLease beginRead() {
        var view=visibility();
        view.activeSources().forEach(source -> readers.merge(source,1,Integer::sum));
        return new ReadLease(view);
    }

    final class ReadLease implements AutoCloseable {
        private final Visibility visibility;
        private boolean closed;
        private ReadLease(Visibility visibility) { this.visibility=visibility; }
        Visibility visibility() { return visibility; }
        @Override public void close() {
            synchronized (UploadVersions.this) {
                if (closed) return;
                closed=true;
                visibility.activeSources().forEach(source -> readers.computeIfPresent(source,
                        (key,count) -> count==1 ? null : count-1));
            }
        }
    }

    synchronized List<String> reclaimable(java.time.Instant cutoff,int limit) throws IOException {
        var protectedSources=new java.util.HashSet<>(visibility().activeSources());
        protectedSources.addAll(writing);
        protectedSources.addAll(readers.keySet());
        var result=new java.util.ArrayList<String>();
        try (var entries=Files.newDirectoryStream(directory,"*.attempt")) {
            for (Path entry:entries) {
                String name=entry.getFileName().toString();
                String source=SOURCE_PREFIX+name.substring(0,name.length()-8);
                if (isVersionSource(source) && !protectedSources.contains(source)
                        && !Files.getLastModifiedTime(entry).toInstant().isAfter(cutoff)) {
                    result.add(source);
                    if (result.size()>=limit) break;
                }
            }
        }
        return result;
    }

    void reclaimed(String source) throws IOException { Files.deleteIfExists(attempt(source)); }

    private void recordAttempt(String source) throws IOException {
        try { Files.createFile(attempt(source)); }
        catch (java.nio.file.FileAlreadyExistsException existing) { }
    }

    public static boolean isVersionSource(String source) {
        if (source==null || !source.startsWith(SOURCE_PREFIX)) return false;
        String id=source.substring(SOURCE_PREFIX.length());
        try { return UUID.fromString(id).toString().equals(id); }
        catch (IllegalArgumentException invalid) { return false; }
    }

    private Path attempt(String source) {
        if (!isVersionSource(source)) throw new IllegalArgumentException("Invalid version source");
        return directory.resolve(source.substring(SOURCE_PREFIX.length())+".attempt");
    }

    private void replace(String name,Entry entry) throws IOException {
        var next=new LinkedHashMap<>(records);
        next.put(name,entry);
        Path temp=Files.createTempFile(directory,".versions-",".tmp");
        try {
            json.writeValue(temp.toFile(),next);
            try (var channel=FileChannel.open(temp,WRITE)) { channel.force(true); }
            Files.move(temp,directory.resolve("versions.json"),ATOMIC_MOVE,REPLACE_EXISTING);
            records=next;
        } finally { try { Files.deleteIfExists(temp); } catch (IOException ignored) { } }
    }
}
