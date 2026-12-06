"""Independent controlled clarification pairs, with manually fixed facts and one shared first turn."""
import re
from adaptive_eval import OUT, decide, save, d

PAIRS=[('release','这个发布单现在该走哪条审批通道？请替我选一条。','发布规程：目标环境为生产时走生产审批通道，目标环境为预发时走预发审批通道。',r'环境|生产.*预发|预发.*生产','目标环境',['生产','预发']),('restore','这次恢复应该选哪个备份集？请给出唯一编号。','恢复手册：请求恢复日期为周一时选备份集 A17，请求恢复日期为周二时选备份集 B42。',r'日期|哪天|哪一天|星期几|周几|周一.*周二','请求恢复日期',['周一','周二'])]

if __name__=='__main__':
    for name,q,doc,pattern,field,values in PAIRS:
        path=OUT/('clarification_'+name+'.json'); claim=path.with_suffix('.claim')
        if path.exists(): continue
        claim.touch(exist_ok=False); d.docs={'fixture':{'content':doc}}; calls=[]; branches=[]
        result=dict(question=q,material=doc,hidden_preassigned=values,field=field,branches=branches,calls=calls)
        try:
            first=decide(q,['fixture'],[],calls); result['first']=first
            if first.get('action')=='ask' and re.search(pattern,first.get('text','')):
                for value in values:
                    reply=field+'为'+value; branches.append(dict(reply=reply,decision=decide(q,['fixture'],[],calls,first['text']+'\n用户：'+reply)))
        except Exception as e: result['error']=d.err(e)
        save(path,result); claim.unlink(); print(name,result.get('first',{}).get('action'),len(branches),result.get('error'),flush=True)
