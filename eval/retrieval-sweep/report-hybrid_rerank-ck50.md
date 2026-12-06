# 检索基线报告（span 覆盖口径）

- 生成时间：2026-12-02 00:04:58
- 评测集：`eval/gold-set-v3.csv`（只跑 dev，holdout 冻结）
- 检索模式：`hybrid+rerank`
- collection：`biz`，nprobe=16，topK=10
- gold 口径：优先 `gold_spans`（`文件名@起-止`，原文区间），空则回退 `gold_refs`（`文件名#chunkIndex`）
- 命中判定：同文件内 overlap(黄金区间, 分片区间)/len(黄金区间) >= 0.30
- 指标：HitRate@5 命中任一 gold；Recall@5 被覆盖的黄金区间占比；证据完整率@5 全部黄金区间均被覆盖的题占比；MRR@10 首个命中排名倒数；nDCG@5 二值相关

## 汇总

```
评测完成：有效 117 条 / 117 条（dev 可答题）｜span 口径 117 条，ref 回退 0 条
HitRate@5=76.1%  Recall@5=65.8%  证据完整率@5=55.6%  MRR@10=0.605  nDCG@5=0.567
检索耗时 P50=544ms  P95=761ms（含查询向量化）
overlap阈值=0.30  缺失偏移的返回分片=0
collection=biz  nprobe=16  topK=10  mode=hybrid+rerank
```

## 逐题

