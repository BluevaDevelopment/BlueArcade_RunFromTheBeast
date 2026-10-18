package net.blueva.arcade.modules.runfromthebeast;

import net.blueva.arcade.api.ModuleAPI;
import net.blueva.arcade.api.achievements.AchievementsAPI;
import net.blueva.arcade.api.config.CoreConfigAPI;
import net.blueva.arcade.api.config.ModuleConfigAPI;
import net.blueva.arcade.api.events.CustomEventRegistry;
import net.blueva.arcade.api.game.GameContext;
import net.blueva.arcade.api.game.GameModule;
import net.blueva.arcade.api.game.GameResult;
import net.blueva.arcade.api.module.ModuleInfo;
import net.blueva.arcade.api.stats.StatsAPI;
import net.blueva.arcade.api.store.StoreAPI;
import net.blueva.arcade.api.ui.VoteMenuAPI;
import net.blueva.arcade.modules.runfromthebeast.game.RunFromTheBeastGameManager;
import net.blueva.arcade.modules.runfromthebeast.listener.RunFromTheBeastListener;
import net.blueva.arcade.modules.runfromthebeast.setup.RunFromTheBeastSetup;
import net.blueva.arcade.modules.runfromthebeast.state.RunFromTheBeastArenaState;
import net.blueva.arcade.modules.runfromthebeast.state.RunFromTheBeastStateRegistry;
import net.blueva.arcade.modules.runfromthebeast.support.RunFromTheBeastArmoryService;
import net.blueva.arcade.modules.runfromthebeast.support.RunFromTheBeastBeastService;
import net.blueva.arcade.modules.runfromthebeast.support.RunFromTheBeastCageService;
import net.blueva.arcade.modules.runfromthebeast.support.RunFromTheBeastCheckpointService;
import net.blueva.arcade.modules.runfromthebeast.support.RunFromTheBeastConfigHelper;
import net.blueva.arcade.modules.runfromthebeast.support.RunFromTheBeastDistanceService;
import net.blueva.arcade.modules.runfromthebeast.support.RunFromTheBeastDisguiseService;
import net.blueva.arcade.modules.runfromthebeast.support.RunFromTheBeastLoadoutService;
import net.blueva.arcade.modules.runfromthebeast.support.RunFromTheBeastMessagingService;
import net.blueva.arcade.modules.runfromthebeast.support.RunFromTheBeastRewardService;
import net.blueva.arcade.modules.runfromthebeast.support.RunFromTheBeastStatsService;
import net.blueva.arcade.modules.runfromthebeast.support.RunFromTheBeastStoreService;
import net.blueva.arcade.modules.runfromthebeast.support.RunFromTheBeastZapperService;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import net.blueva.arcade.api.setup.ModuleSetupCommand;
import net.blueva.arcade.api.setup.ModuleSetupMetadata;
import net.blueva.arcade.api.setup.ModuleSetupStep;
import net.blueva.arcade.api.setup.ModuleSetupStatusCheck;
import java.util.List;

public class RunFromTheBeastModule implements GameModule<Player, Location, World, Material, ItemStack, Sound, Block, Entity, Listener, EventPriority> {

    private static final String MODULE_ID = "run_from_the_beast";

    public ModuleConfigAPI moduleConfig;
    public CoreConfigAPI coreConfig;
    private ModuleInfo moduleInfo;

    private RunFromTheBeastStateRegistry stateRegistry;
    private RunFromTheBeastGameManager gameManager;
    private RunFromTheBeastMessagingService messagingService;
    private RunFromTheBeastCheckpointService checkpointService;
    private RunFromTheBeastStoreService storeService;
    private RunFromTheBeastZapperService zapperService;
    private RunFromTheBeastDisguiseService disguiseService;

