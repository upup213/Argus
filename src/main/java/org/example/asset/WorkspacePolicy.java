package org.example.asset;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@Service
@ConditionalOnProperty(name="alerting.enabled",havingValue="true")
public class WorkspacePolicy {
    public record Rights(Set<String> environments, boolean writer, boolean investigate, boolean enabled) {}
    public record Revision<T>(long revision, T value) {}
    private final JdbcTemplate db;
    private final ObjectMapper json;
    public WorkspacePolicy(JdbcTemplate db,ObjectMapper json) {this.db=db;this.json=json;}

    public <T> Revision<T> current(String category,String subject,Class<T> type,T fallback) {
        return db.query("""
                select revision,payload::text from workspace_policy where category=? and subject=?
                order by revision desc limit 1
                """,(r,n)->{
                    try {return new Revision<T>(r.getLong(1),json.readValue(r.getString(2),type));}
                    catch (java.io.IOException ex) {throw new IllegalStateException("Invalid policy");}
                },category,subject).stream().findFirst().orElse(new Revision<>(0,fallback));
    }

    public void save(String category,String subject,String actor,long revision,Object value) {
        int changed=db.update("""
                insert into workspace_policy(category,subject,actor,revision,payload)
                select ?,?,?,?::bigint+1,?::jsonb
                where ?=(select coalesce(max(revision),0) from workspace_policy where category=? and subject=?)
                on conflict do nothing
                """,category,subject,actor,revision,json.valueToTree(value).toString(),revision,category,subject);
        if(changed!=1) throw new ResponseStatusException(CONFLICT);
    }

    static Rights ceiling(AssetApi.Grant base) {
        return new Rights(base.environments(),base.writer(),base.investigate(),true);
    }

    AssetApi.Grant restrict(String actor,AssetApi.Grant base) {
        var r=current("access",actor,Rights.class,ceiling(base)).value();
        if(!r.enabled())return null;
        var envs=new HashSet<>(base.environments());
        envs.retainAll(r.environments());
        return new AssetApi.Grant(base.token(),Set.copyOf(envs),r.writer()&&base.writer(),r.investigate()&&base.investigate());
    }
}
