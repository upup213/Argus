> 来源：Redis 官方文档（英文）
> 原文路径：commands/ft.hybrid.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Performs hybrid search combining text search and vector similarity with configurable fusion methods.

`FT.HYBRID` provides a unified interface for combining traditional full-text and vector-based search within a single query. It supports hybrid retrieval use cases such as semantic search, Retrieval-Augmented Generation (RAG), and intelligent agent applications. The command builds on the familiar query syntax of `FT.SEARCH` and `FT.AGGREGATE`, simplifying hybrid query construction while enabling flexible post-processing through aggregation capabilities.

> [!NOTE]
> This command will only return document IDs (`keyid`) and scores to which the user has read access.
> To retrieve entire documents, use projections with `LOAD *` or `LOAD  field...`.

[Examples](#examples)

## Required arguments

index

is the name of the index. You must first create the index using [`FT.CREATE`](/content/commands/ft.create.md).

SEARCH "search-expression"

defines the text search component of the hybrid query. The search expression uses the same syntax as [`FT.SEARCH`](/content/commands/ft.search.md) queries, supporting all text search capabilities including field-specific searches, boolean operations, and phrase matching.

VSIM @vector_field "vector-data"

defines the vector similarity component of the hybrid query. The `@vector_field` specifies which vector field in the index to search against (for example, `$vector`), and `"vector-data"` contains the query vector for similarity comparison (for example, `PARAMS 2 $vector `).

## Optional arguments

SCORER algorithm params...

specifies the scoring algorithm and parameters for the text search component. Supports aliasing and follows the parameter count convention where the first number indicates the total count of following parameters.

Example: `SCORER 4 BM25 1.2 0.75` uses BM25 algorithm with parameters 1.2 and 0.75.

YIELD_SCORE_AS alias-search-score

assigns an alias to the search score for use in post-processing operations like `APPLY` or `SORTBY`.

KNN count K top-k [EF_RUNTIME ef-value] [SHARD_K_RATIO shard-k-ratio] [YIELD_SCORE_AS name]

configures K-nearest neighbors search for vector similarity. The `count` parameter indicates the number of following parameters. `K` specifies the number of nearest neighbors to find. `EF_RUNTIME` controls the search accuracy vs. speed tradeoff. `SHARD_K_RATIO` controls the number of results each shard retrieves relative to the requested `top_k` in cluster setups. `YIELD_SCORE_AS` assigns an alias to the score value. See the [vector search](/content/develop/ai/search-and-query/vectors/_index.md#cluster-optimization-examples) documentation for more information about `SHARD_K_RATIO`.

RANGE count RADIUS radius-value [EPSILON epsilon-value] [YIELD_SCORE_AS name]

configures range-based vector search within a specified radius. The `count` parameter indicates the number of following parameters. `RADIUS` defines the maximum distance for matches. `EPSILON` provides additional precision control.

FILTER "filter-expression"

applies pre-filtering to vector search results or post-filtering when used after the `COMBINE` step as post-processing. This filter affects which documents are considered for vector similarity but doesn't impact scoring. In contrast, the `SEARCH` component affects both filtering and scoring. The `FILTER` syntax uses a search expression with the same syntax as [`FT.SEARCH`](/content/commands/ft.search.md), supporting all text search capabilities including field-specific searches, boolean operations, and phrase matching

POLICY [ADHOC_BF|BATCHES] [BATCH_SIZE batch-size-value]

controls the pre-filtering policy for vector queries. `ADHOC_BF` processes filters on-demand and `BATCHES` processes in configurable batch sizes. See the [pre-filtering policy](/content/develop/ai/search-and-query/vectors/_index.md#filters) for more information.

COMBINE method params...

specifies how to fuse the text search and vector similarity results. Supports multiple fusion methods:

- **RRF (Reciprocal Rank Fusion)**: Default method. Parameters include `WINDOW` (default 20) and `CONSTANT` (default 60).
- **LINEAR**: Linear combination with `ALPHA` and `BETA` weights.
- **FUNCTION**: Custom fusion function (future support).

Example: `COMBINE RRF 4 WINDOW 40 CONSTANT 1.5`

YIELD_SCORE_AS alias-combined-score

assigns an alias to the combined fusion score for use in post-processing operations.

LOAD count field...

specifies which fields to return in the results. The `count` parameter indicates the number of fields that follow.

Example: `LOAD 3 @category @brand @price`

GROUPBY count field... REDUCE function...

groups results by specified fields and applies reduction functions. Follows the parameter count convention. The `count` parameter indicates the number of fields that follow.

Example: `GROUPBY 4 category brand REDUCE 2 COUNT 0`

APPLY expression AS field

applies transformations to create new fields. Can reference aliased scores and distances.

Example: `APPLY "@vector_distance+@score" AS final_score`

SORTBY count field [ASC|DESC]

sorts the final results by the specified field in ascending or descending order. The `count` parameter indicates the number of fields that follow.

LIMIT offset num

limits the final results. Default limit is 10 when not specified. The `offset` parameter is zero-indexed.

PARAMS count key value...

defines parameter substitution for the query. Parameters can be referenced in search expressions using `$parameter_name`.

Example: `PARAMS 4 min_price 50 max_price 200`

EXPLAINSCORE

returns an explanation of how each result's combined score was calculated. Available in Redis 8.10 and later.

Each result gets a `score` field holding a two-element array: the combined score, followed by a nested explanation tree. You don't need `WITHSCORES`. The tree shows:

- The final score formula and the fusion method with its parameters: `RRF` with `window` and `constant`, or `LINEAR` with `alpha`, `beta`, and `window`.
- The text branch: the scorer name, such as `BM25STD`, and the scorer's own breakdown. With `RRF`, it shows the text rank. With `LINEAR`, it shows the text contribution and the normalized text score.
- The vector branch: `KNN` or `RANGE` with its radius and epsilon. With `RRF`, it shows the vector rank. With `LINEAR`, it shows the vector contribution and the normalized vector score. `RANGE` also shows whether the document matched within the radius.

A branch that didn't match the document shows ``.

`EXPLAINSCORE` can't be combined with `GROUPBY`. The command returns the error `EXPLAINSCORE is not supported with GROUPBY`.

TIMEOUT timeout

sets a runtime timeout for the query execution in milliseconds. When the query times out, the [`search-on-timeout`](/content/develop/ai/search-and-query/administration/configuration.md#search-on-timeout) policy applies. With `RETURN` or `RETURN_STRICT`, the command returns the results accumulated so far and reports the timeout in `warnings`. With `FAIL`, it returns an error.

## Default values and behaviors

FT.HYBRID provides sensible defaults to ease onboarding:

- **Query count**: 2 (one SEARCH and one VSIM component required)
- **Default LIMIT**: 10 results
- **Default SCORER**: BM25STD for text search
- **Default KNN K**: 10 neighbors
- **Default RRF WINDOW**: 20
- **Default RRF CONSTANT**: 60
- **Default EF_RUNTIME**: 10 (as vector KNN [default](https://redis.io/docs/latest/develop/ai/search-and-query/vectors/#hnsw-index))
- **Default EPSILON**: 0.01 (as the vector RANGE [default](/content/develop/ai/search-and-query/vectors/_index.md#hnsw-index))
## Parameter count convention

All multi-parameter options use a count prefix that contains ALL tokens that follow:

- `KNN 4 K 10 EF_RUNTIME 100` - 2 key-value pairs
- `PARAMS 4 min_price 50 max_price 200` - 2 key-value pairs
- `COMBINE RRF 4 WINDOW 40 CONSTANT 1.5` - RRF method with 2 key-value pairs

The only exception is alias usage with `AS`, which is not counted:
- `APPLY "@vector_distance+@score" AS final_score`
- `LOAD 3 @category AS cat @brand AS brd @price AS prc`

## Reserved fields

The following fields are reserved for internal use:

- `@__key` - reserved for loading key IDs when required
- `@__score` - reserved for the combined score (can be aliased)
- `@vector_distance` - yields the vector distance (can be aliased)
- `@__combined_score` - fused score from the COMBINE step

## Examples

Basic hybrid search

Perform a simple hybrid search combining text search for "laptop" with vector similarity:

127.0.0.1:6379> FT.HYBRID products-idx
  SEARCH "laptop"
  VSIM @description_vector $query_vec
  KNN 2 K 10
  PARAMS 2 query_vec

Hybrid search with custom scoring and fusion

Search for electronics with custom BM25 parameters and RRF fusion:

127.0.0.1:6379> FT.HYBRID products-idx
  SEARCH "@category:electronics"
  SCORER 4 BM25 1.5 0.8
  YIELD_SCORE_AS text_score
  VSIM @features_vector $query_vec
  KNN 4 K 20 EF_RUNTIME 200
  YIELD_SCORE_AS vector_score
  COMBINE RRF 4 WINDOW 50 CONSTANT 80
  YIELD_SCORE_AS hybrid_score
  SORTBY 2 hybrid_score DESC
  LIMIT 0 20
  PARAMS 2 query_vec

Hybrid search with pre-filtering

Search with vector pre-filtering and post-processing:

127.0.0.1:6379> FT.HYBRID products-idx
  SEARCH "smartphone"
  VSIM @image_vector $query_vec
  KNN 2 K 15
  FILTER "@price:[100 500]"
  COMBINE LINEAR 4 ALPHA 0.7 BETA 0.3
  LOAD 4 @title @price @category @rating
  APPLY "@price * 0.9" AS discounted_price
  SORTBY 2 rating DESC
  PARAMS 2 query_vec

Hybrid search with parameters

Use parameter substitution for dynamic queries:

127.0.0.1:6379> FT.HYBRID products-idx
  SEARCH "@brand:$brand_name"
  VSIM @content_vector $query_vector
  RANGE 4 RADIUS 0.8 EPSILON 0.1
  FILTER "@availability:$stock_status"
  PARAMS 6 brand_name "Apple" query_vector  stock_status "in_stock"

Explain hybrid scores

Return the top result with an explanation of its RRF score. The document ranked first in both the text and vector branches:

127.0.0.1:6379> FT.HYBRID products-idx
  SEARCH "shoes"
  VSIM @embedding $query_vec
  KNN 2 K 3
  EXPLAINSCORE
  LIMIT 0 1
  PARAMS 2 query_vec
1) total_results
2) (integer) 3
3) results
4) 1) 1) score
      2) 1) "0.03278688524590164"
         2) 1) final score: 1 / (constant 60.00 + rank 1) + 1 / (constant 60.00 + rank 1) = 0.032786885245901641
            2) 1) 1) Hybrid score (RRF: window=20, constant=60.00)
                  2) 1) 1) text rank = 1
                        2) 1) 1) Text scorer: BM25STD
                              2) 1) 1) Final BM25 : words BM25 1.39 * document score 1.00
                                    2) 1) 1) (Weight 1.00 * children BM25 1.39)
                                          2) 1) shoes: (0.69 = Weight 1.00 * IDF 0.69 * (F 1.00 * (k1 1.2 + 1)) / (F 1.00 + k1 1.2 * (1 - b 0.75 + b 0.75 * Doc Len 3 / Average Doc Len 3.00)))
                                             2) +shoe: (0.69 = Weight 1.00 * IDF 0.69 * (F 1.00 * (k1 1.2 + 1)) / (F 1.00 + k1 1.2 * (1 - b 0.75 + b 0.75 * Doc Len 3 / Average Doc Len 3.00)))
                     2) 1) vector branch (KNN)
                        2) 1) vector rank = 1
      3) "__key"
      4) "product:1"
      5) "__score"
      6) "0.0327868852459"
