package org.example.alert;

import org.example.common.ApiResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/incidents")
@ConditionalOnProperty(prefix="alerting", name="enabled", havingValue="true")
public class IncidentController {
    private final IncidentService incidents;

    public IncidentController(IncidentService incidents) { this.incidents=incidents; }

    @GetMapping("/{id}")
    public Object detail(@PathVariable UUID id) {
        return ApiResponse.success(incidents.detail(id));
    }

    @PostMapping("/{id}/changes")
    public Object change(@PathVariable UUID id, @RequestBody IncidentService.Change request) {
        if (!Set.of("MERGE","SPLIT").contains(Objects.toString(request.action(),"")))
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT,
                    "Submit knowledge changes through /api/workspace/proposals");
        return ApiResponse.success(Map.of("version",incidents.change(id,request)));
    }

    @GetMapping("/{id}/memory")
    public Object memory(@PathVariable UUID id, @RequestParam(defaultValue="") String errorCode) {
        return ApiResponse.success(incidents.recall(id,errorCode.isBlank()?Set.of():Set.of(errorCode)));
    }

    @ExceptionHandler(NoSuchElementException.class)
    ResponseEntity<?> missing() { return ResponseEntity.notFound().build(); }

    @ExceptionHandler({IllegalArgumentException.class,org.springframework.http.converter.HttpMessageNotReadableException.class})
    ResponseEntity<?> invalid() { return ResponseEntity.badRequest().body(ApiResponse.error(400,"复盘字段无效或不完整")); }

    @ExceptionHandler(IllegalStateException.class)
    ResponseEntity<?> conflict() {
        return ResponseEntity.status(409).body(ApiResponse.error(409,"请检查版本、事件归属、环境、演练标签和复盘状态"));
    }
}
