import sys,pathlib
sys.argv=['asset_uat_release.py','operation',sys.argv[1]]
scope={'__file__':str(pathlib.Path('deploy/asset_uat_release.py').resolve())}
source=pathlib.Path(scope['__file__']).read_text(encoding='utf-8').split('\ntry:\n    mode=sys.argv[1]')[0]
exec(compile(source,scope['__file__'],'exec'),scope)
try:scope['execute'](scope['PRELUDE']+pathlib.Path(sys.argv[3] if len(sys.argv)>3 else 'deploy/asset_uat_operation_remote.py').read_text(encoding='utf-8'),timeout=360)
finally:scope['C'].close()
