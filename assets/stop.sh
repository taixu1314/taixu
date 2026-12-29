#!/system/bin/sh
D=/data/local/tmp/taixu
if [ -f "$D/daemon.pid" ]; then
  P=$(cat "$D/daemon.pid" 2>/dev/null)
  [ -n "$P" ] && kill "$P" 2>/dev/null
fi
for p in $(pgrep -f "com.taixu.core.daemon.Main" 2>/dev/null); do kill "$p" 2>/dev/null; done
for p in $(pgrep -f "$D/evgrab" 2>/dev/null); do kill "$p" 2>/dev/null; done
sleep 0.4
rm -f "$D/daemon.pid" "$D/trig_quit"
if pgrep -f "com.taixu.core.daemon.Main" >/dev/null 2>&1; then
  for p in $(pgrep -f "com.taixu.core.daemon.Main" 2>/dev/null); do kill -9 "$p" 2>/dev/null; done
  sleep 0.2
fi
if pgrep -f "com.taixu.core.daemon.Main" >/dev/null 2>&1; then echo "still-running"; else echo "stopped"; fi
