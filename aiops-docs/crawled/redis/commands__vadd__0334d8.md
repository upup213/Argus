> 来源：Redis 官方文档（英文）
> 原文路径：commands/vadd.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Add a new element into the vector set specified by `key`. The vector can be provided as 32-bit floating point (`FP32`) blob of values, or as floating point numbers as strings, prefixed by the number of elements (3 in the example below):

```
VADD mykey VALUES 3 0.1 1.2 0.5 my-element
```

## Required arguments

key

is the name of the key that will hold the vector set data.

FP32 vector or VALUES num vector

either a 32-bit floating point (FP32) blob of values or `num` floating point numbers as strings. When using the FP32 format, the blob must use little-endian encoding. On platforms with different endianness, you should either manually adjust the byte order or use the VALUES syntax instead.

element

is the name of the element that is being added to the vector set.

## Optional arguments

REDUCE dim

implements random projection to reduce the dimensionality of the vector. The projection matrix is saved and reloaded along with the vector set. Please note that the REDUCE option must be passed immediately before the vector. For example,

```
VADD mykey REDUCE 50 VALUES ...
```

CAS

performs the operation partially using threads, in a check-and-set style. The neighbor candidates collection, which is slow, is performed in the background, while the command is executed in the main thread.

NOQUANT

in the first VADD call for a given key, NOQUANT forces the vector to be created without int8 quantization, which is otherwise the default.

BIN

forces the vector to use binary quantization instead of int8. This is much faster and uses less memory, but impacts the recall quality.

Q8

forces the vector to use signed 8-bit quantization. This is the default, and the option only exists to make sure to check at insertion time that the vector set is of the same format.

> [!NOTE]
> `NOQUANT`, `Q8`, and `BIN` are mutually exclusive.

EF build-exploration-factor

plays a role in the effort made to find good candidates when connecting the new node to the existing Hierarchical Navigable Small World (HNSW) graph. The default is 200. Using a larger value may help in achieving a better recall. To improve the recall it is also possible to increase EF during VSIM searches.

SETATTR attributes

associates attributes in the form of a JavaScript object to the newly created entry or updates the attributes (if they already exist).
It is the same as calling the VSETATTR command separately.

M numlinks

is the maximum number of connections that each node of the graph will have with other nodes. The default is 16. More connections means more memory, but provides for more efficient graph exploration. Nodes at layer zero (every node exists at least at layer zero) have `M * 2` connections, while the other layers only have `M` connections. For example, setting `M` to `64` will use at least 1024 bytes of memory for layer zero. That's `M * 2` connections times 8 bytes (pointers), or `128 * 8 = 1024`. For higher layers, consider the following:

- Each node appears in ~1.33 layers on average (empirical observation from HNSW papers), which works out to be 0.33 higher layers per node.
- Each of those higher layers has `M = 64` connections.

So, the additional amount of memory is approximately `0.33 × 64 × 8 ≈ 169.6` bytes per node, bringing the total memory to ~1193 bytes.

If you don't have a recall quality problem, the default is acceptable, and uses a minimal amount of memory.

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Integer reply](../../develop/reference/protocol-spec#integers): 1 if key was added; 0 if key was not added.
* [Simple error reply](../../develop/reference/protocol-spec#simple-errors): if the command was malformed.

-tab-sep-

One of the following:
* [Boolean reply](../../develop/reference/protocol-spec#booleans): true if key was added; false if key was not added.
* [Simple error reply](../../develop/reference/protocol-spec#simple-errors): if the command was malformed.

## Related topics

- [Vector sets](/content/develop/data-types/vector-sets/_index.md)
- [Filtered search](/content/develop/data-types/vector-sets/filtered-search.md)
