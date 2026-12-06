> 来源：Redis 官方文档（英文）
> 原文路径：operate/oss_and_stack/stack-with-enterprise/release-notes/redisearch/redisearch-1.1-release-notes.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

## Requirements

RediSearch v1.1.0 requires:

- Minimum Redis compatibility version (database): 4.0.0
- Minimum Redis Enterprise Software version (cluster): 5.0.0

## RediSearch 1.1.0 (April 2018)

This is a major version (we almost named it 2.0), which includes months of work, mostly on the brand new aggregations engine.

### Aggregations

Aggregations are a way to process the results of a search query, group, sort and transform them - and extract analytic insights from them. Much like aggregation queries in other databases and search engines, they can be used to create analytics report, or to perform Faceted Search style queries.

#### Example aggregation request

For example, indexing a web-server's logs, we can create report for unique users by hour. Suppose our schema includes the **SORTABLE** fields `timestamp` (Unix-timestamp) and `userId`:

```sh
FT.AGGREGATE idx "*"
   APPLY hour(@timestamp) AS hour
   GROUPBY 1 @hour
      REDUCE COUNT_DISTINCT 1 @userId AS unique_users
   SORTBY 2 @hour ASC
```

See [the full documentation on aggregations for more details](http://redisearch.io/Aggregations/)

### Bug fixes over 1.0.10

- Fixed #[313](https://github.com/RediSearch/RediSearch/issues/313) - removed -mpopcnt compile flag.

- Fixed #[312](https://github.com/RediSearch/RediSearch/issues/312) - crash on highlighting
