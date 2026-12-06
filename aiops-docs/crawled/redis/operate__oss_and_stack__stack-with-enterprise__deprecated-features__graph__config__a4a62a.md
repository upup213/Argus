> 来源：Redis 官方文档（英文）
> 原文路径：operate/oss_and_stack/stack-with-enterprise/deprecated-features/graph/config.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

You cannot use `GRAPH.CONFIG SET` to configure RedisGraph in [Redis Software](/content/operate/rs/_index.md) or [Redis Cloud](/content/operate/rc/_index.md). Instead, use one of the following methods.

For Redis Cloud:

- _Flexible or Annual [subscriptions](/content/operate/rc/subscriptions/_index.md)_: contact [support](https://redis.com/company/support/) to request a configuration change.

- _Free or Fixed subscriptions_: you cannot change RedisGraph configuration.

For Redis Software, use either:

- [`rladmin tune db`](/content/operate/rs/references/cli-utilities/rladmin/tune.md#tune-db):

    ```sh
    $ rladmin tune db db: module_name graph \
        module_config_params "setting-name setting-value"
    ```

- [Configure module](/content/operate/rs/references/rest-api/requests/modules/config.md) REST API request:

    ```sh
    POST /v1/modules/config/bdb/
    {
      "modules": [
        {
          "module_name": "graph",
          "module_args": "setting-name setting-value"
        }
      ]
    }
    ```

| Setting | RedisSoftware | RedisCloud | Notes |
|:--------|:----------------------|:-----------------|:------|
| [CACHE_SIZE](https://github.com/RedisGraph/RedisGraph/blob/master/docs/docs/configuration.md#cache_size) | &#x2705; Supported | &#x2705; Flexible & Annual&#x274c; Free & Fixed | Default: 25 |
| [MAX_QUEUED_QUERIES](https://github.com/RedisGraph/RedisGraph/blob/master/docs/docs/configuration.md#max_queued_queries) | &#x2705; Supported | &#x2705; Flexible & Annual&#x274c; Free & Fixed | Default: 25 |
| [NODE_CREATION_BUFFER](https://github.com/RedisGraph/RedisGraph/blob/master/docs/docs/configuration.md#node_creation_buffer) | &#x2705; Supported | &#x2705; Flexible & Annual&#x274c; Free & Fixed | Default: 16384 |
| [OMP_THREAD_COUNT](https://github.com/RedisGraph/RedisGraph/blob/master/docs/docs/configuration.md#omp_thread_count) | &#x2705; Supported | &#x2705; Flexible & Annual\*&#x274c; Free & Fixed | \* Updates automatically when you change your plan.Redis Software default: Set by planRedis Cloud defaults:• Flexible & Annual: Set by plan• Free & Fixed: 1 |
| [QUERY_MEM_CAPACITY](https://github.com/RedisGraph/RedisGraph/blob/master/docs/docs/configuration.md#query_mem_capacity) | &#x2705; Supported | &#x2705; Flexible & Annual&#x274c; Free & Fixed | Default: 100000000 |
| [RESULTSET_SIZE](https://github.com/RedisGraph/RedisGraph/blob/master/docs/docs/configuration.md#resultset_size) | &#x2705; Supported | &#x2705; Flexible & Annual&#x274c; Free & Fixed | Default: 10000 |
| [THREAD_COUNT](https://github.com/RedisGraph/RedisGraph/blob/master/docs/docs/configuration.md#thread_count) | &#x2705; Supported | &#x2705; Flexible & Annual\*&#x274c; Free & Fixed | \* Updates automatically when you change your plan.Redis Software default: Set by planRedis Cloud defaults:• Flexible & Annual: Set by plan• Free & Fixed: 1 |
| [TIMEOUT](https://github.com/RedisGraph/RedisGraph/blob/master/docs/docs/configuration.md#timeout) | &#x2705; Supported | &#x2705; Flexible & Annual&#x274c; Free & Fixed | Default: 100 |
| [VKEY_MAX_ENTITY_COUNT](https://github.com/RedisGraph/RedisGraph/blob/master/docs/docs/configuration.md#vkey_max_entity_count) | &#x2705; Supported | &#x2705; Flexible & Annual&#x274c; Free & Fixed | Default: 100000 |
