package org.example.agent.tool;

import java.time.Instant;
import java.util.List;

public interface LogQueryProvider {
    default Result assetErrors(String environment, String job, String instance, String serviceName,
                               Instant start, Instant end) {
        return new Result("UNSUPPORTED",instance,start,end,List.of());
    }
    record Entry(Instant time, String message) {}
    record Result(String status, String instance, Instant start, Instant end, List<Entry> entries, boolean truncated, int pages) {
        public Result(String status, String instance, Instant start, Instant end, List<Entry> entries) {
            this(status, instance, start, end, entries, false, 1);
        }
    }
    default Result window(String instance, Instant start, Instant end) {
        var r = fetch(instance,start,end,false,50);
        return new Result(r.status(),instance,start,end,r.entries(),r.entries().size()==50,1);
    }
    default Result fetchTrace(String instance, Instant start, Instant end, String businessTraceId, boolean errorsOnly, int limit) {
        return new Result("UNSUPPORTED", instance, start, end, List.of());
    }
    Result fetch(String instance, Instant start, Instant end, boolean errorsOnly, int limit);
}
