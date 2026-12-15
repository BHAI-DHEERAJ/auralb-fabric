package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.ModeSetting;
import com.auralb.client.setting.NumberSetting;
import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Walk on water, lava and powder snow.
 *
 * <p>The trick is not teleporting or clipping anything: while you stand on a liquid surface the
 * player's vertical delta is kept at a small positive value and the fall distance is reset every
 * tick, so vanilla never gets the downward speed it needs to switch you into swimming. Horizontal
 * movement is untouched, which is why you run across the surface at normal walking speed.</p>
 *
 * <p>Each liquid has its own {@code Solid}/{@code Ignore} mode. {@code Solid} holds you up;
 * {@code Ignore} does nothing, so water stays water. Dipping is deliberately supported: sneaking
 * drops you through the surface, and falling from more than {@code Dip Fall Height} does the same,
 * which is how you get into the water without turning the module off first.</p>
 */
public class Jesus extends Module {

    /** Small upward hold; enough to beat the fluid drag, too small to look like flight. */
    private static final double HOLD = 0.11;

    private final BoolSetting powderSnow = add(new BoolSetting("Powder Snow", true));
    private final ModeSetting waterMode = add(new ModeSetting("Water Mode", "Solid", "Solid", "Ignore"));
    private final BoolSetting dipOnSneak = add(new BoolSetting("Water Dip On Sneak", true));
    private final BoolSetting dipOnFall = add(new BoolSetting("Water Dip On Fall", true));
    private final NumberSetting dipFallHeight = add(new NumberSetting("Water Dip Fall Height", 4.0, 1.0, 64.0, 1.0, "m"));

    private final ModeSetting lavaMode = add(new ModeSetting("Lava Mode", "Solid", "Solid", "Ignore"));
    private final BoolSetting dipIfResistant = add(new BoolSetting("Dip If Fire Resistant", true));
    private final BoolSetting dipOnSneakLava = add(new BoolSetting("Lava Dip On Sneak", true));
    private final NumberSetting lavaDipFallHeight = add(new NumberSetting("Lava Dip Fall Height", 4.0, 1.0, 64.0, 1.0, "m"));

    public Jesus() {
        super("Jesus", "Walks on liquids and powder snow.", Category.MOVEMENT);
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().level == null || mc().player.isDeadOrDying()) {
            return;
        }
        if (Freecam.isActive() || mc().player.isSpectator() || mc().player.isPassenger()) {
            return;
        }

        BlockPos feet = mc().player.blockPosition();

        if (powderSnow.get() && mc().level.getBlockState(feet).getBlock() == Blocks.POWDER_SNOW) {
            hold();
            return;
        }

        if (waterMode.is("Solid") && mc().player.isInWater()) {
            if (!dips(true)) {
                hold();
            }
            return;
        }

        if (lavaMode.is("Solid") && mc().player.isInLava()) {
            if (!dips(false)) {
                hold();
            }
        }
    }

    /** True when the player asked to go under: sneaking, a long fall, or already burning. */
    private boolean dips(boolean water) {
        if (water) {
            if (dipOnSneak.get() && mc().player.isShiftKeyDown()) {
                return true;
            }
            return dipOnFall.get() && mc().player.fallDistance > dipFallHeight.get();
        }
        if (dipIfResistant.get() && mc().player.hasEffect(MobEffects.FIRE_RESISTANCE)) {
            return true;
        }
        if (dipOnSneakLava.get() && mc().player.isShiftKeyDown()) {
            return true;
        }
        return mc().player.fallDistance > lavaDipFallHeight.get();
    }

    /**
     * Keeps the player at the surface: the vertical delta can only be pushed up, never held down, so
     * a jump or a step off a ledge still works normally.
     */
    private void hold() {
        Vec3 velocity = mc().player.getDeltaMovement();
        double vy = velocity.y;
        if (vy < HOLD) {
            vy = HOLD;
        }
        mc().player.setDeltaMovement(velocity.x, vy, velocity.z);
        mc().player.resetFallDistance();
    }
}
