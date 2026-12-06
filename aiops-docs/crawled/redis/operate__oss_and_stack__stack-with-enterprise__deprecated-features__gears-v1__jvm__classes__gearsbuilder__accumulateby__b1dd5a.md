> 来源：Redis 官方文档（英文）
> 原文路径：operate/oss_and_stack/stack-with-enterprise/deprecated-features/gears-v1/jvm/classes/gearsbuilder/accumulateby.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

```java
public  GearsBuilder accumulateBy​(
	gears.operations.ExtractorOperation extractor,
	gears.operations.AccumulateByOperation accumulator)

public  GearsBuilder accumulateBy​(
	gears.operations.ValueInitializerOperation valueInitializer,
	gears.operations.ExtractorOperation extractor,
	gears.operations.AccumulateByOperation accumulator)
```

Iterates through the records in the pipe, groups them based on the provided extractor, and then reduces each group to a single record per group with the accumulator function.

The initial value of the accumulator is null unless you provide a value initializer operation as a parameter.

## Parameters

Type parameters:

| Name | Description |
|------|-------------|
| I | The template type of the returned builder |

Function parameters:

| Name | Type | Description |
|------|------|-------------|
| accumulator | AccumulateByOperation | A function with logic to update the accumulator value with each record |
| extractor | ExtractorOperation | Extracts a specific value from each record |
| valueInitializer | ValueInitializerOperation | Whenever the accumulated value is null, use this function to initialize it |

## Returns

Returns a GearsBuilder object with a new template type.

## Examples

Both of the following examples count the number of unique values.

Without the `valueInitializer` parameter:

```java
GearsBuilder.CreateGearsBuilder(reader).
   	accumulateBy(r->{
   		return r.getStringVal();
   	},(k, a, r)->{
   		Integer ret = null;
   		if(a == null) {
   			ret = 0;
   		}else {
   			ret = (Integer)a;
   		}
   		return ret + 1;
});
```

With the `valueInitializer` parameter:

```java
GearsBuilder.CreateGearsBuilder(reader).
    	accumulateBy(()->{
   		return 0;
   	},r->{
   		return r.getStringVal();
   	},(k, a, r)->{
   		return a + 1;
   	});
```