    @Override
    public void onLoad() {
        moduleInfo = ModuleAPI.getModuleInfo(MODULE_ID);

        if (moduleInfo == null) {
            throw new IllegalStateException("ModuleInfo not available for Run From The Beast module");
        }

        moduleConfig = ModuleAPI.getModuleConfig(moduleInfo.getId());
        coreConfig = ModuleAPI.getCoreConfig();
        StatsAPI statsAPI = ModuleAPI.getStatsAPI();
        StoreAPI storeAPI = ModuleAPI.getStoreAPI();
        VoteMenuAPI voteMenu = ModuleAPI.getVoteMenuAPI();
        AchievementsAPI achievementsAPI = ModuleAPI.getAchievementsAPI();

        RunFromTheBeastConfigHelper configHelper = new RunFromTheBeastConfigHelper();
        RunFromTheBeastStatsService statsService = new RunFromTheBeastStatsService(statsAPI, moduleInfo);
        storeService = new RunFromTheBeastStoreService(moduleConfig, storeAPI, moduleInfo, configHelper);
        zapperService = new RunFromTheBeastZapperService(moduleConfig, storeService);
        RunFromTheBeastCageService cageService = new RunFromTheBeastCageService(configHelper);
        RunFromTheBeastBeastService beastService = new RunFromTheBeastBeastService(moduleConfig, storeAPI);
        RunFromTheBeastLoadoutService loadoutService = new RunFromTheBeastLoadoutService(moduleConfig, configHelper);
        RunFromTheBeastDistanceService distanceService = new RunFromTheBeastDistanceService(moduleConfig);
        disguiseService = new RunFromTheBeastDisguiseService();
        RunFromTheBeastRewardService rewardService = new RunFromTheBeastRewardService(moduleConfig);
        RunFromTheBeastArmoryService armoryService = new RunFromTheBeastArmoryService(moduleConfig, configHelper);

        messagingService = new RunFromTheBeastMessagingService(moduleConfig, coreConfig, moduleInfo, configHelper);
        checkpointService = new RunFromTheBeastCheckpointService(moduleConfig, configHelper);
        stateRegistry = new RunFromTheBeastStateRegistry();
        gameManager = new RunFromTheBeastGameManager(
                moduleConfig,
                coreConfig,
                moduleInfo,
                stateRegistry,
                cageService,
                messagingService,
                loadoutService,
                checkpointService,
                beastService,
                distanceService,
                rewardService,
                statsService,
                armoryService,
                storeService,
                disguiseService,
                configHelper
        );

        statsService.registerStats();

        moduleConfig.register("settings.yml");
        moduleConfig.register("achievements.yml");
        moduleConfig.register("store.yml");
        moduleConfig.register("rewards.yml");

        if (achievementsAPI != null) {
            achievementsAPI.registerModuleAchievements(moduleInfo.getId(), "achievements.yml");
        }

        storeService.registerStoreItems();

        ModuleAPI.getSetupAPI().registerHandler(moduleInfo.getId(), new RunFromTheBeastSetup(this));

        if (moduleConfig != null && voteMenu != null) {
            voteMenu.registerGame(
                    moduleInfo.getId(),
                    Material.valueOf(moduleConfig.getString("menus.vote.item")),
                    moduleConfig.getTranslation(null, "vote_menu.name"),
                    moduleConfig.getTranslationList(null, "vote_menu.lore")
            );
        }
    }

    @Override
    public void onStart(GameContext<Player, Location, World, Material, ItemStack, Sound, Block, Entity> context) {
        gameManager.onStart(context);
    }

    @Override
    public void onCountdownTick(GameContext<Player, Location, World, Material, ItemStack, Sound, Block, Entity> context,
                                int secondsLeft) {
        messagingService.sendCountdownTick(context, secondsLeft);
    }

    @Override
    public void onCountdownFinish(GameContext<Player, Location, World, Material, ItemStack, Sound, Block, Entity> context) {
        messagingService.sendCountdownFinish(context);
    }

    @Override
    public boolean freezePlayersOnCountdown() {
        return true;
    }

