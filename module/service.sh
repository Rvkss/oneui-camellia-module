#!/system/bin/sh
# Wait until boot finishes before applying UI settings
while [ "$(getprop sys.boot_completed)" != "1" ]; do
    sleep 2
done
sleep 5

# Smooth One UI-style animation speed & lighter blur for 4 GB RAM
settings put global window_animation_scale 0.85
settings put global transition_animation_scale 0.85
settings put global animator_duration_scale 0.90
settings put global disable_window_blurs 1
