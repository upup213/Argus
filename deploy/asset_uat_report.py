from pathlib import Path
import json,csv,re,os,hashlib,collections
root=Path.cwd();e=root/'deploy/evidence/asset-uat/20261218-144428'
records=[json.loads(x) for x in (e/'release.jsonl').read_text(encoding='utf-8').splitlines()]
for record in records:
 for line in record['output'].splitlines():
  if line.startswith('RESULT_FILE '):
   _,name,body=line.split(' ',2)
   (e/name).write_text(json.dumps(json.loads(body),ensure_ascii=False,indent=2),encoding='utf-8')
 if record['mode']=='verify' and record['exit']==0:
  (e/'verification.json').write_text(json.dumps(json.loads(record['output']),ensure_ascii=False,indent=2),encoding='utf-8')
cases={x['id']:x for x in json.loads((e/'http-cases.json').read_text(encoding='utf-8'))}
for c in json.loads((e/'verification.json').read_text(encoding='utf-8'))['cases']:
 if not c['id'].startswith('REMOTE-'):cases[c['id']]=c
def add(id,status,detail,evidence,environment):
 cases[id]={'id':id,'result':status,'detail':detail,'evidence':evidence,'environment':environment,'time':'2026-12-18T07:12:44Z'}
add('DB-06','PASS','隔离库备份后运行旧包，事件读取 200。重新运行新包后资产读取 200，资产历史行摘要始终一致。','rollback-result.json','HOST_AGENT isolated')
add('E2E-05','BLOCKED','现场核验有独立记录。远端请求关联日志未显示诊断，但缺少全部调用入口的请求级计数，不能据此证明全部零调用。','verification.json; replay-result.json; trace.json','HOST_AGENT')
add('REG-01','PASS','本轮指定范围回归 59 项通过，0 失败，0 跳过。真实 HTTP 验收另计，有失败。','package.log','local-isolated')
add('REG-02','PASS','隔离模拟告警 202，trace 含 supervisor、planner、executor，最终分析 succeeded。','replay-result.json','HOST_AGENT isolated')
add('REG-03','BLOCKED','回放期间资产聊天 200，原事件 succeeded，恢复请求 202 且原事件 resolved。远端资产请求零诊断调用仍缺完整计数证据。','replay-result.json; trace.json','HOST_AGENT isolated')
add('REG-04','PASS','工具测试 restrictScope、enforceScope、scopedPlanCannotOverrideAlertInstance 等通过，约束未放宽。','package.log; regression-tests.json','local-isolated')
add('REG-05','PASS','模拟请求只发隔离实例且 FEISHU_ENABLED=false。正式事件、轨迹、通知及记忆等七张原有表与升级前完整备份逐表内容摘要一致。','formal-data-comparison.json; cleanup-result.json; replay-result.json','HOST_AGENT')
for c in cases.values():
 c.setdefault('evidence','requests.jsonl; http-cases.json')
trd=(root/'ARGUS-5.1-E2E-TRD.md').read_text(encoding='utf-8')
rows=[]
for line in trd.splitlines():
 m=re.match(r'\| ((?:DB|SEC|AST|CHAT|E2E|REG)-\d+) \| (.*?) \| (.*?) \|',line)
 if m:
  id,scenario,expected=m.groups()
  rows.append({**cases[id],'scenario':scenario,'expected':expected})
assert len(rows)==48
with (e/'cases.csv').open('w',encoding='utf-8-sig',newline='') as f:
 w=csv.DictWriter(f,fieldnames=['id','result','environment','time','scenario','expected','detail','evidence']);w.writeheader();w.writerows(rows)
counts=dict(collections.Counter(c['result'] for c in rows))
# Preserve this run's exact regression output with known environment values removed.
env={}
for line in (root/'.env').read_text(encoding='utf-8-sig').splitlines():
 m=re.match(r'^([A-Za-z_0-9]+)=(.*)$',line)
 if m:env[m[1]]=m[2].strip().strip('"').strip("'")
def redact(s):
 for k,v in sorted(env.items(),key=lambda x:-len(x[1])):
  if len(v)>3 and re.search('IP|KEY|TOKEN|PASSWORD|SECRET|USERNAME|BASE|URL|APP_ID',k):s=s.replace(v,'[REDACTED]')
 return re.sub(r'(?<![\w.])(?:\d{1,3}\.){3}\d{1,3}(?![\w.])','[ADDRESS]',s)
tmp=Path(os.environ['TEMP'])/'20261218-144428'
for name in ['package.log','http-test.log']:
 (e/name).write_text(redact((tmp/name).read_text(encoding='utf-8',errors='replace')),encoding='utf-8')
# Export only the suites actually named by this run's package log.
import xml.etree.ElementTree as ET
names=re.findall(r'\[INFO\] Running ([\w.]+)',(tmp/'package.log').read_text(encoding='utf-8',errors='replace'))
suites=[]
for name in names:
 p=root/'target/surefire-reports'/('TEST-'+name+'.xml')
 a=ET.parse(p).getroot()
 suites.append({'suite':name,**{k:a.attrib[k] for k in ['tests','failures','errors','skipped']},'methods':[x.attrib['name'] for x in a.findall('testcase')]})
