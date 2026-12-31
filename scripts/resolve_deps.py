#!/usr/bin/env python3
import os, re, sys, urllib.request, urllib.error
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DEPS = ROOT / 'manual-build' / 'deps'
DEPS.mkdir(parents=True, exist_ok=True)
REPOS = [
    'https://dl.google.com/dl/android/maven2',
    'https://repo.maven.apache.org/maven2',
    'https://repo1.maven.org/maven2',
]
NS = {'m': 'http://maven.apache.org/POM/4.0.0'}

def fetch(url):
    req = urllib.request.Request(url, headers={'User-Agent':'LokalLM-manual-build/0.1'})
    with urllib.request.urlopen(req, timeout=60) as r:
        return r.read()

def artifact_path(group, artifact, version, filename):
    return f"{group.replace('.', '/')}/{artifact}/{version}/{filename}"

def fetch_first(group, artifact, version, filename):
    errors=[]
    for repo in REPOS:
        url=f"{repo}/{artifact_path(group,artifact,version,filename)}"
        try:
            data=fetch(url)
            return data,url
        except Exception as e:
            errors.append(f"{url}: {e}")
    raise RuntimeError('\n'.join(errors))

def text(elem, path, props):
    node=elem.find(path, NS)
    if node is None or node.text is None:
        return None
    value=node.text.strip()
    for _ in range(10):
        m=re.search(r'\$\{([^}]+)\}', value)
        if not m: break
        key=m.group(1)
        if key not in props: break
        value=value.replace(m.group(0), props[key])
    return value

def parse_pom(group, artifact, version, seen_poms=None):
    if seen_poms is None: seen_poms=set()
    key=(group,artifact,version)
    if key in seen_poms:
        return {}, {}, []
    seen_poms.add(key)
    data,url=fetch_first(group,artifact,version,f"{artifact}-{version}.pom")
    root=ET.fromstring(data)
    props={
        'project.groupId':group,'pom.groupId':group,
        'project.artifactId':artifact,'pom.artifactId':artifact,
        'project.version':version,'pom.version':version,
    }
    parent=root.find('m:parent',NS)
    managed={}
    deps=[]
    if parent is not None:
        pg=text(parent,'m:groupId',props); pa=text(parent,'m:artifactId',props); pv=text(parent,'m:version',props)
        if pg and pa and pv:
            try:
                pprops,pmanaged,pdeps=parse_pom(pg,pa,pv,seen_poms)
                props.update(pprops); managed.update(pmanaged)
            except Exception as e:
                print(f"WARN parent pom {pg}:{pa}:{pv}: {e}", file=sys.stderr)
    props_node=root.find('m:properties',NS)
    if props_node is not None:
        for child in props_node:
            tag=child.tag.split('}')[-1]
            if child.text: props[tag]=child.text.strip()
    # dependency management
    for dep in root.findall('./m:dependencyManagement/m:dependencies/m:dependency',NS):
        dg=text(dep,'m:groupId',props); da=text(dep,'m:artifactId',props); dv=text(dep,'m:version',props)
        if dg and da and dv: managed[(dg,da)]=dv
    packaging=text(root,'m:packaging',props) or 'jar'
    for dep in root.findall('./m:dependencies/m:dependency',NS):
        dg=text(dep,'m:groupId',props); da=text(dep,'m:artifactId',props)
        dv=text(dep,'m:version',props) or managed.get((dg,da))
        scope=text(dep,'m:scope',props) or 'compile'
        optional=(text(dep,'m:optional',props) or 'false').lower()=='true'
        dtype=text(dep,'m:type',props) or 'jar'
        if not dg or not da or not dv: continue
        if scope in ('test','provided','system') or optional: continue
        if dv.startswith('[') or dv.startswith('('):
            # choose upper/lower concrete token; good enough for AndroidX ranges
            nums=re.findall(r'[0-9][0-9A-Za-z.\-]*',dv)
            if not nums: continue
            dv=nums[-1]
        deps.append((dg,da,dv,dtype))
    return props,managed,deps,packaging

# parse_pom return arity differs for cached; normalize wrapper
orig_parse_pom=parse_pom
def parse_pom2(group,artifact,version):
    result=orig_parse_pom(group,artifact,version,set())
    if len(result)==3:
        return result[0],result[1],result[2],'jar'
    return result

def version_key(v):
    parts=re.split(r'[.\-]',v)
    out=[]
    for p in parts:
        out.append((0,int(p),'') if p.isdigit() else (1,0,p))
    return out

seeds=[
    ('androidx.core','core-ktx','1.15.0','aar'),
    ('com.google.ai.edge.litertlm','litertlm-android','0.21.0','aar'),
    ('org.jetbrains.kotlinx','kotlinx-coroutines-android','1.11.0','jar'),
    ('com.google.mlkit','text-recognition','16.0.1','aar'),
    ('io.github.ljcamargo','llamacpp-kotlin','0.5.3','aar'),
    ('com.github.mwiede','jsch','2.28.10','jar'),
]
resolved={}
queue=list(seeds)
while queue:
    group,artifact,version,dtype=queue.pop(0)
    key=(group,artifact)
    if key in resolved and version_key(resolved[key][0])>=version_key(version):
        continue
    resolved[key]=(version,dtype)
    try:
        _,_,deps,packaging=parse_pom2(group,artifact,version)
    except Exception as e:
        print(f"WARN pom {group}:{artifact}:{version}: {e}",file=sys.stderr)
        continue
    if dtype=='jar' and packaging=='aar':
        resolved[key]=(version,'aar')
    for dep in deps:
        # Skip Kotlin stdlib variants; kotlinc supplies a matching stdlib.
        if dep[0]=='org.jetbrains.kotlin' and dep[1].startswith('kotlin-stdlib'):
            continue
        if dep[0]=='org.jetbrains' and dep[1]=='annotations':
            continue
        queue.append(dep)

print(f"Resolved {len(resolved)} artifacts")
manifest=[]
for (group,artifact),(version,dtype) in sorted(resolved.items()):
    ext='aar' if dtype=='aar' else 'jar'
    filename=f"{artifact}-{version}.{ext}"
    out=DEPS/filename
    if not out.exists() or out.stat().st_size==0:
        try:
            data,url=fetch_first(group,artifact,version,filename)
        except Exception:
            # POM packaging may differ from declared type; try the other extension.
            ext='jar' if ext=='aar' else 'aar'
            filename=f"{artifact}-{version}.{ext}"
            out=DEPS/filename
            data,url=fetch_first(group,artifact,version,filename)
        out.write_bytes(data)
        print(f"DOWN {group}:{artifact}:{version} {ext} {len(data)}")
    else:
        print(f"HAVE {group}:{artifact}:{version} {ext} {out.stat().st_size}")
    manifest.append(f"{group}:{artifact}:{version}:{ext}:{out.name}")
(DEPS/'manifest.txt').write_text('\n'.join(manifest)+'\n')
