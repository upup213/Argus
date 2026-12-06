> 来源：Redis 官方文档（英文）
> 原文路径：commands/pfmerge.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

> [!NOTE]
> This command's behavior varies in clustered Redis environments. See the [multi-key operations](/content/develop/using-commands/multi-key-operations.md) page for more information.

Merge multiple HyperLogLog values into a unique value that will approximate
the cardinality of the union of the observed sets of the source HyperLogLog
structures.

The computed merged HyperLogLog is set to the destination variable, which is
created if it does not exist (defaulting to an empty HyperLogLog).

If the destination variable exists, it is treated as one of the source sets
and its cardinality will be included in the cardinality of the computed
HyperLogLog.

## Required arguments

destkey

The destination HyperLogLog key in which to store the merged result.

## Optional arguments

sourcekey [sourcekey ...]

One or more source HyperLogLog keys to merge into `destkey`. `destkey` itself is also included in the merge.

## Examples

redis> PFADD hll1 foo bar zap a
(integer) 1
redis> PFADD hll2 a b c foo
(integer) 1
redis> PFMERGE hll3 hll1 hll2
OK
redis> PFCOUNT hll3
(integer) 6

## Redis Software and Redis Cloud compatibility

## Return information

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK`.

-tab-sep-

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK`.
