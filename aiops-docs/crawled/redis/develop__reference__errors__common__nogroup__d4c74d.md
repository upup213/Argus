> 来源：Redis 官方文档（英文）
> 原文路径：develop/reference/errors/common/nogroup.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Redis returns this error when a stream command uses a consumer group that doesn't exist. The message names both the stream key and the group, because either one can be missing. Commands such as [`XREADGROUP`](/content/commands/xreadgroup.md), [`XPENDING`](/content/commands/xpending.md), [`XCLAIM`](/content/commands/xclaim.md), and [`XGROUP CREATECONSUMER`](/content/commands/xgroup-createconsumer.md) can return it.

```
NOGROUP No such key 'mystream' or consumer group 'mygroup' in XREADGROUP with GROUP option
```

## In client libraries

## Example

```
> XREADGROUP GROUP mygroup consumer1 STREAMS mystream >
(error) NOGROUP No such key 'mystream' or consumer group 'mygroup' in XREADGROUP with GROUP option
```

## How to fix it

- **The group hasn't been created.** Create it with [`XGROUP CREATE`](/content/commands/xgroup-create.md) before any consumer reads from it. Add `MKSTREAM` to create the stream as well, if it doesn't exist yet:

    ```
    > XGROUP CREATE mystream mygroup $ MKSTREAM
    OK
    ```

    Without `MKSTREAM`, you can't create a group for a stream that doesn't exist:

    ```
    ERR The XGROUP subcommand requires the key to exist. Note that for CREATE you may want to use the MKSTREAM option to create an empty stream automatically.
    ```

- **The stream was deleted.** A consumer group is part of its stream. So when the stream key is deleted, or expires, its groups are deleted too. Create the group again.
- **The key or group name is different.** Names are case-sensitive. To list a stream's groups, run [`XINFO GROUPS`](/content/commands/xinfo-groups.md).

If several consumers create the group when they start, see [`BUSYGROUP`](/content/develop/reference/errors/common/busygroup.md). For more about consumer groups, see [Consumer groups](/content/develop/data-types/streams/_index.md#consumer-groups).
