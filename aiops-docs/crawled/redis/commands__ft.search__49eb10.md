> 来源：Redis 官方文档（英文）
> 原文路径：commands/ft.search.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Search the index with a textual query, returning either documents or just ids.

> [!NOTE]
> This command will only return keys to which the user has read access.

[Examples](#examples)

## Required arguments

index

is index name. You must first create the index using [`FT.CREATE`](/content/commands/ft.create.md).

query

is text query to search. If it's more than a single word, put it in quotes. Refer to [Query syntax](/content/develop/ai/search-and-query/query/_index.md) for more details.

## Optional arguments

NOCONTENT

returns the document ids and not the content. This is useful if RediSearch is only an index on an external document collection.

VERBATIM

does not try to use stemming for query expansion but searches the query terms verbatim.

NOSTOPWORDS (deprecated)

ignores any defined stop words in full text searches. Note: this option is deprecated as of Redis 8.0.

WITHSCORES

also returns the relative internal score of each document. This can be used to merge results from multiple instances.

WITHPAYLOADS

retrieves optional document payloads. See [`FT.CREATE`](/content/commands/ft.create.md). The payloads follow the document id and, if `WITHSCORES` is set, the scores.

WITHSORTKEYS

returns the value of the sorting key, right after the id and score and/or payload, if requested. This is usually not needed, and exists for distributed search coordination purposes. This option is relevant only if used in conjunction with `SORTBY`.

FILTER numeric_attribute min max

limits results to those having numeric values ranging between `min` and `max`, if numeric_attribute is defined as a numeric attribute in [`FT.CREATE`](/content/commands/ft.create.md).
  `min` and `max` follow [`ZRANGE`](/content/commands/zrange.md) syntax, and can be `-inf`, `+inf`, and use `(` for exclusive ranges. Multiple numeric filters for different attributes are supported in one query.
**Deprecated since v2.10**: [Query dialect 2](/content/develop/ai/search-and-query/advanced-concepts/dialects.md#dialect-2) explains the query syntax for numeric fields that replaces this argument.

GEOFILTER {geo_attribute} {lon} {lat} {radius} m|km|mi|ft

filter the results to a given `radius` from `lon` and `lat`. Radius is given as a number and units. See [`GEORADIUS`](/content/commands/georadius.md) for more details.
**Deprecated since v2.6**: [Query dialect 3](/content/develop/ai/search-and-query/advanced-concepts/dialects.md#dialect-3) explains the query syntax for geospatial fields that replaces this argument.

INKEYS {num} {attribute} ...

limits the result to a given set of keys specified in the list. The first argument must be the length of the list and greater than zero. Non-existent keys are ignored, unless all the keys are non-existent.

INFIELDS {num} {attribute} ...

filters the results to those appearing only in specific attributes of the document, like `title` or `URL`. You must include `num`, which is the number of attributes you're filtering by. For example, if you request `title` and `URL`, then `num` is 2.

RETURN {num} {identifier} AS {property} ...

limits the attributes returned from the document. `num` is the number of attributes following the keyword. If `num` is 0, it acts like `NOCONTENT`.
  `identifier` is either an attribute name (for hashes and JSON) or a JSON Path expression (for JSON).
  `property` is an optional name used in the result. If not provided, the `identifier` is used in the result.

SUMMARIZE ...

returns only the sections of the attribute that contain the matched text. On a JSON index, `SUMMARIZE` requires Redis Open Source 8.10.2 or later and `RETURN` with explicit attribute names, and does not support multi-value JSONPaths. See [Highlighting](/content/develop/ai/search-and-query/advanced-concepts/highlight.md#json-indexes) for the full rules.

HIGHLIGHT ...

formats occurrences of matched text. On a JSON index, `HIGHLIGHT` requires Redis Open Source 8.10.2 or later and `RETURN` with explicit attribute names, and does not support multi-value JSONPaths. See [Highlighting](/content/develop/ai/search-and-query/advanced-concepts/highlight.md#json-indexes) for the full rules.

SLOP {slop}

is the number of intermediate terms allowed to appear between the terms of the query.
Suppose you're searching for a phrase _hello world_.
If some terms appear in-between _hello_ and _world_, a `SLOP` greater than `0` allows for these text attributes to match.
By default, there is no `SLOP` constraint.

INORDER

requires the terms in the document to have the same order as the terms in the query, regardless of the offsets between them. Typically used in conjunction with `SLOP`. Default is `false`.

LANGUAGE {language}

use a stemmer for the supplied language during search for query expansion. If querying documents in Chinese, set to `chinese` to
  properly tokenize the query terms. Defaults to English. If an unsupported language is sent, the command returns an error.
  See [`FT.CREATE`](/content/commands/ft.create.md) for the list of languages. If `LANGUAGE` was specified as part of index
  creation, it doesn't need to specified with `FT.SEARCH`.

EXPANDER {expander}

uses a custom query expander instead of the stemmer. See [Extensions](/content/develop/ai/search-and-query/administration/extensions.md).

SCORER {scorer}

uses a [built-in](/content/develop/ai/search-and-query/advanced-concepts/scoring.md) or a [user-provided](/content/develop/ai/search-and-query/administration/extensions.md) scoring function.

EXPLAINSCORE

returns a textual description of how the scores were calculated. Using this option requires `WITHSCORES`.

PAYLOAD {payload}

adds an arbitrary, binary safe payload that is exposed to custom scoring functions. See [Extensions](/content/develop/ai/search-and-query/administration/extensions.md).

SORTBY {attribute} [ASC|DESC] [WITHCOUNT]

orders the results by the value of this attribute. This applies to both text and numeric attributes. Attributes needed for `SORTBY` should be declared as `SORTABLE` in the index, in order to be available with very low latency. Note that this adds memory overhead.

**Sorting Optimizations**: performance is optimized for sorting operations on `DIALECT 4` in different scenarios:
  - Skip Sorter - applied when there is no sort of any kind. The query can return after it reaches the `LIMIT` requested results.
  - Partial Range - applied when there is a `SORTBY` clause over a numeric field, with no filter or filter by the same numeric field, the query iterate on a range large enough to satisfy the `LIMIT` requested results.
  - Hybrid - applied when there is a `SORTBY` clause over a numeric field and another non-numeric filter. Some results will get filtered, and the initial range may not be large enough. The iterator is then rewinding with the following ranges, and an additional iteration takes place to collect the `LIMIT` requested results.
  - No optimization - If there is a sort by score or by non-numeric field, there is no other option but to retrieve all results and compare their values.

**Counts behavior**: optional `WITHCOUNT` argument returns accurate counts for the query results with sorting. This operation processes all results in order to get an accurate count, being less performant than the optimized option (default behavior on `DIALECT 4`)

You can also use `WITHOUTCOUNT` in place of `DIALECT 4` when used with either `FT.SEARCH` or `FT.AGGREGATE`.

LIMIT first num

limits the results to the offset and number of results given. Note that the offset is zero-indexed. The default is 0 10, which returns 10 items starting from the first result. You can use `LIMIT 0 0` to count the number of documents in the result set without actually returning them.

**`LIMIT` behavior**:  If you use the `LIMIT` option without sorting, the results returned are non-deterministic, which means that subsequent queries may return duplicated or missing values. Add `SORTBY` with a unique field, or use `FT.AGGREGATE` with the `WITHCURSOR` option to ensure deterministic result set paging.

TIMEOUT {milliseconds}

overrides the timeout parameter of the module.

PARAMS {nargs} {name} {value}

defines one or more value parameters. Each parameter has a name and a value.

You can reference parameters in the `query` by a `$`, followed by the parameter name, for example, `$user`. Each such reference in the search query to a parameter name is substituted by the corresponding parameter value. For example, with parameter definition `PARAMS 4 lon 29.69465 lat 34.95126`, the expression `@loc:[$lon $lat 10 km]` is evaluated to `@loc:[29.69465 34.95126 10 km]`. You cannot reference parameters in the query string where concrete values are not allowed, such as in field names, for example, `@loc`. To use `PARAMS`, set
[`DIALECT`](/content/develop/ai/search-and-query/advanced-concepts/dialects.md#dialect-2)
to `2` or greater than `2` (this requires [RediSearch v2.4](https://github.com/RediSearch/RediSearch/releases/tag/v2.4.3) or above).

DIALECT {dialect_version}

selects the dialect version under which to execute the query. If not specified, the query will execute under the default dialect version set during module initial loading or via [`FT.CONFIG SET`](/content/commands/ft.config-set.md) command. See [Query dialects](/content/develop/ai/search-and-query/advanced-concepts/dialects.md) for more information.

## Return

FT.SEARCH returns an array reply. The first element is an integer reply that contains the total number of documents that match the query. The remaining elements are pairs: a document ID followed by an array of attribute-value pairs.

This total is not necessarily the number of documents returned in the reply. `LIMIT` controls how many matching documents follow the count. It defaults to `0 10`, so a query with more than 10 matching documents returns a count greater than the number of returned documents. Use `LIMIT 0 0` to get only the total.

For example, if 42 documents match the query, the count is 42, even though the reply returns only the first 10 documents:

```sh
127.0.0.1:6379> FT.SEARCH idx "@title:redis" NOCONTENT
 1) (integer) 42
 2) "doc:1"
 3) "doc:2"
...
11) "doc:10"

127.0.0.1:6379> FT.SEARCH idx "@title:redis" LIMIT 0 0
1) (integer) 42
```

> [!NOTE]
>
> - If you specify `NOCONTENT`, the command returns an array where the first element is the total number of matching documents and the remaining elements are document IDs.
> - If a matching key expires or is updated while a query is running, Redis returns a null array when it tries to load the updated key's value. The key still counts as a matching document.
> - The number of matching documents is accurate unless the query uses the sorting optimizations of `DIALECT 4` or `WITHOUTCOUNT`. These queries stop as soon as they collect the results requested by `LIMIT`, so the reported number is capped at the size of the `LIMIT` window instead of counting every matching document. Add `WITHCOUNT` to a `SORTBY` clause to get an accurate count.

### Return multiple values

When the index is defined `ON JSON`, a reply for a single attribute or a single JSONPath may return multiple values when the JSONPath matches multiple values, or when the JSONPath matches an array.

Prior to RediSearch v2.6, only the first of the matched values was returned.
Starting with RediSearch v2.6, all values are returned, wrapped with a top-level array.

In order to maintain backward compatibility, the default behavior with RediSearch v2.6 is to return only the first value.

To return all the values, use `DIALECT` 3 (or greater, when available).

The `DIALECT` can be specified as a parameter in the FT.SEARCH command. If it is not specified, the `DEFAULT_DIALECT` is used, which can be set using [`FT.CONFIG SET`](/content/commands/ft.config-set.md) or by passing it as an argument to the `redisearch` module when it is loaded.

For example, with the following document and index:

```sh
127.0.0.1:6379> JSON.SET doc:1 $ '[{"arr": [1, 2, 3]}, {"val": "hello"}, {"val": "world"}]'
OK
127.0.0.1:6379> FT.CREATE idx ON JSON PREFIX 1 doc: SCHEMA $..arr AS arr NUMERIC $..val AS val TEXT
OK
```
Notice the different replies, with and without `DIALECT 3`:

```sh
127.0.0.1:6379> FT.SEARCH idx * RETURN 2 arr val
1) (integer) 1
2) "doc:1"
3) 1) "arr"
   2) "[1,2,3]"
   3) "val"
   4) "hello"

127.0.0.1:6379> FT.SEARCH idx * RETURN 2 arr val DIALECT 3
1) (integer) 1
2) "doc:1"
3) 1) "arr"
   2) "[[1,2,3]]"
   3) "val"
   4) "[\"hello\",\"world\"]"
```

## Complexity

FT.SEARCH complexity is O(n) for single word queries. `n` is the number of the results in the result set. Finding all the documents that have a specific term is O(1), however, a scan on all those documents is needed to load the documents data from redis hashes and return them.

The time complexity for more complex queries varies, but in general it's proportional to the number of words, the number of intersection points between them and the number of results in the result set.

## Examples

Search for a term in every text attribute

Search for the term "wizard" in every TEXT attribute of an index containing book data.

127.0.0.1:6379> FT.SEARCH books-idx "wizard"

Search for a term in title attribute

Search for the term _dogs_ in the `title` attribute.

127.0.0.1:6379> FT.SEARCH books-idx "@title:dogs"

Search for books from specific years

Search for books published in 2020 or 2021.

127.0.0.1:6379> FT.SEARCH books-idx "@published_at:[2020 2021]"

Search for a restaurant by distance from longitude/latitude

Search for Chinese restaurants within 5 kilometers of longitude -122.41, latitude 37.77 (San Francisco).

127.0.0.1:6379> FT.SEARCH restaurants-idx "chinese @location:[-122.41 37.77 5 km]"

Search for a book by terms but boost specific term

Search for the term _dogs_ or _cats_ in the `title` attribute, but give matches of _dogs_ a higher relevance score (also known as _boosting_).

127.0.0.1:6379> FT.SEARCH books-idx "(@title:dogs | @title:cats) | (@title:dogs) => { $weight: 5.0; }"

Search for a book by a term and EXPLAINSCORE

Search for books with _dogs_ in any TEXT attribute in the index and request an explanation of scoring for each result.

127.0.0.1:6379> FT.SEARCH books-idx "dogs" WITHSCORES EXPLAINSCORE

Search for a book by a term and TAG

Search for books with _space_ in the title that have `science` in the TAG attribute `categories`.

127.0.0.1:6379> FT.SEARCH books-idx "@title:space @categories:{science}"

Search for a book by a term but limit the number

Search for books with _Python_ in any `TEXT` attribute, returning 10 results starting with the 11th result in the entire result set (the offset parameter is zero-based), and return only the `title` attribute for each result.

127.0.0.1:6379> FT.SEARCH books-idx "python" LIMIT 10 10 RETURN 1 title

Search for a book by a term and price

Search for books with _Python_ in any `TEXT` attribute, returning the price stored in the original JSON document.

127.0.0.1:6379> FT.SEARCH books-idx "python" RETURN 3 $.book.price AS price

Search for a book by title and distance

Search for books with semantically similar title to _Planet Earth_. Return top 10 results sorted by distance.

127.0.0.1:6379> FT.SEARCH books-idx "*=>[KNN 10 @title_embedding $query_vec AS title_score]" PARAMS 2 query_vec  SORTBY title_score DIALECT 2

Vector search with cluster optimization

Search for books with titles that are semantically similar to _Planet Earth_ using cluster optimization. Each shard retrieves 60% of the requested results for improved performance in Redis cluster environments. See the [query attributes](/content/develop/ai/search-and-query/advanced-concepts/query_attributes.md) reference page for more information.

127.0.0.1:6379> FT.SEARCH books-idx "*=>[KNN 100 @title_embedding $query_vec]=>{$SHARD_K_RATIO: 0.6; $YIELD_DISTANCE_AS: title_score}" PARAMS 2 query_vec  SORTBY title_score DIALECT 2

Search for a phrase using SLOP

Search for a phrase _hello world_.
First, create an index.

127.0.0.1:6379> FT.CREATE memes SCHEMA phrase TEXT
OK

Add variations of the phrase _hello world_.

127.0.0.1:6379> HSET s1 phrase "hello world"
(integer) 1
127.0.0.1:6379> HSET s2 phrase "hello simple world"
(integer) 1
127.0.0.1:6379> HSET s3 phrase "hello somewhat less simple world"
(integer) 1
127.0.0.1:6379> HSET s4 phrase "hello complicated yet encouraging problem solving world"
(integer) 1
127.0.0.1:6379> HSET s5 phrase "hello complicated yet amazingly encouraging problem solving world"
(integer) 1

Then, search for the phrase _hello world_. The result returns all documents that contain the phrase.

127.0.0.1:6379> FT.SEARCH memes '@phrase:(hello world)' NOCONTENT
1) (integer) 5
2) "s1"
3) "s2"
4) "s3"
5) "s4"
6) "s5"

Now, return all documents that have one of fewer words between _hello_ and _world_.

127.0.0.1:6379> FT.SEARCH memes '@phrase:(hello world)' NOCONTENT SLOP 1
1) (integer) 2
2) "s1"
3) "s2"

