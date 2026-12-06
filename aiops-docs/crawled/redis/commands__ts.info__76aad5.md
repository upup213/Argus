> 来源：Redis 官方文档（英文）
> 原文路径：commands/ts.info.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Return information and statistics for a time series.

[Examples](#examples)

## Required arguments

key
is key name of the time series.

## Optional arguments

[DEBUG]

is an optional flag to get a more detailed information about the chunks.

## Examples

Find information about a temperature/humidity time series by location and sensor type

Create a set of sensors to measure temperature and humidity in your study and kitchen.

127.0.0.1:6379> TS.CREATE telemetry:study:temperature LABELS room study type temperature
OK
127.0.0.1:6379> TS.CREATE telemetry:study:humidity LABELS room study type humidity
OK
127.0.0.1:6379> TS.CREATE telemetry:kitchen:temperature LABELS room kitchen type temperature
OK
127.0.0.1:6379> TS.CREATE telemetry:kitchen:humidity LABELS room kitchen type humidity
OK

Find information about the time series for temperature in the kitchen.

127.0.0.1:6379> TS.INFO telemetry:kitchen:temperature
 1) totalSamples
 2) (integer) 0
 3) memoryUsage
 4) (integer) 4246
 5) firstTimestamp
 6) (integer) 0
 7) lastTimestamp
 8) (integer) 0
 9) retentionTime
10) (integer) 0
11) chunkCount
12) (integer) 1
13) chunkSize
14) (integer) 4096
15) chunkType
16) compressed
17) duplicatePolicy
18) (nil)
19) labels
20) 1) 1) "room"
       2) "kitchen"
    2) 1) "type"
       2) "temperature"
21) sourceKey
22) (nil)
23) rules
24) (empty array)

Query the time series using DEBUG to get more information about the chunks.

127.0.0.1:6379> TS.INFO telemetry:kitchen:temperature DEBUG
 1) totalSamples
 2) (integer) 0
 3) memoryUsage
 4) (integer) 4246
 5) firstTimestamp
 6) (integer) 0
 7) lastTimestamp
 8) (integer) 0
 9) retentionTime
10) (integer) 0
11) chunkCount
12) (integer) 1
13) chunkSize
14) (integer) 4096
15) chunkType
16) compressed
17) duplicatePolicy
18) (nil)
19) labels
20) 1) 1) "room"
       2) "kitchen"
    2) 1) "type"
       2) "temperature"
21) sourceKey
22) (nil)
23) rules
24) (empty array)
25) keySelfName
26) "telemetry:kitchen:temperature"
27) Chunks
28) 1)  1) startTimestamp
        2) (integer) 0
        3) endTimestamp
        4) (integer) 0
        5) samples
        6) (integer) 0
        7) size
        8) (integer) 4096
        9) bytesPerSample
       10) "inf"

## Redis Software and Redis Cloud compatibility

## Return information

