#!/system/bin/sh
D=/data/local/tmp/taixu
OLD=/data/local/tmp/sfghost
cd "$D" || exit 1

# Mutual exclusion with the legacy sfghost daemon (EVIOCGRAB and SF layer z-order conflict)
if [ -f "$OLD/daemon.pid" ]; then
  OP=$(cat "$OLD/daemon.pid" 2>/dev/null)
  if [ -n "$OP" ] && [ -d "/proc/$OP" ] && grep -q "com.taixu.sfghost.Main" "/proc/$OP/cmdline" 2>/dev/null; then
    echo "conflict:legacy sfghost running ($OP), stop it first"; exit 3
  fi
fi
if pgrep -f "com.taixu.sfghost.Main" >/dev/null 2>&1; then
  echo "conflict:legacy sfghost running, stop it first"; exit 3
fi

if [ -f "$D/daemon.pid" ]; then
  P=$(cat "$D/daemon.pid" 2>/dev/null)
  if [ -n "$P" ] && [ -d "/proc/$P" ] && grep -q "com.taixu.core.daemon.Main" "/proc/$P/cmdline" 2>/dev/null; then
    echo "already:$P"; exit 0
  fi
fi
for p in $(pgrep -f "$D/evgrab" 2>/dev/null); do kill "$p" 2>/dev/null; done
rm -f "$D/daemon.pid"
CLASSPATH="$D/daemon.dex" nohup /system/bin/app_process /system/bin com.taixu.core.daemon.Main </dev/null >>"$D/stdout.log" 2>&1 &
sleep 1.5
P=$(cat "$D/daemon.pid" 2>/dev/null)
if [ -n "$P" ] && [ -d "/proc/$P" ]; then echo "started:$P"; else echo "failed"; fi
