> 来源：Redis 官方文档（英文）
> 原文路径：commands/memory-stats.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

The `MEMORY STATS` command returns an [Array reply](/content/develop/reference/protocol-spec.md#arrays) about the memory usage of the
server.

The information about memory usage is provided as metrics and their respective
values. The following metrics are reported:

*   `peak.allocated`: Peak memory consumed by Redis in bytes (see [`INFO`](/content/commands/info.md)'s
     `used_memory_peak`)
*   `total.allocated`: Total number of bytes allocated by Redis using its
     allocator (see [`INFO`](/content/commands/info.md)'s `used_memory`)
*   `startup.allocated`: Initial amount of memory consumed by Redis at startup
     in bytes (see [`INFO`](/content/commands/info.md)'s `used_memory_startup`)
*   `replication.backlog`: Size in bytes of the replication backlog (see
     [`INFO`](/content/commands/info.md)'s `repl_backlog_active`)
*   `clients.slaves`: The total size in bytes of all replicas overheads (output
     and query buffers, connection contexts)
*   `clients.normal`: The total size in bytes of all clients overheads (output
     and query buffers, connection contexts)
*   `cluster.links`: Memory usage by cluster links (Added in Redis 7.0, see [`INFO`](/content/commands/info.md)'s `mem_cluster_links`).
*   `aof.buffer`: The summed size in bytes of AOF related buffers.
*   `lua.caches`: the summed size in bytes of the overheads of the Lua scripts'
     caches
*   `functions.caches`: the summed size in bytes of the overheads of the Function scripts'
     caches
*   `hash.templates`: Total memory in bytes used by all compact hash templates (see [`INFO`](/content/commands/info.md)'s `used_memory_hash_templates`). Added in Redis 8.10.
*   `dbXXX`: For each of the server's databases, the overheads of the main,
     expiry, and [blessed-key](/content/commands/bless) dictionaries
     (`overhead.hashtable.main`, `overhead.hashtable.expires`, and
    `overhead.hashtable.blessed`, respectively) are reported in bytes.
    `overhead.hashtable.blessed` was added in Redis 8.12.
*   `overhead.db.hashtable.lut`: Total overhead of dictionary buckets in databases (Added in Redis 7.4)
*   `overhead.db.hashtable.rehashing`: Temporary memory overhead of database dictionaries currently being rehashed (Added in Redis 7.4)
*   `overhead.total`: The sum of all overheads, i.e. `startup.allocated`,
     `replication.backlog`, `clients.slaves`, `clients.normal`, `aof.buffer` and
     those of the internal data structures that are used in managing the
     Redis keyspace (see [`INFO`](/content/commands/info.md)'s `used_memory_overhead`)
*   `db.dict.rehashing.count`: Number of DB dictionaries currently being rehashed (Added in Redis 7.4)
*   `keys.count`: The total number of keys stored across all databases in the
     server
*   `keys.bytes-per-key`: The ratio between `dataset.bytes` and `keys.count`
*   `dataset.bytes`: The size in bytes of the dataset, i.e. `overhead.total`
     subtracted from `total.allocated` (see [`INFO`](/content/commands/info.md)'s `used_memory_dataset`)
*   `dataset.percentage`: The percentage of `dataset.bytes` out of the total
     memory usage
*   `peak.percentage`: The percentage of `total.allocated` out of
     `peak.allocated`
*   `allocator.allocated`: See [`INFO`](/content/commands/info.md)'s `allocator_allocated`
*   `allocator.active`: See [`INFO`](/content/commands/info.md)'s `allocator_active`
*   `allocator.resident`: See [`INFO`](/content/commands/info.md)'s `allocator_resident`
*   `allocator.muzzy`: See [`INFO`](/content/commands/info.md)'s `allocator_muzzy`
*   `allocator-fragmentation.ratio`: See [`INFO`](/content/commands/info.md)'s `allocator_frag_ratio`
*   `allocator-fragmentation.bytes`: See [`INFO`](/content/commands/info.md)'s `allocator_frag_bytes`
*   `allocator-rss.ratio`: See [`INFO`](/content/commands/info.md)'s `allocator_rss_ratio`
*   `allocator-rss.bytes`: See [`INFO`](/content/commands/info.md)'s `allocator_rss_bytes`
*   `rss-overhead.ratio`: See [`INFO`](/content/commands/info.md)'s `rss_overhead_ratio`
*   `rss-overhead.bytes`: See [`INFO`](/content/commands/info.md)'s `rss_overhead_bytes`
*   `fragmentation`: See [`INFO`](/content/commands/info.md)'s `mem_fragmentation_ratio`
*   `fragmentation.bytes`: See [`INFO`](/content/commands/info.md)'s `mem_fragmentation_bytes`

**A note about the word slave used in this man page**: Starting with Redis 5, if not for backward compatibility, the Redis project no longer uses the word slave. Unfortunately in this command the word slave is part of the protocol, so we'll be able to remove such occurrences only when this API will be naturally deprecated.

## Redis Software and Redis Cloud compatibility

## Return information

[Array reply](../../develop/reference/protocol-spec#arrays): a nested list of memory usage metrics and their values.

-tab-sep-

[Map reply](../../develop/reference/protocol-spec#maps): memory usage metrics and their values.
