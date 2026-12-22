package org.example.alert;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import java.util.*;

/** Exercise the production queue with a process-local recipient in a disposable database. */
public final class IncidentLoopNoticeProbe {
    public static void main(String[] args) throws Exception {
        var source = new DriverManagerDataSource("jdbc:postgresql://fixture-db:5432/fixture", "fixture",
                System.getenv("ARGUS_FIXTURE_PASSWORD"));
        var db = new JdbcTemplate(source);
        var tx = new DataSourceTransactionManager(source);
        var json = new ObjectMapper().findAndRegisterModules();
        var events = new AlertEventRepository(db, json, tx);
        var queue = new FeishuQueue(db, new IncidentService(db, events, json), events, null, json,
                tx, "oc_loop_isolated", "", "", "");
        if (args[0].equals("register")) { queue.register(); return; }
        var id = UUID.fromString(args[0]);
        var notices = new LinkedHashMap<String,String>();
        for (int i=0; i<4; i++) queue.tick((key,body) -> {
            var kind = db.queryForObject("select kind from feishu_outbox where id=? and event_id=?", String.class, UUID.fromString(key), id);
            if (!body.contains(id.toString()) || !body.contains("loop-01") || notices.put(kind, body) != null)
                throw new AssertionError("notification mismatch");
            return true;
        });
        System.out.println("LOCAL_NOTICES="+json.writeValueAsString(notices));
    }
}
