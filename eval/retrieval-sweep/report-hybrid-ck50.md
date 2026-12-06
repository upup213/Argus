# 检索基线报告（span 覆盖口径）

- 生成时间：2026-12-01 23:54:12
- 评测集：`eval/gold-set-v3.csv`（只跑 dev，holdout 冻结）
- 检索模式：`hybrid`
- collection：`biz`，nprobe=16，topK=10
- gold 口径：优先 `gold_spans`（`文件名@起-止`，原文区间），空则回退 `gold_refs`（`文件名#chunkIndex`）
- 命中判定：同文件内 overlap(黄金区间, 分片区间)/len(黄金区间) >= 0.30
- 指标：HitRate@5 命中任一 gold；Recall@5 被覆盖的黄金区间占比；证据完整率@5 全部黄金区间均被覆盖的题占比；MRR@10 首个命中排名倒数；nDCG@5 二值相关

## 汇总

```
评测完成：有效 117 条 / 117 条（dev 可答题）｜span 口径 117 条，ref 回退 0 条
HitRate@5=76.1%  Recall@5=64.1%  证据完整率@5=52.1%  MRR@10=0.588  nDCG@5=0.554
检索耗时 P50=299ms  P95=675ms（含查询向量化）
overlap阈值=0.30  缺失偏移的返回分片=0
collection=biz  nprobe=16  topK=10  mode=hybrid
```

## 逐题