Now, return all documents with three or fewer words between _hello_ and _world_.

127.0.0.1:6379> FT.SEARCH memes '@phrase:(hello world)' NOCONTENT SLOP 3
1) (integer) 3
2) "s1"
3) "s2"
4) "s3"

`s5` needs a higher `SLOP` to match, `SLOP 6` or higher, to be exact. See what happens when you set `SLOP` to `5`.

127.0.0.1:6379> FT.SEARCH memes '@phrase:(hello world)' NOCONTENT SLOP 5
1) (integer) 4
2) "s1"
3) "s2"
4) "s3"
5) "s4"

If you add additional terms (and stemming), you get these results.

127.0.0.1:6379> FT.SEARCH memes '@phrase:(hello amazing world)' NOCONTENT
1) (integer) 1
2) "s5"

127.0.0.1:6379> FT.SEARCH memes '@phrase:(hello encouraged world)' NOCONTENT SLOP 5
1) (integer) 2
2) "s4"
3) "s5"

127.0.0.1:6379> FT.SEARCH memes '@phrase:(hello encouraged world)' NOCONTENT SLOP 4
1) (integer) 1
2) "s4"

If you swap the terms, you can still retrieve the correct phrase.

127.0.0.1:6379> FT.SEARCH memes '@phrase:(amazing hello world)' NOCONTENT
1) (integer) 1
2) "s5"

