#!/system/bin/sh
# StarBloom HD native-resolution watcher for Petit Planet (星布谷地).
# Resolution-only derivative adapted from PlanetPerf v2.3 (assets/watchdog.sh),
# Copyright (c) 2026 PlanetPerf contributors, MIT License.
# Modifications Copyright (c) 2026 StarBloom HD contributors, MIT License.
#
# This variant intentionally contains NO frame-rate patching code. It only
# injects a render-size routine after verifying three original instruction
# words, then reads the modified memory back before reporting success.

trap '' HUP
BASE=/data/adb/starbloom_hd
PKGS="com.miHoYo.Planet com.miHoYo.Planet.bilibili com.miHoYo.Planet.bili com.HoYoverse.Planet gg.com.HoYoverse.Planet"
LOG="$BASE/patch.log"

log() { echo "$(date '+%F %T') $*" >> "$LOG"; }

base_of() {
    grep 'libunity.so' "/proc/$1/maps" 2>/dev/null \
        | awk '$3=="00000000"{print $1}' | sort -r | head -1 | cut -d- -f1
}

# Prefer a game process that already has libunity.so mapped; fall back to the
# first running game process so the app can still display "waiting for library".
find_game() {
    FB_PID=""
    FB_PKG=""
    for p in $PKGS; do
        for pid in $(pidof "$p" 2>/dev/null); do
            case "$pid" in ''|*[!0-9]*) continue ;; esac
            [ -d "/proc/$pid" ] || continue
            if [ -z "$FB_PID" ]; then
                FB_PID="$pid"
                FB_PKG="$p"
            fi
            if [ -n "$(base_of "$pid")" ]; then
                echo "$pid $p"
                return 0
            fi
        done
    done
    if [ -n "$FB_PID" ]; then
        echo "$FB_PID $FB_PKG"
        return 0
    fi
    return 1
}

hexadd() {
    awk -v a="$1" -v b="$2" 'BEGIN{
        va=0; sa=a; sub(/^0x/,"",sa)
        for(i=1;i<=length(sa);i++){ c=substr(sa,i,1); va=va*16+(index("0123456789abcdef",tolower(c))-1) }
        vb=0; sb=b; sub(/^0x/,"",sb)
        for(i=1;i<=length(sb);i++){ c=substr(sb,i,1); vb=vb*16+(index("0123456789abcdef",tolower(c))-1) }
        printf "%.0f", va+vb
    }'
}

rd32() {
    dd if="/proc/$1/mem" bs=1 skip="$2" count=4 2>/dev/null \
        | od -An -tx4 | tr -d ' \n'
}

mem_hex() {
    dd if="/proc/$1/mem" bs=1 skip="$2" count="$3" 2>/dev/null \
        | od -An -tx1 | tr -d ' \n'
}

hex_of() {
    printf "$1" | od -An -tx1 | tr -d ' \n'
}

# $3 is a printf format containing \xNN escape sequences.
wrN() {
    printf "$3" | dd of="/proc/$1/mem" bs=1 seek="$2" conv=notrunc 2>/dev/null
}

# Returns printf-style \xNN escape text for an ARM64 MOVZ W<reg>, #<value>.
mov_size() {
    value=$1
    reg=$2
    printf '\\x%02x\\x%02x\\x%02x\\x52' \
        "$(( (value & 7) << 5 | reg ))" "$(( (value >> 3) & 255 ))" "$(( 128 | (value >> 11) ))"
}

read_config() {
    RW=""
    RH=""
    [ -f "$BASE/config" ] || return 1
    { read -r RW; read -r RH; } < "$BASE/config" || return 1
    case "$RW" in ''|0*|*[!0-9]*) return 1 ;; esac
    case "$RH" in ''|0*|*[!0-9]*) return 1 ;; esac
    [ "${#RW}" -le 5 ] && [ "${#RH}" -le 5 ] || return 1
    [ "$RW" -ge 480 ] && [ "$RW" -le 7680 ] || return 1
    [ "$RH" -ge 480 ] && [ "$RH" -le 7680 ] || return 1
    [ $((RW % 2)) -eq 0 ] && [ $((RH % 2)) -eq 0 ] || return 1
    return 0
}