[Array reply](/content/develop/reference/protocol-spec.md#arrays) with information about the time series as flattened name-value pairs:

| Name[Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings) | Description
| ---------------------------- | -
| `totalSamples`    | [Integer reply](/content/develop/reference/protocol-spec.md#integers) Total number of samples in this time series
| `memoryUsage`     | [Integer reply](/content/develop/reference/protocol-spec.md#integers) Total number of bytes allocated for this time series, which is the sum of  - The memory used for storing the series' configuration parameters (retention period, duplication policy, etc.)- The memory used for storing the series' compaction rules- The memory used for storing the series' labels (key-value pairs)- The memory used for storing the chunks (chunk header + compressed/uncompressed data)
| `firstTimestamp`  | [Integer reply](/content/develop/reference/protocol-spec.md#integers) First timestamp present in this time series (Unix timestamp in milliseconds)
| `lastTimestamp`   | [Integer reply](/content/develop/reference/protocol-spec.md#integers) Last timestamp present in this time series  (Unix timestamp in milliseconds)
| `retentionTime`   | [Integer reply](/content/develop/reference/protocol-spec.md#integers) The retention period, in milliseconds, for this time series
| `chunkCount`      | [Integer reply](/content/develop/reference/protocol-spec.md#integers) Number of chunks used for this time series
| `chunkSize`       | [Integer reply](/content/develop/reference/protocol-spec.md#integers) The initial allocation size, in bytes, for the data part of each new chunk.Actual chunks may consume more memory. Changing the chunk size (using [`TS.ALTER`](/content/commands/ts.alter.md)) does not affect existing chunks.
| `chunkType`       | [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings) The chunks type: `compressed` or `uncompressed`
| `duplicatePolicy` | [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings) or [Nil reply](/content/develop/reference/protocol-spec.md#bulk-strings) The [duplicate policy](/content/develop/data-types/timeseries/configuration.md#duplicate_policy) of this time series
| `labels`          | [Array reply](/content/develop/reference/protocol-spec.md#arrays) or [Nil reply](/content/develop/reference/protocol-spec.md#bulk-strings) Metadata labels of this time series Each element is a 2-elements [Array reply](/content/develop/reference/protocol-spec.md#arrays) of ([Bulk string reply](/content/develop/reference/protocol-spec.md#bulk-strings), [Bulk string reply](/content/develop/reference/protocol-spec.md#bulk-strings)) representing (label, value)
| `sourceKey`       | [Bulk string reply](/content/develop/reference/protocol-spec.md#bulk-strings) or [Nil reply](/content/develop/reference/protocol-spec.md#bulk-strings)Key name for source time series in case the current series is a target of a [compaction rule](/content/commands/ts.createrule.md)
| `rules`           | [Array reply](/content/develop/reference/protocol-spec.md#arrays) [Compaction rules](/content/commands/ts.createrule.md) defined in this time series Each rule is an [Array reply](/content/develop/reference/protocol-spec.md#arrays) with 4 elements:- [Bulk string reply](/content/develop/reference/protocol-spec.md#bulk-strings): The compaction key- [Integer reply](/content/develop/reference/protocol-spec.md#integers): The bucket duration- [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings): The aggregator- [Integer reply](/content/develop/reference/protocol-spec.md#integers): The alignment (since RedisTimeSeries v1.8)

When [`DEBUG`](/content/commands/debug.md) is specified, the response also contains:

| Name[Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings) | Description
| ---------------------------- | -
| `keySelfName`     | [Bulk string reply](/content/develop/reference/protocol-spec.md#bulk-strings) Name of the key
| `Chunks`          | [Array reply](/content/develop/reference/protocol-spec.md#arrays) with information about the chunksEach element is an [Array reply](/content/develop/reference/protocol-spec.md#arrays) of information about a single chunk in a name([Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings))-value pairs:- `startTimestamp` - [Integer reply](/content/develop/reference/protocol-spec.md#integers) - First timestamp present in the chunk- `endTimestamp` - [Integer reply](/content/develop/reference/protocol-spec.md#integers) - Last timestamp present in the chunk- `samples` - [Integer reply](/content/develop/reference/protocol-spec.md#integers) - Total number of samples in the chunk- `size` - [Integer reply](/content/develop/reference/protocol-spec.md#integers) - the chunk's internal data size (without overheads) in bytes- `bytesPerSample` - [Bulk string reply](/content/develop/reference/protocol-spec.md#bulk-strings) (double) - Ratio of `size` and `samples`

-tab-sep-

[Map reply](/content/develop/reference/protocol-spec.md#maps) with information about the time series. The map contains the same fields as described in the RESP2 response, but organized as key-value pairs in a map structure rather than a flattened array.

When [`DEBUG`](/content/commands/debug.md) is specified, the response also contains the additional `keySelfName` and `Chunks` fields as described above.

## See also

[`TS.RANGE`](/content/commands/ts.range.md) | [`TS.QUERYINDEX`](/content/commands/ts.queryindex.md) | [`TS.GET`](/content/commands/ts.get.md)

## Related topics

[RedisTimeSeries](/content/develop/data-types/timeseries/_index.md)
