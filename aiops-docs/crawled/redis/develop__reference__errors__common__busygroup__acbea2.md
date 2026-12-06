> 来源：Redis 官方文档（英文）
> 原文路径：develop/reference/errors/common/busygroup.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Redis returns this error from [`XGROUP CREATE`](/content/commands/xgroup-create.md) when the stream already has a consumer group with that name.

```
BUSYGROUP Consumer Group name already exists
```

## In client libraries

## Example

```
> XGROUP CREATE mystream mygroup $ MKSTREAM
OK
> XGROUP CREATE mystream mygroup $ MKSTREAM
(error) BUSYGROUP Consumer Group name already exists
```

## How to fix it

This error is often harmless. Many apps create their consumer group each time they start, so after the first start, the group already exists. In that case, catch this error in your code and carry on.

- **To change where the group starts reading,** use [`XGROUP SETID`](/content/commands/xgroup-setid.md) instead of creating the group again.
- **To start over,** delete the group with [`XGROUP DESTROY`](/content/commands/xgroup-destroy.md), and then create it again. Deleting a group also deletes its list of pending messages, which are messages that consumers have read but not yet acknowledged.
