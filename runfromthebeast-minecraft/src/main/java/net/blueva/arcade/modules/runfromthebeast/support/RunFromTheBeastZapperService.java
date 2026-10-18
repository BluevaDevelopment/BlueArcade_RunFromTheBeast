package net.blueva.arcade.modules.runfromthebeast.support;

import net.blueva.arcade.api.config.ModuleConfigAPI;
import net.blueva.arcade.api.game.GameContext;
import net.blueva.arcade.api.game.GamePhase;
import net.blueva.arcade.modules.runfromthebeast.state.RunFromTheBeastArenaState;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Snowball;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.inventory.ItemStack;

public class RunFromTheBeastZapperService {
    private final ModuleConfigAPI config;
    private final RunFromTheBeastStoreService store;

    public RunFromTheBeastZapperService(ModuleConfigAPI config, RunFromTheBeastStoreService store) {
        this.config = config;
        this.store = store;
    }

    public boolean fire(GameContext<Player, Location, World, Material, ItemStack, Sound, Block, Entity> context,
                        RunFromTheBeastArenaState state, Player beast, ItemStack item) {
        if (!store.isZapper(item)) return false;
        // Recognized tools must not till blocks, including while the beast is caged.
        if (!canUse(context, state, beast) || state.getZapperShots() <= 0) return true;
        Snowball shot = beast.launchProjectile(Snowball.class);
        shot.setVelocity(shot.getVelocity().multiply(2));
        state.getZapperProjectiles().put(shot.getUniqueId(), shot);
        state.setZapperShots(state.getZapperShots() - 1);
        if (state.getZapperShots() == 0) beast.getInventory().setItemInMainHand(null);
        return true;
    }

    public void hit(GameContext<Player, Location, World, Material, ItemStack, Sound, Block, Entity> context,
                    RunFromTheBeastArenaState state, Projectile shot) {
        if (state == null || state.getZapperProjectiles().remove(shot.getUniqueId()) == null) return;
        Location center = shot.getLocation();
        shot.remove();
        if (!(shot.getShooter() instanceof Player beast) || !canUse(context, state, beast)) return;
        double radius = Math.max(0, config.getDoubleFrom("store.yml", "gameplay.zapper.radius", 2.0));
        double damage = Math.max(0, config.getDoubleFrom("store.yml", "gameplay.zapper.damage", 5.0));
        int ticks = Math.max(1, config.getIntFrom("store.yml", "gameplay.zapper.effect_duration_ticks", 200));
        for (Player runner : context.getAlivePlayers()) {
            if (state.isEnded()) break;
            if (runner.equals(beast) || !context.isPlayerPlaying(runner)) continue;
            Location location = runner.getLocation();
            if (!center.getWorld().equals(location.getWorld())
                    || Math.abs(center.getX() - location.getX()) > radius
                    || Math.abs(center.getY() - location.getY()) > radius
                    || Math.abs(center.getZ() - location.getZ()) > radius) continue;
            runner.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, ticks, 4));
            runner.addPotionEffect(new PotionEffect(PotionEffectType.CONFUSION, ticks, 5));
            runner.addPotionEffect(new PotionEffect(PotionEffectType.SLOW, ticks, 2));
            runner.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_DIGGING, ticks, 5));
            // Preserve the normal damage listener, lethal elimination and beast kill credit.
            runner.damage(damage, beast);
        }
    }

    private boolean canUse(GameContext<Player, Location, World, Material, ItemStack, Sound, Block, Entity> context,
                           RunFromTheBeastArenaState state, Player beast) {
        return state != null && !state.isEnded() && context.getPhase() == GamePhase.PLAYING
                && state.isBeastReleased() && beast.getUniqueId().equals(state.getBeastId())
                && context.isPlayerPlaying(beast)
                && config.getBooleanFrom("store.yml", "gameplay.enabled", true)
                && config.getBooleanFrom("store.yml", "category_settings.root.enabled", true)
                && config.getBooleanFrom("store.yml", "category_settings.zappers.enabled", true);
    }
}
