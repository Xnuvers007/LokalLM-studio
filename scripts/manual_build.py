#!/usr/bin/env python3
import os, re, shutil, subprocess, sys, zipfile
from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
WORK = ROOT / 'manual-build' / 'work'
DEPS = ROOT / 'manual-build' / 'deps'
SDK = Path(os.environ.get('ANDROID_HOME') or os.environ.get('ANDROID_SDK_ROOT') or ROOT / 'toolchain' / 'sdk')
BUILD_TOOLS = Path(os.environ['ANDROID_BUILD_TOOLS']) if os.environ.get('ANDROID_BUILD_TOOLS') else (
    SDK / 'build-tools-37' / 'android-37.0'
    if (SDK / 'build-tools-37' / 'android-37.0').exists()
    else sorted((SDK / 'build-tools').glob('*'))[-1]
)
ANDROID_JAR = SDK / 'platforms' / 'android-34' / 'android.jar'
JDK = Path(os.environ.get('JAVA_HOME') or ROOT / 'toolchain' / 'jdk-21.0.13.1+2')
KOTLINC = Path(os.environ.get('KOTLINC') or ROOT / 'toolchain' / 'kotlinc' / 'bin' / 'kotlinc')
KOTLIN_STDLIB = Path(os.environ.get('KOTLIN_STDLIB') or ROOT / 'toolchain' / 'kotlinc' / 'lib' / 'kotlin-stdlib.jar')
OUT_DIR = ROOT / 'manual-build' / 'output'
EXCLUDE_AARS = {'litert-2.5.0.aar', 'litertlm-android-0.20.1.aar'}  # replaced by litert-ynnpack per LiteRT-LM 0.21 docs

def run(cmd, **kwargs):
    printable = []
    hide_next = False
    for part in cmd:
        text = str(part)
        if hide_next:
            printable.append('[redacted]')
            hide_next = False
        elif text in {'--ks-pass', '--key-pass', '-storepass', '-keypass'}:
            printable.append(text)
            hide_next = True
        elif text.startswith('pass:'):
            printable.append('pass:[redacted]')
        else:
            printable.append(text)
    print('+', ' '.join(printable), flush=True)
    env = os.environ.copy()
    env['JAVA_HOME'] = str(JDK)
    env['PATH'] = f"{JDK/'bin'}:{env.get('PATH','')}"
    subprocess.run([str(c) for c in cmd], check=True, env=env, **kwargs)

