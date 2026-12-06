> 来源：Redis 官方文档（英文）
> 原文路径：integrate/write-behind/reference/data-transformation-block-types/filter.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Filter records

**Properties**

| Name           | Type     | Description                                   | Required |
| -------------- | -------- | --------------------------------------------- | -------- |
| **expression** | `string` | Expression                               | yes      |
| **language**   | `string` | LanguageEnum: `"jmespath"`, `"sql"` | yes      |

**Additional Properties:** not allowed

**Example**

```yaml
source:
  server_name: redislabs
  schema: dbo
  table: emp
transform:
  - uses: filter
    with:
      language: sql
      expression: age>20
```