| qid | 口径 | gold数 | top1 | 命中 | 全覆盖@5 | 首个gold排名 | Recall@5 | nDCG@5 | 耗时ms | 最高分 |
|---|---|---:|---|---|---|---:|---:|---:|---:|---:|
| Q001 | span | 1 | disk_high_usage.md@3451-3883 | 是 | 是 | 2 | 1.00 | 0.63 | 8774 | 0.729 |
| Q002 | span | 1 | disk_high_usage.md@554-709 | 否 | 否 | 7 | 0.00 | 0.00 | 556 | 0.765 |
| Q004 | span | 1 | cpu_high_usage.md@821-970 | 是 | 是 | 1 | 1.00 | 1.00 | 352 | 0.805 |
| Q005 | span | 1 | cpu_high_usage.md@1112-1241 | 是 | 是 | 1 | 1.00 | 1.00 | 331 | 0.813 |
| Q007 | span | 1 | memory_high_usage.md@1619-1839 | 是 | 是 | 1 | 1.00 | 1.00 | 287 | 0.771 |
| Q008 | span | 1 | service_unavailable.md@1188-1494 | 是 | 是 | 1 | 1.00 | 1.00 | 300 | 0.741 |
| Q010 | span | 1 | slow_response.md@872-1166 | 是 | 是 | 1 | 1.00 | 1.00 | 344 | 0.804 |
| Q011 | span | 1 | disk_high_usage.md@3019-3269 | 是 | 是 | 4 | 1.00 | 0.43 | 321 | 0.767 |
| Q014 | span | 1 | cpu_high_usage.md@972-1110 | 是 | 是 | 1 | 1.00 | 1.00 | 330 | 0.831 |
| Q016 | span | 1 | cpu_high_usage.md@255-567 | 是 | 是 | 1 | 1.00 | 1.00 | 367 | 0.783 |
| Q019 | span | 1 | memory_high_usage.md@1411-1617 | 是 | 是 | 1 | 1.00 | 1.00 | 287 | 0.766 |
| Q020 | span | 1 | memory_high_usage.md@1031-1220 | 是 | 是 | 1 | 1.00 | 1.00 | 286 | 0.779 |
| Q022 | span | 1 | service_unavailable.md@1760-2004 | 是 | 是 | 1 | 1.00 | 1.00 | 280 | 0.752 |
| Q023 | span | 1 | service_unavailable.md@906-1186 | 是 | 是 | 1 | 1.00 | 1.00 | 294 | 0.747 |
| Q026 | span | 1 | slow_response.md@1441-1706 | 是 | 是 | 1 | 1.00 | 1.00 | 439 | 0.681 |
| Q028 | span | 1 | slow_response.md@1168-1439 | 是 | 是 | 1 | 1.00 | 1.00 | 292 | 0.785 |
| Q029 | span | 1 | slow_response.md@1708-1967 | 是 | 是 | 1 | 1.00 | 1.00 | 278 | 0.774 |
| Q031 | span | 1 | disk_high_usage.md@1932-2292 | 否 | 否 | 8 | 0.00 | 0.00 | 315 | 0.639 |
| Q032 | span | 1 | slow_response.md@872-1166 | 是 | 是 | 1 | 1.00 | 1.00 | 275 | 0.781 |
| Q033 | span | 1 | cpu_high_usage.md@821-970 | 是 | 是 | 1 | 1.00 | 1.00 | 675 | 0.772 |
| Q034 | span | 1 | memory_high_usage.md@1411-1617 | 是 | 是 | 4 | 1.00 | 0.43 | 288 | 0.654 |
| Q035 | span | 1 | slow_response.md@1708-1967 | 是 | 是 | 2 | 1.00 | 0.63 | 287 | 0.800 |
| Q036 | span | 2 | integrate__redis-data-integration__data-pipelines__prepare-dbs__snowflake__e82732.md@11321-12858 | 是 | 是 | 1 | 1.00 | 0.88 | 272 | 0.751 |
| Q037 | span | 1 | concepts__architecture__nodes__79f7e9.md@5284-6034 | 是 | 是 | 1 | 1.00 | 1.00 | 296 | 0.749 |
| Q038 | span | 2 | develop__reference__errors__common__crossslot__c9704f.md@0-579 | 否 | 否 | - | 0.00 | 0.00 | 395 | 0.722 |
| Q039 | span | 1 | reference__node__kubelet-pods-api__6806e3.md@709-1631 | 是 | 是 | 1 | 1.00 | 1.00 | 303 | 0.782 |
| Q040 | span | 1 | ops-change-process.md@2105-2908 | 是 | 是 | 1 | 1.00 | 1.00 | 303 | 0.748 |
| Q041 | span | 1 | 10-connect__03RocketMQ Connect Quick Start__2c7688.md@3006-3769 | 是 | 是 | 1 | 1.00 | 1.00 | 322 | 0.739 |
| Q042 | span | 1 | assets-dependency-topology.md@78-1266 | 是 | 是 | 1 | 1.00 | 1.00 | 274 | 0.788 |
| Q043 | span | 1 | integrate__redis-data-integration__data-pipelines__prepare-dbs__aws-aurora-rds__aws-rds-sqlserver__647c2a.md@0-800 | 是 | 是 | 2 | 1.00 | 0.63 | 716 | 0.814 |
| Q044 | span | 2 | reference__access-authn-authz__admission-controllers__6eb3df.md@3540-3802 | 否 | 否 | - | 0.00 | 0.00 | 281 | 0.752 |
| Q045 | span | 1 | concepts__security__secrets-good-practices__42c638.md@521-1324 | 是 | 是 | 2 | 1.00 | 0.63 | 299 | 0.798 |
| Q046 | span | 2 | operate__oss_and_stack__install__install-stack__homebrew__c9a4f0.md@4157-5222 | 否 | 否 | - | 0.00 | 0.00 | 454 | 0.742 |
| Q047 | span | 1 | 10-connect__04RocketMQ Connect In Action1__239779.md@588-1311 | 是 | 是 | 1 | 1.00 | 1.00 | 367 | 0.878 |
| Q048 | span | 1 | commands__arop__6323dc.md@1538-1943 | 否 | 否 | - | 0.00 | 0.00 | 291 | 0.554 |
| Q049 | span | 2 | disk_high_usage.md@791-1259 | 是 | 是 | 1 | 1.00 | 0.88 | 286 | 0.779 |
| Q050 | span | 1 | 01-quickstart__04quickstartWithHelmInKubernetes__f76e06.md@715-1604 | 是 | 是 | 1 | 1.00 | 1.00 | 813 | 0.811 |
| Q051 | span | 2 | concepts__workloads__pods__pod-lifecycle__e6dd5c.md@6003-6503 | 否 | 否 | - | 0.00 | 0.00 | 321 | 0.646 |
| Q052 | span | 2 | redis-persistence.md@5480-5801 | 是 | 否 | 2 | 0.50 | 0.39 | 333 | 0.847 |
| Q053 | span | 1 | 04-deployment__04Exporter__fddb92.md@26321-27037 | 是 | 是 | 1 | 1.00 | 1.00 | 295 | 0.851 |
| Q054 | span | 2 | memory_high_usage.md@799-1029 | 否 | 否 | 10 | 0.00 | 0.00 | 996 | 0.671 |
| Q055 | span | 1 | concepts__overview__working-with-objects__annotations__bd1e24.md@245-944 | 是 | 是 | 1 | 1.00 | 1.00 | 304 | 0.732 |
| Q056 | span | 2 | integrate__redis-data-integration__2.0.0__data-pipelines__prepare-dbs__oracle__233b04.md@0-1934 | 否 | 否 | - | 0.00 | 0.00 | 308 | 0.650 |
| Q057 | span | 2 | redis-persistence.md@5927-6245 | 是 | 否 | 1 | 0.50 | 0.61 | 309 | 0.845 |
| Q058 | span | 1 | assets-server-inventory.md@1931-3121 | 是 | 是 | 1 | 1.00 | 1.00 | 286 | 0.741 |
| Q059 | span | 2 | integrate__redis-data-integration__cdc-offsets-and-retention__cb6d0f.md@12391-13987 | 是 | 否 | 2 | 0.50 | 0.39 | 345 | 0.675 |
| Q060 | span | 2 | tasks__job__job-with-pod-to-pod-communication__4501c7.md@1328-2881 | 是 | 否 | 1 | 0.50 | 0.61 | 285 | 0.783 |
| Q061 | span | 1 | commands__zcard__0ab548.md@0-214 | 否 | 否 | - | 0.00 | 0.00 | 306 | 0.628 |
| Q062 | span | 1 | tasks__debug__debug-application__debug-init-containers__97383d.md@2090-2446 | 是 | 是 | 5 | 1.00 | 0.39 | 288 | 0.752 |
| Q063 | span | 2 | integrate__redis-data-integration__2.0.0__data-pipelines__prepare-dbs__sql-server__eda7f5.md@31029-32400 | 是 | 否 | 2 | 0.50 | 0.39 | 317 | 0.638 |
| Q064 | span | 2 | tutorials__cluster-management__install-use-dra__28321f.md@3794-4820 | 是 | 否 | 1 | 0.50 | 0.61 | 288 | 0.769 |
| Q065 | span | 2 | setup__production-environment__tools__kubeadm__troubleshooting-kubeadm__d5592b.md@2916-3392 | 否 | 否 | - | 0.00 | 0.00 | 289 | 0.754 |
| Q066 | span | 1 | integrate__write-behind__reference__cli__redis-di-scaffold__bafca4.md@0-219 | 否 | 否 | - | 0.00 | 0.00 | 284 | 0.770 |
| Q067 | span | 2 | service_unavailable.md@1188-1494 | 是 | 否 | 1 | 0.50 | 0.61 | 268 | 0.768 |
| Q068 | span | 2 | k8s-debug-running-pod.md@12728-12901 | 是 | 否 | 3 | 0.50 | 0.31 | 257 | 0.625 |
| Q069 | span | 1 | integrate__redis-data-integration__2.0.0__observability__4a1ddf.md@28610-29447 | 是 | 是 | 3 | 1.00 | 0.50 | 583 | 0.718 |
| Q070 | span | 1 | operate__oss_and_stack__stack-with-enterprise__timeseries__config__79bf6d.md@170-848 | 是 | 是 | 1 | 1.00 | 1.00 | 333 | 0.780 |
| Q071 | span | 1 | 05-bestPractice__04access__82f128.md@153-477 | 是 | 是 | 4 | 1.00 | 0.43 | 334 | 0.782 |
| Q072 | span | 2 | concepts__services-networking__ingress__645b96.md@3164-3789 | 否 | 否 | - | 0.00 | 0.00 | 330 | 0.700 |
| Q073 | span | 2 | commands__scan__b42e83.md@16112-16358 | 是 | 是 | 1 | 1.00 | 0.92 | 338 | 0.703 |
| Q074 | span | 2 | integrate__redis-data-integration__2.0.0__data-pipelines__prepare-dbs__mongodb__94811e.md@3053-4392 | 是 | 是 | 3 | 1.00 | 0.54 | 299 | 0.698 |
| Q075 | span | 1 | tasks__administer-cluster__kubelet-credential-provider__bcd07b.md@4439-5307 | 是 | 是 | 5 | 1.00 | 0.39 | 308 | 0.727 |
| Q076 | span | 1 | 05-bestPractice__01bestpractice__d521dc.md@2321-3167 | 是 | 是 | 4 | 1.00 | 0.43 | 289 | 0.837 |
| Q077 | span | 1 | reference__setup-tools__kubeadm__generated__kubeadm_config__kubeadm_config_migrate__23210d.md@1342-1988 | 否 | 否 | - | 0.00 | 0.00 | 267 | 0.778 |
| Q078 | span | 1 | concepts__overview__kubectl__9b5c6b.md@953-1529 | 否 | 否 | 6 | 0.00 | 0.00 | 295 | 0.718 |
| Q079 | span | 2 | tasks__administer-cluster__safely-drain-node__0be3d1.md@1907-2681 | 否 | 否 | - | 0.00 | 0.00 | 271 | 0.626 |
| Q080 | span | 1 | tutorials__services__connect-applications-service__db60ef.md@11149-12645 | 是 | 是 | 3 | 1.00 | 0.50 | 355 | 0.768 |
| Q081 | span | 2 | service_unavailable.md@1188-1494 | 是 | 否 | 2 | 0.50 | 0.39 | 306 | 0.593 |
| Q082 | span | 1 | reference__setup-tools__kubeadm__implementation-details__fe6fe6.md@8506-8596 | 否 | 否 | - | 0.00 | 0.00 | 278 | 0.738 |
| Q083 | span | 1 | reference__setup-tools__kubeadm__generated__kubeadm_certs__kubeadm_certs_renew_etcd-peer__118699.md@532-1601 | 是 | 是 | 1 | 1.00 | 1.00 | 296 | 0.796 |
| Q084 | span | 2 | ops-oncall-escalation.md@1120-2157 | 是 | 否 | 1 | 0.50 | 0.61 | 280 | 0.617 |
| Q085 | span | 1 | integrate__write-behind__quickstart__write-behind-guide__83f8d3.md@9500-9894 | 否 | 否 | - | 0.00 | 0.00 | 273 | 0.769 |
| Q086 | span | 2 | operate__oss_and_stack__stack-with-enterprise__deprecated-features__gears-v1__python__install__5b036b.md@1482-1658 | 是 | 否 | 1 | 0.50 | 0.61 | 290 | 0.843 |
| Q087 | span | 1 | ops-incident-postmortems.md@4626-5975 | 是 | 是 | 2 | 1.00 | 0.63 | 277 | 0.771 |
| Q088 | span | 1 | integrate__redis-data-integration__1.19.1__faq__35e8b4.md@1569-2033 | 否 | 否 | - | 0.00 | 0.00 | 289 | 0.668 |
| Q089 | span | 1 | assets-service-registry.md@1055-2221 | 是 | 是 | 2 | 1.00 | 0.63 | 297 | 0.679 |
| Q090 | span | 1 | reference__access-authn-authz__service-accounts-admin__04cebb.md@13497-13925 | 是 | 是 | 2 | 1.00 | 0.63 | 294 | 0.731 |
| Q091 | span | 1 | develop__reference__errors__common__wrongpass__b3cdd5.md@0-519 | 否 | 否 | - | 0.00 | 0.00 | 304 | 0.755 |
| Q092 | span | 1 | operate__oss_and_stack__management__replication__3dca20.md@12104-13082 | 是 | 是 | 1 | 1.00 | 1.00 | 276 | 0.689 |
| Q093 | span | 2 | tasks__configure-pod-container__resize-container-resources__0f7872.md@8632-9382 | 是 | 否 | 2 | 0.50 | 0.39 | 287 | 0.750 |
| Q094 | span | 1 | tasks__debug__debug-cluster__resource-usage-monitoring__2cf070.md@1414-2382 | 否 | 否 | - | 0.00 | 0.00 | 297 | 0.576 |
| Q095 | span | 2 | tasks__administer-cluster__memory-manager__57ca59.md@1068-1905 | 是 | 否 | 2 | 0.50 | 0.39 | 275 | 0.783 |
| Q096 | span | 2 | integrate__redis-data-integration__2.0.0__data-pipelines__prepare-dbs__mongodb__94811e.md@3053-4392 | 是 | 否 | 4 | 0.50 | 0.26 | 268 | 0.685 |
| Q097 | span | 2 | tutorials__kubernetes-basics__explore__explore-intro__88c9e9.md@2100-2601 | 否 | 否 | - | 0.00 | 0.00 | 317 | 0.648 |
| Q098 | span | 2 | tasks__run-application__scale-deployment__6148ba.md@3277-3779 | 是 | 否 | 1 | 0.50 | 0.61 | 297 | 0.661 |
| Q099 | span | 1 | commands__cms.merge__1cb29a.md@809-885 | 否 | 否 | - | 0.00 | 0.00 | 286 | 0.514 |
| Q100 | span | 1 | mw-springboot.md@5518-6206 | 是 | 是 | 1 | 1.00 | 1.00 | 284 | 0.768 |
| Q101 | span | 1 | reference__kubectl__quick-reference__79a090.md@2655-2850 | 否 | 否 | - | 0.00 | 0.00 | 310 | 0.798 |
| Q102 | span | 1 | reference__scheduling__policies__29bcc9.md@0-573 | 是 | 是 | 1 | 1.00 | 1.00 | 317 | 0.827 |
| Q103 | span | 2 | commands__module-load__5afc3e.md@0-693 | 是 | 否 | 4 | 0.50 | 0.26 | 287 | 0.686 |
| Q104 | span | 2 | operate__oss_and_stack__stack-with-enterprise__search__query-performance-factor__00efd0.md@6235-7972 | 是 | 是 | 1 | 1.00 | 0.85 | 305 | 0.702 |
| Q105 | span | 1 | reference__setup-tools__kubeadm__generated__kubeadm_init__kubeadm_init_phase_kubeconfig_admin__5e1d2e.md@219-348 | 否 | 否 | - | 0.00 | 0.00 | 265 | 0.790 |
| Q106 | span | 2 | tutorials__stateful-application__basic-stateful-set__025881.md@6829-7382 | 是 | 否 | 1 | 0.50 | 0.61 | 284 | 0.794 |
| Q107 | span | 1 | develop__reference__sentinel-clients__5e37f0.md@8234-9006 | 是 | 是 | 1 | 1.00 | 1.00 | 301 | 0.749 |
| Q108 | span | 1 | tasks__configure-pod-container__resize-pod-resources__1524ff.md@4747-5284 | 否 | 否 | - | 0.00 | 0.00 | 303 | 0.807 |
| Q109 | span | 1 | operate__oss_and_stack__stack-with-enterprise__deprecated-features__gears-v1__jvm__classes__readers__commandoverrider__ab7b37.md@0-915 | 是 | 是 | 1 | 1.00 | 1.00 | 528 | 0.762 |
| Q110 | span | 2 | setup__best-practices__cluster-large__da85ff.md@409-643 | 是 | 否 | 1 | 0.50 | 0.61 | 351 | 0.729 |
| Q111 | span | 1 | concepts__scheduling-eviction__pod-priority-preemption__5e89c7.md@7849-8664 | 是 | 是 | 1 | 1.00 | 1.00 | 308 | 0.815 |
| Q112 | span | 2 | tasks__run-application__update-deployment-rolling__2ae533.md@3796-4810 | 是 | 否 | 1 | 0.50 | 0.61 | 430 | 0.740 |
| Q113 | span | 1 | redis-key-eviction.md@4382-4713 | 是 | 是 | 5 | 1.00 | 0.39 | 735 | 0.688 |
| Q114 | span | 2 | concepts__workloads__pods__pod-lifecycle__e6dd5c.md@5183-6001 | 是 | 否 | 2 | 0.50 | 0.39 | 346 | 0.734 |
| Q115 | span | 1 | tasks__administer-cluster__namespaces__f6fe1d.md@3987-5298 | 是 | 是 | 5 | 1.00 | 0.39 | 312 | 0.735 |
| Q116 | span | 2 | integrate__redis-data-integration__2.0.0__data-pipelines__prepare-dbs__sql-server__eda7f5.md@31029-32400 | 是 | 否 | 3 | 0.50 | 0.31 | 307 | 0.616 |
| Q117 | span | 2 | reference__access-authn-authz__rbac__822414.md@8478-9855 | 是 | 否 | 1 | 0.50 | 0.61 | 298 | 0.698 |
| Q118 | span | 1 | slow_response.md@542-702 | 否 | 否 | - | 0.00 | 0.00 | 310 | 0.597 |
| Q119 | span | 1 | operate__oss_and_stack__stack-with-enterprise__search__redisearch-2-upgrade__146113.md@1609-2323 | 是 | 是 | 1 | 1.00 | 1.00 | 284 | 0.763 |
| Q120 | span | 1 | concepts__workloads__controllers__job__99db82.md@8908-9928 | 否 | 否 | - | 0.00 | 0.00 | 297 | 0.713 |
| Q121 | span | 1 | 04-deployment__02admintool__d4f594.md@63392-64308 | 是 | 是 | 1 | 1.00 | 1.00 | 272 | 0.649 |
| Q122 | span | 2 | k8s-pod-lifecycle.md@6304-6469 | 是 | 否 | 3 | 0.50 | 0.31 | 364 | 0.673 |
| Q123 | span | 2 | integrate__redis-data-integration__data-pipelines__prepare-dbs__snowflake__e82732.md@11321-12858 | 是 | 否 | 2 | 0.50 | 0.39 | 312 | 0.727 |
| Q124 | span | 2 | k8s-probes.md@1901-3538 | 是 | 否 | 4 | 0.50 | 0.26 | 266 | 0.754 |
| Q125 | span | 2 | tasks__configure-pod-container__configure-gmsa__bab04d.md@7678-8760 | 是 | 是 | 1 | 1.00 | 1.00 | 283 | 0.831 |
| Q126 | span | 2 | cpu_high_usage.md@821-970 | 是 | 是 | 1 | 1.00 | 1.00 | 285 | 0.723 |
| Q127 | span | 2 | slow_response.md@542-702 | 是 | 否 | 4 | 0.50 | 0.26 | 307 | 0.771 |
| Q128 | span | 1 | 02-producer__06message5__b1ad9c.md@5246-6171 | 是 | 是 | 1 | 1.00 | 1.00 | 283 | 0.683 |
| Q129 | span | 2 | reference__setup-tools__kubeadm__generated__kubeadm_upgrade__kubeadm_upgrade_plan__118bf7.md@207-378 | 是 | 否 | 1 | 0.50 | 0.61 | 358 | 0.690 |
| Q130 | span | 2 | concepts__scheduling-eviction__assign-pod-node__2293c7.md@9166-10185 | 是 | 否 | 1 | 0.50 | 0.61 | 284 | 0.767 |

## 无答案题（观察项，暂不判对错）

| qid | 返回条数 | 最高分 | 备注 |
|---|---:|---:|---|
| Q013 | 10 | 0.597 | 无过滤阈值，返回非空不代表误答 |
| Q017 | 10 | 0.636 | 无过滤阈值，返回非空不代表误答 |
| Q025 | 10 | 0.604 | 无过滤阈值，返回非空不代表误答 |

## 说明

- `ref` 口径表示该题仍是旧 `gold_refs`（chunkIndex）判定，尚未回填 span，结果仅供参考；
- 若“缺失偏移的返回分片”大于 0，说明索引里还有旧数据（metadata 无 startIndex/endIndex），需重建索引后再跑；
- 无答案题没有分数阈值，当前只能观察返回条数和最高分，拒答率需在实现阈值过滤后再统计。
