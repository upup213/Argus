> 来源：Redis 官方文档（英文）
> 原文路径：commands/bitconvert.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

`BITCONVERT` is an internal command that preserves string-to-native bitmap
conversions during replication and append-only file (AOF) replay. Applications
cannot call it directly.

## Required arguments

key

The key to convert to a native bitmap.

## Details

Redis uses this command to replay a representation change independently of the
receiving node's `bitmap-default-roaring` setting. Ordinary clients receive an
unknown-command error and do not see it in `COMMAND INFO` or `COMMAND DOCS`.

Converting a string preserves its bits, logical byte length, and expiration.
A missing key becomes an empty native bitmap. An existing native bitmap is
unchanged. Other value types return `WRONGTYPE`; strings beyond the supported
native bitmap length return an error.

## Redis Software and Redis Cloud compatibility

## Return information

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK`.

-tab-sep-

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK`.

## See also

[`SETBIT`](/content/commands/setbit.md) | [`BITROAROP`](/content/commands/bitroarop.md)

## Related topics

- [Roaring-compressed bitmaps](/content/develop/data-types/strings/bitmaps.md#roaring-compressed-bitmaps)
