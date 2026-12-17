ui_print "- Installing One UI Look v1.3 for Camellia..."
set_perm_recursive $MODPATH 0 0 0755 0644
set_perm $MODPATH/service.sh 0 0 0755
ui_print "- Done! Reboot to apply changes."
