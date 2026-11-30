#!/system/bin/sh
# Fallback without Shizuku: keeps the reader running until the next reboot.
while :; do
  APK=$(pm path vn.cardroid.slottest | head -1 | cut -d: -f2)
  CLASSPATH=$APK app_process / --nice-name=cardroid_live vn.cardroid.slottest.Live $APK >>/data/local/tmp/live.txt 2>&1
  sleep 2
done