| qid | 口径 | gold数 | top1 | 命中 | 全覆盖@5 | 首个gold排名 | Recall@5 | nDCG@5 | 耗时ms | 最高分 |
|---|---|---:|---|---|---|---:|---:|---:|---:|---:|
| Q001 | span | 1 | disk_high_usage.md@791-1259 | 是 | 是 | 1 | 1.00 | 1.00 | 16209 | 0.736 |
| Q002 | span | 1 | disk_high_usage.md@554-709 | 否 | 否 | - | 0.00 | 0.00 | 643 | 0.765 |
| Q004 | span | 1 | cpu_high_usage.md@821-970 | 是 | 是 | 1 | 1.00 | 1.00 | 599 | 0.805 |
| Q005 | span | 1 | cpu_high_usage.md@1112-1241 | 是 | 是 | 1 | 1.00 | 1.00 | 503 | 0.813 |
| Q007 | span | 1 | memory_high_usage.md@1619-1839 | 是 | 是 | 1 | 1.00 | 1.00 | 563 | 0.771 |
| Q008 | span | 1 | service_unavailable.md@1188-1494 | 是 | 是 | 1 | 1.00 | 1.00 | 559 | 0.741 |
| Q010 | span | 1 | cpu_high_usage.md@1243-1372 | 是 | 是 | 2 | 1.00 | 0.63 | 558 | 0.738 |
| Q011 | span | 1 | disk_high_usage.md@791-1259 | 是 | 是 | 1 | 1.00 | 1.00 | 571 | 0.779 |
| Q014 | span | 1 | cpu_high_usage.md@972-1110 | 是 | 是 | 1 | 1.00 | 1.00 | 555 | 0.831 |
| Q016 | span | 1 | cpu_high_usage.md@255-567 | 是 | 是 | 1 | 1.00 | 1.00 | 554 | 0.783 |
| Q019 | span | 1 | memory_high_usage.md@1411-1617 | 是 | 是 | 1 | 1.00 | 1.00 | 464 | 0.766 |
| Q020 | span | 1 | memory_high_usage.md@1031-1220 | 是 | 是 | 1 | 1.00 | 1.00 | 460 | 0.779 |
| Q022 | span | 1 | service_unavailable.md@1760-2004 | 是 | 是 | 1 | 1.00 | 1.00 | 559 | 0.752 |
| Q023 | span | 1 | service_unavailable.md@906-1186 | 是 | 是 | 1 | 1.00 | 1.00 | 526 | 0.747 |
| Q026 | span | 1 | slow_response.md@1441-1706 | 是 | 是 | 1 | 1.00 | 1.00 | 548 | 0.681 |
| Q028 | span | 1 | slow_response.md@1168-1439 | 是 | 是 | 1 | 1.00 | 1.00 | 606 | 0.785 |
| Q029 | span | 1 | slow_response.md@1708-1967 | 是 | 是 | 1 | 1.00 | 1.00 | 544 | 0.774 |
| Q031 | span | 1 | disk_high_usage.md@4392-4535 | 是 | 是 | 4 | 1.00 | 0.43 | 513 | 0.702 |
| Q032 | span | 1 | slow_response.md@872-1166 | 是 | 是 | 1 | 1.00 | 1.00 | 537 | 0.781 |
| Q033 | span | 1 | cpu_high_usage.md@821-970 | 是 | 是 | 1 | 1.00 | 1.00 | 513 | 0.772 |
| Q034 | span | 1 | cpu_high_usage.md@972-1110 | 是 | 是 | 2 | 1.00 | 0.63 | 463 | 0.704 |
| Q035 | span | 1 | slow_response.md@1708-1967 | 否 | 否 | 10 | 0.00 | 0.00 | 525 | 0.800 |
| Q036 | span | 2 | integrate__redis-data-integration__data-pipelines__prepare-dbs__snowflake__e82732.md@11321-12858 | 是 | 是 | 1 | 1.00 | 0.88 | 596 | 0.751 |
| Q037 | span | 1 | concepts__scheduling-eviction__topology-spread-constraints__2dbcdd.md@9124-10271 | 是 | 是 | 4 | 1.00 | 0.43 | 556 | 0.658 |
| Q038 | span | 2 | develop__reference__errors__common__crossslot__c9704f.md@0-579 | 否 | 否 | - | 0.00 | 0.00 | 622 | 0.722 |
| Q039 | span | 1 | tasks__debug__debug-cluster__topology__9ede11.md@4363-4681 | 否 | 否 | 10 | 0.00 | 0.00 | 643 | 0.700 |
| Q040 | span | 1 | ops-change-process.md@2105-2908 | 是 | 是 | 1 | 1.00 | 1.00 | 598 | 0.748 |
| Q041 | span | 1 | 10-connect__03RocketMQ Connect Quick Start__2c7688.md@3006-3769 | 是 | 是 | 1 | 1.00 | 1.00 | 510 | 0.739 |
| Q042 | span | 1 | assets-dependency-topology.md@78-1266 | 是 | 是 | 1 | 1.00 | 1.00 | 588 | 0.788 |
| Q043 | span | 1 | integrate__redis-data-integration__data-pipelines__prepare-dbs__aws-aurora-rds__aws-rds-sqlserver__647c2a.md@0-800 | 是 | 是 | 3 | 1.00 | 0.50 | 544 | 0.814 |
| Q044 | span | 2 | concepts__containers__images__65f713.md@3709-4422 | 否 | 否 | 7 | 0.00 | 0.00 | 543 | 0.684 |
| Q045 | span | 1 | concepts__configuration__secret__5fa1d9.md@21162-21972 | 是 | 是 | 1 | 1.00 | 1.00 | 580 | 0.787 |
| Q046 | span | 2 | operate__oss_and_stack__install__archive__install-stack__mac-os__7de89e.md@961-1675 | 否 | 否 | - | 0.00 | 0.00 | 527 | 0.708 |
| Q047 | span | 1 | 10-connect__04RocketMQ Connect In Action1__239779.md@588-1311 | 是 | 是 | 1 | 1.00 | 1.00 | 565 | 0.878 |
| Q048 | span | 1 | develop__data-types__arrays__2ef375.md@3682-4308 | 否 | 否 | - | 0.00 | 0.00 | 566 | 0.569 |
| Q049 | span | 2 | disk_high_usage.md@791-1259 | 是 | 否 | 1 | 0.50 | 0.61 | 494 | 0.779 |
| Q050 | span | 1 | 01-quickstart__04quickstartWithHelmInKubernetes__f76e06.md@715-1604 | 是 | 是 | 1 | 1.00 | 1.00 | 482 | 0.811 |
| Q051 | span | 2 | tasks__inject-data-application__environment-variable-expose-pod-information__a1981d.md@1130-1562 | 否 | 否 | - | 0.00 | 0.00 | 550 | 0.000 |
| Q052 | span | 2 | operate__oss_and_stack__management__persistence__8d9d19.md@11487-12197 | 是 | 否 | 5 | 0.50 | 0.24 | 610 | 0.729 |
| Q053 | span | 1 | 04-deployment__04Exporter__fddb92.md@26321-27037 | 是 | 是 | 1 | 1.00 | 1.00 | 595 | 0.851 |
| Q054 | span | 2 | integrate__redis-data-integration__2.0.0__reference__config-yaml-reference__5c7b22.md@38475-39028 | 是 | 否 | 5 | 0.50 | 0.24 | 596 | 0.627 |
| Q055 | span | 1 | reference__labels-annotations-taints__audit-annotations__e38e0e.md@0-524 | 是 | 是 | 5 | 1.00 | 0.39 | 548 | 0.594 |
| Q056 | span | 2 | integrate__redis-data-integration__data-pipelines__prepare-dbs__oracle__archive-log-retention__a96977.md@0-1376 | 否 | 否 | - | 0.00 | 0.00 | 671 | 0.649 |
| Q057 | span | 2 | redis-persistence.md@5927-6245 | 是 | 否 | 1 | 0.50 | 0.61 | 880 | 0.845 |
| Q058 | span | 1 | assets-server-inventory.md@1931-3121 | 是 | 是 | 1 | 1.00 | 1.00 | 518 | 0.741 |
| Q059 | span | 2 | integrate__redis-data-integration__1.19.1__data-pipelines__supported-types__f0a182.md@24196-24527 | 否 | 否 | 6 | 0.00 | 0.00 | 704 | 0.647 |
| Q060 | span | 2 | tasks__job__job-with-pod-to-pod-communication__4501c7.md@1328-2881 | 是 | 否 | 1 | 0.50 | 0.61 | 705 | 0.783 |
| Q061 | span | 1 | commands__zcard__0ab548.md@0-214 | 否 | 否 | - | 0.00 | 0.00 | 521 | 0.628 |
| Q062 | span | 1 | tasks__configure-pod-container__configure-pod-initialization__358a2f.md@226-1457 | 否 | 否 | 8 | 0.00 | 0.00 | 672 | 0.000 |
| Q063 | span | 2 | integrate__redis-data-integration__2.0.0__data-pipelines__prepare-dbs__sql-server__eda7f5.md@31029-32400 | 是 | 否 | 3 | 0.50 | 0.31 | 598 | 0.638 |
| Q064 | span | 2 | tutorials__cluster-management__install-use-dra__28321f.md@3794-4820 | 是 | 否 | 1 | 0.50 | 0.61 | 585 | 0.769 |
| Q065 | span | 2 | setup__production-environment__tools__kubeadm__troubleshooting-kubeadm__d5592b.md@2007-2426 | 否 | 否 | - | 0.00 | 0.00 | 526 | 0.767 |
| Q066 | span | 1 | integrate__redis-data-integration__2.0.0__reference__cli__redis-di-scaffold__7c9440.md@0-547 | 否 | 否 | - | 0.00 | 0.00 | 515 | 0.775 |
| Q067 | span | 2 | service_unavailable.md@1188-1494 | 是 | 是 | 1 | 1.00 | 0.88 | 761 | 0.768 |
| Q068 | span | 2 | tasks__access-application-cluster__web-ui-dashboard__de1860.md@6027-6192 | 是 | 否 | 1 | 0.50 | 0.61 | 519 | 0.617 |
| Q069 | span | 1 | integrate__redis-data-integration__2.0.0__observability__4a1ddf.md@28610-29447 | 是 | 是 | 2 | 1.00 | 0.63 | 592 | 0.718 |
| Q070 | span | 1 | operate__oss_and_stack__stack-with-enterprise__timeseries__config__79bf6d.md@170-848 | 是 | 是 | 1 | 1.00 | 1.00 | 518 | 0.780 |
| Q071 | span | 1 | 12-security__01security__c71225.md@467-784 | 是 | 是 | 1 | 1.00 | 1.00 | 518 | 0.840 |
| Q072 | span | 2 | concepts__services-networking__ingress__645b96.md@3164-3789 | 否 | 否 | 6 | 0.00 | 0.00 | 542 | 0.700 |
| Q073 | span | 2 | commands__scan__b42e83.md@16112-16358 | 是 | 是 | 1 | 1.00 | 0.88 | 846 | 0.703 |
| Q074 | span | 2 | integrate__redis-data-integration__1.19.1__data-pipelines__prepare-dbs__mongodb__6e9e30.md@312-917 | 是 | 是 | 1 | 1.00 | 0.85 | 598 | 0.664 |
| Q075 | span | 1 | tasks__administer-cluster__kubelet-credential-provider__bcd07b.md@564-1065 | 是 | 是 | 2 | 1.00 | 0.63 | 630 | 0.766 |
| Q076 | span | 1 | 05-bestPractice__01bestpractice__d521dc.md@2321-3167 | 是 | 是 | 2 | 1.00 | 0.63 | 523 | 0.837 |
| Q077 | span | 1 | reference__setup-tools__kubeadm__kubeadm-reset__186a65.md@225-648 | 否 | 否 | - | 0.00 | 0.00 | 530 | 0.736 |
| Q078 | span | 1 | reference__kubectl__generated__kubectl_set__kubectl_set_serviceaccount__d122a7.md@9787-10794 | 是 | 是 | 5 | 1.00 | 0.39 | 613 | 0.698 |
| Q079 | span | 2 | reference__kubectl__introduction__83a257.md@1087-1182 | 是 | 否 | 3 | 0.50 | 0.31 | 533 | 0.628 |
| Q080 | span | 1 | tasks__access-application-cluster__connecting-frontend-backend__d3c724.md@3810-4438 | 是 | 是 | 5 | 1.00 | 0.39 | 557 | 0.770 |
| Q081 | span | 2 | integrate__redis-data-integration__data-pipelines__prepare-dbs__sql-server__a04d23.md@31023-32394 | 是 | 否 | 2 | 0.50 | 0.39 | 713 | 0.586 |
| Q082 | span | 1 | setup__production-environment__tools__kubeadm__create-cluster-kubeadm__30693a.md@13168-13653 | 否 | 否 | - | 0.00 | 0.00 | 542 | 0.751 |
| Q083 | span | 1 | reference__setup-tools__kubeadm__generated__kubeadm_certs__kubeadm_certs_renew_etcd-peer__118699.md@532-1601 | 是 | 是 | 1 | 1.00 | 1.00 | 568 | 0.796 |
| Q084 | span | 2 | ops-oncall-escalation.md@1120-2157 | 是 | 否 | 1 | 0.50 | 0.61 | 472 | 0.617 |
| Q085 | span | 1 | integrate__redis-data-integration__1.19.1__reference__cli__redis-di-deploy__843127.md@0-482 | 是 | 是 | 1 | 1.00 | 1.00 | 557 | 0.794 |
| Q086 | span | 2 | operate__oss_and_stack__stack-with-enterprise__deprecated-features__gears-v1__python__install__5b036b.md@1482-1658 | 是 | 是 | 1 | 1.00 | 0.88 | 613 | 0.843 |
| Q087 | span | 1 | ops-incident-postmortems.md@4626-5975 | 是 | 是 | 2 | 1.00 | 0.63 | 563 | 0.771 |
| Q088 | span | 1 | integrate__redis-data-integration__1.19.1__faq__35e8b4.md@5659-6475 | 是 | 是 | 2 | 1.00 | 0.63 | 595 | 0.610 |
| Q089 | span | 1 | assets-service-registry.md@1055-2221 | 是 | 是 | 2 | 1.00 | 0.63 | 530 | 0.679 |
| Q090 | span | 1 | tutorials__cluster-management__kubelet-standalone__f26439.md@6590-7110 | 是 | 是 | 2 | 1.00 | 0.63 | 496 | 0.674 |
| Q091 | span | 1 | develop__reference__errors__common__wrongpass__b3cdd5.md@0-519 | 否 | 否 | - | 0.00 | 0.00 | 501 | 0.755 |
| Q092 | span | 1 | operate__oss_and_stack__management__replication__3dca20.md@12104-13082 | 是 | 是 | 1 | 1.00 | 1.00 | 807 | 0.689 |
| Q093 | span | 2 | tasks__configure-pod-container__resize-container-resources__0f7872.md@8632-9382 | 是 | 否 | 2 | 0.50 | 0.39 | 643 | 0.750 |
| Q094 | span | 1 | integrate__redis-data-integration__reference__cli__redis-di-get-metric-collection__6f16a5.md@0-523 | 是 | 是 | 2 | 1.00 | 0.63 | 500 | 0.645 |
| Q095 | span | 2 | tasks__administer-cluster__memory-manager__57ca59.md@3235-4171 | 是 | 否 | 1 | 0.50 | 0.61 | 515 | 0.765 |
| Q096 | span | 2 | integrate__redis-data-integration__1.19.1__data-pipelines__supported-types__f0a182.md@24196-24527 | 否 | 否 | 6 | 0.00 | 0.00 | 490 | 0.616 |
| Q097 | span | 2 | tasks__debug__debug-application__debug-running-pod__037c9c.md@3977-5358 | 否 | 否 | - | 0.00 | 0.00 | 548 | 0.766 |
| Q098 | span | 2 | tasks__run-application__scale-deployment__6148ba.md@3277-3779 | 是 | 否 | 1 | 0.50 | 0.61 | 527 | 0.661 |
| Q099 | span | 1 | commands__cms.merge__1cb29a.md@809-885 | 否 | 否 | - | 0.00 | 0.00 | 552 | 0.514 |
| Q100 | span | 1 | mw-springboot.md@5518-6206 | 是 | 是 | 1 | 1.00 | 1.00 | 521 | 0.768 |
| Q101 | span | 1 | reference__kubectl__generated__kubectl_config__kubectl_config_delete-user__4b8668.md@200-355 | 否 | 否 | - | 0.00 | 0.00 | 520 | 0.844 |
| Q102 | span | 1 | reference__scheduling__policies__29bcc9.md@0-573 | 是 | 是 | 1 | 1.00 | 1.00 | 513 | 0.827 |
| Q103 | span | 2 | operate__oss_and_stack__install__install-stack__homebrew__c9a4f0.md@5406-6676 | 否 | 否 | 7 | 0.00 | 0.00 | 518 | 0.665 |
| Q104 | span | 2 | operate__oss_and_stack__stack-with-enterprise__search__query-performance-factor__00efd0.md@8035-8528 | 是 | 否 | 4 | 0.50 | 0.26 | 511 | 0.660 |
| Q105 | span | 1 | reference__setup-tools__kubeadm__generated__kubeadm_init__kubeadm_init_phase_kubeconfig_admin__5e1d2e.md@219-348 | 否 | 否 | - | 0.00 | 0.00 | 602 | 0.790 |
| Q106 | span | 2 | tutorials__stateful-application__basic-stateful-set__025881.md@6829-7382 | 是 | 否 | 1 | 0.50 | 0.61 | 529 | 0.794 |
| Q107 | span | 1 | operate__oss_and_stack__management__sentinel__be3627.md@29191-30060 | 是 | 是 | 2 | 1.00 | 0.63 | 634 | 0.740 |
| Q108 | span | 1 | tasks__administer-cluster__manage-resources__cpu-default-namespace__8e38da.md@0-474 | 否 | 否 | 10 | 0.00 | 0.00 | 488 | 0.793 |
| Q109 | span | 1 | operate__oss_and_stack__stack-with-enterprise__deprecated-features__gears-v1__jvm__classes__readers__commandoverrider__ab7b37.md@0-915 | 是 | 是 | 1 | 1.00 | 1.00 | 522 | 0.762 |
| Q110 | span | 2 | setup__best-practices__cluster-large__da85ff.md@409-643 | 是 | 否 | 1 | 0.50 | 0.61 | 498 | 0.729 |
| Q111 | span | 1 | concepts__scheduling-eviction__pod-priority-preemption__5e89c7.md@7849-8664 | 是 | 是 | 1 | 1.00 | 1.00 | 579 | 0.815 |
| Q112 | span | 2 | tasks__manage-kubernetes-objects__update-api-object-kubectl-patch__d3e2a6.md@1644-2133 | 是 | 否 | 3 | 0.50 | 0.31 | 529 | 0.681 |
| Q113 | span | 1 | commands__json.debug-memory__660e2f.md@0-551 | 是 | 是 | 1 | 1.00 | 1.00 | 507 | 0.848 |
| Q114 | span | 2 | k8s-pod-lifecycle.md@4220-5349 | 否 | 否 | 9 | 0.00 | 0.00 | 503 | 0.686 |
| Q115 | span | 1 | tutorials__cluster-management__namespaces-walkthrough__9463b1.md@4945-6373 | 是 | 是 | 3 | 1.00 | 0.50 | 498 | 0.773 |
| Q116 | span | 2 | integrate__redis-data-integration__2.0.0__data-pipelines__prepare-dbs__gcp-cloud-sql-mysql__520ec5.md@6807-8244 | 否 | 否 | 8 | 0.00 | 0.00 | 526 | 0.000 |
| Q117 | span | 2 | reference__access-authn-authz__rbac__822414.md@8478-9855 | 是 | 否 | 1 | 0.50 | 0.61 | 539 | 0.698 |
| Q118 | span | 1 | slow_response.md@872-1166 | 是 | 是 | 2 | 1.00 | 0.63 | 558 | 0.568 |
| Q119 | span | 1 | operate__oss_and_stack__stack-with-enterprise__search__redisearch-2-upgrade__146113.md@0-1463 | 是 | 是 | 2 | 1.00 | 0.63 | 514 | 0.702 |
| Q120 | span | 1 | tasks__job__indexed-parallel-processing-static__f5895b.md@0-694 | 否 | 否 | 7 | 0.00 | 0.00 | 513 | 0.786 |
| Q121 | span | 1 | 04-deployment__02admintool__d4f594.md@63392-64308 | 是 | 是 | 1 | 1.00 | 1.00 | 495 | 0.649 |
| Q122 | span | 2 | concepts__workloads__pods__pod-lifecycle__e6dd5c.md@4731-4929 | 是 | 否 | 5 | 0.50 | 0.24 | 1037 | 0.671 |
| Q123 | span | 2 | integrate__redis-data-integration__2.0.0__data-pipelines__prepare-dbs__snowflake__960d5c.md@6734-8454 | 是 | 是 | 1 | 1.00 | 0.85 | 583 | 0.632 |
| Q124 | span | 2 | k8s-probes.md@1901-3538 | 是 | 否 | 3 | 0.50 | 0.31 | 514 | 0.754 |
| Q125 | span | 2 | tasks__configure-pod-container__configure-gmsa__bab04d.md@7678-8760 | 是 | 是 | 1 | 1.00 | 1.00 | 610 | 0.831 |
| Q126 | span | 2 | cpu_high_usage.md@255-567 | 是 | 是 | 1 | 1.00 | 0.92 | 453 | 0.719 |
| Q127 | span | 2 | cpu_high_usage.md@255-567 | 是 | 否 | 4 | 0.50 | 0.26 | 462 | 0.756 |
| Q128 | span | 1 | 02-producer__06message5__b1ad9c.md@5246-6171 | 是 | 是 | 1 | 1.00 | 1.00 | 544 | 0.683 |
| Q129 | span | 2 | reference__setup-tools__kubeadm__kubeadm-upgrade-phase__6a18ff.md@411-905 | 是 | 否 | 2 | 0.50 | 0.39 | 511 | 0.000 |
| Q130 | span | 2 | concepts__scheduling-eviction__assign-pod-node__2293c7.md@9166-10185 | 是 | 否 | 1 | 0.50 | 0.61 | 572 | 0.767 |

## 无答案题（观察项，暂不判对错）

| qid | 返回条数 | 最高分 | 备注 |
|---|---:|---:|---|
| Q013 | 10 | 0.633 | 无过滤阈值，返回非空不代表误答 |
| Q017 | 10 | 0.613 | 无过滤阈值，返回非空不代表误答 |
| Q025 | 10 | 0.560 | 无过滤阈值，返回非空不代表误答 |

## 说明

- `ref` 口径表示该题仍是旧 `gold_refs`（chunkIndex）判定，尚未回填 span，结果仅供参考；
- 若“缺失偏移的返回分片”大于 0，说明索引里还有旧数据（metadata 无 startIndex/endIndex），需重建索引后再跑；
- 无答案题没有分数阈值，当前只能观察返回条数和最高分，拒答率需在实现阈值过滤后再统计。
