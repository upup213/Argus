> 来源：Redis 官方文档（英文）
> 原文路径：commands/arring.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Inserts values into a ring buffer of specified size, wrapping and truncating as needed.

## Required arguments

key

The name of the key that holds the array.

size

The size of the ring buffer window. Each value is inserted at `insert_idx % size`, wrapping back to index `0` when the end of the window is reached. When the buffer is full, newer values overwrite older ones. If `size` is smaller than the current window, the array is truncated to fit.

value

One or more string values to insert into the ring buffer. Each value is placed at the next position in the ring and the cursor advances accordingly.

## Examples

redis> ARRING readings 3 "v0"
(integer) 0
redis> ARRING readings 3 "v1"
(integer) 1
redis> ARRING readings 3 "v2"
(integer) 2
redis> ARRING readings 3 "v3"
(integer) 0
redis> ARGET readings 0
"v3"
redis> ARCOUNT readings
(integer) 3
redis> ARLASTITEMS readings 3
1) "v1"
2) "v2"
3) "v3"

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](../../develop/reference/protocol-spec#integers): The last index where a value was inserted.

-tab-sep-

[Integer reply](../../develop/reference/protocol-spec#integers): The last index where a value was inserted.
