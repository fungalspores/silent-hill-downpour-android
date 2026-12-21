#!/usr/bin/env python3
"""Silent Hill: Downpour for Android — build driver (replaces build_apk.sh / compile_android.sh /
compile_one_android.sh / link_android.sh).

    build.py sdk [target ...]     ninja in the SDK (default: rexruntime rexgpu-xenos)
    build.py compile [jobs]       game TUs -> objects (resumable: skips up-to-date .o)
    build.py one SRC OBJ          one translation unit with the game's flags
    build.py link                 libdownpour.so + runtime libs -> out-android/ (+BRK patch, strip)
    build.py apk [--out FILE]     resources -> javac -> d8 -> native libs -> zip -> sign
    build.py all                  compile, link, apk
    build.py install [--out F]    apk + install on the device through Shizuku (pm install -r)

Every path is an environment variable with a default; nothing is hard-coded to one machine.
Requires: the ReXGlue SDK built for Android (out/build/android), the NDK sysroot, aapt2/zipalign
(see ANDROID_TOOLS.md), a JDK, llvm-strip, and the signing key.
"""
import argparse
import os
import re
import shutil
import subprocess
import sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

ROOT = Path(os.environ.get("SHD_ROOT", "/root/shd"))
TOOLS = Path(os.environ.get("ANDROID_TOOLS", "/root/android-tools"))
SDK = Path(os.environ.get("SHD_SDK", ROOT / "rexglue-sdk"))
GEN = Path(os.environ.get("SHD_GEN", ROOT / "codegen/generated/default"))
OBJ = Path(os.environ.get("SHD_OBJ", ROOT / "android-game-obj"))
OUT = Path(os.environ.get("SHD_OUT", ROOT / "out-android"))
BUILD = Path(os.environ.get("SHD_APK_BUILD", ROOT / "apk-build"))
KEY = Path(os.environ.get("SHD_KEYSTORE", "/root/downpour-key.keystore"))
KEY_ALIAS = os.environ.get("SHD_KEY_ALIAS", "downpour")
KEY_PASS = os.environ.get("SHD_KEY_PASS", "downpour123")
CXX = os.environ.get("SHD_CXX", ROOT / "android-standalone/bin/clang++")
SYSROOT = Path(os.environ.get("SHD_SYSROOT", TOOLS / "ndk/sysroot"))
PLATFORM = Path(os.environ.get("SHD_PLATFORM", TOOLS / "platforms/android-35/android.jar"))
MIN_SDK = os.environ.get("SHD_MIN_SDK", "30")
TARGET_SDK = os.environ.get("SHD_TARGET_SDK", "35")

LAUNCHER = ROOT / "launcher-src"
MANIFEST = LAUNCHER / "AndroidManifest.xml"
APK_LIBS = ["libSDL3.so", "librexruntime.so", "librexgpu-xenos.so", "libdownpour.so",
            "libmain_hook.so", "libfile_redirect_hook.so", "libgsl_alloc_hook.so",
            "libhook_impl.so", "libc++_shared.so"]
EXPECT_OBJECTS = 328

CXXFLAGS = ("-std=c++23 -O2 -DNDEBUG -fPIC -fvisibility=hidden -ffp-contract=off "
            "-fno-strict-aliasing -march=armv8-a -gline-tables-only -DREX_HAS_VULKAN=1 "
            '-DREXGLUE_BUILD_CONFIG="Release"')
INCLUDES = [SDK / "include", SDK / "out/build/android/rexglue-sdk/include", GEN, ROOT / "app-src",
            SDK / "src", SDK / "thirdparty/spdlog/include", SDK / "thirdparty/fmt/include",
            SDK / "thirdparty/simde", SDK / "thirdparty/simde/simde",
            SDK / "thirdparty/tomlplusplus/include", SDK / "thirdparty/utfcpp/source",
            SDK / "thirdparty/xxHash", SDK / "thirdparty/imgui", SDK / "thirdparty/sdl3/include"]


def run(cmd, **kw):
    cmd = [str(c) for c in cmd]
    print("+", " ".join(cmd)[:200] + (" ..." if len(" ".join(cmd)) > 200 else ""))
    return subprocess.run(cmd, check=True, **kw)


def manifest_version():
    text = MANIFEST.read_text()
    code = re.search(r'android:versionCode="(\d+)"', text).group(1)
    name = re.search(r'android:versionName="([^"]+)"', text).group(1)
    return code, name


# ---------------------------------------------------------------- SDK

def cmd_sdk(args):
    targets = args.targets or ["rexruntime", "rexgpu-xenos"]
    run(["ninja", "-C", SDK / "out/build/android", *targets])


# ---------------------------------------------------------------- game TUs

