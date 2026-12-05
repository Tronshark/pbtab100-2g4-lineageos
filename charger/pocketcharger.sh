#!/system/bin/sh
# pocketcharger.sh - off-mode charging UI for the Precision Biometric PBTAB100-2G4
#
# Replaces the stock AOSP `charger` (which draws a sideways battery into the
# raw 1024x600 framebuffer and then blanks the panel while leaving the
# backlight on -> white screen).
#
# Started from /vendor/etc/init/pocketcharger.rc when the device boots in
# charger mode.  Runs as root, draws pre-rotated portrait frames straight to
# /dev/graphics/fb0 and controls the backlight itself.
#
#   short Power press : wake the display (stays on for $SHOW seconds)
#   short Power press : when already awake, turn the display off again
#   long Power press  : boot Android (held for $HOLD seconds)
#   Volume Up / Down  : rotate the UI (cw <-> ccw) while the display is on
#   cable unplugged   : display off, then power off after 15 seconds
#
# A single long-lived `getevent` is piped into a `read -t 1` loop.  The input
# device therefore stays open for the whole session: key-up events are never
# lost in the gap between polls (that bug made short Power taps register as a
# long press and boot Android).  The 1-second read timeout doubles as the
# animation and screen-timeout tick.
#
# Logs to the kernel log (dmesg | grep pocketcharger) and to /vendor/pbtab/trace.

BASE=/vendor/pbtab
FRAMES=$BASE/frames
TMP=/dev/pocketcharger.raw
TRACE=$BASE/trace

FB=/dev/graphics/fb0
BL=/sys/class/leds/lcd-backlight/brightness
FBBLANK=/sys/class/graphics/fb0/blank
PAN=/sys/class/graphics/fb0/pan
INPUT=

FRAME_BYTES=7471104   # 1024 x 1824 x 4 (three 1024x600 buffers + 24 pad rows)
FRAME_BLOCKS=1824     # FRAME_BYTES / 4096
SHOW=15               # seconds the display stays lit after activity
HOLD=3                # seconds Power must be held to boot Android
BRIGHT=190

log() { echo "pocketcharger: $*" > /dev/kmsg 2>/dev/null; }
now() { cut -d. -f1 /proc/uptime 2>/dev/null; }
trace() { printf '%s %s\n' "$(now)" "$*" >> "$TRACE" 2>/dev/null; }
num() { tr -dc '0-9' < "$1" 2>/dev/null; }

find_input() {
    for d in /dev/input/event*; do
        [ -e "$d" ] || continue
        if getevent -lp "$d" 2>/dev/null | grep -q KEY_POWER; then
            INPUT=$d
            return 0
        fi
    done
    return 1
}

online_any() {
    [ "$(num /sys/class/power_supply/charger/online)" = "1" ] && return 0
    [ "$(num /sys/class/power_supply/usb/online)" = "1" ] && return 0
    [ "$(num /sys/class/power_supply/ac/online)" = "1" ] && return 0
    return 1
}

read_capacity() {
    cap=$(num /sys/class/power_supply/battery/capacity)
    [ -z "$cap" ] && cap=0
    lvl=$(( cap / 2 * 2 ))
    [ "$lvl" -lt 0 ] && lvl=0
    [ "$lvl" -gt 100 ] && lvl=100
}

screen_on() {
    echo 0 > "$FBBLANK" 2>/dev/null
    echo "$BRIGHT" > "$BL" 2>/dev/null
}

screen_off() {
    echo 0 > "$BL" 2>/dev/null
    echo 4 > "$FBBLANK" 2>/dev/null
}

draw() {
    # draw LEVEL PULSE ROTATION
    f="$FRAMES/$3/$(printf '%03d' "$1")_$2.raw.gz"
    if [ ! -f "$f" ]; then
        log "missing frame: $f"
        return 1
    fi
    if ! gzip -dc "$f" > "$TMP" 2>/dev/null; then
        log "gunzip failed: $f"
        return 1
    fi
    sz=$(wc -c < "$TMP" 2>/dev/null | tr -d ' ')
    if [ "$sz" != "$FRAME_BYTES" ]; then
        log "bad frame size $sz for $f"
        return 1
    fi
    if ! dd if="$TMP" of="$FB" bs=4096 count=$FRAME_BLOCKS 2>/dev/null; then
        log "framebuffer write failed"
        return 1
    fi
    # Force the controller to re-fetch from memory, even when waking from
    # FB_BLANK_POWERDOWN where the panel was turned off.  All three virtual
    # buffers hold the same image, so the intermediate band is identical.
    echo 0,600 > "$PAN" 2>/dev/null
    echo 0,0 > "$PAN" 2>/dev/null
    return 0
}

