> 来源：Redis 官方文档（英文）
> 原文路径：operate/oss_and_stack/stack-with-enterprise/deprecated-features/gears-v1/jvm/classes/gearsfuture/setresult.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

```java
public void setResult​(I result)
	throws java.lang.Exception
```

Sets a computation to run asynchronously.

## Parameters

| Name | Type | Description |
|------|------|-------------|
| result | template type I | The result of a computation |

## Returns

None

## Example

```java
GearsBuilder.CreateGearsBuilder(reader).map(r->r.getKey()).
	asyncFilter(r->{
		GearsFuture f = new GearsFuture();
		try {
			f.setResult(r.equals("x"));
		} catch (Exception e) {
			e.printStackTrace();
		}
		return f;
});
```
