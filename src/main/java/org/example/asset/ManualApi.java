package org.example.asset;

import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/manuals")
@ConditionalOnProperty(name="alerting.enabled", havingValue="true")
public class ManualApi {
    private final ManualCatalog manuals;
    private final AssetApi access;
    public ManualApi(ManualCatalog manuals, AssetApi access) { this.manuals=manuals; this.access=access; }

    public ManualSearchTool searchTool() {
        var grant = access.authorize(null,false);
        return new ManualSearchTool(manuals,grant.environments(),grant.actor());
    }

    @GetMapping
    public List<ManualCatalog.State> list(@RequestParam String env) {
        access.authorize(env,true);
        return manuals.list(env);
    }
    @GetMapping("/search")
    public List<ManualCatalog.Hit> search(@RequestParam String env,@RequestParam String query,
                                          @RequestParam(defaultValue="5") int limit,
                                          @RequestParam(defaultValue="bm25") String mode) {
        access.authorize(env,false);
        return manuals.searchRanked(env,query,limit,mode);
    }
    @PostMapping("/{id}/versions")
    public long draft(@RequestParam String env,@PathVariable String id,@RequestBody ManualCatalog.Draft body) {
        return manuals.draft(env,id,access.authorize(env,true).actor(),body);
    }
    @GetMapping("/{id}/versions")
    public List<ManualCatalog.Revision> history(@RequestParam String env,@PathVariable String id,
            @RequestParam(defaultValue="9223372036854775807") long before,
            @RequestParam(defaultValue="20") int limit) {
        access.authorize(env,true);
        return manuals.history(env,id,before,limit);
    }
    @GetMapping("/{id}/versions/{version}")
    public ManualCatalog.Version version(@RequestParam String env,@PathVariable String id,@PathVariable long version) {
        access.authorize(env,true);
        return manuals.readVersion(env,id,version);
    }
    @GetMapping("/{id}")
    public ManualCatalog.Version active(@RequestParam String env,@PathVariable String id) {
        access.authorize(env,false);
        return manuals.active(env,id);
    }
    @PutMapping("/{id}/active")
    public ManualCatalog.State publish(@RequestParam String env,@PathVariable String id,
                                       @RequestParam long expected,@RequestParam long version) {
        return manuals.setActive(env,id,access.authorize(env,true).actor(),expected,version);
    }
    @DeleteMapping("/{id}/active")
    public ManualCatalog.State withdraw(@RequestParam String env,@PathVariable String id,@RequestParam long expected) {
        return manuals.setActive(env,id,access.authorize(env,true).actor(),expected,null);
    }
}
