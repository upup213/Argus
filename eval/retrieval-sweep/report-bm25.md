# 检索基线报告（span 覆盖口径）

- 生成时间：2026-12-01 22:45:42
- 评测集：`eval/gold-set-v3.csv`（只跑 dev，holdout 冻结）
- 检索模式：`bm25`
- collection：`biz`，nprobe=16，topK=10
- gold 口径：优先 `gold_spans`（`文件名@起-止`，原文区间），空则回退 `gold_refs`（`文件名#chunkIndex`）
- 命中判定：同文件内 overlap(黄金区间, 分片区间)/len(黄金区间) >= 0.30
- 指标：HitRate@5 命中任一 gold；Recall@5 被覆盖的黄金区间占比；证据完整率@5 全部黄金区间均被覆盖的题占比；MRR@10 首个命中排名倒数；nDCG@5 二值相关

## 汇总

```
评测完成：有效 117 条 / 117 条（dev 可答题）｜span 口径 117 条，ref 回退 0 条
HitRate@5=61.5%  Recall@5=49.1%  证据完整率@5=36.8%  MRR@10=0.493  nDCG@5=0.442
overlap阈值=0.30  缺失偏移的返回分片=0
collection=biz  nprobe=16  topK=10  mode=bm25
```

## 逐题

| qid | 口径 | gold数 | top1 | 命中 | 全覆盖@5 | 首个gold排名 | Recall@5 | nDCG@5 | 最高分 |
|---|---|---:|---|---|---|---:|---:|---:|---:|
| Q001 | span | 1 | disk_high_usage.md@711-778 | 是 | 是 | 4 | 1.00 | 0.43 | 0.000 |
| Q002 | span | 1 | disk_high_usage.md@554-709 | 否 | 否 | - | 0.00 | 0.00 | 0.000 |
| Q004 | span | 1 | cpu_high_usage.md@821-970 | 是 | 是 | 1 | 1.00 | 1.00 | 0.000 |
| Q005 | span | 1 | cpu_high_usage.md@1112-1241 | 是 | 是 | 1 | 1.00 | 1.00 | 0.000 |
| Q007 | span | 1 | memory_high_usage.md@1619-1839 | 是 | 是 | 1 | 1.00 | 1.00 | 0.000 |
| Q008 | span | 1 | service_unavailable.md@1188-1494 | 是 | 是 | 1 | 1.00 | 1.00 | 0.000 |
| Q010 | span | 1 | cpu_high_usage.md@1243-1372 | 是 | 是 | 2 | 1.00 | 0.63 | 0.000 |
| Q011 | span | 1 | disk_high_usage.md@3019-3269 | 否 | 否 | 7 | 0.00 | 0.00 | 0.000 |
| Q014 | span | 1 | memory_high_usage.md@1031-1220 | 是 | 是 | 2 | 1.00 | 0.63 | 0.000 |
| Q016 | span | 1 | cpu_high_usage.md@255-567 | 是 | 是 | 1 | 1.00 | 1.00 | 0.000 |
| Q019 | span | 1 | memory_high_usage.md@1411-1617 | 是 | 是 | 1 | 1.00 | 1.00 | 0.000 |
| Q020 | span | 1 | memory_high_usage.md@1031-1220 | 是 | 是 | 1 | 1.00 | 1.00 | 0.000 |
| Q022 | span | 1 | service_unavailable.md@1496-1758 | 是 | 是 | 4 | 1.00 | 0.43 | 0.000 |
| Q023 | span | 1 | service_unavailable.md@906-1186 | 是 | 是 | 1 | 1.00 | 1.00 | 0.000 |
| Q026 | span | 1 | slow_response.md@1441-1706 | 是 | 是 | 1 | 1.00 | 1.00 | 0.000 |
| Q028 | span | 1 | slow_response.md@1168-1439 | 是 | 是 | 1 | 1.00 | 1.00 | 0.000 |
| Q029 | span | 1 | slow_response.md@1708-1967 | 是 | 是 | 1 | 1.00 | 1.00 | 0.000 |
| Q031 | span | 1 | disk_high_usage.md@1932-2292 | 否 | 否 | - | 0.00 | 0.00 | 0.000 |
| Q032 | span | 1 | slow_response.md@872-1166 | 是 | 是 | 1 | 1.00 | 1.00 | 0.000 |
| Q033 | span | 1 | cpu_high_usage.md@821-970 | 是 | 是 | 1 | 1.00 | 1.00 | 0.000 |
| Q034 | span | 1 | tutorials__configuration__pod-sidecar-containers__e8da24.md@1588-1907 | 否 | 否 | 9 | 0.00 | 0.00 | 0.000 |
| Q035 | span | 1 | slow_response.md@1708-1967 | 是 | 是 | 2 | 1.00 | 0.63 | 0.000 |
| Q036 | span | 2 | integrate__redis-data-integration__1.19.1__data-pipelines__prepare-dbs__snowflake__75034c.md@10811-12348 | 是 | 否 | 3 | 0.50 | 0.31 | 0.000 |
| Q037 | span | 1 | concepts__architecture__nodes__79f7e9.md@5284-6034 | 是 | 是 | 1 | 1.00 | 1.00 | 0.000 |
| Q038 | span | 2 | tutorials__services__source-ip__d7b222.md@3523-3753 | 否 | 否 | - | 0.00 | 0.00 | 0.000 |
| Q039 | span | 1 | reference__node__kubelet-pods-api__6806e3.md@709-1631 | 是 | 是 | 1 | 1.00 | 1.00 | 0.000 |
| Q040 | span | 1 | ops-change-process.md@2105-2908 | 是 | 是 | 1 | 1.00 | 1.00 | 0.000 |
| Q041 | span | 1 | 10-connect__03RocketMQ Connect Quick Start__2c7688.md@3006-3769 | 是 | 是 | 1 | 1.00 | 1.00 | 0.000 |
| Q042 | span | 1 | assets-dependency-topology.md@78-1266 | 是 | 是 | 1 | 1.00 | 1.00 | 0.000 |
| Q043 | span | 1 | integrate__redis-data-integration__2.0.0__data-pipelines__prepare-dbs__aws-aurora-rds__aws-rds-sqlserver__e413a4.md@0-806 | 是 | 是 | 1 | 1.00 | 1.00 | 0.000 |
| Q044 | span | 2 | concepts__containers__images__65f713.md@2086-2246 | 否 | 否 | - | 0.00 | 0.00 | 0.000 |
| Q045 | span | 1 | concepts__security__rbac-good-practices__f77719.md@2777-3459 | 是 | 是 | 3 | 1.00 | 0.50 | 0.000 |
| Q046 | span | 2 | operate__oss_and_stack__install__archive__install-stack__mac-os__7de89e.md@961-1675 | 否 | 否 | - | 0.00 | 0.00 | 0.000 |
| Q047 | span | 1 | 10-connect__04RocketMQ Connect In Action1__239779.md@588-1311 | 是 | 是 | 1 | 1.00 | 1.00 | 0.000 |
| Q048 | span | 1 | reference__config-api__kubelet-config.v1__fabe73.md@7678-7987 | 否 | 否 | - | 0.00 | 0.00 | 0.000 |
| Q049 | span | 2 | disk_high_usage.md@791-1259 | 是 | 否 | 1 | 0.50 | 0.61 | 0.000 |
| Q050 | span | 1 | 01-quickstart__04quickstartWithHelmInKubernetes__f76e06.md@715-1604 | 是 | 是 | 1 | 1.00 | 1.00 | 0.000 |
| Q051 | span | 2 | 01-quickstart__02quickstartWithDocker__db87f9.md@718-915 | 否 | 否 | - | 0.00 | 0.00 | 0.000 |
| Q052 | span | 2 | redis-persistence.md@5480-5801 | 是 | 否 | 3 | 0.50 | 0.31 | 0.000 |
| Q053 | span | 1 | 04-deployment__04Exporter__fddb92.md@26321-27037 | 是 | 是 | 1 | 1.00 | 1.00 | 0.000 |
| Q054 | span | 2 | memory_high_usage.md@799-1029 | 是 | 否 | 3 | 0.50 | 0.31 | 0.000 |
| Q055 | span | 1 | concepts__overview__working-with-objects__annotations__bd1e24.md@1992-2147 | 是 | 是 | 2 | 1.00 | 0.63 | 0.000 |
| Q056 | span | 2 | integrate__redis-data-integration__1.19.1__data-pipelines__prepare-dbs__oracle__67a766.md@39601-41232 | 否 | 否 | - | 0.00 | 0.00 | 0.000 |
| Q057 | span | 2 | redis-persistence.md@5927-6245 | 是 | 否 | 1 | 0.50 | 0.61 | 0.000 |
| Q058 | span | 1 | assets-server-inventory.md@1931-3121 | 是 | 是 | 1 | 1.00 | 1.00 | 0.000 |
| Q059 | span | 2 | integrate__redis-data-integration__1.19.1__data-pipelines__prepare-dbs__mongodb__6e9e30.md@3051-4390 | 是 | 否 | 2 | 0.50 | 0.39 | 0.000 |
| Q060 | span | 2 | tasks__job__job-with-pod-to-pod-communication__4501c7.md@1328-2881 | 是 | 否 | 1 | 0.50 | 0.61 | 0.000 |
| Q061 | span | 1 | k8s-probes.md@777-1965 | 否 | 否 | - | 0.00 | 0.00 | 0.000 |
| Q062 | span | 1 | tasks__debug__debug-application__debug-init-containers__97383d.md@2090-2446 | 否 | 否 | 10 | 0.00 | 0.00 | 0.000 |
| Q063 | span | 2 | integrate__redis-data-integration__1.19.1__data-pipelines__prepare-dbs__sql-server__f17ca9.md@30325-31690 | 是 | 否 | 1 | 0.50 | 0.61 | 0.000 |
| Q064 | span | 2 | tutorials__cluster-management__install-use-dra__28321f.md@3794-4820 | 是 | 否 | 1 | 0.50 | 0.61 | 0.000 |
| Q065 | span | 2 | setup__production-environment__tools__kubeadm__create-cluster-kubeadm__30693a.md@3691-4418 | 否 | 否 | - | 0.00 | 0.00 | 0.000 |
| Q066 | span | 1 | setup__production-environment__tools__kubeadm__control-plane-flags__e33ee4.md@4405-4630 | 否 | 否 | - | 0.00 | 0.00 | 0.000 |
| Q067 | span | 2 | service_unavailable.md@1188-1494 | 是 | 否 | 1 | 0.50 | 0.61 | 0.000 |
| Q068 | span | 2 | tasks__extend-kubernetes__configure-multiple-schedulers__98c1bb.md@4706-5229 | 否 | 否 | - | 0.00 | 0.00 | 0.000 |
| Q069 | span | 1 | disk_high_usage.md@791-1259 | 否 | 否 | - | 0.00 | 0.00 | 0.000 |
| Q070 | span | 1 | operate__oss_and_stack__stack-with-enterprise__timeseries__config__79bf6d.md@170-848 | 是 | 是 | 1 | 1.00 | 1.00 | 0.000 |
| Q071 | span | 1 | 05-bestPractice__04access__82f128.md@153-477 | 否 | 否 | 9 | 0.00 | 0.00 | 0.000 |
| Q072 | span | 2 | reference__kubernetes-api__service-resources__ingress-v1__4656c6.md@3873-4870 | 是 | 否 | 3 | 0.50 | 0.31 | 0.000 |
| Q073 | span | 2 | reference__kubernetes-api__common-parameters__common-parameters__6cca90.md@1224-1294 | 是 | 否 | 3 | 0.50 | 0.31 | 0.000 |
| Q074 | span | 2 | integrate__redis-data-integration__1.19.1__data-pipelines__prepare-dbs__mongodb__6e9e30.md@3051-4390 | 是 | 是 | 1 | 1.00 | 0.85 | 0.000 |
| Q075 | span | 1 | reference__config-api__kubelet-config.v1__fabe73.md@3528-4574 | 否 | 否 | - | 0.00 | 0.00 | 0.000 |
| Q076 | span | 1 | 01-quickstart__01quickstart__ca7dc9.md@1610-2014 | 是 | 是 | 4 | 1.00 | 0.43 | 0.000 |
| Q077 | span | 1 | setup__production-environment__tools__kubeadm__troubleshooting-kubeadm__d5592b.md@13435-13645 | 否 | 否 | - | 0.00 | 0.00 | 0.000 |
| Q078 | span | 1 | concepts__overview__kubectl__9b5c6b.md@953-1529 | 否 | 否 | - | 0.00 | 0.00 | 0.000 |
| Q079 | span | 2 | tutorials__kubernetes-basics__deploy-app__deploy-intro__e2f6e7.md@2035-2439 | 否 | 否 | - | 0.00 | 0.00 | 0.000 |
| Q080 | span | 1 | tutorials__services__connect-applications-service__db60ef.md@11149-12645 | 否 | 否 | 10 | 0.00 | 0.00 | 0.000 |
| Q081 | span | 2 | ops-error-codes.md@47229-48528 | 否 | 否 | - | 0.00 | 0.00 | 0.000 |
| Q082 | span | 1 | reference__setup-tools__kubeadm__implementation-details__fe6fe6.md@7432-8570 | 否 | 否 | - | 0.00 | 0.00 | 0.000 |
| Q083 | span | 1 | tasks__administer-cluster__kubeadm__kubeadm-certs__da6aa8.md@14369-15335 | 是 | 是 | 3 | 1.00 | 0.50 | 0.000 |
| Q084 | span | 2 | ops-oncall-escalation.md@1120-2157 | 是 | 否 | 1 | 0.50 | 0.61 | 0.000 |
| Q085 | span | 1 | tasks__configure-pod-container__static-pod__f12300.md@3213-3390 | 否 | 否 | - | 0.00 | 0.00 | 0.000 |
| Q086 | span | 2 | operate__oss_and_stack__stack-with-enterprise__deprecated-features__gears-v1__python__install__5b036b.md@1482-1658 | 是 | 否 | 1 | 0.50 | 0.61 | 0.000 |
| Q087 | span | 1 | ops-incident-postmortems.md@5911-6705 | 是 | 是 | 1 | 1.00 | 1.00 | 0.000 |
| Q088 | span | 1 | reference__access-authn-authz__extensible-admission-controllers__2b8888.md@30563-31481 | 否 | 否 | - | 0.00 | 0.00 | 0.000 |
| Q089 | span | 1 | assets-service-registry.md@1055-2221 | 否 | 否 | - | 0.00 | 0.00 | 0.000 |
| Q090 | span | 1 | tasks__extend-kubernetes__configure-multiple-schedulers__98c1bb.md@2782-3282 | 否 | 否 | - | 0.00 | 0.00 | 0.000 |
| Q091 | span | 1 | reference__config-api__kubelet-credentialprovider.v1__758446.md@4344-5065 | 否 | 否 | - | 0.00 | 0.00 | 0.000 |
| Q092 | span | 1 | 05-bestPractice__01bestpractice__d521dc.md@6715-8303 | 否 | 否 | - | 0.00 | 0.00 | 0.000 |
| Q093 | span | 2 | tasks__configure-pod-container__resize-container-resources__0f7872.md@8632-9382 | 是 | 否 | 4 | 0.50 | 0.26 | 0.000 |
| Q094 | span | 1 | reference__kubectl__kuberc__e74979.md@712-1430 | 否 | 否 | - | 0.00 | 0.00 | 0.000 |
| Q095 | span | 2 | tasks__administer-cluster__memory-manager__57ca59.md@1068-1905 | 是 | 否 | 2 | 0.50 | 0.39 | 0.000 |
| Q096 | span | 2 | integrate__redis-data-integration__1.19.1__data-pipelines__prepare-dbs__mongodb__6e9e30.md@3051-4390 | 是 | 否 | 3 | 0.50 | 0.31 | 0.000 |
| Q097 | span | 2 | tutorials__stateful-application__basic-stateful-set__025881.md@24035-25124 | 否 | 否 | - | 0.00 | 0.00 | 0.000 |
| Q098 | span | 2 | tasks__run-application__scale-deployment__6148ba.md@3277-3779 | 是 | 否 | 1 | 0.50 | 0.61 | 0.000 |
| Q099 | span | 1 | tasks__configure-pod-container__configure-liveness-readiness-startup-probes__a9cf3e.md@305-1427 | 否 | 否 | - | 0.00 | 0.00 | 0.000 |
| Q100 | span | 1 | ops-error-codes.md@8253-8406 | 是 | 是 | 2 | 1.00 | 0.63 | 0.000 |
| Q101 | span | 1 | tasks__configure-pod-container__configure-runasusername__9873dd.md@1279-2192 | 否 | 否 | - | 0.00 | 0.00 | 0.000 |
| Q102 | span | 1 | reference__scheduling__policies__29bcc9.md@0-573 | 是 | 是 | 1 | 1.00 | 1.00 | 0.000 |
| Q103 | span | 2 | operate__oss_and_stack__stack-with-enterprise__deprecated-features__graph__graph-quickstart__b04854.md@195-741 | 是 | 否 | 1 | 0.50 | 0.61 | 0.000 |
| Q104 | span | 2 | operate__oss_and_stack__stack-with-enterprise__search__query-performance-factor__00efd0.md@6235-7972 | 是 | 否 | 1 | 0.50 | 0.61 | 0.000 |
| Q105 | span | 1 | tasks__administer-cluster__kubeadm__kubeadm-certs__da6aa8.md@14369-15335 | 否 | 否 | - | 0.00 | 0.00 | 0.000 |
| Q106 | span | 2 | tutorials__stateful-application__basic-stateful-set__025881.md@6829-7382 | 是 | 否 | 1 | 0.50 | 0.61 | 0.000 |
| Q107 | span | 1 | develop__reference__sentinel-clients__5e37f0.md@8234-9006 | 是 | 是 | 1 | 1.00 | 1.00 | 0.000 |
| Q108 | span | 1 | tasks__administer-cluster__quota-api-object__c68aff.md@3026-3702 | 否 | 否 | - | 0.00 | 0.00 | 0.000 |
| Q109 | span | 1 | operate__oss_and_stack__stack-with-enterprise__deprecated-features__gears-v1__jvm__classes__readers__commandoverrider__ab7b37.md@0-915 | 是 | 是 | 1 | 1.00 | 1.00 | 0.000 |
| Q110 | span | 2 | tasks__administer-cluster__reserve-compute-resources__0c8ebf.md@0-448 | 是 | 否 | 5 | 0.50 | 0.24 | 0.000 |
| Q111 | span | 1 | concepts__scheduling-eviction__pod-priority-preemption__5e89c7.md@7849-8664 | 是 | 是 | 1 | 1.00 | 1.00 | 0.000 |
| Q112 | span | 2 | tutorials__kubernetes-basics__scale__scale-intro__94f92e.md@1544-2029 | 否 | 否 | - | 0.00 | 0.00 | 0.000 |
| Q113 | span | 1 | redis-key-eviction.md@4382-4713 | 否 | 否 | - | 0.00 | 0.00 | 0.000 |
| Q114 | span | 2 | reference__kubectl__quick-reference__79a090.md@5461-5549 | 是 | 否 | 3 | 0.50 | 0.31 | 0.000 |
| Q115 | span | 1 | concepts__services-networking__dns-pod-service__9ad22f.md@431-1199 | 否 | 否 | - | 0.00 | 0.00 | 0.000 |
| Q116 | span | 2 | reference__access-authn-authz__validating-admission-policy__2e30e8.md@2178-2888 | 否 | 否 | 9 | 0.00 | 0.00 | 0.000 |
| Q117 | span | 2 | reference__access-authn-authz__rbac__822414.md@8478-9855 | 是 | 否 | 1 | 0.50 | 0.61 | 0.000 |
| Q118 | span | 1 | slow_response.md@872-1166 | 否 | 否 | - | 0.00 | 0.00 | 0.000 |
| Q119 | span | 1 | tasks__administer-cluster__kubeadm__kubeadm-upgrade__d8e428.md@0-959 | 否 | 否 | - | 0.00 | 0.00 | 0.000 |
| Q120 | span | 1 | concepts__workloads__controllers__job__99db82.md@8908-9928 | 否 | 否 | - | 0.00 | 0.00 | 0.000 |
| Q121 | span | 1 | reference__kubectl__docker-cli-to-kubectl__e17c70.md@3962-4822 | 否 | 否 | 6 | 0.00 | 0.00 | 0.000 |
| Q122 | span | 2 | tasks__configure-pod-container__attach-handler-lifecycle-event__6b8b45.md@1091-1716 | 是 | 否 | 5 | 0.50 | 0.24 | 0.000 |
| Q123 | span | 2 | integrate__redis-data-integration__1.19.1__data-pipelines__prepare-dbs__snowflake__75034c.md@10811-12348 | 是 | 否 | 2 | 0.50 | 0.39 | 0.000 |
| Q124 | span | 2 | k8s-probes.md@1901-3538 | 否 | 否 | 7 | 0.00 | 0.00 | 0.000 |
| Q125 | span | 2 | tasks__configure-pod-container__configure-gmsa__bab04d.md@5442-7020 | 是 | 是 | 1 | 1.00 | 1.00 | 0.000 |
| Q126 | span | 2 | cpu_high_usage.md@821-970 | 是 | 是 | 1 | 1.00 | 0.92 | 0.000 |
| Q127 | span | 2 | service_unavailable.md@2664-2771 | 是 | 否 | 3 | 0.50 | 0.31 | 0.000 |
| Q128 | span | 1 | 02-producer__06message5__b1ad9c.md@5246-6171 | 是 | 是 | 1 | 1.00 | 1.00 | 0.000 |
| Q129 | span | 2 | reference__setup-tools__kubeadm__generated__kubeadm_upgrade__kubeadm_upgrade_plan__118bf7.md@207-378 | 是 | 否 | 1 | 0.50 | 0.61 | 0.000 |
| Q130 | span | 2 | concepts__scheduling-eviction__assign-pod-node__2293c7.md@9166-10185 | 是 | 否 | 1 | 0.50 | 0.61 | 0.000 |

## 无答案题（观察项，暂不判对错）

| qid | 返回条数 | 最高分 | 备注 |
|---|---:|---:|---|
| Q013 | 10 | 0.000 | 无过滤阈值，返回非空不代表误答 |
| Q017 | 10 | 0.000 | 无过滤阈值，返回非空不代表误答 |
| Q025 | 10 | 0.000 | 无过滤阈值，返回非空不代表误答 |

## 说明

- `ref` 口径表示该题仍是旧 `gold_refs`（chunkIndex）判定，尚未回填 span，结果仅供参考；
- 若“缺失偏移的返回分片”大于 0，说明索引里还有旧数据（metadata 无 startIndex/endIndex），需重建索引后再跑；
- 无答案题没有分数阈值，当前只能观察返回条数和最高分，拒答率需在实现阈值过滤后再统计。
