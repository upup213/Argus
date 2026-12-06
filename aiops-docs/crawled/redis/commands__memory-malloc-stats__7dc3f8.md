> 来源：Redis 官方文档（英文）
> 原文路径：commands/memory-malloc-stats.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

The `MEMORY MALLOC-STATS` command provides an internal statistics report from
the memory allocator.

This command is currently implemented only when using **jemalloc** as an
allocator, and evaluates to a benign NOOP for all others.

## Redis Software and Redis Cloud compatibility

## Return information

[Bulk string reply](../../develop/reference/protocol-spec#bulk-strings): a long string of statistics.

-tab-sep-

[Verbatim string reply](../../develop/reference/protocol-spec#verbatim-strings): a long string of statistics.
