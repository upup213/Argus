package org.example.agent.tool;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import static java.nio.file.StandardCopyOption.ATOMIC_MOVE;
import static java.nio.file.StandardCopyOption.REPLACE_EXISTING;

/** Stores one observation per approved component, version and canonical topic. */
final class OfficialDocsSnapshots {
    enum Status { FIRST_SEEN, UNCHANGED, BODY_CHANGED, SOURCE_CHANGED, OUT_OF_ORDER, UNAVAILABLE }
    record Comparison(Status status, Instant previousAt) {}
    private final Path directory;

    OfficialDocsSnapshots(Path directory) { this.directory=directory; }

    synchronized Comparison observe(DashScopeDocs.Query query, OfficialDocsSearchTool.Result result) {
        Path temp=null;
        try {
            Files.createDirectories(directory);
            String name=(query.component()+"-"+query.version()+"-"+query.term()).replace(' ','_');
            Path target=directory.resolve(name+".txt");
            Status status=Status.FIRST_SEEN;
            Instant previous=null;
            if (Files.exists(target)) {
                if (Files.size(target)>4096) return new Comparison(Status.UNAVAILABLE,null);
                List<String> lines=Files.readAllLines(target);
                if (lines.size()!=3 || !lines.get(1).matches("[a-f0-9]{64}"))
                    return new Comparison(Status.UNAVAILABLE,null);
                URI previousUrl=URI.create(lines.get(0));
                previous=Instant.parse(lines.get(2));
                if (result.accessedAt().isBefore(previous)) return new Comparison(Status.OUT_OF_ORDER,previous);
                status=!result.url().equals(previousUrl) ? Status.SOURCE_CHANGED
                        : result.bodySha256().equals(lines.get(1)) ? Status.UNCHANGED : Status.BODY_CHANGED;
            }
            temp=Files.createTempFile(directory,".snapshot-",".tmp");
            Files.write(temp,List.of(result.url().toString(),result.bodySha256(),result.accessedAt().toString()));
            Files.move(temp,target,ATOMIC_MOVE,REPLACE_EXISTING);
            return new Comparison(status,previous);
        } catch (IOException | IllegalArgumentException | java.time.DateTimeException | SecurityException failure) {
            return new Comparison(Status.UNAVAILABLE,null);
        } finally {
            if (temp!=null) try { Files.deleteIfExists(temp); } catch (IOException | SecurityException ignored) { }
        }
    }
}
