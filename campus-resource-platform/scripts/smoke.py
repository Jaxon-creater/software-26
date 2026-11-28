#!/usr/bin/env python3
"""真实 HTTP 验收。仅对自己的测试环境运行；会创建标有 smoke 的账号、预约和工单。"""
import concurrent.futures, datetime as dt, json, os, secrets, time, urllib.request, urllib.error
from pathlib import Path
from zoneinfo import ZoneInfo
ROOT=Path(__file__).resolve().parents[1];RESULT=[]
BASE=os.getenv('SMOKE_BASE_URL','').rstrip('/')
PASSWORD=os.getenv('SMOKE_PASSWORD','Campus2026!')
def request(path,method='GET',body=None,token=None,expected=200):
    port=8081 if path.startswith('/api/m1') else 8082 if path.startswith('/api/m2') else 8083 if path.startswith('/api/m3') else 8080
    headers={'Content-Type':'application/json'}
    if token:headers['Authorization']='Bearer '+token
    req=urllib.request.Request((BASE or f'http://127.0.0.1:{port}')+path,data=json.dumps(body).encode() if body is not None else None,headers=headers,method=method)
    try:
        with urllib.request.urlopen(req,timeout=20) as r:status=r.status;data=json.loads(r.read())
    except urllib.error.HTTPError as e:status=e.code;data=json.loads(e.read())
    if expected is not None:assert status==expected,(method,path,status,data)
    return (status,data) if expected is None else data
def login(name):return request('/api/auth/login','POST',{'username':name,'password':PASSWORD})['token']
def check(name,condition=True):
    assert condition,name
    RESULT.append(name);print('PASS',name,flush=True)
def until(path,id,status,token):
    for _ in range(35):
        item=next(x for x in request(path,token=token) if x['id']==id)
        if item['status']==status:return item
        time.sleep(1)
    raise AssertionError(('等待状态超时',id,status,item))