    @Override
    public void onGameStart(GameContext<Player, Location, World, Material, ItemStack, Sound, Block, Entity> context) {
        gameManager.onGameStart(context);
    }

    @Override
    public void onEnd(GameContext<Player, Location, World, Material, ItemStack, Sound, Block, Entity> context,
                      GameResult<Player> result) {
        gameManager.onEnd(context, result);
    }

    @Override
    public void onDisable() {
        gameManager.onDisable();
    }

    @Override
    public void registerEvents(CustomEventRegistry<Listener, EventPriority> registry) {
        registry.register(new RunFromTheBeastListener(this));
    }

    @Override
    public Map<String, String> getCustomPlaceholders(Player player) {
        Map<String, String> placeholders = new HashMap<>();
        GameContext<Player, Location, World, Material, ItemStack, Sound, Block, Entity> context = getGameContext(player);
        if (context == null) {
            return placeholders;
        }

        RunFromTheBeastArenaState state = stateRegistry.getState(context.getArenaId());
        if (state == null) {
            return placeholders;
        }

        Player beast = gameManager.getBeast(context, state);
        int runnersAlive = gameManager.getAliveRunners(context, state).size();
        placeholders.putAll(messagingService.buildCustomPlaceholders(context, state, player, beast, runnersAlive));

        return placeholders;
    }

    public GameContext<Player, Location, World, Material, ItemStack, Sound, Block, Entity> getGameContext(Player player) {
        return stateRegistry.getGameContext(player);
    }

    public RunFromTheBeastArenaState getArenaState(GameContext<Player, Location, World, Material, ItemStack, Sound, Block, Entity> context) {
        if (context == null) {
            return null;
        }
        return stateRegistry.getState(context.getArenaId());
    }

    public boolean isBeast(GameContext<Player, Location, World, Material, ItemStack, Sound, Block, Entity> context, Player player) {
        RunFromTheBeastArenaState state = getArenaState(context);
        return state != null && gameManager.isBeast(context, state, player);
    }

    public void handleCheckpointSet(GameContext<Player, Location, World, Material, ItemStack, Sound, Block, Entity> context,
                                    Player player) {
        RunFromTheBeastArenaState state = getArenaState(context);
        if (state != null) {
            gameManager.handleCheckpointSet(context, player, state);
        }
    }

    public void handleCheckpointReturn(GameContext<Player, Location, World, Material, ItemStack, Sound, Block, Entity> context,
                                       Player player) {
        RunFromTheBeastArenaState state = getArenaState(context);
        if (state != null) {
            gameManager.handleCheckpointReturn(context, player, state);
        }
    }

    public void handleOutOfBounds(GameContext<Player, Location, World, Material, ItemStack, Sound, Block, Entity> context,
                                  Player player,
                                  boolean deathBlock) {
        gameManager.handleOutOfBounds(context, player, deathBlock);
    }

    public void handleDamage(GameContext<Player, Location, World, Material, ItemStack, Sound, Block, Entity> context,
                             Player victim,
                             Player killer) {
        RunFromTheBeastArenaState state = getArenaState(context);
        gameManager.handleDamage(context, state, victim, killer);
    }

    public boolean isBeastDisguise(Entity entity) {
        GameContext<Player, Location, World, Material, ItemStack, Sound, Block, Entity> context =
                stateRegistry.getGameContextForDisguise(entity);
        return context != null && disguiseService.isDisguise(getArenaState(context), entity);
    }

    public void handleDisguiseDamage(Entity disguise, Player attacker, double damage) {
        GameContext<Player, Location, World, Material, ItemStack, Sound, Block, Entity> context =
                stateRegistry.getGameContextForDisguise(disguise);
        if (context == null) {
            return;
        }
        gameManager.handleDisguiseDamage(context, getArenaState(context), attacker, damage);
    }

    public void openArmory(Player player,
                           GameContext<Player, Location, World, Material, ItemStack, Sound, Block, Entity> context,
                           org.bukkit.block.Container container) {
        RunFromTheBeastArenaState state = getArenaState(context);
        gameManager.openArmory(player, context, state, container);
    }

