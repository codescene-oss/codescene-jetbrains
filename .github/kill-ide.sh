#!/usr/bin/env bash
root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd -P)/"
root_re="$(printf '%s' "$root" | sed 's/[][\.*^$+?(){}|]/\\&/g')"

targets="$(
    pgrep -f "${root_re}build/idea-sandbox" 2>/dev/null
    pgrep -f "${root_re}gradle/wrapper/gradle-wrapper\.jar.*run[A-Za-z]*Ide" 2>/dev/null
)"

make_parents=""
for pid in $targets; do
    parent="$(ps -o ppid= -p "$pid" 2>/dev/null | tr -d ' ')"
    depth=0
    while [ -n "$parent" ] && [ "$parent" -gt 1 ] && [ "$depth" -lt 10 ]; do
        name="$(basename "$(ps -o comm= -p "$parent" 2>/dev/null)")"
        if [[ "$name" =~ ^g?make$ ]] && ps -o args= -p "$parent" 2>/dev/null | grep -Eq 'run-(ide|rider)'; then
            make_parents="$make_parents $parent"
        fi
        parent="$(ps -o ppid= -p "$parent" 2>/dev/null | tr -d ' ')"
        depth=$((depth + 1))
    done
done

for pid in $targets $make_parents; do
    kill "$pid" 2>/dev/null || true
done
