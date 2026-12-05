#!/usr/bin/env bash
# الاستخدام: ./bump.sh "🆕 ميزة" "🐞 إصلاح"
set -e
cd "$(dirname "$0")"
V=$(python3 -c "import json;print(json.load(open('version.json'))['v']+1)")
python3 - "$V" "$@" <<'PY'
import json,sys
v=int(sys.argv[1]);notes=sys.argv[2:] or ["🔧 تحسينات"]
json.dump({"v":v,"notes":notes},open("version.json","w"),ensure_ascii=False)
PY
sed -i "s/const APP_V=[0-9]*;/const APP_V=$V;/" index.html
sed -i "s/goals3d-v[0-9]*/sales-track-v$V/" sw.js
echo "الإصدار بقى $V"