    public Material getCheckpointSetMaterial() {
        return checkpointService.getCheckpointSetMaterial();
    }

    public Material getCheckpointReturnMaterial() {
        return checkpointService.getCheckpointReturnMaterial();
    }

    public boolean handleZapper(GameContext<Player, Location, World, Material, ItemStack, Sound, Block, Entity> context,
                                Player player, ItemStack item) {
        return zapperService.fire(context, getArenaState(context), player, item);
    }

    public void handleZapperHit(GameContext<Player, Location, World, Material, ItemStack, Sound, Block, Entity> context,
                                Projectile projectile) {
        zapperService.hit(context, getArenaState(context), projectile);
    }

    public boolean isShredderPlate(ItemStack item) {
        return storeService.isShredderPlate(item);
    }

    public boolean isResetWand(ItemStack item) {
        return storeService.isResetWand(item);
    }

    public void handleShredderPlaced(GameContext<Player, Location, World, Material, ItemStack, Sound, Block, Entity> context,
                                     org.bukkit.event.block.BlockPlaceEvent event) {
        RunFromTheBeastArenaState state = getArenaState(context);
        if (state != null && isBeast(context, event.getPlayer())) {
            storeService.registerShredderTrap(state, event.getBlockPlaced(), event.getBlockReplacedState().getType());
        }
    }

    public void handleShredderTrigger(GameContext<Player, Location, World, Material, ItemStack, Sound, Block, Entity> context,
                                      Player player,
                                      Location location) {
        RunFromTheBeastArenaState state = getArenaState(context);
        if (state != null && !isBeast(context, player)) {
            storeService.triggerShredderTrap(state, player, location);
        }
    }

    public void handleResetWand(GameContext<Player, Location, World, Material, ItemStack, Sound, Block, Entity> context,
                                Player player) {
        RunFromTheBeastArenaState state = getArenaState(context);
        if (state != null && isBeast(context, player)) {
            int reset = storeService.resetNearbyTraps(state, player.getLocation());
            String message = moduleConfig.getTranslation(player, "messages.store.reset_wand")
                    .replace("{count}", String.valueOf(reset));
            context.getMessagesAPI().sendRaw(player, message);
        }
    }

    @Override
    public ModuleSetupMetadata getSetupMetadata() {
        return new ModuleSetupMetadata() {

            @Override
            public List<ModuleSetupStep> getSetupSteps() {
                return List.of(
                        new ModuleSetupStep("beastspawn", true, "Configure Beastspawn", "Configure the module-specific beastspawn setup data.", List.of("/baa game <arena> run_from_the_beast beastspawn"), "beast spawn location"),
                        new ModuleSetupStep("beastzone", true, "Configure Beastzone", "Configure the module-specific beastzone setup data.", List.of("/baa game <arena> run_from_the_beast beastzone"), "selection region")
                );
            }

            @Override
            public List<ModuleSetupCommand> getSetupCommands() {
                return List.of(
                        new ModuleSetupCommand("beastspawn", "/baa game <arena> run_from_the_beast beastspawn", "Configure beastspawn setup data.", true),
                        new ModuleSetupCommand("beastzone", "/baa game <arena> run_from_the_beast beastzone", "Configure beastzone setup data.", true)
                );
            }

            @Override
            public List<ModuleSetupStatusCheck<?, ?, ?>> getStatusChecks() {
                return List.of(
                        new ModuleSetupStatusCheck<>("beastspawn", true, "Set the beast spawn location.", context -> context.getData().has("game.beast.spawn.x")),
                        new ModuleSetupStatusCheck<>("beastzone", true, "Select the beast cage region.", context -> context.getData().has("game.beast_cage.bounds.min.x") && context.getData().has("game.beast_cage.bounds.max.x"))
                );
            }
        };
    }

}
