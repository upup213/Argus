> 来源：Redis 官方文档（英文）
> 原文路径：operate/oss_and_stack/stack-with-enterprise/enterprise-capabilities.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

This article describes compatibility between Redis Software features and Redis Open Source features. Version numbers indicate the minimum module version required for feature support.

## Supported Redis Open Source features

The following table shows which Redis Open Source features are supported by Redis Software and Redis Cloud.

| Feature | RedisSoftware | RedisCloud |
|:-------|:-------------------------|:-----------------------|
| [Redis Search](/content/operate/oss_and_stack/stack-with-enterprise/search/_index.md) | &#x2705; Supported | &#x2705; Supported |
| [JSON](/content/operate/oss_and_stack/stack-with-enterprise/json/_index.md)   | &#x2705; Supported | &#x2705; Supported |
| [Time series](/content/operate/oss_and_stack/stack-with-enterprise/timeseries/_index.md) | &#x2705; Supported | &#x2705; Supported |
| [Probabilistic](/content/operate/oss_and_stack/stack-with-enterprise/bloom/_index.md) | &#x2705; Supported | &#x2705; Supported |
| [Gears](/content/operate/oss_and_stack/stack-with-enterprise/deprecated-features/gears-v1/_index.md) | &#x2705; Supported | &#x274c; Not supported |
| [Triggers and functions](/content/operate/oss_and_stack/stack-with-enterprise/deprecated-features/triggers-and-functions/_index.md) | &#x26A0;&#xFE0F; Deprecated | &#x26A0;&#xFE0F; Deprecated |
| [Graph](/content/operate/oss_and_stack/stack-with-enterprise/deprecated-features/graph/_index.md) | &#x26A0;&#xFE0F; Deprecated | &#x26A0;&#xFE0F; Deprecated |

## Feature compatibility

The following tables show Redis Software feature support for each Redis Open Source feature.

Version numbers indicate when the feature was first supported.  If you're using an earlier version than what's shown in the table, the feature is not supported.

For details about individual features, see the corresponding documentation.

| Feature name/capability   | [Redis Search](/content/operate/oss_and_stack/stack-with-enterprise/search/_index.md) | [JSON](/content/operate/oss_and_stack/stack-with-enterprise/json/_index.md)    |
|---------------------------|:--------------:|:------------:|
| Active-Active (CRDB)[^5]  | Yes (v2.0)     | Yes (v2.2)   |
| Backup/Restore            | Yes (v1.4)     | Yes (v1.0)   |
| Clustering                | Yes (v1.6)[^3] | Yes (v1.0)   |
| Custom hashing policy     | Yes (v2.0)     | Yes (v1.0)   |
| Eviction expiration       | Yes (v2.0)     | Yes (v1.0)   |
| Failover/migration        | Yes (v1.4)     | Yes (v1.0)   |
| Internode encryption      | Yes (v2.0.11)  | Yes (v1.0.8) |
| Module data types         | Yes            | Yes          |
| Persistence (AOF)         | Yes (v1.4)     | Yes (v1.0)   |
| Persistence (snapshot)    | Yes (v1.6)     | Yes (v1.0)   |
| Auto Tiering [^4]         | Yes (v2.0)     | Yes (v1.0)   |
| Redis Flex                | No             | Yes (v8.0)   |
| Replica Of                | Yes (v1.6)[^2] | Yes (v1.0)   |
| Reshard/rebalance         | Yes (v2.0)     | Yes (v1.0)   |

| Feature name/capability | [Time series](/content/operate/oss_and_stack/stack-with-enterprise/timeseries/_index.md) | [Probabilistic](/content/operate/oss_and_stack/stack-with-enterprise/bloom/_index.md) | [Gears](/content/operate/oss_and_stack/stack-with-enterprise/deprecated-features/gears-v1/_index.md) |
|--------------------------|:--------------:|:------------:|:----------:|
| Active-Active (CRDB)[^5] | No             | No           | Yes (v1.0) |
| Backup/Restore           | Yes (v1.2)     | Yes (v2.0)   | Yes (v1.0) |
| Clustering               | Yes (v1.2)     | Yes (v2.0)   | Yes (v1.0) |
| Custom hashing policy    | Yes (v1.2)     | Yes (v2.0)   | Yes (v1.0) |
| Eviction expiration      | Yes (v1.2)     | Yes (v2.0)   | Yes (v1.0) |
| Failover/migration       | Yes (v1.2)     | Yes (v2.0)   | Yes (v1.0) |
| Internode encryption     | Yes (v1.4.9)   | Yes (v2.2.6) | Yes (v1.2) |
| Module data types        | Yes            | Yes          | Yes        |
| Persistence (AOF)        | Yes (v1.2)     | Yes (v2.0)   | Yes (v1.0) |
| Persistence (snapshot)   | Yes (v1.2)     | Yes (v2.0)   | Yes (v1.0) |
| Auto Tiering [^4]        | Yes (v1.6)[^6] | Yes (vTBD)   | Yes (vTBD) |
| Redis Flex               | No               | Yes (v8.0)   | No |
| Replica Of               | Yes (v1.2)     | Yes (v2.0)   | No         |
| Reshard/rebalance        | Yes (v1.2)     | Yes (v2.0)   | Yes (v1.0) |

## Feature descriptions

The following table briefly describes each feature shown in the earlier tables.

| Feature name/capability | Description |
|-------------------------|-------------|
| Active-Active (CRDB)    | Compatible with Active-Active (CRDB) databases  |
| Backup/Restore          | Supports import and export features |
| Clustering              | Compatible with sharded databases and shard migration |
| Custom hashing policy   | Compatible with databases using custom hashing policies |
| Eviction expiration     | Allows data to be evicted when the database reaches memory limits |
| Failover/migration      | Compatible with primary/replica failover and the migration of shards between nodes within the cluster |
| Internode encryption    | Compatible with encryption on the data plane |
| Persistence (AOF)       | Compatible with databases using AoF persistence |
| Persistence (snapshot)  | Compatible with databases using snapshot persistence |
| Auto Tiering    | Compatible with Auto Tiering |
| Redis Flex      | Compatible with Redis Flex |
| Replica Of              | Compatible with Active-Passive replication |
| Reshard/rebalance       | Compatible with database scaling for clustered databases, which redistributes data between the new shards. |

## Footnotes
