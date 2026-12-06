> 来源：Redis 官方文档（英文）
> 原文路径：integrate/redis-data-integration/1.19.1/reference/data-transformation/add_field.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Add fields to a record

**Option 1 (alternative):**
Add multiple fields

**Properties**

| Name                         | Type       | Description | Required |
| ---------------------------- | ---------- | ----------- | -------- |
| [**fields**](#option1fields) | `object[]` | Fields | yes      |

**Additional Properties:** not allowed

**Example**

```yaml
source:
  schema: dbo
  table: emp
transform:
  - uses: add_field
    with:
      fields:
        - field: name.full_name
          language: jmespath
          expression: concat([name.fname, ' ', name.lname])
        - field: name.fname_upper
          language: jmespath
          expression: upper(name.fname)
```

**Option 2 (alternative):**
Add one field

**Properties**

| Name           | Type     | Description                                                                                                                                                                                           | Required |
| -------------- | -------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | -------- |
| **field**      | `string` | Field                                                                                                                                                                                            | yes      |
| **expression** | `string` | Expression                                                                                                                                                                                       | yes      |
| **language**   | `string` | LanguageEnum: `"jmespath"`, `"sql"`                                                                                                                                                         | yes      |
| **cache**      | `object` | Cache the result of the field expression. See [`cache`](/content/integrate/redis-data-integration/1.19.1/reference/data-transformation/cache.md) for the property list. **Flink processor only.** | no       |

**Additional Properties:** not allowed

**Example**

```yaml
source:
  schema: dbo
  table: emp
transform:
  - uses: add_field
    with:
      field: country
      language: sql
      expression: country_code || ' - ' || UPPER(country_name)
```

## Option 1: fields\[\]: array

Fields

**Items**

**Item Properties**

| Name           | Type     | Description                                                                                                                                                                                           | Required |
| -------------- | -------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | -------- |
| **field**      | `string` | Field                                                                                                                                                                                            | yes      |
| **expression** | `string` | Expression                                                                                                                                                                                       | yes      |
| **language**   | `string` | LanguageEnum: `"jmespath"`, `"sql"`                                                                                                                                                         | yes      |
| **cache**      | `object` | Cache the result of the field expression. See [`cache`](/content/integrate/redis-data-integration/1.19.1/reference/data-transformation/cache.md) for the property list. **Flink processor only.** | no       |

**Item Additional Properties:** not allowed

**Example**

```yaml
- {}
```
