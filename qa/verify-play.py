"""Validate identifiers, device permissions and 16 KiB ELF alignment in a Play bundle."""

import struct
import sys
import zipfile
from collections import defaultdict
from xml.etree import ElementTree

manifest = ElementTree.parse(sys.argv[2]).getroot()
android = "{http://schemas.android.com/apk/res/android}"
assert manifest.attrib["package"] == "com.sync30.converter"
assert manifest.attrib[android + "versionCode"] == "5"
assert manifest.attrib[android + "versionName"] == "2.2.0"
assert manifest.find("uses-sdk").attrib[android + "targetSdkVersion"] == "36"
assert manifest.find("application").get(android + "debuggable") != "true"
permissions = [node.get(android + "name") for node in manifest if node.tag.startswith("uses-permission")]
assert not permissions, permissions

libs = defaultdict(set)
with zipfile.ZipFile(sys.argv[1]) as bundle:
    assert "base/assets/notices/index.html" in bundle.namelist()
    assert len([name for name in bundle.namelist() if name.startswith("base/assets/notices/") and name.endswith(".html")]) >= 11
    for name in bundle.namelist():
        if not name.startswith("base/lib/") or not name.endswith(".so"):
            continue
        _, _, abi, library = name.split("/")
        image = bundle.read(name)
        assert image[:6] == b"\x7fELF\x02\x01", name
        pos = struct.unpack_from("<Q", image, 32)[0]
        size, count = struct.unpack_from("<HH", image, 54)
        segments = []
        for index in range(count):
            entry = pos + index * size
            if struct.unpack_from("<I", image, entry)[0] != 1:
                continue
            offset, virtual = struct.unpack_from("<QQ", image, entry + 8)
            align = struct.unpack_from("<Q", image, entry + 48)[0]
            assert align >= 16384 and (virtual - offset) % 16384 == 0, (name, align)
            segments.append(align)
        assert segments, name
        libs[abi].add(library)
        print(name, segments)
assert set(libs) == {"arm64-v8a", "x86_64"}, list(libs)
assert libs["arm64-v8a"] == libs["x86_64"]
assert {"libffmpegkit.so", "libavcodec.so", "libc++_shared.so"} <= libs["arm64-v8a"]