But, if you use `INORDER`, you get zero results.

127.0.0.1:6379> FT.SEARCH memes '@phrase:(amazing hello world)' NOCONTENT INORDER
1) (integer) 0

Likewise, if you use a query attribute `$inorder` set to `true`, `s5` is not retrieved.

127.0.0.1:6379> FT.SEARCH memes '@phrase:(amazing hello world)=>{$inorder: true;}' NOCONTENT
1) (integer) 0

To sum up, the `INORDER` argument or `$inorder` query attribute require the query terms to match terms with similar ordering.

Polygon Search with WITHIN, CONTAINS, INTERSECTS, and DISJOINT operators

Query for polygons which:

- contain a given geoshape
- are within a given geoshape
- intersect with a given geoshape
- are disjoint (nothing in common) with a given shape

`INTERSECTS` and `DISJOINT` were introduced in v2.10.

First, create an index using `GEOSHAPE` type with a `FLAT` coordinate system:

127.0.0.1:6379> FT.CREATE idx SCHEMA geom GEOSHAPE FLAT
OK

Adding a couple of geometries using [`HSET`](/content/commands/hset.md):

127.0.0.1:6379> HSET small geom 'POLYGON((1 1, 1 100, 100 100, 100 1, 1 1))'
(integer) 1
127.0.0.1:6379> HSET large geom 'POLYGON((1 1, 1 200, 200 200, 200 1, 1 1))'
(integer) 1