def main():
    student,other,admin,first,second,dispatch,worker=[login(n) for n in ['student','student2','admin','approver1','approver2','dispatcher','technician']]
    check('七类角色真实登录')
    request('/api/rooms',expected=401);check('匿名访问被拒绝')
    request('/api/users',token=student,expected=403);check('学生不能读取用户管理列表')
    rooms=request('/api/rooms',token=student);public=next(r for r in rooms if not r['department']);dept=next(r for r in rooms if r['department'])
    day=dt.datetime.now(ZoneInfo('Asia/Shanghai')).date()+dt.timedelta(days=3)
    def instant(h):return dt.datetime.combine(day,dt.time(h),ZoneInfo('Asia/Shanghai')).isoformat()
    from urllib.parse import urlencode
    def available(room,a=10,b=12,who=student):return request('/api/m1/seats/available?'+urlencode({'start':instant(a),'end':instant(b),'roomId':room}),token=who)
    check('院系自管空间隔离',len(available(dept['id'],who=other))==0)
    selected=available(public['id'])[0]
    body={'seatId':selected['id'],'startsAt':instant(10),'endsAt':instant(12)}
    def race(token):return request('/api/m1/reservations','POST',body,token,expected=None)
    with concurrent.futures.ThreadPoolExecutor(2) as pool:raced=list(pool.map(race,[student,other]))
    check('真实并发预约仅一人成功',sorted(x[0] for x in raced)==[200,409])
    winner=raced[0][1] if raced[0][0]==200 else raced[1][1];owner=student if raced[0][0]==200 else other;outsider=other if owner==student else student
    request(f"/api/m1/reservations/{winner['id']}/cancel",'POST',token=outsider,expected=403);check('不能取消他人预约')
    request(f"/api/m1/reservations/{winner['id']}/cancel",'POST',token=owner);check('取消释放座位',any(x['id']==selected['id'] for x in available(public['id'])))
    invalid={**body,'endsAt':instant(15)};request('/api/m1/reservations','POST',invalid,student,400);check('五小时预约被拒绝')
    target=next(r for r in rooms if not r['department'] and r['id']!=public['id'])
    application=request('/api/m2/applications','POST',{'roomId':target['id'],'startsAt':instant(14),'endsAt':instant(16),'reason':'smoke 集成验收','participants':10},student)
    request(f"/api/m2/applications/{application['id']}/decisions",'POST',{'approve':True,'comment':'smoke 一级通过'},first)
    request(f"/api/m2/applications/{application['id']}/decisions",'POST',{'approve':True,'comment':'smoke 二级通过'},second)
    until('/api/m2/applications',application['id'],'APPROVED',student)
    check('M2 经两级审批真实占用 M1',len(available(target['id'],14,16))==0)
    technician=next(u for u in request('/api/users',token=dispatch) if u['username']=='technician')
    tickets=[]
    for index,reporter in enumerate([student,other]):
        ticket=request('/api/m3/tickets','POST',{'roomId':target['id'],'category':'设施故障','description':f'smoke 工单 {index}'},reporter)
        request(f"/api/m3/tickets/{ticket['id']}/assign",'POST',{'technicianId':technician['id']},dispatch)
        request(f"/api/m3/tickets/{ticket['id']}/start",'POST',token=worker)
        until('/api/m3/tickets',ticket['id'],'IN_PROGRESS',reporter);tickets.append((ticket,reporter))
    check('M3 开始维修通过 HTTP 下架全部座位',len(available(target['id']))==0)
    for index,(ticket,reporter) in enumerate(tickets):
        request(f"/api/m3/tickets/{ticket['id']}/complete",'POST',{'note':'smoke 已修复'},worker)
        check(f'完工待验收时继续下架 {index+1}',len(available(target['id']))==0)
        request(f"/api/m3/tickets/{ticket['id']}/acceptance",'POST',{'pass':True,'rating':5,'note':'smoke 验收通过'},reporter)
        until('/api/m3/tickets',ticket['id'],'COMPLETED',reporter)
        if index==0:check('只结束一个工单不会错误恢复',len(available(target['id']))==0)
    check('全部维修验收后非占用时段恢复',len(available(target['id']))>0)
    check('维修解除仍保留整室占用',len(available(target['id'],14,16))==0)
    request(f"/api/m2/applications/{application['id']}/cancel",'POST',token=student);until('/api/m2/applications',application['id'],'CANCELLED',student)
    check('撤销整室申请后恢复对应时段',len(available(target['id'],14,16))>0)
    events=request('/api/m1/events',token=admin);check('状态来源包含 M1/M2/M3',{'M1','M2','M3'}.issubset({e['sourceType'] for e in events}))
    resource={'name':'smoke 临时教室','building':'验收楼','department':'','opensAt':'08:00','closesAt':'22:00','active':True}
    room=request('/api/rooms','POST',resource,admin)
    seat=request('/api/seats','POST',{'roomId':room['id'],'code':'SMOKE01','socket':'FIXED','active':True},admin)
    check('管理员创建教室和座位',any(x['id']==seat['id'] for x in available(room['id'])))
    booked=request('/api/m1/reservations','POST',{'seatId':seat['id'],'startsAt':instant(10),'endsAt':instant(12)},admin)
    request(f"/api/rooms/{room['id']}",'PUT',{**resource,'active':False},admin,409)
    check('在用教室禁止直接改配置')
    request(f"/api/m1/reservations/{booked['id']}/cancel",'POST',token=admin)
    request(f"/api/seats/{seat['id']}",'PUT',{'roomId':room['id'],'code':'SMOKE01','socket':'FIXED','active':False},admin)
    request(f"/api/rooms/{room['id']}",'PUT',{**resource,'active':False},admin)
    check('停用资源保留历史且不可预约',not available(room['id']))
    suffix=secrets.token_hex(3);role='READER_'+suffix.upper();username='smoke_'+suffix;password=secrets.token_urlsafe(15)
    request('/api/roles','POST',{'id':role,'label':'smoke 只读运营','permissions':['seat:read','stats:read']},admin)
    user=request('/api/users','POST',{'username':username,'name':'smoke 权限验收','department':'计算机学院','email':'smoke@example.test','roles':[role],'password':password,'active':True},admin)
    reader=request('/api/auth/login','POST',{'username':username,'password':password})['token']
    request('/api/m1/stats',token=reader);request('/api/policy','PUT',{'maxHours':4,'approvalHours':24,'repairHours':24},reader,403);check('自定义角色权限生效')
    request('/api/roles','POST',{'id':role,'label':'smoke 只读','permissions':['seat:read']},admin);request('/api/auth/me',token=reader,expected=401);check('角色修改后旧令牌失效')
    request('/api/m1/stats',token=reader,expected=401);check('业务服务同步拒绝失效令牌')
    request(f"/api/users/{user['id']}",'PUT',{'username':username,'name':'smoke 权限验收','department':'计算机学院','email':'smoke@example.test','roles':[role],'active':False},admin)
    for _ in range(15):
        notices=request('/api/notifications',token=student);audits=request('/api/audits',token=admin)
        if notices and audits:break
        time.sleep(1)
    check('持久通知与审计实际写回公共层',bool(notices and audits))
    request('/api/auth/logout','POST',token=student);request('/api/auth/me',token=student,expected=401);check('退出后令牌不可继续使用')
    (ROOT/'.run').mkdir(exist_ok=True);(ROOT/'.run/smoke-report.json').write_text(json.dumps({'time':dt.datetime.now(dt.timezone.utc).isoformat(),'passed':len(RESULT),'checks':RESULT},ensure_ascii=False,indent=2))
    print(f'真实 HTTP 验收通过：{len(RESULT)} 项。',flush=True)
if __name__=='__main__':main()