# Sets PATCH_STATE, PATCH_DETAIL and (when available) UBASE.
patch_resolution() {
    PP=$1
    UBASE=""
    PATCH_STATE=waiting_for_libunity
    PATCH_DETAIL=libunity_not_mapped_yet
    [ -z "$PP" ] && return 0
    UBASE=$(base_of "$PP")
    if [ -z "$UBASE" ]; then
        return 0
    fi

    SA=$(hexadd "$UBASE" 0x15b3d40)
    SB=$(hexadd "$UBASE" 0x15b3d94)
    SC=$(hexadd "$UBASE" 0xda0874)
    CA=$(hexadd "$UBASE" 0x191a160)
    CB=$(hexadd "$UBASE" 0x191a1a0)
    CC=$(hexadd "$UBASE" 0x191a280)

    if [ "$(cat "$BASE/applied_pid" 2>/dev/null)" = "$PP" ]; then
        if [ "$(rd32 "$PP" "$SA")" = "140d9908" ] &&
           [ "$(rd32 "$PP" "$SB")" = "140d9903" ] &&
           [ "$(rd32 "$PP" "$SC")" = "142de683" ]; then
            PATCH_STATE=applied_already
            PATCH_DETAIL=pid_already_patched
            return 0
        fi
        # The marker is stale (e.g. the game reloaded native code).
        rm -f "$BASE/applied_pid"
    fi

    if [ "$(rd32 "$PP" "$SA")" != "29400b01" ] ||
       [ "$(rd32 "$PP" "$SB")" != "b9411261" ] ||
       [ "$(rd32 "$PP" "$SC")" != "291d5696" ]; then
        PATCH_STATE=fingerprint_mismatch
        PATCH_DETAIL=guard_word_mismatch
        # Log once per process instead of filling patch.log every second.
        if [ "$(cat "$BASE/mismatch_pid" 2>/dev/null)" != "$PP" ]; then
            echo "$PP" > "$BASE/mismatch_pid"
            log "guard word mismatch pid=$PP pkg=${GAME_PKG:-?} libunity=${UBASE:-?}"
        fi
        return 1
    fi
    rm -f "$BASE/mismatch_pid"

    W8=$(mov_size "$RW" 8)
    H9=$(mov_size "$RH" 9)
    W1=$(mov_size "$RW" 1)
    H2=$(mov_size "$RH" 2)
    GEOMETRY="${W8}\x68\x12\x01\xb9${H9}\x69\x16\x01\xb9${W1}"
    CA_PAYLOAD="${GEOMETRY}${H2}\xf3\x66\xf2\x17"
    CB_PAYLOAD="${GEOMETRY}${H2}\xf9\x66\xf2\x17"
    CC_PAYLOAD="${W8}${H9}\x88\x26\x1d\x29\x7b\x19\xd2\x17"

    # 1) Fill the three code caves. Branch instructions are untouched so far.
    if ! { wrN "$PP" "$CA" "$CA_PAYLOAD" &&
           wrN "$PP" "$CB" "$CB_PAYLOAD" &&
           wrN "$PP" "$CC" "$CC_PAYLOAD"; }; then
        PATCH_STATE=write_failed
        PATCH_DETAIL=cave_write_failed
        log "cave write failed pid=$PP"
        return 1
    fi

    # 2) Redirect the three call sites only after the caves verified by dd status.
    if ! { wrN "$PP" "$SA" '\x08\x99\x0d\x14' &&
           wrN "$PP" "$SB" '\x03\x99\x0d\x14' &&
           wrN "$PP" "$SC" '\x83\xe6\x2d\x14'; }; then
        PATCH_STATE=write_failed
        PATCH_DETAIL=branch_write_failed
        log "branch write failed pid=$PP"
        return 1
    fi

    # 3) Independent read-back of every injected byte and every branch word.
    if [ "$(mem_hex "$PP" "$CA" 28)" != "$(hex_of "$CA_PAYLOAD")" ] ||
       [ "$(mem_hex "$PP" "$CB" 28)" != "$(hex_of "$CB_PAYLOAD")" ] ||
       [ "$(mem_hex "$PP" "$CC" 16)" != "$(hex_of "$CC_PAYLOAD")" ] ||
       [ "$(rd32 "$PP" "$SA")" != "140d9908" ] ||
       [ "$(rd32 "$PP" "$SB")" != "140d9903" ] ||
       [ "$(rd32 "$PP" "$SC")" != "142de683" ]; then
        PATCH_STATE=write_failed
        PATCH_DETAIL=readback_mismatch
        log "readback mismatch pid=$PP target=${RW}x${RH}"
        return 1
    fi

    echo "$PP" > "$BASE/applied_pid"
    PATCH_STATE=applied
    PATCH_DETAIL=caves_and_branches_verified
    log "resolution ${RW}x${RH} applied pid=$PP pkg=${GAME_PKG:-?} verified=readback"
    return 0
}

write_status() {
    S_ENABLED=$1
    {
        echo "DAEMON=1"
        echo "ENABLED=$S_ENABLED"
        echo "TARGET_W=${RW:-0}"
        echo "TARGET_H=${RH:-0}"
        echo "GAME_RUNNING=${GAME_RUNNING:-0}"
        echo "PID=${PID:-}"
        echo "GAME_PKG=${GAME_PKG:-}"
        echo "UBASE=${UBASE:-}"
        echo "PATCH=${PATCH_STATE:-unknown}"
        echo "DETAIL=${PATCH_DETAIL:-none}"
        echo "UPDATED=$(date +%s)"
    } > "$BASE/status.tmp" 2>/dev/null && mv "$BASE/status.tmp" "$BASE/status"
}

daemon_loop() {
    while true; do
        set -- $(find_game)
        GAME_PID=${1:-}
        GAME_NAME=${2:-}
        GAME_RUNNING=0
        PID=""
        GAME_PKG=""
        UBASE=""
        RW=""
        RH=""
        if read_config; then
            if [ -n "$GAME_PID" ]; then
                GAME_RUNNING=1
                PID="$GAME_PID"
                GAME_PKG="$GAME_NAME"
                patch_resolution "$GAME_PID"
            else
                PATCH_STATE=waiting_for_game
                PATCH_DETAIL=game_not_running
                rm -f "$BASE/applied_pid" "$BASE/mismatch_pid"
            fi
            write_status 1
        else
            PATCH_STATE=disabled
            PATCH_DETAIL=no_valid_config
            rm -f "$BASE/applied_pid" "$BASE/mismatch_pid"
            write_status 0
        fi
        sleep 1
    done
}

if [ "${1:-}" = "--daemon" ]; then
    daemon_loop
fi
