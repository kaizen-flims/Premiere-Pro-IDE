#!/usr/bin/env bash
# Produce a network-independent Android asset pack. The upstream kit is read-only.
set -euo pipefail
kit=$(realpath "$1")
out=$(realpath -m "$2/app/src/main/assets/glass")
test "$(git -C "$kit" rev-parse HEAD:src/components/liquid-glass)" = ac593238d42c0c2d84bfa25505f03e3df54825b4
base=$(cd "$(dirname "$0")" && pwd)
temp=$(mktemp -d)
trap 'rm -rf "$temp"' EXIT
cp "$base"/{package*.json,index.html,site.css,app.tsx} "$temp/"
cp -R "$kit/src/components/liquid-glass" "$temp/kit"
diff -qr "$kit/src/components/liquid-glass" "$temp/kit"
cd "$temp"
npm ci --ignore-scripts --no-fund --no-audit
mkdir -p "$out/notices"
cp index.html "$out/"
cp "$kit/LICENSE" "$out/notices/Liquid-Glass-UI.txt"
for dep in react react-dom scheduler @ui-sdk/react @ui-sdk/core tailwindcss; do
  cp "node_modules/$dep/LICENSE" "$out/notices/$(basename "$(dirname "$dep")")-$(basename "$dep").txt"
done
node_modules/.bin/esbuild app.tsx --bundle --minify --target=chrome111 --jsx=automatic --legal-comments=inline '--define:process.env.NODE_ENV="production"' --outfile="$out/app.js"
node_modules/.bin/tailwindcss -i site.css -o "$out/site.css" --minify
test -s "$out/app.js"
grep -q 'webgl2' "$out/app.js"
echo "Bundled Liquid Glass UI $(git -C "$kit" rev-parse --short HEAD) locally"
# Android loads one self-contained document. No initial HTTPS request or
# intercepted navigation is required, even with network loading disabled.
python3 - "$out" <<'PY'
from pathlib import Path
import sys,base64,hashlib
root=Path(sys.argv[1])
html=(root/'index.html').read_text()
css=(root/'site.css').read_text()
js=(root/'app.js').read_text()
assert '</script' not in js.lower() and '</style' not in css.lower()
sri=base64.b64encode(hashlib.sha256(js.encode()).digest()).decode()
html=html.replace("script-src 'self'","script-src 'sha256-"+sri+"'")
html=html.replace('<link rel="stylesheet" href="./site.css">','<style>'+css+'</style>')
html=html.replace('<script defer src="./app.js"></script>','<script>'+js+'</script>')
assert 'src="./' not in html and len(html.encode())<900000
(root/'index.html').write_text(html)
(root/'app.js').unlink()
(root/'site.css').unlink()
PY
