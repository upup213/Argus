> 来源：Redis 官方文档（英文）
> 原文路径：integrate/write-behind/reference/data-transformation-block-types/cassandra_write.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Write into a Cassandra data store

**Properties**

| Name                                                   | Type     | Description                                                                                                                   | Required |
| ------------------------------------------------------ | -------- | ----------------------------------------------------------------------------------------------------------------------------- | -------- |
| **connection**(The connection to use for loading) | `string` | Logical connection name as defined in the connections.yaml                                                               | yes      |
| **keyspace**                                           | `string` | Keyspace                                                                                                                 | yes      |
| **table**(The target table name)                  | `string` | Target table name                                                                                                        | yes      |
| [**keys**](#keys)(Business keys)                  | `array`  |                                                                                                                               | yes      |
| [**mapping**](#mapping)(Fields to write)          | `array`  |                                                                                                                               | yes      |
| **opcode_field**                                       | `string` | Name of the field in the payload that holds the operation (c - create, d - delete, u - update) for this record in the DB | yes      |

**Additional Properties:** not allowed

**Example**

```yaml
id: load_snowflake
type: relational.write
properties:
  connection: eu_datalake
  table: employees
  schema: dbo
  load_strategy: APPEND
```

## keys\[\]: Business keys

**Items: name of column**

**No properties.**

**Example**

```yaml
- fname
- lname: last_name
```

## mapping\[\]: Fields to write

**Items: name of column**

**No properties.**

**Example**

```yaml
- fname
- lname: last_name
- address
- gender
```
