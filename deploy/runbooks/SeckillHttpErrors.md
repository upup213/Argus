Runbook SeckillHttpErrors 业务请求错误率上升。先查 HTTP_5XX_RATIO，再结合 HTTP_RPS 看样本量。查 logs，利用 exceptions 聚合异常并核对上下文。按异常类型选择下游指标。