def tu_list():
    """(source, object) for every translation unit of libdownpour.so."""
    result = []
    for src in sorted(GEN.glob("shd_recomp.*.cpp")) + [GEN / "shd_init.cpp", GEN / "shd_register.cpp",
                                                        ROOT / "app-src/main.cpp",
                                                        SDK / "src/ui/windowed_app_main_sdl.cpp",
                                                        SDK / "src/ui/rex_app.cpp"]:
        base = src.stem
        if base == "main":
            obj = OBJ / "shd_main.o"
        elif base in ("windowed_app_main_sdl", "rex_app"):
            obj = OBJ / f"ui_{base}.o"
        else:
            obj = OBJ / f"{base}.o"
        result.append((src, obj))
    return result


def compile_one(src, obj, log=None):
    cmd = [CXX, *CXXFLAGS.split(), *[f"-I{p}" for p in INCLUDES], "-c", src, "-o", obj]
    r = subprocess.run([str(c) for c in cmd], capture_output=True, text=True)
    if r.returncode != 0:
        msg = f"FAILED: {src}\n{r.stderr[-4000:]}"
        print(msg, file=sys.stderr)
        if log:
            with open(log, "a") as f:
                f.write(msg + "\n")
        return False
    return True


def cmd_one(args):
    ok = compile_one(Path(args.src), Path(args.obj), ROOT / "compile_android.log")
    sys.exit(0 if ok else 1)


def cmd_compile(args):
    OBJ.mkdir(parents=True, exist_ok=True)
    todo = [(s, o) for s, o in tu_list() if not (o.exists() and o.stat().st_mtime >= s.stat().st_mtime)]
    print(f"{len(todo)} TUs to build (-j{args.jobs}), {len(tu_list()) - len(todo)} up to date")
    failed = 0
    with ThreadPoolExecutor(max_workers=args.jobs) as pool:
        for ok in pool.map(lambda so: compile_one(so[0], so[1], ROOT / "compile_android.log"), todo):
            if not ok:
                failed += 1
    n = len(list(OBJ.glob("*.o")))
    print(f"objects: {n}/{EXPECT_OBJECTS}, failed {failed}")
    if failed or n < EXPECT_OBJECTS:
        sys.exit(1)


# ---------------------------------------------------------------- link

def cmd_link(args):
    objs = sorted(OBJ.glob("*.o"))
    if len(objs) < EXPECT_OBJECTS:
        sys.exit(f"only {len(objs)} objects in {OBJ}, expected {EXPECT_OBJECTS} (run: build.py compile)")
    libs = SDK / "out/linux-arm64"
    hooks = SDK / "out/build/android/adrenotools/src/hook"
    OUT.mkdir(parents=True, exist_ok=True)
    for old in OUT.glob("*.so"):
        old.unlink()
    run([CXX, "-shared", "-Wl,-soname,libdownpour.so", "-Wl,--no-undefined", *objs,
         f"-L{libs}", f"-L{SYSROOT}/usr/lib/aarch64-linux-android/{MIN_SDK}",
         f"-L{SYSROOT}/usr/lib/aarch64-linux-android",
         "-lrexruntime", "-lrexgpu-xenos", "-lSDL3", "-lc++_shared", "-lc", "-lm", "-ldl",
         "-landroid", "-llog", "-o", OUT / "libdownpour.so"])
    for so in ("librexruntime.so", "librexgpu-xenos.so", "libSDL3.so"):
        shutil.copy2(libs / so, OUT / so)
    for so in ("libmain_hook.so", "libfile_redirect_hook.so", "libgsl_alloc_hook.so", "libhook_impl.so"):
        shutil.copy2(hooks / so, OUT / so)
    shutil.copy2(SYSROOT / "usr/lib/aarch64-linux-android/libc++_shared.so", OUT / "libc++_shared.so")
    run([sys.executable, Path(__file__).with_name("brk_patch.py"), *sorted(OUT.glob("*.so"))])
    for so in OUT.glob("*.so"):
        run(["llvm-strip", "--strip-all", so])
    for so in sorted(OUT.glob("*.so")):
        print(f"{so.name:28s} {so.stat().st_size / 1048576:6.1f} MB")


# ---------------------------------------------------------------- APK

