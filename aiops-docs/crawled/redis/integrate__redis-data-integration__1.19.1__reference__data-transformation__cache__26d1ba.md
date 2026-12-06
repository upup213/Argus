> 来源：Redis 官方文档（英文）
> 原文路径：integrate/redis-data-integration/1.19.1/reference/data-transformation/cache.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Cache the result of an expression or lookup. Caching avoids re-evaluating
the expression or re-querying Redis when the same input field values
appear repeatedly. Cache keys are derived from the values of the input
fields referenced by the expression, not from the full record.

The `cache:` block can be added to the following transformations and
output expressions:

- The expression in [`add_field`](/content/integrate/redis-data-integration/1.19.1/reference/data-transformation/add_field.md) (single-field and per-item form).
- The expression in [`filter`](/content/integrate/redis-data-integration/1.19.1/reference/data-transformation/filter.md).
- The expression in [`map`](/content/integrate/redis-data-integration/1.19.1/reference/data-transformation/map.md).
- The argument expressions in [`redis.lookup`](/content/integrate/redis-data-integration/1.19.1/reference/data-transformation/lookup.md). The same block accepts a `lookup_cache:` variant that caches the lookup result returned by Redis.
- The dynamic `key` and `expire` expressions of the `redis.write` output.

**Flink processor only.** The classic processor silently ignores `cache:` blocks.

**Properties**

| Name            | Type      | Description                                                    | Required | Default |
| --------------- | --------- | -------------------------------------------------------------- | -------- | ------- |
| **enabled**     | `boolean` | Set to `true` to enable caching.                               | no       | `false` |
| **max_size**    | `integer` | Maximum number of entries kept in the cache. Must be positive. | no       | `1000`  |
| **ttl_seconds** | `integer` | Time-to-live for each entry, in seconds. Must be positive.     | no       | `60`    |

**Additional Properties:** not allowed

**Example**

```yaml
source:
  schema: dbo
  table: customer
transform:
  - uses: add_field
    with:
      field: country
      language: sql
      expression: country_code || ' - ' || UPPER(country_name)
      cache:
        enabled: true
        max_size: 500
        ttl_seconds: 300
```

See
[Caching expression results](/content/integrate/redis-data-integration/1.19.1/data-pipelines/transform-examples/caching-expression-results.md)
for additional examples.
