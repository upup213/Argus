> 来源：Redis 官方文档（英文）
> 原文路径：operate/oss_and_stack/stack-with-enterprise/deprecated-features/gears-v1/jvm/classes/gearsbuilder/asyncforeach.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

```java
public GearsBuilder asyncForeach​(
    gears.operations.AsyncForeachOperation foreach)
```

The `asyncForeach` function allows you to use a [`GearsFuture`](/content/operate/oss_and_stack/stack-with-enterprise/deprecated-features/gears-v1/jvm/classes/gearsfuture/_index.md) object to define a set of operations and run them asynchronously for each record in the pipe.

## Parameters

| Name | Type | Description |
|------|------|-------------|
| foreach | AsyncForeachOperation | The set of operations to run for each record |

## Returns

Returns a GearsBuilder object with a new template type.

## Example

```java
GearsBuilder.CreateGearsBuilder(reader).map(r->r.getKey()).
	asyncForeach(r->{
		GearsFuture f = new GearsFuture();
		new Thread(new Runnable() {

			@Override
			public void run() {
				try {
					Thread.sleep(1);

					f.setResult(r);
				} catch (Exception e) {
					e.printStackTrace();
				}
			}
		}).start();
		return f;
});
```
