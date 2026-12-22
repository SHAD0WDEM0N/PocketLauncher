#!/usr/bin/env python3
"""Exclude xBRZ and the pre-Android-8 private buffer API from the pinned N64 trial.

The two code paths carry GPLv3-family grants; this removes them, not their
notices or the need for whole-binary licence review. Android minSdk is 26.
"""
from pathlib import Path
import re
import sys

HQ = "GLideN64/src/GLideNHQ/"
BUFFER = "GLideN64/src/Graphics/OpenGLContext/GraphicBuffer/"


def replace_once(text, old, new):
    if text.count(old) != 1:
        raise ValueError("Expected exactly one upstream anchor: " + repr(old))
    return text.replace(old, new, 1)


def substitute_once(text, pattern, replacement):
    result, count = re.subn(pattern, replacement, text, flags=re.M | re.S)
    if count != 1:
        raise ValueError("Unexpected upstream structure: " + pattern)
    return result


def patch(root):
    root = Path(root)
    pending = {}

    def edit(path, transform):
        current = (root / path).read_text()
        pending[path] = transform(current)

    def remove_make_inputs(text):
        for path in (
            "src/Graphics/OpenGLContext/GraphicBuffer/PrivateApi/GraphicBuffer.cpp",
            "src/GLideNHQ/TextureFilters_xbrz.cpp",
        ):
            line = [line for line in text.splitlines(keepends=True)
                    if "$(VIDEODIR_GLIDEN64)/" + path in line]
            if len(line) != 1 or not line[0].rstrip().endswith(chr(92)):
                raise ValueError("Unexpected make input: " + path)
            text = replace_once(text, line[0], "")
        return text

    edit("Makefile.common", remove_make_inputs)
    edit(HQ + "TextureFilters.h", lambda s: replace_once(
        s, '#include "TextureFilters_xbrz.h"\n', ""))

    edit(HQ + "TextureFilters.cpp", lambda s: substitute_once(
        s, r"^\s*case BRZ2X_ENHANCEMENT:.*?(?=^\s*case HQ4X_ENHANCEMENT:)", ""))

    def filter_options(text):
        text = substitute_once(text,
            r"^\s*case BRZ3X_ENHANCEMENT:.*?(?=^\s*default:)", "")
        return replace_once(text, "_options = options;", """// Ignore stale xBRZ preferences without changing ordinary scaling.
    const auto enhancementOption = options & ENHANCEMENT_MASK;
    if (enhancementOption >= BRZ2X_ENHANCEMENT &&
        enhancementOption <= BRZ6X_ENHANCEMENT)
        options &= ~ENHANCEMENT_MASK;
    _options = options;""")

    edit(HQ + "TxFilter.cpp", filter_options)

    def option_table(text):
        for scale in range(2, 7):
            text = replace_once(text, f"BRZ{scale}X_ENHANCEMENT", "NO_ENHANCEMENT")
        return text

    edit("GLideN64/src/TextureFilterHandler.cpp", option_table)

    def core_options(text):
        for scale in range(2, 7):
            text = replace_once(text, f'            {{"{scale}xBRZ", NULL}},\n', "")
        return text

    edit("libretro/libretro_core_options.h", core_options)

    def buffer_header(text):
        text = replace_once(text,
            "#include <Graphics/OpenGLContext/GraphicBuffer/PrivateApi/GraphicBuffer.h>\n", "")
        text = replace_once(text, "\tstatic int getApiLevel();\n", "")
        text = replace_once(text, "\tbool m_private;\n", "")
        text = replace_once(text, "\tGraphicBuffer* m_privateGraphicBuffer;\n", "")
        text = replace_once(text, "\tAHardwareBuffer* m_publicGraphicBuffer;", 
                            "\tAHardwareBuffer* m_publicGraphicBuffer = nullptr;")
        return replace_once(text, "\tunsigned int m_stride;\n", "")

    edit(BUFFER + "GraphicBufferWrapper.h", buffer_header)

    def buffer_cpp(text):
        # Preserve the upstream attribution and the header contract. Replace
        # the obsolete private path with a public-only wrapper using the
        # existing AndroidHardwareBufferCompat implementation.
        text = replace_once(text, "#include <dlfcn.h>\n#include <sys/system_properties.h>\n#include <sstream>\n", "#include <cerrno>\n")
        start = text.index("GraphicBufferWrapper::GraphicBufferWrapper()")
        end = text.rfind("\n}")
        if start >= end or "getApiLevel() <= 23" not in text:
            raise ValueError("Unexpected upstream buffer implementation")
        return text[:start] + """GraphicBufferWrapper::GraphicBufferWrapper() = default;

GraphicBufferWrapper::~GraphicBufferWrapper() { release(); }

bool GraphicBufferWrapper::isSupportAvailable() {
    return AndroidHardwareBufferCompat::IsSupportAvailable();
}

bool GraphicBufferWrapper::isPublicSupportAvailable() {
    return isSupportAvailable();
}

bool GraphicBufferWrapper::allocate(const AHardwareBuffer_Desc *desc) {
    if (!desc || !isSupportAvailable()) return false;
    release();
    return AndroidHardwareBufferCompat::GetInstance().Allocate(desc, &m_publicGraphicBuffer) == 0;
}

int GraphicBufferWrapper::lock(uint64_t usage, void **out_virtual_address) {
    if (!m_publicGraphicBuffer || !out_virtual_address) return -EINVAL;
    return AndroidHardwareBufferCompat::GetInstance().Lock(
        m_publicGraphicBuffer, usage, -1, nullptr, out_virtual_address);
}

void GraphicBufferWrapper::release() {
    if (m_publicGraphicBuffer) {
        AndroidHardwareBufferCompat::GetInstance().Release(m_publicGraphicBuffer);
        m_publicGraphicBuffer = nullptr;
    }
}

void GraphicBufferWrapper::unlock() {
    if (m_publicGraphicBuffer)
        AndroidHardwareBufferCompat::GetInstance().Unlock(m_publicGraphicBuffer, nullptr);
}

EGLClientBuffer GraphicBufferWrapper::getClientBuffer() {
    return m_publicGraphicBuffer ? eglGetNativeClientBufferANDROID(m_publicGraphicBuffer) : nullptr;
}

unsigned GraphicBufferWrapper::getStride() const {
    if (!m_publicGraphicBuffer) return 0;
    AHardwareBuffer_Desc desc{};
    AndroidHardwareBufferCompat::GetInstance().Describe(m_publicGraphicBuffer, &desc);
    return desc.stride;
}
""" + text[end:]

    edit(BUFFER + "GraphicBufferWrapper.cpp", buffer_cpp)

    # Only commit the patch once every anchored edit has succeeded.
    for path, content in pending.items():
        if "xbrz::" in content or "PrivateApi/GraphicBuffer" in content:
            raise ValueError("Excluded dependency remains: " + path)
    for path, content in pending.items():
        (root / path).write_text(content)


if __name__ == "__main__":
    patch(sys.argv[1])
