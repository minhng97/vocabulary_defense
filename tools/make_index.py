"""Cập nhật game cho app: python tools/make_index.py voc_def_0.9.xx.html
Chép file hub mới vào app/src/main/assets/index.html và chèn sẵn tools/tts_shim.js (giọng đọc Android) ngay sau <head>."""
import sys, pathlib
root = pathlib.Path(__file__).resolve().parent.parent
h = pathlib.Path(sys.argv[1]).read_text(encoding="utf-8")
shim = (root / "tools" / "tts_shim.js").read_text(encoding="utf-8")
i = h.index("<head>") + len("<head>")
out = h[:i] + "\n<script>" + shim + "</script>" + h[i:]
(root / "app/src/main/assets/index.html").write_text(out, encoding="utf-8")
print("OK →", root / "app/src/main/assets/index.html")
