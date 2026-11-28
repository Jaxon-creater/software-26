#!/usr/bin/env python3
"""生成独立环境的随机凭据；不覆盖现有文件，不输出密钥。"""
import argparse,os,secrets
from pathlib import Path
p=argparse.ArgumentParser();p.add_argument('--output',default='.env');p.add_argument('--demo',action='store_true');p.add_argument('--stack',default='campus');p.add_argument('--port',default='18080');a=p.parse_args()
file=Path(a.output)
if file.exists():raise SystemExit(f'{file} 已存在，拒绝覆盖')
values={'STACK_NAME':a.stack,'WEB_PORT':a.port,'WEB_BIND_ADDRESS':'127.0.0.1','APP_PROFILE':'dev' if a.demo else 'prod','DEMO_SEED':'true' if a.demo else 'false','DEMO_PASSWORD':'Campus2026!' if a.demo else secrets.token_urlsafe(24),'BOOTSTRAP_ADMIN_USERNAME':'admin','BOOTSTRAP_ADMIN_PASSWORD':secrets.token_urlsafe(24),'RELEASE_VERSION':'local','BUILD_SHA':'local','MAIL_ENABLED':'false'}
for key in ['CAMPUS_JWT_SECRET','CAMPUS_CHECKIN_SECRET','SERVICE_TOKEN_D','SERVICE_TOKEN_M1','SERVICE_TOKEN_M2','SERVICE_TOKEN_M3','POSTGRES_PASSWORD']+[prefix+name for prefix in ['DB_PASSWORD_','MIGRATOR_PASSWORD_'] for name in ['D','M1','M2','M3']]:values[key]=secrets.token_hex(32)
fd=os.open(file,os.O_WRONLY|os.O_CREAT|os.O_EXCL,0o600)
with os.fdopen(fd,'w') as f:f.write('\n'.join(k+'='+v for k,v in values.items())+'\n')
print(f'环境配置已写入 {file}，权限 0600。生产初始管理员密码请在本机文件中查看，不要提交或截图传播。')