def cmd_apk(args):
    out_apk = Path(args.out or ROOT / "downpour.apk")
    missing = [l for l in APK_LIBS if not (OUT / l).exists()]
    if missing:
        sys.exit(f"missing native libs in {OUT}: {missing} (run: build.py link)")
    code, name = manifest_version()
    aapt2 = TOOLS / "bin/aapt2"
    zipalign = TOOLS / "bin/zipalign"
    d8 = TOOLS / "build-tools/34/lib/d8.jar"
    apksigner = TOOLS / "build-tools/34/lib/apksigner.jar"
    if BUILD.exists():
        shutil.rmtree(BUILD)
    (BUILD / "obj").mkdir(parents=True)
    (BUILD / "gen").mkdir(parents=True)

    print("=== 1. resources (aapt2 via qemu) ===")
    run([aapt2, "compile", "--dir", LAUNCHER / "res", "-o", BUILD / "res.zip"])
    run([aapt2, "link", "-o", BUILD / "base.apk", "--manifest", MANIFEST, "-I", PLATFORM,
         "-A", LAUNCHER / "assets", "--java", BUILD / "gen",
         f"--min-sdk-version", MIN_SDK, f"--target-sdk-version", TARGET_SDK,
         f"--version-code", code, f"--version-name", name, "--auto-add-overlay", BUILD / "res.zip"])

    print("=== 2. javac ===")
    sources = [str(p) for d in (LAUNCHER / "com", LAUNCHER / "org", BUILD / "gen") for p in Path(d).rglob("*.java")]
    run(["javac", "-source", "17", "-target", "17", "-classpath", PLATFORM, "-d", BUILD / "obj", *sources])

    print("=== 3. d8 -> classes.dex ===")
    classes = [str(p) for p in (BUILD / "obj").rglob("*.class")]
    run(["java", "-cp", d8, "com.android.tools.r8.D8", "--release", "--lib", PLATFORM,
         "--min-api", MIN_SDK, "--output", BUILD, *classes])

    print("=== 4. native libraries ===")
    libdir = BUILD / "lib/arm64-v8a"
    libdir.mkdir(parents=True)
    for so in APK_LIBS:
        shutil.copy2(OUT / so, libdir / so)

    print("=== 5. packaging ===")
    app = BUILD / "app.apk"
    shutil.copy2(BUILD / "base.apk", app)
    run(["zip", "-q", app, "classes.dex"], cwd=BUILD)
    run(["zip", "-q", "-0", app, *[f"lib/arm64-v8a/{so}" for so in APK_LIBS]], cwd=BUILD)

    print("=== 6. zipalign + sign ===")
    run([zipalign, "-f", "4", app, BUILD / "aligned.apk"])
    run(["java", "-jar", apksigner, "sign", "--ks", KEY, "--ks-pass", f"pass:{KEY_PASS}",
         "--ks-key-alias", KEY_ALIAS, "--key-pass", f"pass:{KEY_PASS}",
         "--v1-signing-enabled", "true", "--v2-signing-enabled", "true", "--v3-signing-enabled", "true",
         f"--min-sdk-version", MIN_SDK, "--out", out_apk, BUILD / "aligned.apk"])
    run(["java", "-jar", apksigner, "verify", "--print-certs", out_apk])
    print(f"=== DONE: {out_apk} ({out_apk.stat().st_size / 1048576:.1f} MB) ===")


def cmd_install(args):
    """apk + pm install -r through Shizuku; the APK goes over the shared Documents/Projects/shd
    folder (Minis mount) because the shell cannot read files from this sandbox directly."""
    cmd_apk(argparse.Namespace(out=args.out))
    apk = Path(args.out or ROOT / "downpour.apk")
    mounted = Path(os.environ.get("SHD_DEVICE_DIR", "/var/minis/mounts/Projects/shd"))
    if not mounted.is_dir():
        sys.exit(f"device folder {mounted} is not mounted")
    shutil.copy2(apk, mounted / apk.name)
    remote = f"/sdcard/Documents/Projects/shd/{apk.name}"
    subprocess.run(["android-shizuku-cli", "exec",
                    f"cp {remote} /data/local/tmp/shd.apk && pm install -r /data/local/tmp/shd.apk"], check=True)


def cmd_all(args):
    cmd_compile(argparse.Namespace(jobs=args.jobs))
    cmd_link(args)
    cmd_apk(args)


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = ap.add_subparsers(dest="cmd", required=True)
    sub.add_parser("sdk").add_argument("targets", nargs="*")
    sub.add_parser("compile").add_argument("jobs", nargs="?", type=int, default=4)
    p = sub.add_parser("one")
    p.add_argument("src")
    p.add_argument("obj")
    sub.add_parser("link")
    sub.add_parser("apk").add_argument("--out")
    sub.add_parser("install").add_argument("--out")
    p = sub.add_parser("all")
    p.add_argument("jobs", nargs="?", type=int, default=4)
    args = ap.parse_args()
    {"sdk": cmd_sdk, "compile": cmd_compile, "one": cmd_one, "link": cmd_link, "apk": cmd_apk,
     "install": cmd_install, "all": cmd_all}[args.cmd](args)


if __name__ == "__main__":
    main()
