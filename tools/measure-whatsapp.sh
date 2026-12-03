#!/bin/sh
# Measure where WhatsApp storage went. Run on the phone (Termux), not on the PC.
#
#   scp -P 8022 tools/measure-whatsapp.sh phone:/sdcard/Download/
#   ssh -p 8022 phone 'sh /sdcard/Download/measure-whatsapp.sh'
#
# Reads only. Deletes nothing. Needs read access to Android/media, which Termux
# has once All Files Access is granted to it.

PKG="${1:-com.whatsapp}"
M="/storage/emulated/0/Android/media/$PKG/WhatsApp/Media"

if [ ! -d "$M" ]; then
    echo "not found: $M" >&2
    echo "pass the package as the first argument, e.g. com.whatsapp.w4b" >&2
    exit 1
fi

cd "$M" || exit 1

echo "package: $PKG"
echo "free:"
df -h /storage/emulated/0 | tail -1

echo
echo "== by folder =="
du -sh -- */ 2>/dev/null | sort -h

echo
echo "== hidden folders (galleries never see these) =="
du -sh -- .*/ 2>/dev/null | sort -h

echo
echo "== total =="
du -sh . 2>/dev/null

echo
echo "== bytes by year, video + images =="
find "WhatsApp Video" "WhatsApp Images" -type f -exec stat -c '%s %Y' {} + 2>/dev/null \
| awk '{y=int($2/31556952)+1970; b[y]+=$1; n[y]++} END{for(k in b) printf "  %d  %7.2f GB  %6d files\n", k, b[k]/1073741824, n[k]}' \
| sort

echo
echo "== video size buckets =="
find "WhatsApp Video" -type f -exec stat -c '%s' {} + 2>/dev/null \
| awk '{m=$1/1048576
        if (m>=100)   k=" >=100 MB"
        else if (m>=50)  k=" 50-100 MB"
        else if (m>=20)  k=" 20-50 MB"
        else if (m>=5)   k=" 5-20 MB"
        else             k=" <5 MB"
        c[k]++; s[k]+=$1}
       END{for(k in c) printf "  %-12s %6d files  %7.2f GB\n", k, c[k], s[k]/1073741824}' \
| sort -k1

echo
echo "== 10 largest files =="
find "WhatsApp Video" "WhatsApp Images" -type f -exec stat -c '%s %n' {} + 2>/dev/null \
| sort -rn | head -10 \
| awk '{printf "  %7.1f MB  %s\n", $1/1048576, substr($0, index($0,$2))}'

echo
echo "== same-size groups (duplicate candidates, not proof) =="
find "WhatsApp Video" "WhatsApp Images" -type f -exec stat -c '%s' {} + 2>/dev/null \
| awk '{c[$1]++} END{g=0; n=0; b=0; for(k in c) if(c[k]>1){g++; n+=c[k]-1; b+=k*(c[k]-1)} printf "  %d groups, %d redundant copies, %.2f GB at most\n", g, n, b/1073741824}'
