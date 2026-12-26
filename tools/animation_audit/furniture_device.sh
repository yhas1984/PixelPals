#!/usr/bin/env bash
# Collect completed pairs and resume the disposable UI suite only during idle periods.
set -eu -o pipefail
cd "$(dirname "$0")/../.."
pkg=com.pixelpals.app.backupqafurniture
runner="$pkg.test/androidx.test.runner.AndroidJUnitRunner"
root=artifacts/muebles-pantalla
series=${SERIES:-live}
indices=${INDICES:-$(seq -s, 0 47)}
passes=${PASSES:-timing,visual}
[[ $passes == timing || $passes == timing,visual ]]
[[ $series =~ ^[a-z0-9]+$ && $indices =~ ^[0-9]+(,[0-9]+)*$ ]]
mkdir -p "$root/$series"
phone() { adb -s "${ANDROID_SERIAL:?set ANDROID_SERIAL}" "$@"; }
collect() {
    local name folders=""
    while read -r name; do
        [[ $name =~ ^[A-Z_]+$ ]] || continue
        if [[ $passes == timing ]]; then
            if [[ ! -s "$root/$series/timing/$name/done.txt" ]]; then folders="$folders timing/$name"; fi
        elif [[ $series == contact ]]; then
            if [[ ! -s "$root/$series/visual/$name/done.txt" ]]; then folders="$folders visual/$name"; fi
        elif [[ ! -s "$root/$series/visual/$name/done.txt" || ! -s "$root/$series/timing/$name/done.txt" ]]; then
            folders="$folders timing/$name visual/$name"
        fi
    done < <(awk -v s="$series" -v p="${passes##*,}" '$1=="DONE"&&$3==s&&$4==p {print $5}' "$root/events.txt" | sort -u)
    [[ -n $folders ]] || return 0
    local staging
    staging=$(mktemp -d "$root/download.XXXXXX")
    if phone exec-out "run-as $pkg sh -c 'cd files/furniture/$series && tar cf - $folders'" | tar -xf - -C "$staging"; then
        for path in $folders; do
            mkdir -p "$root/$series/$path"
            mv "$staging/$path/"* "$root/$series/$path/"
        done
        find "$staging" -depth -type d -empty -exec rmdir {} \;
    fi
}
idle() {
    local status age
    status=$(phone shell 'dumpsys power | grep -E "mWakefulness=|lastUserActivityTime=|lastUserActivityTimeNoChangeLights="') || return 1
    grep -q 'mWakefulness=Awake' <<<"$status" || return 1
    age=$(sed -En 's/.*\(([0-9]+) ms ago\).*/\1/p' <<<"$status" | sort -n | head -1)
    [[ $age =~ ^[0-9]+$ && $age -ge 10000 ]] || return 1
    phone shell 'dumpsys window | grep "mDreamingLockscreen=false" > /dev/null' || return 1
    phone shell 'dumpsys activity |grep -F "ActiveInstrumentation" > /dev/null && exit 1 || exit 0'
}
end=$((SECONDS + ${WINDOW_SECONDS:-300}))
while (( SECONDS < end )); do
    if [[ -f "$root/stop-$series" ]]; then break; fi
    if phone exec-out "run-as $pkg cat files/furniture/events.txt" > "$root/progress.tmp" && [[ -s "$root/progress.tmp" ]]; then
        mv "$root/progress.tmp" "$root/events.txt"
        tail -1 "$root/events.txt"
        if ! tail -1 "$root/events.txt" | grep -q "^PASS .* timing "; then collect; fi
        if tail -1 "$root/events.txt" | grep -q "^FINISHED $series "; then break; fi
    fi
    if idle; then
        echo "Starting $series $(date +%T)"
        phone shell am instrument -w -e class com.pixelpals.app.feature.home.FurnitureScreen#live \
            -e series "$series" -e passes "$passes" -e indices "$indices" "$runner" \
            > "$root/$series-$(date +%H%M%S).log" || true
    fi
    sleep 5
done
