"""Reads how an ELF file's segments are aligned (from Buddy's tools/guard.py)."""
import struct

# phones with 16 KB memory pages load only libraries laid out for them
PAGE_16K = 0x4000


def elf_info(data):
    """(e_machine, [p_align of each LOAD segment]) of an ELF file, or None for anything else."""
    try:
        return _elf_info(data)
    except struct.error:
        return None


def _elf_info(data):
    if len(data) < 52 or data[:4] != b"\x7fELF":
        return None
    is64, endian = data[4] == 2, "<" if data[5] == 1 else ">"
    (machine,) = struct.unpack_from(endian + "H", data, 18)
    if is64:
        phoff, = struct.unpack_from(endian + "Q", data, 32)
        phentsize, phnum = struct.unpack_from(endian + "HH", data, 54)
    else:
        phoff, = struct.unpack_from(endian + "I", data, 28)
        phentsize, phnum = struct.unpack_from(endian + "HH", data, 42)
    aligns = []
    for k in range(phnum):
        p = phoff + k * phentsize
        if p + phentsize > len(data):
            break
        (ptype,) = struct.unpack_from(endian + "I", data, p)
        if ptype == 1:  # PT_LOAD
            aligns.append(struct.unpack_from(endian + "Q", data, p + 48)[0] if is64
                          else struct.unpack_from(endian + "I", data, p + 28)[0])
    return machine, aligns