5) warnings
6) (empty array)
7) execution_time
8) "2.0055"

## Complexity

FT.HYBRID complexity depends on both the text search and vector similarity components:
- Text search: O(n) for simple term searches, where n is the number of matching documents. In multi-term queries with INTERSECT or UNION, or when using fuzzy or prefix matches, the complexity increases proportionally to the total number of entries scanned across all participating terms.
- Vector search: O(log n) for KNN with HNSW index, O(n) for range queries
- Fusion: O(k) where k is the number of results to combine
- Overall complexity is typically dominated by the more expensive component

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Array](/content/develop/reference/protocol-spec.md#arrays) with the first element being the total number of results, followed by document IDs and their field-value pairs as [arrays](/content/develop/reference/protocol-spec.md#arrays).
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: no such index, syntax error in query.

-tab-sep-

One of the following:
* [Map](/content/develop/reference/protocol-spec.md#maps) with the following fields:
    - `total_results`: [Integer](/content/develop/reference/protocol-spec.md#integers) - total number of results
    - `execution_time`: [double](/content/develop/reference/protocol-spec.md#doubles) containing hybrid query execution time
    - `warnings`: [Array](/content/develop/reference/protocol-spec.md#arrays) of warning messages indicating partial results due to index errors or `MAXPREFIXEXPANSIONS`, out-of-memory conditions, and `TIMEOUT` reached
    - `results`: [Array](/content/develop/reference/protocol-spec.md#arrays) of [maps](/content/develop/reference/protocol-spec.md#maps) containing document information
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: no such index, syntax error in query.

## See also

[`FT.CREATE`](/content/commands/ft.create.md) | [`FT.SEARCH`](/content/commands/ft.search.md) | [`FT.AGGREGATE`](/content/commands/ft.aggregate.md)

## Related topics

- [Vector search concepts](/content/develop/ai/search-and-query/vectors/_index.md)
- [Combined search](/content/develop/ai/search-and-query/query/combined.md)
- [Search commands in MULTI/EXEC transactions and Lua scripts](/content/develop/ai/search-and-query/advanced-concepts/transactions.md)
