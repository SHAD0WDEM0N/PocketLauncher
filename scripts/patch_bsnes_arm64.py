#!/usr/bin/env python3
"""Save AAPCS64 callee-saved d8-d15 in the pinned libco coroutine switch."""
from pathlib import Path
import sys

path = Path(sys.argv[1])
source = path.read_text()
# Context has 512 bytes. The new slots start after the two saved SP/LR words.
edits = (
    (
        '      "  stp x16, x30, [x1, #160]\\n"\n',
        '      "  stp x16, x30, [x1, #160]\\n"\n'
        '      "  stp d8, d9, [x1, #176]\\n"\n'
        '      "  stp d10, d11, [x1, #192]\\n"\n'
        '      "  stp d12, d13, [x1, #208]\\n"\n'
        '      "  stp d14, d15, [x1, #224]\\n"\n',
    ),
    (
        '      "  ldp x16, x17, [x0, #160]\\n"\n',
        '      "  ldp x16, x17, [x0, #160]\\n"\n'
        '      "  ldp d8, d9, [x0, #176]\\n"\n'
        '      "  ldp d10, d11, [x0, #192]\\n"\n'
        '      "  ldp d12, d13, [x0, #208]\\n"\n'
        '      "  ldp d14, d15, [x0, #224]\\n"\n',
    ),
    (
        '   ptr[21] = (uintptr_t)entrypoint; /* PC (link register x31 gets saved here). */\n',
        '   ptr[21] = (uintptr_t)entrypoint; /* PC (link register x31 gets saved here). */\n'
        '   for (unsigned i = 22; i < 30; ++i) ptr[i] = 0; /* d8-d15 */\n',
    ),
)
for before, after in edits:
    if after in source:
        continue
    if source.count(before) != 1:
        raise SystemExit("Unexpected libco source; re-audit the pinned patch")
    source = source.replace(before, after)
path.write_text(source)
