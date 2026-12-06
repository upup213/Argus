> 来源：Redis 官方文档（英文）
> 原文路径：operate/oss_and_stack/stack-with-enterprise/search/search-active-active.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Starting with RediSearch 2.x, supported in Redis Software (RS) 6.0 and later, you can [enable Redis Search](/content/operate/rs/installing-upgrading/modules/add-module-to-database.md) for [Active-Active databases](/content/operate/rs/databases/active-active/_index.md) at the time of creation.

You can run search operations on any instance of an Active-Active database.

## How it works

1. Create an Active-Active database with RediSearch 2.x enabled. Active-Active databases created with or upgraded to Redis version 8 or later automatically enable Redis Search.
1. [Create the index](/content/commands/ft.create.md) on each instance of the database.
1. If you are using [synonyms](/content/develop/ai/search-and-query/advanced-concepts/synonyms.md), you need to add them to each replica.
1. The index is maintained by each instance outside of the database keyspace, so only updates to the hashes in the databases are synchronized.

## Command compatibility

Active-Active databases do not support the following Redis Search commands:

- [`FT.SUGADD`](/content/commands/ft.sugadd.md)
- [`FT.SUGGET`](/content/commands/ft.sugget.md)
- [`FT.SUGDEL`](/content/commands/ft.sugdel.md)
- [`FT.SUGLEN`](/content/commands/ft.suglen.md)

## Example

Here's an example to help visualize Active-Active Redis Search:

| Time  | Description | CRDB Instance1 | Redis Search Instance 1 | CRDB Instance 2 | Redis Search Instance 2 |
| :---: | :--- | :--- | :--- | :--- | :--- |
|  t0 | Create the index on each instance |  | FT.CREATE idx .... |  | FT.CREATE idx .... |
|  t1 | Add doc1 as a hash on instance 1; Redis Search indexes doc1 on instance 1 | HSET doc1 field1 "a" | (Index doc1 field1 "a") |  |  |
|  t2 | Add doc2 as a hash on instance 2; Redis Search indexes doc2 on instance 2 |  |  | HSET doc1 field2 "b" | (Index doc1 field2 "b") |
|  t3 | Searching for "a" in each instance only finds the result in instance 1 |  | FT.Search idx "a"1) 12) doc1 |  | FT.Search idx "a"1) 0 |
|  t4 | Active-Active synchronization | - Sync - |  | - Sync - |  |
|  t5 | Both hashes are found in each instance | HGETALL doc11) "field2"2) "b"3) "field1"4) "a" |  | HGETALL doc11) "field2"2) "b"3) "field1"4) "a" |  |
|  t6 | Searching for "a" in each instance finds both documents |  | FT.Search idx "a"1) 12) doc1 |  | FT.Search idx "a"1) 12) doc1 |

The practical result is that you have a geo-distributed database with a high level of consistency that can also run search operations on any instance.