Query with `WITHIN` operator:

127.0.0.1:6379> FT.SEARCH idx '@geom:[WITHIN $poly]' PARAMS 2 poly 'POLYGON((0 0, 0 150, 150 150, 150 0, 0 0))' DIALECT 3

1) (integer) 1
2) "small"
3) 1) "geom"
   2) "POLYGON((1 1, 1 100, 100 100, 100 1, 1 1))"

Query with `CONTAINS` operator:

127.0.0.1:6379> FT.SEARCH idx '@geom:[CONTAINS $poly]' PARAMS 2 poly 'POLYGON((2 2, 2 50, 50 50, 50 2, 2 2))' DIALECT 3

1) (integer) 2
2) "small"
3) 1) "geom"
   2) "POLYGON((1 1, 1 100, 100 100, 100 1, 1 1))"
4) "large"
5) 1) "geom"
   2) "POLYGON((1 1, 1 200, 200 200, 200 1, 1 1))"

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Array](/content/develop/reference/protocol-spec.md#arrays): the first element is the total number of documents that match the query. The remaining elements are document IDs followed by their field-value pairs as [arrays](/content/develop/reference/protocol-spec.md#arrays). The number of documents returned in the reply is limited by `LIMIT`, so it is often smaller than the total number of matching documents.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: no such index, syntax error in query.

-tab-sep-

One of the following:
* [Map](/content/develop/reference/protocol-spec.md#maps) with the following fields:
    - `total_results`: [Integer](/content/develop/reference/protocol-spec.md#integers) - the total number of documents that match the query, regardless of how many are returned in `results`
    - `results`: [Array](/content/develop/reference/protocol-spec.md#arrays) of [maps](/content/develop/reference/protocol-spec.md#maps) containing document information, limited by `LIMIT`
    - `attributes`: [Array](/content/develop/reference/protocol-spec.md#arrays) of attribute names
    - `format`: [Simple string](/content/develop/reference/protocol-spec.md#simple-strings) - result format
    - `warning`: [Array](/content/develop/reference/protocol-spec.md#arrays) of warning messages
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: no such index, syntax error in query.

## See also

[`FT.CREATE`](/content/commands/ft.create.md) | [`FT.AGGREGATE`](/content/commands/ft.aggregate.md)

## Related topics

- [Extensions](/content/develop/ai/search-and-query/administration/extensions.md)
- [Highlighting](/content/develop/ai/search-and-query/advanced-concepts/highlight.md)
- [Key and field expiration behavior](/content/develop/ai/search-and-query/advanced-concepts/expiration.md)
- [Query syntax](/content/develop/ai/search-and-query/query/_index.md)
- [RediSearch](/content/develop/ai/search-and-query/_index.md)
- [Search commands in MULTI/EXEC transactions and Lua scripts](/content/develop/ai/search-and-query/advanced-concepts/transactions.md)