def main():
    if WORK.exists():
        shutil.rmtree(WORK)
    WORK.mkdir(parents=True)
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    extracted = WORK / 'aar'
    extracted.mkdir()
    class_jars = []
    res_dirs = []
    asset_files = []  # (source, apk path)
    native_libs = {}  # (abi, name) -> source
    library_packages = []  # (package, R.txt path or None)

    for dep in sorted(DEPS.iterdir()):
        if dep.name in EXCLUDE_AARS:
            print('EXCLUDE', dep.name)
            continue
        if dep.suffix == '.jar':
            class_jars.append(dep)
            continue
        if dep.suffix != '.aar':
            continue
        dest = extracted / dep.stem
        dest.mkdir(parents=True)
        with zipfile.ZipFile(dep) as z:
            z.extractall(dest)
        if (dest / 'classes.jar').exists():
            class_jars.append(dest / 'classes.jar')
        for jar in sorted((dest / 'libs').glob('*.jar')) if (dest / 'libs').exists() else []:
            class_jars.append(jar)
        if (dest / 'res').exists() and any((dest / 'res').rglob('*')):
            res_dirs.append(dest / 'res')
        if (dest / 'assets').exists():
            for f in sorted((dest / 'assets').rglob('*')):
                if f.is_file():
                    asset_files.append((f, 'assets/' + str(f.relative_to(dest / 'assets'))))
        for abi in tuple(os.environ.get('LOKALLM_ABIS', 'arm64-v8a,x86_64').split(',')):
            jni = dest / 'jni' / abi
            if not jni.exists():
                continue
            for f in sorted(jni.glob('*.so')):
                key = (abi, f.name)
                if key in native_libs:
                    print('WARN duplicate native lib', key, 'keeping', native_libs[key], 'skipping', f)
                else:
                    native_libs[key] = f
        manifest = dest / 'AndroidManifest.xml'
        package = None
        if manifest.exists():
            try:
                package = ET.parse(manifest).getroot().attrib.get('package')
            except Exception as e:
                print('WARN manifest parse', dep.name, e)
        if package:
            library_packages.append((package, dest / 'R.txt' if (dest / 'R.txt').exists() else None))

    # Compile resources: app first, then libraries.
    compiled = []
    app_res = ROOT / 'app' / 'src' / 'main' / 'res'
    all_res = [app_res] + res_dirs
    compiled_dir = WORK / 'compiled-res'
    compiled_dir.mkdir()
    for i, res in enumerate(all_res):
        out = compiled_dir / f'res-{i:03d}.zip'
        run([BUILD_TOOLS / 'aapt2', 'compile', '--dir', res, '-o', out])
        compiled.append(out)

    gen_dir = WORK / 'gen'
    gen_dir.mkdir()
    symbols = WORK / 'symbols.txt'
    resources_apk = WORK / 'resources.apk'
    run([
        BUILD_TOOLS / 'aapt2', 'link',
        '-o', resources_apk,
        '-I', ANDROID_JAR,
        '--manifest', ROOT / 'app' / 'src' / 'main' / 'AndroidManifest.xml',
        '--java', gen_dir,
        '--output-text-symbols', symbols,
        '--min-sdk-version', '26',
        '--target-sdk-version', '34',
        '--version-code', '5',
        '--version-name', '0.2.1',
        '--auto-add-overlay',
        *compiled,
    ])

    # Generate library R.java files from each AAR R.txt + final symbol IDs.
    symbol_ids = {}
    symbol_arrays = {}
    for line in symbols.read_text(errors='ignore').splitlines():
        # int type name 0x...
        m = re.match(r'int\s+(\S+)\s+(\S+)\s+(0x[0-9a-fA-F]+)', line)
        if m:
            symbol_ids[(m.group(1), m.group(2))] = m.group(3)
            continue
        m = re.match(r'int\[\]\s+(\S+)\s+(\S+)\s+\{(.*)\}', line)
        if m:
            symbol_arrays[(m.group(1), m.group(2))] = m.group(3).strip()

    generated_java = list(gen_dir.rglob('*.java'))
    seen_packages = set()
    for package, rtxt in library_packages:
        if package in seen_packages or package == 'id.lokallm.studio':
            continue
        seen_packages.add(package)
        if rtxt is None:
            continue
        fields = {}
        for line in rtxt.read_text(errors='ignore').splitlines():
            m = re.match(r'int\s+(\S+)\s+(\S+)\s+', line)
            if m:
                typ, name = m.group(1), m.group(2)
                value = symbol_ids.get((typ, name))
                if value:
                    fields.setdefault(typ, []).append(f'        public static final int {name} = {value};')
                continue
            m = re.match(r'int\[\]\s+(\S+)\s+(\S+)\s+', line)
            if m:
                typ, name = m.group(1), m.group(2)
                value = symbol_arrays.get((typ, name))
                if value is not None:
                    fields.setdefault(typ, []).append(f'        public static final int[] {name} = new int[] {{ {value} }};')
        if not fields:
            continue
        pkg_dir = gen_dir.joinpath(*package.split('.'))
        pkg_dir.mkdir(parents=True, exist_ok=True)
        rjava = pkg_dir / 'R.java'
        with rjava.open('w') as f:
            f.write(f'package {package};\npublic final class R {{\n')
            for typ in sorted(fields):
                f.write(f'    public static final class {typ} {{\n')
                f.write('\n'.join(fields[typ]) + '\n')
                f.write('    }\n')
            f.write('}\n')
        generated_java.append(rjava)

    print('Class jars:', len(class_jars))
    print('Native libs:', sorted(native_libs))
    print('Assets:', len(asset_files))
    print('Generated R files:', len(generated_java))

    kotlin_sources = sorted((ROOT / 'app' / 'src' / 'main' / 'java').rglob('*.kt'))
    classpath = ':'.join(str(p) for p in [ANDROID_JAR, KOTLIN_STDLIB] + class_jars)
    app_classes = WORK / 'app-classes.jar'
    run([
        KOTLINC,
        '-classpath', classpath,
        '-d', app_classes,
        '-jvm-target', '17',
        '-no-stdlib',
        '-no-reflect',
        *kotlin_sources,
        *generated_java,
    ])

    dex_dir = WORK / 'dex'
    dex_dir.mkdir()
    # D8 cannot take module-info.class duplicates; strip them into filtered jars.
    filtered_jars = []
    filter_dir = WORK / 'filtered-jars'
    filter_dir.mkdir()
    for jar in class_jars + [KOTLIN_STDLIB]:
        with zipfile.ZipFile(jar) as zin:
            names = zin.namelist()
            if 'module-info.class' not in names and not any(n.startswith('META-INF/versions/') for n in names):
                filtered_jars.append(jar)
                continue
            out = filter_dir / jar.name
            # Avoid collisions from different dirs with same jar name.
            if out.exists():
                out = filter_dir / f"{jar.parent.name}-{jar.name}"
            with zipfile.ZipFile(out, 'w', zipfile.ZIP_DEFLATED) as zout:
                for item in zin.infolist():
                    if item.filename == 'module-info.class' or item.filename.startswith('META-INF/versions/'):
                        continue
                    zout.writestr(item, zin.read(item.filename))
            filtered_jars.append(out)

    run([
        BUILD_TOOLS / 'd8',
        '--lib', ANDROID_JAR,
        '--min-api', '26',
        '--output', dex_dir,
        app_classes,
        *filtered_jars,
    ])

    # Package Java/Kotlin resources from jars. D8 only dexes classes; without
    # kotlin/*.kotlin_builtins and META-INF/services, kotlin-reflect fails at
    # runtime with "Built-in class kotlin.Any is not found" when LiteRT-LM
    # inspects tool definitions.
    java_resources = {}
    service_resources = {}
    for jar in [app_classes] + class_jars + [KOTLIN_STDLIB]:
        with zipfile.ZipFile(jar) as zin:
            for item in zin.infolist():
                name = item.filename
                if item.is_dir() or name.endswith('.class'):
                    continue
                if name == 'META-INF/MANIFEST.MF' or name == 'META-INF/INDEX.LIST':
                    continue
                if name.startswith(('META-INF/proguard/', 'META-INF/com.android.tools/', 'META-INF/maven/')):
                    continue
                if name.startswith(('commonMain/', 'nonJvmMain/', 'linuxMain/', 'nativeMain/')):
                    continue
                if re.match(r'META-INF/[^/]+\.(SF|RSA|DSA|EC)$', name, re.IGNORECASE):
                    continue
                data = zin.read(name)
                if name.startswith('META-INF/services/'):
                    lines = service_resources.setdefault(name, [])
                    for line in data.decode('utf-8', errors='ignore').splitlines():
                        line = line.strip()
                        if line and not line.startswith('#') and line not in lines:
                            lines.append(line)
                elif name in java_resources and java_resources[name] != data:
                    print('WARN duplicate Java resource with different content, keeping first:', name, 'from', jar)
                else:
                    java_resources.setdefault(name, data)
    for name, lines in service_resources.items():
        java_resources[name] = ('\n'.join(lines) + '\n').encode()
    print('Java/Kotlin resources:', len(java_resources), sorted(n for n in java_resources if n.endswith('.kotlin_builtins')))

    unsigned = WORK / 'unsigned.apk'
    shutil.copyfile(resources_apk, unsigned)
    with zipfile.ZipFile(unsigned, 'a') as apk:
        existing = set(apk.namelist())
        for name, data in sorted(java_resources.items()):
            if name not in existing:
                apk.writestr(name, data, compress_type=zipfile.ZIP_DEFLATED)
                existing.add(name)
        for dex in sorted(dex_dir.glob('*.dex')):
            if dex.name not in existing:
                apk.write(dex, dex.name, compress_type=zipfile.ZIP_DEFLATED)
        for (abi, name), src in sorted(native_libs.items()):
            arc = f'lib/{abi}/{name}'
            if arc not in existing:
                apk.write(src, arc, compress_type=zipfile.ZIP_STORED)
        for src, arc in asset_files:
            if arc not in existing:
                apk.write(src, arc, compress_type=zipfile.ZIP_DEFLATED)
                existing.add(arc)

    aligned = WORK / 'aligned.apk'
    run([BUILD_TOOLS / 'zipalign', '-p', '-f', '4', unsigned, aligned])

    keystore = Path(os.environ.get('LOKALLM_KEYSTORE') or ROOT / 'manual-build' / 'lokallm-release.jks')
    keypass_file = Path(os.environ.get('LOKALLM_KEYSTORE_PASSWORD_FILE') or ROOT / 'manual-build' / 'keystore-password.txt')
    env_password = os.environ.get('LOKALLM_KEYSTORE_PASSWORD', '')
    if not keystore.exists():
        import secrets, string
        password = env_password or ''.join(secrets.choice(string.ascii_letters + string.digits) for _ in range(32))
        keypass_file.write_text(password + '\n')
        run([
            JDK / 'bin' / 'keytool', '-genkeypair', '-v',
            '-keystore', keystore,
            '-alias', 'lokallm',
            '-keyalg', 'RSA', '-keysize', '4096', '-validity', '10000',
            '-storepass', password, '-keypass', password,
            '-dname', 'CN=LokalLM Studio, OU=Android, O=LokalLM, L=Indonesia, ST=Indonesia, C=ID',
        ])
    password = env_password or keypass_file.read_text().strip()
    final_apk = OUT_DIR / os.environ.get('LOKALLM_OUTPUT', 'LokalLM-Studio-v0.2.1-universal64.apk')
    run([
        BUILD_TOOLS / 'apksigner', 'sign',
        '--ks', keystore,
        '--ks-key-alias', os.environ.get('LOKALLM_KEY_ALIAS', 'lokallm'),
        '--ks-pass', f'pass:{password}',
        '--key-pass', f'pass:{password}',
        '--out', final_apk,
        aligned,
    ])
    run([BUILD_TOOLS / 'apksigner', 'verify', '--verbose', '--print-certs', final_apk])
    run([BUILD_TOOLS / 'aapt2', 'dump', 'badging', final_apk])
    print('FINAL', final_apk, final_apk.stat().st_size)

if __name__ == '__main__':
    main()
