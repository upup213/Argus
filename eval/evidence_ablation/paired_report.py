from run import OUT, read, save, summary, Counter, defaultdict
qs=read(OUT/'manifest.json')['questions']; summary(qs)
stats=defaultdict(Counter); historical=Counter(); empty=Counter(); tiers=Counter(); x={}
for q in qs:
    arms=read(OUT/'results'/f"{q['qid']}.json")['conditions']; assert set(arms)==set(q['conditions'])|({'historical'} if q['history'] else set())
    def status(v,k):
        if k=='correct':
            pts=v.get('fact',v['judgment']).get('points',[])
            if v.get('review',{}).get('correct') is False: return False
            if not pts or any(p.get('unknown') for p in pts) or v[k] is None: return None
        elif v['issues']: return None
        return v[k]
    full=status(arms['full'],'passed'); drops=[status(v,'passed') for k,v in arms.items() if k.startswith('drop ')]; st=stats[q['dataset']]; st['full_'+str(full)]+=1
    if full and all(s['covered'] for s in q['spans']):
        st.update({'loss':drops.count(False),'omittable':drops.count(True),'uncertain':drops.count(None)}); tiers['unresolved' if None in drops else 'all_loss' if all(v is False for v in drops) else 'all_pass' if all(drops) else 'mixed']+=1
    elif full is False: st['reverse_pass']+=drops.count(True)
    empty[str(status(arms['empty'],'correct'))+'/'+str(status(arms['empty'],'passed'))]+=1
    if q['history']:
        h=arms['historical']; historical[str(status(h,'correct'))+'/'+str(status(h,'support'))]+=1
    if q['qid']=='X001': x={k:[v['correct'],v['support'],v['ground'],v['passed']] for k,v in arms.items()}
obj=dict(dataset=stats,tiers=tiers,history_correct_support=historical,empty_correct_pass=empty,X001=x,complete_original_audits=len(list((OUT/'audit_results').glob('*.json')))); save(OUT/'paired_report.json',obj);print(obj)
