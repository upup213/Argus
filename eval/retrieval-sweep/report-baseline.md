# 检索基线报告（span 覆盖口径）

- 生成时间：2026-12-01 23:31:11
- 评测集：`eval/gold-set-v3.csv`（只跑 dev，holdout 冻结）
- 检索模式：`vector`
- collection：`biz`，nprobe=4，topK=10
- gold 口径：优先 `gold_spans`（`文件名@起-止`，原文区间），空则回退 `gold_refs`（`文件名#chunkIndex`）
- 命中判定：同文件内 overlap(黄金区间, 分片区间)/len(黄金区间) >= 0.30
- 指标：HitRate@5 命中任一 gold；Recall@5 被覆盖的黄金区间占比；证据完整率@5 全部黄金区间均被覆盖的题占比；MRR@10 首个命中排名倒数；nDCG@5 二值相关

## 汇总

```
评测完成：有效 117 条 / 117 条（dev 可答题）｜span 口径 117 条，ref 回退 0 条
HitRate@5=73.5%  Recall@5=62.4%  证据完整率@5=51.3%  MRR@10=0.568  nDCG@5=0.542
检索耗时 P50=255ms  P95=385ms（含查询向量化）
overlap阈值=0.30  缺失偏移的返回分片=0
collection=biz  nprobe=4  topK=10  mode=vector
```

## 逐题

