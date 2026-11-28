#!/usr/bin/env python3
"""临时破坏时长规则，确认关键测试会失败；无论结果如何均恢复原源码。先完成一次正常构建。"""
import hashlib,json,os,subprocess
from pathlib import Path
root=Path(__file__).resolve().parents[1]
source=root/'apps/m1-reservation/src/main/java/com/campus/m1/ReservationService.java'
original=source.read_bytes();needle=b'Duration.ofHours(max)';replacement=b'Duration.ofHours(max + 1)'
if original.count(needle)!=1:raise SystemExit('目标规则已变化，请重新选择破坏点，不自动猜测')
mutated=original.replace(needle,replacement)
run=root/'.run';run.mkdir(exist_ok=True)
command=['./mvnw','-q','-o','-Dmaven.repo.local=.cache/m2','-pl','apps/m1-reservation','-am','-Dtest=ReservationIntegrationTest#validatesHourLimitAndAlignment','-Dsurefire.failIfNoSpecifiedTests=false','test']
env={**os.environ,'MAVEN_USER_HOME':str(root/'.cache/maven-home')}
try:
    source.write_bytes(mutated)
    with(run/'mutation-broken.log').open('w') as log:broken=subprocess.run(command,cwd=root,env=env,stdout=log,stderr=subprocess.STDOUT)
finally:
    if source.read_bytes()!=mutated:raise RuntimeError('测试期间源文件被其他人修改，未覆盖该修改，请人工核对破坏点')
    source.write_bytes(original)
log=(run/'mutation-broken.log').read_text()
if broken.returncode==0 or 'nothing was thrown' not in log:raise SystemExit('未观察到预期断言失败，源码已恢复，请检查日志，不能宣称破坏验证通过')
with(run/'mutation-restored.log').open('w') as log:restored=subprocess.run(command,cwd=root,env=env,stdout=log,stderr=subprocess.STDOUT)
if restored.returncode!=0:raise SystemExit('源码已恢复，但正常测试未通过，请查看 mutation-restored.log')
(run/'mutation-report.json').write_text(json.dumps({'mutation':'预约上限 max 临时改为 max+1','expectedTest':'ReservationIntegrationTest#validatesHourLimitAndAlignment','brokenTestFailed':True,'restoredTestPassed':True,'originalSourceSha256':hashlib.sha256(original).hexdigest(),'restoredSourceSha256':hashlib.sha256(source.read_bytes()).hexdigest()},ensure_ascii=False,indent=2))
print('破坏验证通过：放宽预约上限后测试按预期变红；源码原样恢复后测试变绿。')
