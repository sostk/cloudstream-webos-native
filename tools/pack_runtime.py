#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Pack plugin runtime directories as the archives a CSWEB_RUNTIME_DOWNLOAD package downloads.

usage: pack_runtime.py --out <dir> --url-base <url> [--header <file>] [--aot-path <path>] <runtime dir>...
   e.g. pack_runtime.py --out build/rt --header gen/x.hpp \
            --url-base https://github.com/sostk/cloudstream-webos-native/releases/download/v0.9.3 \
            runtime/dist/runtime-aarch64 runtime/dist/runtime-armv7

For each runtime, writes <out>/runtime-<arch>-<first 16 hex of SHA-256>.tar.gz and prints a JSON line
with arch, sha256, size, unpacked, url (<url base>/<file name>) and file. With --header, also writes
the C++ header runtime_install.cpp includes: a table of every archive, from which the app takes the
one for the TV's kernel. The archive is what core/tar_gz.cpp accepts, and is reproducible for the
same input: ustar entries sorted by name under runtime-<arch>/, regular files and directories only,
uid/gid 0, fixed mtime, mode 0755 (directories, files with an execute bit) or 0644, gzip without a
name or time. Symlinks, devices and anything else in the directory are refused.

With --aot-path (/tmp/<app id>/rt of the package), a runtime whose boot image (AOT.json) was compiled
for another path is refused: the app would start it without the image. tools/retarget-aot.sh compiles
it again for that path.
"""
import argparse
import gzip
import hashlib
import io
import json
import os
import stat
import sys
import tarfile

EPOCH = 1262304000  # 2010-01-01, as the kit's mkipk


def entries(root):
    out = []
    for dirpath, dirnames, filenames in os.walk(root):
        dirnames.sort()
        for name in sorted(dirnames + filenames):
            full = os.path.join(dirpath, name)
            st = os.lstat(full)
            rel = os.path.relpath(full, root)
            if stat.S_ISDIR(st.st_mode):
                out.append((rel, None, st))
            elif stat.S_ISREG(st.st_mode):
                out.append((rel, full, st))
            else:
                sys.exit(f"pack_runtime: {rel}: not a regular file or directory")
    return sorted(out, key=lambda e: e[0])


def check_aot(runtime, aot_path):
    try:
        with open(os.path.join(runtime, "AOT.json")) as f:
            stable = json.load(f).get("stable_path")
    except FileNotFoundError:
        return  # no boot image: started imageless whatever the path
    if stable != aot_path:
        sys.exit(f"pack_runtime: {runtime}: boot image compiled for {stable}, but this package links {aot_path}; "
                 f"run tools/retarget-aot.sh {runtime} {aot_path}")


def pack(runtime, out, url_base, aot_path=None):
    root = os.path.abspath(runtime)
    top = os.path.basename(root.rstrip("/"))
    if not top.startswith("runtime-"):
        sys.exit(f"pack_runtime: {runtime}: the directory must be named runtime-<arch>")
    if aot_path:
        check_aot(root, aot_path)
    arch = top[len("runtime-"):]
    raw = io.BytesIO()
    unpacked = 0
    with tarfile.open(fileobj=raw, mode="w", format=tarfile.USTAR_FORMAT) as tar:
        top_info = tarfile.TarInfo(top)
        top_info.type, top_info.mode, top_info.mtime = tarfile.DIRTYPE, 0o755, EPOCH
        tar.addfile(top_info)
        for rel, full, st in entries(root):
            info = tarfile.TarInfo(f"{top}/{rel}")
            info.mtime, info.uid, info.gid, info.uname, info.gname = EPOCH, 0, 0, "", ""
            if full is None:
                info.type, info.mode = tarfile.DIRTYPE, 0o755
                tar.addfile(info)
            else:
                info.mode = 0o755 if st.st_mode & 0o111 else 0o644
                info.size = st.st_size
                unpacked += st.st_size
                with open(full, "rb") as f:
                    tar.addfile(info, f)
    gz = io.BytesIO()
    with gzip.GzipFile(filename="", mode="wb", fileobj=gz, compresslevel=9, mtime=0) as z:
        z.write(raw.getvalue())
    data = gz.getvalue()
    sha = hashlib.sha256(data).hexdigest()
    name = f"{top}-{sha[:16]}.tar.gz"
    os.makedirs(out, exist_ok=True)
    with open(os.path.join(out, name), "wb") as f:
        f.write(data)
    return {"arch": arch, "sha256": sha, "size": len(data), "unpacked": unpacked,
            "url": url_base.rstrip("/") + "/" + name, "file": name}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", required=True)
    ap.add_argument("--url-base", required=True)
    ap.add_argument("--header")
    ap.add_argument("--aot-path")
    ap.add_argument("runtimes", nargs="+")
    args = ap.parse_args()
    infos = [pack(r, args.out, args.url_base, args.aot_path) for r in args.runtimes]
    if len({i["arch"] for i in infos}) != len(infos):
        sys.exit("pack_runtime: two runtimes of the same architecture")
    if args.header:
        os.makedirs(os.path.dirname(os.path.abspath(args.header)), exist_ok=True)
        rows = ",\n".join(f'    {{"{i["arch"]}", "{i["sha256"]}", {i["size"]}LL, {i["unpacked"]}LL, "{i["url"]}"}}'
                           for i in infos)
        with open(args.header, "w") as f:
            f.write("// Generated by tools/pack_runtime.py: the runtime archives this package downloads.\n"
                    "#pragma once\n"
                    "struct CswebRuntimeArchiveRow {\n"
                    "    const char *arch, *sha256;\n"
                    "    long long size, unpacked;\n"
                    "    const char *url;\n"
                    "};\n"
                    f"static const CswebRuntimeArchiveRow kCswebRuntimeArchives[] = {{\n{rows}\n}};\n")
    for i in infos:
        print(json.dumps(i))


if __name__ == "__main__":
    main()
