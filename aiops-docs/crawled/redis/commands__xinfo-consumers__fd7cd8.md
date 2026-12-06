> 来源：Redis 官方文档（英文）
> 原文路径：commands/xinfo-consumers.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

This command returns the list of consumers that belong to the `groupname` consumer group of the stream stored at `key`.

The following information is provided for each consumer in the group:

* **name**: the consumer's name
* **pending**: the number of entries in the PEL: pending messages for the consumer, which are messages that were delivered but are yet to be acknowledged
* **idle**: the number of milliseconds that have passed since the consumer's last attempted interaction (Examples: [`XREADGROUP`](/content/commands/xreadgroup.md), [`XCLAIM`](/content/commands/xclaim.md), [`XAUTOCLAIM`](/content/commands/xautoclaim.md))
* **inactive**: the number of milliseconds that have passed since the consumer's last successful interaction (Examples: [`XREADGROUP`](/content/commands/xreadgroup.md) that actually read some entries into the PEL, [`XCLAIM`](/content/commands/xclaim.md)/[`XAUTOCLAIM`](/content/commands/xautoclaim.md) that actually claimed some entries)

Note that before Redis 7.2.0, **idle** used to denote the time passed since last successful interaction.
In 7.2.0, **inactive** was added and **idle** was changed to denote the time passed since last attempted interaction.

## Required arguments

key

The stream key.

group

The consumer group name.

## Examples

```
> XINFO CONSUMERS mystream mygroup
1) 1) name
   2) "Alice"
   3) pending
   4) (integer) 1
   5) idle
   6) (integer) 9104628
   7) inactive
   8) (integer) 18104698
2) 1) name
   2) "Bob"
   3) pending
   4) (integer) 1
   5) idle
   6) (integer) 83841983
   7) inactive
   8) (integer) 993841998
```

## Redis Software and Redis Cloud compatibility

## Return information

[Array reply](../../develop/reference/protocol-spec#arrays): a list of consumers and their attributes.

-tab-sep-

[Array reply](../../develop/reference/protocol-spec#arrays): a list of consumers and their attributes.
