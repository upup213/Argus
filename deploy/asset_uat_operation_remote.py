name='argus51-uat-20261218-144428';dbname='argus51_uat_20261218144428'
e=envfile(P/'app.env');user=e.get('ALERT_DATABASE_USERNAME','argus');main=e['ALERT_DATABASE_URL'].rsplit('/',1)[-1].split('?')[0]
baseline='argus51_baseline_20261218144428'
sh(['docker','exec','argus-db-1','createdb','-U',user,'-O',user,baseline])
with (R/'events-before.dump').open('rb') as f:subprocess.run(['docker','exec','-i','argus-db-1','pg_restore','-U',user,'-d',baseline,'--no-owner'],stdin=f,check=True,stdout=subprocess.DEVNULL)
def sql(db,q):return sh(['docker','exec','argus-db-1','psql','-U',user,'-d',db,'-Atc',q]).strip()
tables=sql(baseline,"select tablename from pg_tables where schemaname='public' order by 1").splitlines()
comparisons={}
for t in tables:
 assert all(c.isalnum() or c=='_' for c in t)
 q='select count(*)::text||chr(124)||coalesce(md5(string_agg(x,chr(10) order by x)),chr(45)) from (select row_to_json(t)::text x from "'+t+'" t) s'
 comparisons[t]=sql(baseline,q)==sql(main,q)
(R/'formal-data-comparison.json').write_text(json.dumps(comparisons))
# Export compact, redacted result objects to the local evidence stream before cleanup.
for f in ['verification.json','replay-result.json','rollback-result.json','formal-data-comparison.json']:
 print('RESULT_FILE '+f+' '+(R/f).read_text())
subprocess.run(['docker','stop',name],check=True,stdout=subprocess.DEVNULL)
with (R/'isolated-final.dump').open('wb') as f:subprocess.run(['docker','exec','argus-db-1','pg_dump','-U',user,'-d',dbname,'-Fc'],stdout=f,check=True)
os.chmod(R/'isolated-final.dump',0o600)
sh(['docker','rm',name])
for db in [dbname,baseline]:sh(['docker','exec','argus-db-1','dropdb','-U',user,db])
path=P/'assets-51.properties'
lines=[x for x in path.read_text().splitlines() if not any(x.startswith('argus.assets.users.'+u+'.') for u in ['writer-a','reader-a','reader-ab'])]
lines=[('argus.assets.users.initializer.environments=verified-51' if x.startswith('argus.assets.users.initializer.environments=') else x) for x in lines]
path.write_text(chr(10).join(lines)+chr(10))
subprocess.run(['docker','exec','argus-session-redis','redis-cli','-n','1','FLUSHDB'],check=True,stdout=subprocess.DEVNULL)
subprocess.run(['docker','compose','up','-d','--no-deps','--force-recreate','app'],cwd=P,check=True,stdout=subprocess.DEVNULL)
result={'health':health(),'isolated_container_removed':True,'isolated_databases_removed':True,'test_session_database_cleared':True,'test_only_accounts_removed':True,'retained_asset_accounts':['initializer (verified-51 writer)','real-reader (verified-51 reader)'],'formal_original_tables_unchanged':comparisons,'rollback_backups_retained':True,'internal_redis_retained':True}
(R/'cleanup-result.json').write_text(json.dumps(result));print('RESULT_FILE cleanup-result.json '+json.dumps(result))
