> 来源：Redis 官方文档（英文）
> 原文路径：commands/cms.merge.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

> [!NOTE]
> This command's behavior varies in clustered Redis environments. See the [multi-key operations](/content/develop/using-commands/multi-key-operations.md) page for more information.

Merges several sketches into one sketch. All sketches must have identical width, depth, and cell size. Weights can be used to multiply certain sketches. Default weight is 1.

## Required arguments

destination

The name of the destination sketch. Must be initialized.

numKeys

Number of sketches to be merged.

source [source ...]

Names of source sketches to be merged.

## Optional arguments

WEIGHTS weight [weight ...]

Multiple of each sketch. Default is 1.

## Examples

```
redis> CMS.MERGE dest 2 test1 test2 WEIGHTS 1 3
OK
```

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:

* [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings) `OK` if executed correctly.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: non-existent key or destination key is not of the same width and/or depth.

-tab-sep-

One of the following:

* [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings) `OK` if executed correctly.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: non-existent key or destination key is not of the same width and/or depth.
