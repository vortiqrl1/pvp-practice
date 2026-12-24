#!/bin/bash
# Prints public signatures of the named classes (names only, no game code).
IFS=: read -ra JARS <<< "$(cat cp.txt)"
: > /tmp/index
for j in "${JARS[@]}"; do [[ $j == *.jar ]] && unzip -Z1 "$j" 2>/dev/null | grep '\.class$' | grep -E '^net/(minecraft|fabricmc)' >> /tmp/index; done
for n in $(cat tools/probe.txt); do
  for c in $(grep -E "/$n\.class$" /tmp/index | sort -u); do
    c=${c%.class}; javap -cp "$(cat cp.txt)" "${c//\//.}" | sed 's/java\.lang\.//g; s/net\.minecraft\./n.m./g'
  done
done
