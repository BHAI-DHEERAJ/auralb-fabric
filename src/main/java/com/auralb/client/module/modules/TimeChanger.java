package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.NumberSetting;

/**
 * Sets your own time of day.
 *
 * <p>The client level takes its clock from the server. This module keeps writing the chosen time
 * into that clock every tick, so the sky, light and mob spawn shading all render at the hour you
 * picked. The server never hears about it — the time is client state, not a command, so nothing is
 * sent and nothing can be rejected.</p>
 *
 * <p>Turning the module off restores the real server time, which is tracked separately while the
 * module runs so the world does not jump to a clock that has been frozen for the last hour.</p>
 */
public class TimeChanger extends Module {

    private final NumberSetting time = add(new NumberSetting("Time", 6000.0, -20000.0, 20000.0, 1.0));

    private long serverTime;
    private long appliedTime;
    private Object level;

    public TimeChanger() {
        super("TimeChanger", "Sets a custom client-side time of day.", Category.RENDER);
    }

    @Override
    public void onDisable() {
        if (mc().level != null && mc().level == level) {
            mc().level.setTimeFromServer(serverTime);
        }
        level = null;
        serverTime = 0L;
        appliedTime = 0L;
    }

    @Override
    public void onTick() {
        if (mc().level == null) {
            return;
        }
        apply();
    }

    private void apply() {
        long forced = (long) (double) time.get();
        if (mc().level != level) {
            level = mc().level;
            serverTime = mc().level.getGameTime();
            appliedTime = forced;
            mc().level.setTimeFromServer(forced);
            return;
        }
        // The server time keeps running underneath: recover it from how far the applied clock moved.
        serverTime += mc().level.getGameTime() - appliedTime;
        appliedTime = forced;
        if (mc().level.getGameTime() != forced) {
            mc().level.setTimeFromServer(forced);
        }
    }
}