show_level() {
    read_capacity
    if draw "$lvl" "$pulse" "$rot"; then
        cur_lvl=$lvl
        cur_pulse=$pulse
    fi
}

save_rot() {
    printf '%s\n' "$1" > "$BASE/config" 2>/dev/null && log "saved rotation $1"
}

boot_android() {
    log "power held ${HOLD}s; booting Android"
    trace "boot_requested"
    setprop sys.boot_from_charger_mode 1 2>/dev/null
    sleep 1
    if [ "$(getprop sys.boot_from_charger_mode 2>/dev/null)" = "1" ]; then
        log "boot property accepted; exiting"
        trace "boot_accepted"
        return 0
    fi
    log "boot property rejected; staying in charger"
    trace "boot_rejected"
    return 1
}

tick() {
    t=$(now)

    # Watchdog: if the stock charger ever comes (back) up, put it down again so
    # it cannot blank the panel behind our back.
    if pgrep -x charger >/dev/null 2>&1; then
        log "stock charger reappeared; stopping it"
        setprop ctl.stop gsicharger 2>/dev/null
    fi

    if online_any; then
        seen_online=1
        unplug_at=0
    elif [ "$seen_online" -eq 1 ]; then
        if [ "$state" = on ]; then
            log "cable unplugged; screen off"
            screen_off
            state=off
            trace "unplug_off"
        fi
        [ "$unplug_at" -eq 0 ] && unplug_at=$t
        if [ $(( t - unplug_at )) -ge 15 ]; then
            log "unplugged for 15s; powering off"
            trace "poweroff"
            echo 0 > "$BL" 2>/dev/null
            reboot -p 2>/dev/null || setprop sys.powerctl shutdown 2>/dev/null
            sleep 30
            unplug_at=0
        fi
    fi

    read_capacity

    # Long press = hold.  Because the input device stays open, a tap's key-up
    # always arrives well before $HOLD seconds and cancels this.
    if [ "$pwr_t0" -ne 0 ] && [ "$pwr_hold" -eq 0 ] && [ $(( t - pwr_t0 )) -ge $HOLD ]; then
        pwr_hold=1
        if boot_android; then
            exit 0
        fi
        off_at=$(( $(now) + SHOW ))
    fi

    # one animation tick per wall-clock second
    if [ "$t" != "$last_t" ]; then
        last_t=$t
        pulse=$(( 1 - pulse ))
    fi

    if [ "$state" = on ]; then
        if [ "$t" -ge "$off_at" ]; then
            log "display timeout; screen off"
            screen_off
            state=off
            trace "timeout_off"
        elif [ "$lvl" != "$cur_lvl" ] || [ "$pulse" != "$cur_pulse" ]; then
            draw "$lvl" "$pulse" "$rot" && cur_lvl=$lvl && cur_pulse=$pulse
        fi
    fi
}

# ---------------------------------------------------------------------------

log "starting"

# The trace lives on /vendor and must survive a forced power-off, so remount it
# writable for the session.
mount -o rw,remount /vendor 2>/dev/null
: > "$TRACE" 2>/dev/null
trace "boot"

# Wait a moment for the framebuffer/backlight to be ready (the `on charger`
# trigger can fire very early in boot).
i=0
while [ ! -e "$FB" ] || [ ! -e "$BL" ]; do
    i=$(( i + 1 ))
    [ "$i" -ge 10 ] && break
    sleep 1
done

if [ ! -d "$FRAMES" ]; then
    log "frames directory missing; leaving the stock charger in place"
    trace "no_frames"
    exit 0
fi
if [ ! -e "$FB" ] || [ ! -e "$BL" ]; then
    log "framebuffer/backlight missing; leaving the stock charger in place"
    trace "no_fb"
    exit 0
fi

rot=$(tr -dc 'a-z' < "$BASE/config" 2>/dev/null)
case "$rot" in
    cw|ccw) ;;
    *) rot=ccw ;;
esac
trace "rot=$rot"

read_capacity

if [ "$1" = "--test" ]; then
    log "test draw level=$lvl rot=$rot"
    screen_on
    draw "$lvl" 0 "$rot"
    log "test result=$?"
    exit 0