(e/'regression-tests.json').write_text(json.dumps(suites,ensure_ascii=False,indent=2),encoding='utf-8')
summary=f"""# Argus 5.1 本轮端到端验收报告

验收日期为 2026-12-18，运行编号为 20261218-144428。报告时间采用 UTC，现场使用 Asia/Shanghai，二者相差八小时。

## 验收结论

**不通过，暂不能签署阶段 5.1 完整验收通过。**

48 项主用例中有 {counts.get('PASS',0)} 项通过、{counts.get('FAIL',0)} 项失败、{counts.get('BLOCKED',0)} 项证据不足。失败集中在 HTTP 错误码契约。资产权限拒绝及参数错误被包装为 500，版本冲突也返回 500。已观察到拒绝且没有隐藏资产数据返回，尚无越权成功证据。

真实双机正向链路已打通。已确认业务服务运行在 HOST_SERVICE，新版 Agent 运行在 HOST_AGENT。普通聊天与 SSE 返回真实部署、主机和精确采集标签。只登记现场核实的一台主机、一个服务、一个副本，环境为 verified-51。

## 三类测试分别结论

- 指定范围回归与构建通过。本轮 Maven package 运行 59 项测试，0 失败、0 错误、0 跳过。
- 本地真实 HTTP 验收未通过。35 项用例中 28 项通过、7 项失败。使用真实 Tomcat、PostgreSQL 与资产实现，模型及调查入口通过 Mockito 隔离。该结果不能替代远端完整应用。
- 远端隔离模拟告警完成。事件分析 succeeded，trace 确认 Supervisor、Planner、Executor，恢复为同一事件的 resolved。回放时资产聊天成功。资产请求自身的全部远端调用计数尚不完整。
- 真实双机资产正向验收通过。E2E-06 因不可见环境返回 500 而失败，E2E-05 因远端零现场调用的证据不足而阻塞。

## 版本与环境

- Git HEAD 为 9b4b2d6804fbca1618627b3eb37e2d4ade8c0b75。
- 工作区原有大量未提交改动，交接记录为 2148 删除、34 修改、23 未跟踪。本轮未 reset、未恢复旧语料、未修改业务源码，交付测试脚本、测试类和证据。
- 构建来源包含当时工作区未提交内容，Git HEAD 不能单独复现产物。
- 新包 SHA256 为 54839be48d8281321449b0a189d9572a94963b72a5b68af1f271673a98447965。
- 旧包 SHA256 为 f8ad69c6a2147e91d4da17d89c93fadfacfd162831cf03276b7ff98a62416a9d。
- 本地 Java 17.0.16、Maven 3.9.11。远端 PostgreSQL 16.16。完整发现记录见 discovery.json。
- 用户明确授权更新远端及清理旧运行版本。本轮替换 Agent 应用，保留原依赖和回滚备份，没有启动旧包的常驻实例。
- 最终会话后端采用新增 Redis 7，仅连接 Docker 内网，没有发布宿主端口。正式应用最终健康状态为 UP，清理后再次执行资产普通聊天与 SSE 验证通过。

## 安全与验收边界

首次 SSH 使用自动接收主机密钥，没有独立核实指纹。后续写操作校验与首次记录的 SHA256 指纹一致，该校验不能替代独立身份核实。

测试过程中，为绕开缺失 Redis 选择内存会话配置，触发两个 SessionStore 同时注册，造成 Agent 短暂启动中断。已移除此配置并验证恢复，最终使用内网 Redis。该部署决策由测试执行时作出，缺陷没有通过业务源码修改掩盖。

失败用例采用遇到首个断言失败即结束的实现，同一条 TRD 用例后续子场景可能未执行。PASS 代表记录中的断言满足，特别是原用例中的部分负向组合不能解释为穷尽测试。

E2E-05 和 REG-03 不以日志缺少诊断关键字作为全部零调用的证明。需要补充完整远端请求级计数才能解除阻塞。本地 trace.json 中的 Mockito 计数仅证明隔离入口未调用。

未压测、未制造业务故障、未主动向正式实例发送模拟告警或外部通知。正式原有七张表在测试后与部署前备份逐表摘要一致。隔离库和测试容器已删除，本地临时 PostgreSQL 已停止。

## 交付文件

- cases.csv 包含全部 48 项、场景、预期、实际结果、时间、环境及证据。
- defects.md 包含缺陷与复现请求。
- trace.md 区分资产请求轨迹与独立现场验证。
- migration.md 记录升级、回退、重升及正式数据校验。
- cleanup.md 记录资源清理、保留账号及备份。
- release.jsonl 保留部署、失败、恢复、回放和清理的脱敏记录。
"""
(e/'summary.md').write_text(summary,encoding='utf-8')
print(json.dumps({'cases':len(rows),'counts':counts,'regression_suites':len(suites)},ensure_ascii=False))
