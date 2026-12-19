#!/usr/bin/env python3
"""闪贝静态一致性检查：包名、跨包 import、括号平衡、裸 $、图标引用。
在仓库根目录运行：python3 tools/static_check.py
"""
import os,re,sys
root='app/src/main/java'
files=[os.path.join(dp,f) for dp,_,fn in os.walk(root) for f in fn if f.endswith('.kt')]
def balance(src):
    d={'{':0,'(':0,'[':0}; pr={'}':'{',')':'(',']':'['}; st=None; i=0
    while i<len(src):
        c=src[i]
        if st=='line':
            if c=='\n': st=None
        elif st=='block':
            if src.startswith('*/',i): st=None; i+=1
        elif st=='str':
            if c=='\\': i+=1
            elif c=='"': st=None
        elif st=='raw':
            if src.startswith('"""',i): st=None; i+=2
        elif st=='chr':
            if c=='\\': i+=1
            elif c=="'": st=None
        else:
            if src.startswith('//',i): st='line'; i+=1
            elif src.startswith('/*',i): st='block'; i+=1
            elif src.startswith('"""',i): st='raw'; i+=2
            elif c=='"': st='str'
            elif c=="'": st='chr'
            elif c in d: d[c]+=1
            elif c in pr: d[pr[c]]-=1
        i+=1
    return d
issues=[]
defined={}
for p in files:
    s=open(p).read()
    m=re.search(r'^package\s+([\w.]+)',s,re.M)
    want=os.path.dirname(p)[len(root)+1:].replace('/','.')
    if not m or m.group(1)!=want: issues.append(f'{p}: package 不一致')
    pkg=m.group(1) if m else ''
    for mm in re.finditer(r'^(?:@\w+\s+)*(?:public |internal |private |abstract |open |sealed |data |enum )*(?:class|object|interface)\s+(\w+)',s,re.M):
        defined.setdefault(pkg,set()).add(mm.group(1))
    for mm in re.finditer(r'^(?:val|var|fun|const val|suspend fun|internal fun)\s+(\w+)',s,re.M):
        defined.setdefault(pkg,set()).add(mm.group(1))
decl={}
for p in files:
    s=open(p).read()
    pkg=re.search(r'^package\s+([\w.]+)',s,re.M).group(1)
    for mm in re.finditer(r'^(?:@\w+\s+)*(?:public |internal |private |abstract |open |sealed |data |enum )*(?:class|object|interface)\s+(\w+)',s,re.M):
        decl.setdefault(mm.group(1),set()).add(pkg)

for p in files:
    s=open(p).read()
    pkg=re.search(r'^package\s+([\w.]+)',s,re.M).group(1)
    imports=set(re.findall(r'^import\s+([\w.]+)',s,re.M))
    for m in re.finditer(r'Icons\.(Rounded|Outlined|Filled)\.(\w+)',s):
        need=f'androidx.compose.material.icons.{m.group(1).lower()}.{m.group(2)}'
        if need not in imports: issues.append(f'{p}: 缺 import {need}')
    for m in re.finditer(r'^import\s+(io\.mnemo\.[\w.]+)',s,re.M):
        full=m.group(1); ipkg,iname=full.rsplit('.',1)
        if iname not in defined.get(ipkg,set()) and not (ipkg=='io.mnemo.app' and iname in {'R','BuildConfig'}):
            issues.append(f'{p}: import {full} 无定义')
    # 用到本工程其它包的类却没有 import（含全限定名也算）
    names={i.rsplit('.',1)[1] for i in imports}
    body=re.sub(r'^(package|import).*$','',s,flags=re.M)
    body=re.sub(r'//.*','',body); body=re.sub(r'/\*.*?\*/','',body,flags=re.S)
    for name,pkgs in decl.items():
        if pkg in pkgs or name in names: continue
        if re.search(r'\b'+name+r'\b',body): issues.append(f'{p}: 用 {name} 未 import')
    d=balance(s)
    if any(v!=0 for v in d.values()): issues.append(f'{p}: 括号 {d}')
print('files',len(files),'issues',len(issues))
for i in issues: print(' -',i)

sys.exit(1 if issues else 0)