fi

# Do not take the screen away from the stock charger unless we can actually
# drive it and read the Power key.
command -v getevent >/dev/null 2>&1 || { log "getevent missing; leaving stock charger"; trace "no_getevent"; exit 0; }
if ! find_input; then
    log "no KEY_POWER input device; leaving stock charger"
    trace "no_input"
    exit 0
fi
log "input device $INPUT"
trace "input=$INPUT"

# Take over from the stock charger now that we know we can drive the display.
# Give init a moment to have started it first.
sleep 1
i=0
while pgrep -x charger >/dev/null 2>&1; do
    setprop ctl.stop gsicharger 2>/dev/null
    sleep 1
    i=$(( i + 1 ))
    [ "$i" -ge 5 ] && break
done
setprop ctl.stop gsicharger 2>/dev/null
log "stock charger stopped"
trace "stock_stopped"

state=on
pulse=0
cur_lvl=-1
cur_pulse=-1
last_t=0
seen_online=0
unplug_at=0
pwr_t0=0        # wall clock when Power went down (0 = not pressed)
pwr_hold=0      # 1 once this press has already requested a boot
pwr_was_on=0    # was the screen on when Power was pressed?

screen_on

# First frame.  If it cannot be drawn, hand the display back to the stock
# charger instead of leaving a black screen with no Power-button handling.
if ! draw "$lvl" 0 "$rot"; then
    log "initial draw failed; restarting stock charger"
    trace "initial_draw_failed"
    setprop ctl.start gsicharger 2>/dev/null
    exit 1
fi
cur_lvl=$lvl
cur_pulse=0
off_at=$(( $(now) + SHOW ))
trace "drawn lvl=$lvl"

# ---------------------------------------------------------------------------
# Event loop.  getevent is unbuffered (setbuf(stdout,NULL)), so this pipeline
# keeps the input fd open continuously and every key event is delivered.
# The right-hand side runs in a subshell; all state lives there.

getevent -l "$INPUT" 2>/dev/null | while :; do
    if read -t 1 line; then
        case "$line" in
            *KEY_POWER*DOWN*)
                log "power down (state=$state)"
                trace "pwr_down state=$state"
                pwr_t0=$(now)
                pwr_hold=0
                pwr_was_on=0
                if [ "$state" = off ]; then
                    # Wake and draw immediately so the panel is never left lit
                    # with a blank framebuffer.
                    screen_on
                    state=on
                    show_level
                    off_at=$(( $(now) + SHOW ))
                    log "display woken"
                    trace "wake"
                else
                    pwr_was_on=1
                    off_at=$(( $(now) + SHOW ))
                fi
                ;;

            *KEY_POWER*UP*)
                if [ "$pwr_t0" -ne 0 ]; then
                    held=$(( $(now) - pwr_t0 ))
                    log "power released after ${held}s (was_on=$pwr_was_on)"
                    trace "pwr_up ${held}s wason=$pwr_was_on"
                    if [ "$pwr_hold" -eq 0 ] && [ "$pwr_was_on" -eq 1 ] && [ "$state" = on ]; then
                        log "tap while awake; screen off"
                        screen_off
                        state=off
                        trace "tap_off"
                    fi
                    pwr_t0=0
                    pwr_hold=0
                fi
                ;;

            *KEY_VOLUMEUP*DOWN*)
                if [ "$state" = on ]; then
                    [ "$rot" = cw ] && rot=ccw || rot=cw
                    save_rot "$rot"
                    log "rotation -> $rot"
                    trace "rot $rot"
                    cur_lvl=-1
                    cur_pulse=-1
                    show_level
                    off_at=$(( $(now) + SHOW ))
                fi
                ;;

            *KEY_VOLUMEDOWN*DOWN*)
                if [ "$state" = on ]; then
                    [ "$rot" = cw ] && rot=ccw || rot=cw
                    save_rot "$rot"
                    log "rotation -> $rot"
                    trace "rot $rot"
                    cur_lvl=-1
                    cur_pulse=-1
                    show_level
                    off_at=$(( $(now) + SHOW ))
                fi
                ;;
        esac
    else
        rc=$?
        if [ "$rc" -eq 1 ]; then
            log "input device closed; exiting"
            trace "input_eof"
            break
        fi
        tick
    fi
done

log "event loop ended"
trace "loop_end"
