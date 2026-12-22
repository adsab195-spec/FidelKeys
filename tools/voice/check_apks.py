from pathlib import Path
import sys, zipfile
for apk in sorted(Path(sys.argv[1]).glob("*.apk")):
    with zipfile.ZipFile(apk) as z:
        libs = [i for i in z.infolist() if i.filename.startswith("lib/") and i.filename.endswith(".so")]
        abis = {i.filename.split("/")[1] for i in libs}
        if abis != {"arm64-v8a"}:
            raise SystemExit(f"{apk}: unexpected ABIs {abis}")
        if not any(i.filename.endswith("/libonnxruntime.so") for i in libs):
            raise SystemExit(f"{apk}: missing ONNX Runtime")
        print(f"{apk.name}: {apk.stat().st_size / 1048576:.2f} MiB; native compressed {sum(i.compress_size for i in libs)/1048576:.2f} MiB")
        for i in sorted(libs, key=lambda i: -i.compress_size):
            print(f"  {i.filename}: {i.compress_size/1048576:.2f} MiB")
