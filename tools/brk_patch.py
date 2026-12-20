#!/usr/bin/env python3
"""BRK -> RET patch for all executable PT_LOAD segments (clang brk-stubs in
deleting destructors of abstract classes cause SIGTRAP on Android/arm64)."""
import struct
import sys

def patch(path):
    data = bytearray(open(path, 'rb').read())
    if data[:4] != b'\x7fELF':
        print(f"{path}: not ELF, skipped"); return
    e_phoff = struct.unpack_from('<Q', data, 0x20)[0]
    e_phentsize = struct.unpack_from('<H', data, 0x36)[0]
    e_phnum = struct.unpack_from('<H', data, 0x38)[0]
    n = 0
    for i in range(e_phnum):
        off = e_phoff + i * e_phentsize
        p_type, p_flags = struct.unpack_from('<II', data, off)[0], struct.unpack_from('<I', data, off + 4)[0]
        p_offset = struct.unpack_from('<Q', data, off + 8)[0]
        p_filesz = struct.unpack_from('<Q', data, off + 32)[0]
        if p_type == 1 and (p_flags & 1):
            for j in range(p_offset, p_offset + p_filesz - 3, 4):
                w = struct.unpack_from('<I', data, j)[0]
                if (w & 0xFFE0001F) == 0xD4200000:
                    struct.pack_into('<I', data, j, 0xD65F03C0)
                    n += 1
    if n:
        open(path, 'wb').write(data)
    print(f"{path}: BRK patched {n}")

for p in sys.argv[1:]:
    patch(p)
