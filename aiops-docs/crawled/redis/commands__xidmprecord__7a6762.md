> 来源：Redis 官方文档（英文）
> 原文路径：commands/xidmprecord.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

`XIDMPRECORD` is an internal command. Users should not call it directly.

Redis uses it to set IDMP metadata, which is then replayed during AOF loading.

## Required arguments

key

is the name of a stream key.

pid

is a producer ID.

iid

is an IDMP (idempotency) ID.

stream-id

is the ID of an existing stream message.

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:

- A [simple string reply](/content/develop/reference/protocol-spec.md#simple-strings) - `OK` when the provided pid/iid pair already maps to the same stream ID (that is, the command is idempotent).
- A [simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in one of the following cases:
    - the key does not exist
    - the key does not refer to a stream
    - the stream ID refers to an non-existent or deleted entry
    - pid and/or iid are empty
    - the pid/iid pair already maps to a different stream ID

-tab-sep-

One of the following:

- A [simple string reply](/content/develop/reference/protocol-spec.md#simple-strings) - `OK` when the provided pid/iid pair already maps to the same stream ID (that is, the command is idempotent).
- A [simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in one of the following cases:
    - the key does not exist
    - the key does not refer to a stream
    - the stream ID refers to an non-existent or deleted entry
    - pid and/or iid are empty
    - the pid/iid pair already maps to a different stream ID