| qid | 口径 | gold数 | top1 | 命中 | 全覆盖@5 | 首个gold排名 | Recall@5 | nDCG@5 | 耗时ms | 最高分 |
|---|---|---:|---|---|---|---:|---:|---:|---:|---:|
| Q001 | span | 1 | disk_high_usage.md@791-1259 | 是 | 是 | 1 | 1.00 | 1.00 | 1812 | 0.736 |
| Q002 | span | 1 | disk_high_usage.md@554-709 | 否 | 否 | - | 0.00 | 0.00 | 236 | 0.765 |
| Q004 | span | 1 | cpu_high_usage.md@821-970 | 是 | 是 | 1 | 1.00 | 1.00 | 238 | 0.805 |
| Q005 | span | 1 | cpu_high_usage.md@1112-1241 | 是 | 是 | 1 | 1.00 | 1.00 | 357 | 0.813 |
| Q007 | span | 1 | memory_high_usage.md@1619-1839 | 是 | 是 | 1 | 1.00 | 1.00 | 248 | 0.771 |
| Q008 | span | 1 | service_unavailable.md@1188-1494 | 是 | 是 | 1 | 1.00 | 1.00 | 283 | 0.741 |
| Q010 | span | 1 | slow_response.md@872-1166 | 是 | 是 | 1 | 1.00 | 1.00 | 244 | 0.804 |
| Q011 | span | 1 | disk_high_usage.md@791-1259 | 是 | 是 | 1 | 1.00 | 1.00 | 257 | 0.779 |
| Q014 | span | 1 | cpu_high_usage.md@972-1110 | 是 | 是 | 1 | 1.00 | 1.00 | 234 | 0.831 |
| Q016 | span | 1 | cpu_high_usage.md@255-567 | 是 | 是 | 1 | 1.00 | 1.00 | 248 | 0.783 |
| Q019 | span | 1 | memory_high_usage.md@1411-1617 | 是 | 是 | 1 | 1.00 | 1.00 | 307 | 0.766 |
| Q020 | span | 1 | memory_high_usage.md@1031-1220 | 是 | 是 | 1 | 1.00 | 1.00 | 279 | 0.779 |
| Q022 | span | 1 | service_unavailable.md@1760-2004 | 是 | 是 | 1 | 1.00 | 1.00 | 257 | 0.752 |
| Q023 | span | 1 | service_unavailable.md@906-1186 | 是 | 是 | 1 | 1.00 | 1.00 | 231 | 0.747 |
| Q026 | span | 1 | cpu_high_usage.md@1243-1372 | 是 | 是 | 3 | 1.00 | 0.50 | 264 | 0.729 |
| Q028 | span | 1 | slow_response.md@1168-1439 | 是 | 是 | 1 | 1.00 | 1.00 | 233 | 0.785 |
| Q029 | span | 1 | slow_response.md@1708-1967 | 是 | 是 | 1 | 1.00 | 1.00 | 252 | 0.774 |
| Q031 | span | 1 | disk_high_usage.md@4392-4535 | 是 | 是 | 2 | 1.00 | 0.63 | 283 | 0.702 |
| Q032 | span | 1 | slow_response.md@872-1166 | 是 | 是 | 1 | 1.00 | 1.00 | 291 | 0.781 |
| Q033 | span | 1 | cpu_high_usage.md@821-970 | 是 | 是 | 1 | 1.00 | 1.00 | 256 | 0.772 |
| Q034 | span | 1 | cpu_high_usage.md@972-1110 | 是 | 是 | 2 | 1.00 | 0.63 | 239 | 0.704 |
| Q035 | span | 1 | slow_response.md@1708-1967 | 是 | 是 | 2 | 1.00 | 0.63 | 256 | 0.800 |
| Q036 | span | 2 | integrate__redis-data-integration__data-pipelines__prepare-dbs__snowflake__e82732.md@11321-12858 | 是 | 否 | 1 | 0.50 | 0.61 | 264 | 0.751 |
| Q037 | span | 1 | concepts__architecture__nodes__79f7e9.md@5284-6034 | 是 | 是 | 1 | 1.00 | 1.00 | 248 | 0.749 |
| Q038 | span | 2 | develop__reference__errors__common__crossslot__c9704f.md@0-579 | 否 | 否 | 7 | 0.00 | 0.00 | 278 | 0.722 |
| Q039 | span | 1 | reference__node__kubelet-pods-api__6806e3.md@709-1631 | 是 | 是 | 1 | 1.00 | 1.00 | 251 | 0.782 |
| Q040 | span | 1 | ops-change-process.md@2105-2908 | 是 | 是 | 1 | 1.00 | 1.00 | 269 | 0.748 |
| Q041 | span | 1 | 10-connect__03RocketMQ Connect Quick Start__2c7688.md@3006-3769 | 是 | 是 | 1 | 1.00 | 1.00 | 265 | 0.739 |
| Q042 | span | 1 | assets-dependency-topology.md@78-1266 | 是 | 是 | 1 | 1.00 | 1.00 | 266 | 0.788 |
| Q043 | span | 1 | integrate__redis-data-integration__data-pipelines__prepare-dbs__aws-aurora-rds__aws-rds-sqlserver__647c2a.md@0-800 | 是 | 是 | 2 | 1.00 | 0.63 | 231 | 0.814 |
| Q044 | span | 2 | reference__access-authn-authz__admission-controllers__6eb3df.md@12000-12211 | 是 | 否 | 5 | 0.50 | 0.24 | 385 | 0.778 |
| Q045 | span | 1 | concepts__security__secrets-good-practices__42c638.md@521-1324 | 是 | 是 | 2 | 1.00 | 0.63 | 233 | 0.798 |
| Q046 | span | 2 | operate__oss_and_stack__install__install-stack__homebrew__c9a4f0.md@4157-5222 | 否 | 否 | - | 0.00 | 0.00 | 249 | 0.742 |
| Q047 | span | 1 | 10-connect__04RocketMQ Connect In Action1__239779.md@588-1311 | 是 | 是 | 1 | 1.00 | 1.00 | 271 | 0.878 |
| Q048 | span | 1 | commands__eval__b07b1a.md@2786-2942 | 否 | 否 | - | 0.00 | 0.00 | 230 | 0.597 |
| Q049 | span | 2 | disk_high_usage.md@791-1259 | 是 | 是 | 1 | 1.00 | 0.85 | 254 | 0.779 |
| Q050 | span | 1 | 01-quickstart__04quickstartWithHelmInKubernetes__f76e06.md@715-1604 | 是 | 是 | 1 | 1.00 | 1.00 | 255 | 0.811 |
| Q051 | span | 2 | k8s-debug-running-pod.md@9730-9928 | 否 | 否 | - | 0.00 | 0.00 | 237 | 0.694 |
| Q052 | span | 2 | redis-persistence.md@5480-5801 | 是 | 否 | 3 | 0.50 | 0.31 | 271 | 0.847 |
| Q053 | span | 1 | 04-deployment__04Exporter__fddb92.md@26321-27037 | 是 | 是 | 1 | 1.00 | 1.00 | 244 | 0.851 |
| Q054 | span | 2 | mw-springboot.md@1809-2037 | 否 | 否 | - | 0.00 | 0.00 | 237 | 0.701 |
| Q055 | span | 1 | concepts__overview__working-with-objects__annotations__bd1e24.md@245-944 | 是 | 是 | 1 | 1.00 | 1.00 | 243 | 0.732 |
| Q056 | span | 2 | integrate__redis-data-integration__2.0.0__data-pipelines__prepare-dbs__oracle__233b04.md@48881-49440 | 是 | 否 | 1 | 0.50 | 0.61 | 263 | 0.675 |
| Q057 | span | 2 | redis-persistence.md@5927-6245 | 是 | 否 | 1 | 0.50 | 0.61 | 242 | 0.845 |
| Q058 | span | 1 | assets-server-inventory.md@1931-3121 | 是 | 是 | 1 | 1.00 | 1.00 | 237 | 0.741 |
| Q059 | span | 2 | integrate__redis-data-integration__cdc-offsets-and-retention__cb6d0f.md@0-1065 | 否 | 否 | - | 0.00 | 0.00 | 305 | 0.697 |
| Q060 | span | 2 | tasks__job__job-with-pod-to-pod-communication__4501c7.md@1328-2881 | 是 | 是 | 1 | 1.00 | 0.88 | 338 | 0.783 |
| Q061 | span | 1 | commands__exists__0f5d27.md@652-770 | 否 | 否 | - | 0.00 | 0.00 | 240 | 0.685 |
| Q062 | span | 1 | tasks__debug__debug-application__debug-init-containers__97383d.md@525-814 | 否 | 否 | 6 | 0.00 | 0.00 | 276 | 0.784 |
| Q063 | span | 2 | integrate__redis-data-integration__2.0.0__data-pipelines__prepare-dbs__sql-server__eda7f5.md@31029-32400 | 是 | 否 | 3 | 0.50 | 0.31 | 264 | 0.638 |
| Q064 | span | 2 | tutorials__cluster-management__install-use-dra__28321f.md@3794-4820 | 是 | 否 | 1 | 0.50 | 0.61 | 238 | 0.769 |
| Q065 | span | 2 | setup__production-environment__tools__kubeadm__troubleshooting-kubeadm__d5592b.md@2007-2426 | 否 | 否 | - | 0.00 | 0.00 | 265 | 0.767 |
| Q066 | span | 1 | integrate__redis-data-integration__2.0.0__reference__cli__redis-di-scaffold__7c9440.md@1877-1980 | 否 | 否 | - | 0.00 | 0.00 | 223 | 0.788 |
| Q067 | span | 2 | service_unavailable.md@1188-1494 | 是 | 否 | 1 | 0.50 | 0.61 | 271 | 0.768 |
| Q068 | span | 2 | tasks__configure-pod-container__assign-cpu-resource__95348e.md@2084-2231 | 否 | 否 | - | 0.00 | 0.00 | 223 | 0.697 |
| Q069 | span | 1 | integrate__redis-data-integration__2.0.0__observability__4a1ddf.md@28610-29447 | 是 | 是 | 2 | 1.00 | 0.63 | 284 | 0.718 |
| Q070 | span | 1 | operate__oss_and_stack__stack-with-enterprise__timeseries__config__79bf6d.md@170-848 | 是 | 是 | 1 | 1.00 | 1.00 | 226 | 0.780 |
| Q071 | span | 1 | 12-security__01security__c71225.md@467-784 | 是 | 是 | 1 | 1.00 | 1.00 | 245 | 0.840 |
| Q072 | span | 2 | concepts__services-networking__ingress__645b96.md@7189-7300 | 否 | 否 | - | 0.00 | 0.00 | 260 | 0.719 |
| Q073 | span | 2 | commands__hrandfield__ffa507.md@1408-2095 | 是 | 否 | 4 | 0.50 | 0.26 | 325 | 0.749 |
| Q074 | span | 2 | integrate__redis-data-integration__cdc-offsets-and-retention__cb6d0f.md@12391-13987 | 是 | 否 | 4 | 0.50 | 0.26 | 303 | 0.712 |
| Q075 | span | 1 | tasks__administer-cluster__kubelet-credential-provider__bcd07b.md@564-1065 | 是 | 是 | 3 | 1.00 | 0.50 | 229 | 0.766 |
| Q076 | span | 1 | 05-bestPractice__01bestpractice__d521dc.md@2321-3167 | 是 | 是 | 2 | 1.00 | 0.63 | 254 | 0.837 |
| Q077 | span | 1 | reference__setup-tools__kubeadm__kubeadm-reset__186a65.md@1863-2408 | 否 | 否 | - | 0.00 | 0.00 | 258 | 0.781 |
| Q078 | span | 1 | reference__kubectl__generated__kubectl_config__kubectl_config_set-credentials__1c26fe.md@204-839 | 否 | 否 | - | 0.00 | 0.00 | 248 | 0.760 |
| Q079 | span | 2 | commands__cluster-forget__17056b.md@0-1279 | 是 | 否 | 5 | 0.50 | 0.24 | 248 | 0.731 |
| Q080 | span | 1 | tasks__access-application-cluster__create-external-load-balancer__f10818.md@1274-2244 | 是 | 是 | 1 | 1.00 | 1.00 | 268 | 0.796 |
| Q081 | span | 2 | service_unavailable.md@1188-1494 | 是 | 否 | 2 | 0.50 | 0.39 | 250 | 0.593 |
| Q082 | span | 1 | reference__config-api__kubeadm-config.v1beta4__2df99d.md@2228-3782 | 否 | 否 | - | 0.00 | 0.00 | 221 | 0.775 |
| Q083 | span | 1 | reference__setup-tools__kubeadm__generated__kubeadm_certs__kubeadm_certs_renew_etcd-peer__118699.md@214-528 | 是 | 是 | 4 | 1.00 | 0.43 | 240 | 0.829 |
| Q084 | span | 2 | ops-alert-rules.md@78-868 | 是 | 否 | 3 | 0.50 | 0.31 | 225 | 0.630 |
| Q085 | span | 1 | integrate__redis-data-integration__1.19.1__reference__cli__redis-di-deploy__843127.md@486-615 | 是 | 是 | 4 | 1.00 | 0.43 | 229 | 0.798 |
| Q086 | span | 2 | operate__oss_and_stack__stack-with-enterprise__deprecated-features__gears-v1__python__install__5b036b.md@1482-1658 | 是 | 否 | 1 | 0.50 | 0.61 | 275 | 0.843 |
| Q087 | span | 1 | ops-incident-postmortems.md@4626-5975 | 是 | 是 | 3 | 1.00 | 0.50 | 228 | 0.771 |
| Q088 | span | 1 | integrate__redis-data-integration__1.19.1__faq__35e8b4.md@1569-2033 | 否 | 否 | 6 | 0.00 | 0.00 | 252 | 0.668 |
| Q089 | span | 1 | assets-service-registry.md@1055-2221 | 是 | 是 | 2 | 1.00 | 0.63 | 342 | 0.679 |
| Q090 | span | 1 | reference__command-line-tools-reference__kubelet__aae2f0.md@177-722 | 是 | 是 | 1 | 1.00 | 1.00 | 281 | 0.747 |
| Q091 | span | 1 | develop__reference__errors__common__wrongpass__b3cdd5.md@0-519 | 否 | 否 | - | 0.00 | 0.00 | 952 | 0.755 |
| Q092 | span | 1 | operate__oss_and_stack__management__replication__3dca20.md@18072-18420 | 是 | 是 | 2 | 1.00 | 0.63 | 271 | 0.706 |
| Q093 | span | 2 | tasks__configure-pod-container__resize-container-resources__0f7872.md@8632-9382 | 是 | 否 | 4 | 0.50 | 0.26 | 230 | 0.750 |
| Q094 | span | 1 | reference__instrumentation__understand-psi-metrics__67b19c.md@7345-7425 | 否 | 否 | - | 0.00 | 0.00 | 244 | 0.664 |
| Q095 | span | 2 | tasks__administer-cluster__memory-manager__57ca59.md@1068-1905 | 是 | 否 | 3 | 0.50 | 0.31 | 567 | 0.783 |
| Q096 | span | 2 | integrate__redis-data-integration__cdc-offsets-and-retention__cb6d0f.md@12391-13987 | 是 | 否 | 3 | 0.50 | 0.31 | 245 | 0.692 |
| Q097 | span | 2 | tasks__debug__debug-application__debug-running-pod__037c9c.md@3977-5358 | 否 | 否 | - | 0.00 | 0.00 | 274 | 0.766 |
| Q098 | span | 2 | concepts__workloads__controllers__deployment__b3699e.md@16687-16786 | 否 | 否 | - | 0.00 | 0.00 | 261 | 0.734 |
| Q099 | span | 1 | 11-contributionGuide__03pull-request__5a5147.md@2733-4124 | 否 | 否 | - | 0.00 | 0.00 | 248 | 0.551 |
| Q100 | span | 1 | mw-springboot.md@5518-6206 | 是 | 是 | 1 | 1.00 | 1.00 | 256 | 0.768 |
| Q101 | span | 1 | reference__kubectl__generated__kubectl_config__kubectl_config_delete-user__4b8668.md@200-355 | 否 | 否 | - | 0.00 | 0.00 | 384 | 0.844 |
| Q102 | span | 1 | reference__scheduling__policies__29bcc9.md@0-573 | 是 | 是 | 1 | 1.00 | 1.00 | 243 | 0.827 |
| Q103 | span | 2 | develop__reference__modules__modules-api-ref__27c7b6.md@0-146 | 否 | 否 | - | 0.00 | 0.00 | 241 | 0.693 |
| Q104 | span | 2 | operate__oss_and_stack__stack-with-enterprise__search__query-performance-factor__00efd0.md@0-924 | 否 | 否 | 6 | 0.00 | 0.00 | 276 | 0.746 |
| Q105 | span | 1 | reference__setup-tools__kubeadm__implementation-details__fe6fe6.md@8506-8596 | 否 | 否 | - | 0.00 | 0.00 | 533 | 0.802 |
| Q106 | span | 2 | tutorials__stateful-application__basic-stateful-set__025881.md@6829-7382 | 是 | 否 | 1 | 0.50 | 0.61 | 275 | 0.794 |
| Q107 | span | 1 | develop__reference__sentinel-clients__5e37f0.md@8234-9006 | 是 | 是 | 1 | 1.00 | 1.00 | 254 | 0.749 |
| Q108 | span | 1 | tasks__configure-pod-container__quality-service-pod__c6938d.md@5063-5846 | 是 | 是 | 4 | 1.00 | 0.43 | 912 | 0.817 |
| Q109 | span | 1 | operate__oss_and_stack__stack-with-enterprise__deprecated-features__gears-v1__jvm__classes__readers__commandoverrider__ab7b37.md@0-915 | 是 | 是 | 1 | 1.00 | 1.00 | 292 | 0.762 |
| Q110 | span | 2 | setup__best-practices__cluster-large__da85ff.md@409-643 | 是 | 否 | 1 | 0.50 | 0.61 | 237 | 0.729 |
| Q111 | span | 1 | tasks__configure-pod-container__resize-container-resources__0f7872.md@2260-2938 | 是 | 是 | 2 | 1.00 | 0.63 | 285 | 0.819 |
| Q112 | span | 2 | tasks__run-application__update-deployment-rolling__2ae533.md@3796-4810 | 是 | 否 | 1 | 0.50 | 0.61 | 270 | 0.740 |
| Q113 | span | 1 | commands__json.debug-memory__660e2f.md@0-551 | 是 | 是 | 1 | 1.00 | 1.00 | 242 | 0.848 |
| Q114 | span | 2 | concepts__workloads__pods__pod-lifecycle__e6dd5c.md@5183-6001 | 是 | 否 | 2 | 0.50 | 0.39 | 268 | 0.734 |
| Q115 | span | 1 | tasks__administer-cluster__namespaces__f6fe1d.md@5234-5960 | 是 | 是 | 1 | 1.00 | 1.00 | 247 | 0.812 |
| Q116 | span | 2 | integrate__redis-data-integration__2.0.0__data-pipelines__prepare-dbs__sql-server__eda7f5.md@5635-6284 | 是 | 否 | 5 | 0.50 | 0.24 | 304 | 0.619 |
| Q117 | span | 2 | reference__kubectl__generated__kubectl_create__kubectl_create_role__67f1aa.md@785-890 | 否 | 否 | 10 | 0.00 | 0.00 | 232 | 0.728 |
| Q118 | span | 1 | mysql-slow-query-log.md@0-149 | 否 | 否 | - | 0.00 | 0.00 | 224 | 0.725 |
| Q119 | span | 1 | operate__oss_and_stack__stack-with-enterprise__search__redisearch-2-upgrade__146113.md@1609-2323 | 是 | 是 | 1 | 1.00 | 1.00 | 297 | 0.763 |
| Q120 | span | 1 | tasks__job__indexed-parallel-processing-static__f5895b.md@0-694 | 否 | 否 | - | 0.00 | 0.00 | 227 | 0.786 |
| Q121 | span | 1 | reference__kubectl__generated__kubectl_rollout__kubectl_rollout_status__a08962.md@2045-2414 | 是 | 是 | 2 | 1.00 | 0.63 | 245 | 0.675 |
| Q122 | span | 2 | k8s-pod-lifecycle.md@6304-6469 | 是 | 否 | 3 | 0.50 | 0.31 | 254 | 0.673 |
| Q123 | span | 2 | integrate__redis-data-integration__data-pipelines__prepare-dbs__snowflake__e82732.md@11321-12858 | 是 | 否 | 2 | 0.50 | 0.39 | 255 | 0.727 |
| Q124 | span | 2 | k8s-probes.md@1901-3538 | 否 | 否 | 6 | 0.00 | 0.00 | 263 | 0.754 |
| Q125 | span | 2 | tasks__configure-pod-container__configure-gmsa__bab04d.md@7678-8760 | 是 | 是 | 1 | 1.00 | 0.92 | 246 | 0.831 |
| Q126 | span | 2 | cpu_high_usage.md@821-970 | 是 | 是 | 1 | 1.00 | 1.00 | 248 | 0.723 |
| Q127 | span | 2 | slow_response.md@542-702 | 是 | 否 | 2 | 0.50 | 0.39 | 265 | 0.771 |
| Q128 | span | 1 | 02-producer__06message5__b1ad9c.md@5246-6171 | 是 | 是 | 1 | 1.00 | 1.00 | 269 | 0.683 |
| Q129 | span | 2 | reference__setup-tools__kubeadm__generated__kubeadm_config__kubeadm_config_migrate__23210d.md@1342-1988 | 否 | 否 | - | 0.00 | 0.00 | 235 | 0.706 |
| Q130 | span | 2 | concepts__scheduling-eviction__assign-pod-node__2293c7.md@9166-10185 | 是 | 否 | 1 | 0.50 | 0.61 | 262 | 0.767 |

## 无答案题（观察项，暂不判对错）

| qid | 返回条数 | 最高分 | 备注 |
|---|---:|---:|---|
| Q013 | 10 | 0.636 | 无过滤阈值，返回非空不代表误答 |
| Q017 | 10 | 0.679 | 无过滤阈值，返回非空不代表误答 |
| Q025 | 10 | 0.631 | 无过滤阈值，返回非空不代表误答 |

## 说明

- `ref` 口径表示该题仍是旧 `gold_refs`（chunkIndex）判定，尚未回填 span，结果仅供参考；
- 若“缺失偏移的返回分片”大于 0，说明索引里还有旧数据（metadata 无 startIndex/endIndex），需重建索引后再跑；
- 无答案题没有分数阈值，当前只能观察返回条数和最高分，拒答率需在实现阈值过滤后再统计。
