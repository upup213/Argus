> 来源：Redis 官方文档（英文）
> 原文路径：commands/bitroarop.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

`BITROAROP` is an internal command that preserves native bitmap results during
replication and append-only file (AOF) replay. Applications cannot call it
directly.

## Required arguments

AND | OR | XOR | NOT | DIFF | DIFF1 | ANDOR | ONE

The bitwise operation, with the same meaning as in
[`BITOP`](/content/commands/bitop.md).

destkey

The destination key. The result overwrites its existing value and removes its
expiration.

key [key ...]

The source bitmap keys. Sources can be strings, native bitmaps, or missing keys.
`NOT` requires exactly one source; `DIFF`, `DIFF1`, and `ANDOR` require at least
two. Other operations require at least one source.

## Details

Redis uses this command to replay a native bitmap result independently of the
receiving node's `bitmap-default-roaring` setting. Ordinary clients receive an
unknown-command error and do not see it in `COMMAND INFO` or `COMMAND DOCS`.

The operation follows `BITOP` semantics, including zero-padding shorter inputs.
A result with a nonzero logical byte length is stored as a native bitmap, even
when all its bits are zero. If all inputs are missing or have zero logical
length, Redis deletes the destination key.

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](../../develop/reference/protocol-spec#integers): the logical size
in bytes of the result, equal to the longest input. This is not the number of
set bits or the compressed memory usage.

-tab-sep-

[Integer reply](../../develop/reference/protocol-spec#integers): the logical size
in bytes of the result, equal to the longest input. This is not the number of
set bits or the compressed memory usage.

## See also

[`BITOP`](/content/commands/bitop.md) | [`BITCONVERT`](/content/commands/bitconvert.md)

## Related topics

- [Roaring-compressed bitmaps](/content/develop/data-types/strings/bitmaps.md#roaring-compressed-bitmaps)
