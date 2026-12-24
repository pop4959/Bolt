package org.popcraft.bolt.listeners;

import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import com.destroystokyo.paper.event.entity.EntityZapEvent;
import io.papermc.paper.event.entity.EntityPushedByEntityAttackEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.EndPortalFrame;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.LightningStrike;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockShearEntityEvent;
import org.bukkit.event.entity.AreaEffectCloudApplyEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityBreakDoorEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityCombustByBlockEvent;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityInteractEvent;
import org.bukkit.event.entity.EntityMountEvent;
import org.bukkit.event.entity.EntityPlaceEvent;
import org.bukkit.event.entity.EntityRemoveEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.EntityTeleportEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.entity.EntityUnleashEvent;
import org.bukkit.event.entity.ExplosionPrimeEvent;
import org.bukkit.event.entity.PlayerLeashEntityEvent;
import org.bukkit.event.entity.PotionSplashEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.SheepDyeWoolEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.hanging.HangingBreakEvent;
import org.bukkit.event.hanging.HangingPlaceEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerBucketEntityEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerShearEntityEvent;
import org.bukkit.event.player.PlayerUnleashEntityEvent;
import org.bukkit.event.vehicle.VehicleDamageEvent;
import org.bukkit.event.vehicle.VehicleDestroyEvent;
import org.bukkit.event.vehicle.VehicleEnterEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.popcraft.bolt.BoltPlugin;
import org.popcraft.bolt.access.Access;
import org.popcraft.bolt.event.LockEntityEvent;
import org.popcraft.bolt.lang.Translation;
import org.popcraft.bolt.listeners.adapter.EntityBreakEventListener;
import org.popcraft.bolt.listeners.adapter.EntityConstructListener;
import org.popcraft.bolt.listeners.adapter.WindChargeExplosionListener;
import org.popcraft.bolt.protection.BlockProtection;
import org.popcraft.bolt.protection.EntityProtection;
import org.popcraft.bolt.protection.Protection;
import org.popcraft.bolt.source.Source;
import org.popcraft.bolt.source.SourceResolver;
import org.popcraft.bolt.source.SourceTypeResolver;
import org.popcraft.bolt.source.SourceTypes;
import org.popcraft.bolt.util.BlockLocation;
import org.popcraft.bolt.util.BoltComponents;
import org.popcraft.bolt.util.BoltPlayer;
import org.popcraft.bolt.util.BukkitPlayerResolver;
import org.popcraft.bolt.util.EnumUtil;
import org.popcraft.bolt.util.Mode;
import org.popcraft.bolt.util.Permission;
import org.popcraft.bolt.util.Profiles;
import org.popcraft.bolt.util.ProtectableConfig;
import org.popcraft.bolt.util.Protections;
import org.popcraft.bolt.util.SchedulerUtil;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

import static org.popcraft.bolt.util.BoltComponents.translateRaw;

public final class EntityListener extends InteractionListener implements Listener {
    private static final SourceResolver ENTITY_SOURCE_RESOLVER = new SourceTypeResolver(Source.of(SourceTypes.ENTITY));
    private static final EntityType COPPER_GOLEM = EnumUtil.valueOf(EntityType.class, "COPPER_GOLEM").orElse(null);
    private static final Tag<Material> COPPER_GOLEM_STATUES = Bukkit.getTag(Tag.REGISTRY_BLOCKS, NamespacedKey.minecraft("copper_golem_statues"), Material.class);
    private static final CreatureSpawnEvent.SpawnReason REANIMATE = EnumUtil.valueOf(CreatureSpawnEvent.SpawnReason.class, "REANIMATE").orElse(null);
    private static final CreatureSpawnEvent.SpawnReason BUILD_COPPERGOLEM = EnumUtil.valueOf(CreatureSpawnEvent.SpawnReason.class, "BUILD_COPPERGOLEM").orElse(null);
    private final Map<NamespacedKey, UUID> spawnEntityPlayers = new ConcurrentHashMap<>();
    private final Map<BlockLocation, BlockProtection> reanimatedCopperGolems = new ConcurrentHashMap<>();

    public EntityListener(final BoltPlugin plugin) {
        super(plugin);
    }

    @EventHandler
    public void onPlayerInteract(final PlayerInteractEvent e) {
        if (!org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK.equals(e.getAction())) {
            return;
        }
        final NamespacedKey spawnEggKey = e.getMaterial().getKey();
        if (!spawnEggKey.getKey().endsWith("_spawn_egg")) {
            return;
        }
        final NamespacedKey entityKey = NamespacedKey.minecraft(spawnEggKey.getKey().replace("_spawn_egg", ""));
        final Player player = e.getPlayer();
        final UUID uuid = player.getUniqueId();
        spawnEntityPlayers.put(entityKey, uuid);
        SchedulerUtil.schedule(plugin, player, () -> spawnEntityPlayers.remove(entityKey));
    }

    @EventHandler
    public void onCreatureSpawn(final CreatureSpawnEvent e) {
        final Entity entity = e.getEntity();
        if (CreatureSpawnEvent.SpawnReason.SPAWNER_EGG.equals(e.getSpawnReason()) || e.getSpawnReason().equals(BUILD_COPPERGOLEM)) {
            // Future: Use CreatureSpawnEvent.SpawnReason.BUILD_COPPERGOLEM
            final UUID uuid = spawnEntityPlayers.remove(entity.getType().getKey());
            if (uuid == null) {
                return;
            }
            final Player player = plugin.getServer().getPlayer(uuid);
            if (player != null) {
                handleEntityPlacementByPlayer(entity, player);
            }
        } else if (entity.getType() == COPPER_GOLEM && e.getSpawnReason().equals(REANIMATE)) {
            // Future: use instanceof CopperGolem or something. Also, CreatureSpawnEvent.SpawnReason.REANIMATE
            // A copper golem statue was reanimated. Transfer the protection over to the golem.
            final Location location = e.getLocation();
            final BlockLocation blockLocation = new BlockLocation(entity.getWorld().getName(), location.getBlockX(), location.getBlockY(), location.getBlockZ());
            final BlockProtection blockProtection = reanimatedCopperGolems.remove(blockLocation);
            if (blockProtection == null) {
                return;
            }
            final EntityProtection newProtection = plugin.createProtection(entity, blockProtection.getOwner(), blockProtection.getType());
            newProtection.setAccess(blockProtection.getAccess());
            plugin.saveProtection(newProtection);
        }
    }

    @EventHandler
    public void onEntityPlace(final EntityPlaceEvent e) {
        final Player player = e.getPlayer();
        if (player != null) {
            handleEntityPlacementByPlayer(e.getEntity(), player);
        }
    }

    @EventHandler
    public void onHangingPlace(final HangingPlaceEvent e) {
        final Player player = e.getPlayer();
        if (player != null) {
            handleEntityPlacementByPlayer(e.getEntity(), player);
        }
    }

    private void handleEntityPlacementByPlayer(final Entity entity, final Player player) {
        if (plugin.player(player.getUniqueId()).hasMode(Mode.NOLOCK)) {
            return;
        }
        if (!plugin.isProtectable(entity)) {
            return;
        }
        final ProtectableConfig protectableConfig = plugin.getProtectableConfig(entity);
        if (protectableConfig == null) {
            return;
        }
        if (protectableConfig.autoProtectPermission() && !player.hasPermission("bolt.protection.autoprotect.%s".formatted(entity.getType().name().toLowerCase()))) {
            return;
        }
        final Access access = protectableConfig.defaultAccess();
        if (access == null) {
            return;
        }
        if (access.restricted() && !player.hasPermission("bolt.type.protection.%s".formatted(access.type()))) {
            return;
        }
        final LockEntityEvent event = new LockEntityEvent(player, entity, true);
        plugin.getEventBus().post(event);
        if (event.isCancelled()) {
            return;
        }
        final EntityProtection newProtection = plugin.createProtection(entity, player.getUniqueId(), access.type());
        // The entity isn't in the world yet, so it can't be looked up by protection UUID in the cache.
        plugin.getHangingCache().addToCache(entity);
        plugin.saveProtection(newProtection);
        if (!plugin.player(player.getUniqueId()).hasMode(Mode.NOSPAM)) {
            BoltComponents.sendMessage(
                    player,
                    Translation.CLICK_LOCKED,
                    plugin.isUseActionBar(),
                    Placeholder.component(Translation.Placeholder.PROTECTION_TYPE, Protections.protectionType(newProtection, player)),
                    Placeholder.component(Translation.Placeholder.PROTECTION, Protections.displayType(entity, player))
            );
        }
    }

    // EntityDeathEvent is cancellable, so only clean up once it's certain the entity died.
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityDeath(final EntityDeathEvent e) {
        final Entity entity = e.getEntity();
        final Protection protection = plugin.findProtection(entity);
        if (protection == null) {
            return;
        }
        plugin.removeProtection(protection);
        if (e.getEntity().getLastDamageCause() instanceof EntityDamageByEntityEvent entityDamageByEntityEvent && getDamagerSource(entityDamageByEntityEvent.getDamager()) instanceof final Player player && plugin.canAccess(protection, player, Permission.DESTROY)) {
            BoltComponents.sendMessage(
                    player,
                    Translation.CLICK_UNLOCKED,
                    plugin.isUseActionBar(),
                    Placeholder.component(Translation.Placeholder.PROTECTION_TYPE, Protections.protectionType(protection, player)),
                    Placeholder.component(Translation.Placeholder.PROTECTION, Protections.displayType(protection, player))
            );
        }
    }

    @EventHandler
    public void onPlayerInteractAtEntity(final PlayerInteractAtEntityEvent e) {
        if (handlePlayerEntityInteraction(e.getPlayer(), e.getRightClicked(), Permission.INTERACT, EquipmentSlot.HAND.equals(e.getHand()))) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onEntityDamageByEntity(final EntityDamageByEntityEvent e) {
        final Entity damager = getDamagerSource(e.getDamager());
        final Entity entity = e.getEntity();
        if (entity instanceof final ItemFrame itemFrame && damager instanceof final Player player) {
            final boolean itemInFrame = !itemFrame.getItem().getType().isAir();
            if (itemInFrame && !plugin.canAccess(entity, player, Permission.WITHDRAW)) {
                e.setCancelled(true);
            }
            return;
        }

        if (damager instanceof final Player player) {
            if (handlePlayerEntityInteraction(player, entity, Permission.DESTROY, true) && forbidDamagingEntity(player, entity)) {
                e.setCancelled(true);
            }
            return;
        }
        final Protection protection = plugin.findProtection(entity);
        if (protection != null && forbidNonPlayerDamage(protection, damager, entity)) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onEntityPushedByEntityAttack(final EntityPushedByEntityAttackEvent e) {
        // A player who couldn't have damaged the entity also shouldn't be able to push it, for example into the void.
        // Knockback can be applied even when the damage that caused it was cancelled.
        final Entity entity = e.getEntity();
        if (!(getDamagerSource(e.getPushedBy()) instanceof final Player player) || !forbidDamagingEntity(player, entity)) {
            return;
        }
        if (!plugin.canAccess(plugin.findProtection(entity), player, Permission.DESTROY)) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onVehicleDamage(final VehicleDamageEvent e) {
        final Entity attacker = getDamagerSource(e.getAttacker());
        final Entity vehicle = e.getVehicle();
        if (!(attacker instanceof final Player player) || !handlePlayerEntityInteraction(player, vehicle, Permission.INTERACT, true)) {
            return;
        }

        if (forbidDamagingEntity(attacker, vehicle)) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onHangingBreakByEntity(final HangingBreakByEntityEvent e) {
        // On 26.3+, this event is fired alongside EntityBreakByEntityEvent, leading to double interactions. If that
        // event is used, ignore this event.
        if (EntityBreakEventListener.canUse()) {
            return;
        }
        onEntityBreakByEntity(e.getEntity(), e.getRemover(), e);
    }

    // The protection itself is removed in onEntityRemove, once the entity is actually gone.
    public void onEntityBreakByEntity(final Entity entity, final Entity remover, Cancellable e) {
        final Entity removerSource = getDamagerSource(remover);
        if (removerSource instanceof final Player player) {
            if (handlePlayerEntityInteraction(player, entity, Permission.DESTROY, true) && forbidDamagingEntity(player, entity)) {
                e.setCancelled(true);
            }
            return;
        }
        final Protection protection = plugin.findProtection(entity);
        if (protection != null && forbidNonPlayerDamage(protection, removerSource, entity)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHangingBreakByEntityMonitor(final HangingBreakByEntityEvent e) {
        if (EntityBreakEventListener.canUse()) {
            return;
        }
        onEntityBreakByEntityMonitor(e.getEntity(), e.getRemover());
    }

    public void onEntityBreakByEntityMonitor(final Entity entity, final Entity remover) {
        sendUnlockedMessage(entity, remover);
    }

    // The protection itself is removed in onEntityRemove, once the entity is actually gone.
    public void onEntityBreak(final Entity entity, Cancellable e) {
        if (plugin.isProtected(entity) && forbidDamagingEntity(null, entity)) {
            e.setCancelled(true);
        }
    }

    /**
     * @return true if the interaction should be cancelled (ignoring entity damage configs)
     */
    private boolean handlePlayerEntityInteraction(final Player player, final Entity entity, final String permission, final boolean shouldSendMessage) {
        if (entity == null) {
            return false;
        }
        final BoltPlayer boltPlayer = plugin.player(player);
        // First interaction in this tick, to avoid some double actions when both hands are sent as events.
        final boolean firstInteraction = !boltPlayer.hasInteracted();
        boolean shouldCancel = false;
        final Protection protection = plugin.findProtection(entity);
        if (firstInteraction && triggerAction(player, protection, entity)) {
            boltPlayer.setInteracted();
            SchedulerUtil.schedule(plugin, player, boltPlayer::clearInteraction);
            shouldCancel = true;
        } else if (protection != null) {
            final boolean hasNotifyPermission = player.hasPermission("bolt.protection.notify");
            final boolean canAccess = plugin.canAccess(protection, player, permission);
            final boolean canInteract = canAccess && Permission.INTERACT.equals(permission);
            if (canInteract && firstInteraction && protection instanceof final EntityProtection entityProtection) {
                protection.setAccessed(System.currentTimeMillis());
                plugin.saveProtection(entityProtection);
            }
            if (!canAccess) {
                shouldCancel = true;
                if (shouldSendMessage && firstInteraction && !hasNotifyPermission) {
                    BoltComponents.sendMessage(
                            player,
                            Translation.LOCKED,
                            plugin.isUseActionBar(),
                            Placeholder.component(Translation.Placeholder.PROTECTION, Protections.displayType(protection, player))
                    );
                }
            }
            if (shouldSendMessage && firstInteraction && hasNotifyPermission) {
                Profiles.findOrLookupProfileByUniqueId(protection.getOwner()).thenAccept(profile -> {
                    final boolean noSpam = plugin.player(player.getUniqueId()).hasMode(Mode.NOSPAM);
                    if (noSpam) {
                        return;
                    }
                    final boolean isYou = player.getUniqueId().equals(protection.getOwner());
                    final String owner = isYou ? translateRaw(Translation.YOU, player) : profile.name();
                    if (owner == null) {
                        SchedulerUtil.schedule(plugin, player, () -> {
                            if (!plugin.isProtected(entity)) {
                                return;
                            }
                            BoltComponents.sendMessage(
                                    player,
                                    Translation.PROTECTION_NOTIFY_GENERIC,
                                    plugin.isUseActionBar(),
                                    Placeholder.component(Translation.Placeholder.PROTECTION_TYPE, Protections.protectionType(protection, player)),
                                    Placeholder.component(Translation.Placeholder.PROTECTION, Protections.displayType(protection, player))
                            );
                        });
                    } else if (!isYou || player.hasPermission("bolt.protection.notify.self")) {
                        SchedulerUtil.schedule(plugin, player, () -> {
                            if (!plugin.isProtected(entity)) {
                                return;
                            }
                            BoltComponents.sendMessage(
                                    player,
                                    Translation.PROTECTION_NOTIFY,
                                    plugin.isUseActionBar(),
                                    Placeholder.component(Translation.Placeholder.PROTECTION_TYPE, Protections.protectionType(protection, player)),
                                    Placeholder.component(Translation.Placeholder.PROTECTION, Protections.displayType(protection, player)),
                                    Placeholder.component(Translation.Placeholder.PLAYER, Component.text(owner))
                            );
                        });
                    }
                });
            }
            boltPlayer.setInteracted();
            SchedulerUtil.schedule(plugin, player, boltPlayer::clearInteraction);
        }
        return shouldCancel;
    }

    @EventHandler
    public void onVehicleDestroy(final VehicleDestroyEvent e) {
        final Entity vehicle = e.getVehicle();
        final Protection protection = plugin.findProtection(vehicle);
        if (protection == null) {
            return;
        }
        // The protection itself is removed in onEntityRemove, once the vehicle is actually gone.
        final Entity remover = getDamagerSource(e.getAttacker());
        if (remover instanceof final Player player) {
            if (!plugin.canAccess(protection, player, Permission.DESTROY) && forbidDamagingEntity(player, vehicle)) {
                e.setCancelled(true);
            }
        } else if (forbidNonPlayerDamage(protection, remover, vehicle)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onVehicleDestroyMonitor(final VehicleDestroyEvent e) {
        sendUnlockedMessage(e.getVehicle(), e.getAttacker());
    }

    private void sendUnlockedMessage(final Entity entity, final Entity remover) {
        if (!(getDamagerSource(remover) instanceof final Player player)) {
            return;
        }
        final Protection protection = plugin.findProtection(entity);
        if (protection == null || !plugin.canAccess(protection, player, Permission.DESTROY)) {
            return;
        }
        BoltComponents.sendMessage(
                player,
                Translation.CLICK_UNLOCKED,
                plugin.isUseActionBar(),
                Placeholder.component(Translation.Placeholder.PROTECTION_TYPE, Protections.protectionType(protection, player)),
                Placeholder.component(Translation.Placeholder.PROTECTION, Protections.displayType(protection, player))
        );
    }

    @EventHandler
    public void onVehicleEnter(final VehicleEnterEvent e) {
        final Protection protection = plugin.findProtection(e.getEntered());
        if (protection == null) {
            return;
        }
        if (!plugin.canAccess(protection, e.getEntered().getUniqueId(), Permission.MOUNT)) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onPlayerInteractEntity(final PlayerInteractEntityEvent e) {
        final Player player = e.getPlayer();
        if (plugin.player(player).triggeredAction()) {
            e.setCancelled(true);
            return;
        }
        final Entity entity = e.getRightClicked();
        if (!plugin.canAccess(entity, player, Permission.INTERACT)) {
            e.setCancelled(true);
            return;
        }
        if (e.getRightClicked() instanceof final ItemFrame itemFrame) {
            final boolean noItemInFrame = itemFrame.getItem().getType().isAir();
            final boolean hasItemInHand = !e.getPlayer().getInventory().getItem(e.getHand()).isEmpty();
            if (noItemInFrame && hasItemInHand && !plugin.canAccess(entity, player, Permission.DEPOSIT)) {
                e.setCancelled(true);
            }
        }
    }

    @EventHandler
    public void onPlayerArmorStandManipulate(final PlayerArmorStandManipulateEvent e) {
        final Player player = e.getPlayer();
        final Entity entity = e.getRightClicked();
        if (!plugin.canAccess(entity, player, Permission.INTERACT)) {
            e.setCancelled(true);
            return;
        }
        final boolean hasPlayerItem = !e.getPlayerItem().getType().isAir();
        final boolean hasArmorStandItem = !e.getArmorStandItem().getType().isAir();
        final List<String> permissionsToCheck = new ArrayList<>();
        if (hasPlayerItem) {
            permissionsToCheck.add(Permission.DEPOSIT);
        }
        if (hasArmorStandItem) {
            permissionsToCheck.add(Permission.WITHDRAW);
        }
        if (!permissionsToCheck.isEmpty() && !plugin.canAccess(entity, player, permissionsToCheck.toArray(new String[0]))) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onHangingBreak(final HangingBreakEvent e) {
        if (HangingBreakEvent.RemoveCause.ENTITY.equals(e.getCause())) {
            return;
        }
        if (plugin.isProtected(e.getEntity()) && !plugin.getEntitiesAllowNonlivingEnvironmentDamage()) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onEntityDamage(final EntityDamageEvent e) {
        if (e instanceof EntityDamageByEntityEvent) {
            // EntityDamageByEntityEvent is already handled in onEntityDamageByEntity
            return;
        }
        if (EntityDamageEvent.DamageCause.ENTITY_ATTACK.equals(e.getCause()) || EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK.equals(e.getCause()) || EntityDamageEvent.DamageCause.PROJECTILE.equals(e.getCause()) || EntityDamageEvent.DamageCause.ENTITY_EXPLOSION.equals(e.getCause())) {
            return;
        }
        final Entity entity = e.getEntity();
        if (!plugin.isProtected(entity)) {
            return;
        }
        if (EntityDamageEvent.DamageCause.VOID.equals(e.getCause()) || EntityDamageEvent.DamageCause.KILL.equals(e.getCause())) {
            // Non-living entities seemingly don't take void or kill damage, they are instantly removed from the world.
            if (!plugin.getEntitiesAllowVoidDamage()) {
                e.setCancelled(true);
            }
        } else if (forbidDamagingEntity(null, entity)) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onEntityMount(final EntityMountEvent e) {
        if (!(e.getEntity() instanceof final Player player)) {
            return;
        }
        if (plugin.player(player).triggeredAction() || !plugin.canAccess(e.getMount(), player, Permission.MOUNT)) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onSheepDyeWool(final SheepDyeWoolEvent e) {
        final Protection protection = plugin.findProtection(e.getEntity());
        if (protection == null) {
            return;
        }
        final Player player = e.getPlayer();
        if (player == null || !plugin.canAccess(protection, player, Permission.INTERACT)) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onPlayerShearEntity(final PlayerShearEntityEvent e) {
        if (!plugin.canAccess(e.getEntity(), e.getPlayer(), Permission.INTERACT)) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onBlockShearEntity(final BlockShearEntityEvent e) {
        if (plugin.isProtected(e.getEntity())) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onPlayerLeashEntity(final PlayerLeashEntityEvent e) {
        if (!plugin.canAccess(e.getEntity(), e.getPlayer(), Permission.INTERACT)) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onPlayerUnleashEntity(final PlayerUnleashEntityEvent e) {
        if (!plugin.canAccess(e.getEntity(), e.getPlayer(), Permission.INTERACT)) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onEntityUnleash(final EntityUnleashEvent e) {
        if (EntityUnleashEvent.UnleashReason.PLAYER_UNLEASH.equals(e.getReason()) || !(e.getEntity() instanceof final LivingEntity entity) || !entity.isLeashed()) {
            return;
        }
        final Protection protection = plugin.findProtection(entity.getLeashHolder());
        if (protection == null) {
            return;
        }
        if (EntityUnleashEvent.UnleashReason.DISTANCE.equals(e.getReason())) {
            if (entity.getPassengers().stream().anyMatch(passenger -> plugin.canAccess(protection, passenger.getUniqueId(), Permission.DESTROY))) {
                plugin.removeProtection(protection);
            } else {
                entity.eject();
                e.setCancelled(true);
            }
        } else {
            plugin.removeProtection(protection);
        }
    }

    @EventHandler
    public void onEntityTransform(final EntityTransformEvent e) {
        if (plugin.isProtected(e.getEntity())) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onEntityZap(final EntityZapEvent e) {
        final Player player = e.getBolt().getCausingPlayer();
        if (player == null && plugin.isProtected(e.getEntity())) {
            e.setCancelled(true);
            return;
        }
        if (player != null && !plugin.canAccess(e.getEntity(), player, Permission.DESTROY)) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onEntityTargetLivingEntity(final EntityTargetLivingEntityEvent e) {
        if (EntityTargetEvent.TargetReason.TEMPT.equals(e.getReason()) && e.getTarget() instanceof final Player player && !plugin.canAccess(e.getEntity(), player, Permission.INTERACT)) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onEntityCombustByBlock(final EntityCombustByBlockEvent e) {
        if (plugin.isProtected(e.getEntity())) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onEntityCombustByEntity(final EntityCombustByEntityEvent e) {
        final Protection protection = plugin.findProtection(e.getEntity());
        if (protection == null) {
            return;
        }
        if (!(getDamagerSource(e.getCombuster()) instanceof final Player player) || !plugin.canAccess(protection, player, Permission.DESTROY)) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onPlayerBucketEntity(final PlayerBucketEntityEvent e) {
        final Protection protection = plugin.findProtection(e.getEntity());
        if (protection == null) {
            return;
        }
        if (!plugin.canAccess(protection, e.getPlayer(), Permission.DESTROY)) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onProjectileHit(final ProjectileHitEvent e) {
        final Entity hitEntity = e.getHitEntity();
        if (hitEntity == null) {
            return;
        }
        final Protection protection = plugin.findProtection(hitEntity);
        if (protection == null) {
            return;
        }
        final Entity damager = getDamagerSource(e.getEntity());
        if (damager instanceof final Player player && plugin.canAccess(protection, player, Permission.DESTROY)) {
            return;
        }
        if (forbidDamagingEntity(damager, hitEntity)) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onPotionSplash(final PotionSplashEvent e) {
        e.getAffectedEntities().removeIf(livingEntity -> {
            final Protection protection = plugin.findProtection(livingEntity);
            if (protection == null) {
                return false;
            }
            return !(getDamagerSource(e.getEntity()) instanceof final Player player) || !plugin.canAccess(protection, player, Permission.DESTROY);
        });
    }

    @EventHandler
    public void onAreaEffectCloudApply(final AreaEffectCloudApplyEvent e) {
        e.getAffectedEntities().removeIf(livingEntity -> {
            final Protection protection = plugin.findProtection(livingEntity);
            if (protection == null) {
                return false;
            }
            return !(e.getEntity().getSource() instanceof final Entity entity) || !(getDamagerSource(entity) instanceof final Player player) || !plugin.canAccess(protection, player, Permission.DESTROY);
        });
    }

    @EventHandler
    public void onExplosionPrime(final ExplosionPrimeEvent e) {
        if (plugin.isProtected(e.getEntity())) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void entityInteract(final EntityInteractEvent e) {
        if (e.getEntity() instanceof Player) {
            return;
        }
        final Protection protection = plugin.findProtection(e.getBlock());
        if (protection == null) {
            return;
        }
        if (!plugin.canAccess(protection, ENTITY_SOURCE_RESOLVER, Permission.ENTITY_INTERACT)) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onEntityBreakDoor(final EntityBreakDoorEvent e) {
        if (e.getEntity() instanceof Player) {
            return;
        }
        final Protection protection = plugin.findProtection(e.getBlock());
        if (protection == null) {
            return;
        }
        if (!plugin.canAccess(protection, ENTITY_SOURCE_RESOLVER, Permission.ENTITY_BREAK_DOOR)) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onEntityChangeBlock(final EntityChangeBlockEvent e) {
        final Block block = e.getBlock();
        final Material type = block.getType();
        // This event is called for zombies breaking doors, but it's already handled by EntityBreakDoorEvent.
        if (Tag.DOORS.isTagged(type) && e.getTo().isAir()) {
            return;
        }
        // Check for ender portal creation destroying protections
        if (Material.END_PORTAL_FRAME.equals(type) && e.getBlockData() instanceof final EndPortalFrame frame) {
            final Set<Block> frames = findEndPortalFrames(block, frame.getFacing(), new HashSet<>());
            if (frames.stream().filter(b -> b.getBlockData() instanceof final EndPortalFrame f && f.hasEye()).count() == 11) {
                if (getEndPortalCenterBlocks(frames).stream().anyMatch(plugin::isProtected)) {
                    e.setCancelled(true);
                    return;
                }
            }
        }
        final Protection protection = plugin.findProtection(e.getBlock());
        if (protection == null) {
            return;
        }
        // This event is called if a bee in a nest produces honey. We don't want to block that.
        if (e.getEntity().getType() == EntityType.BEE && e.getBlock().getType() == e.getTo() && Tag.BEEHIVES.isTagged(e.getTo())) {
            return;
        }
        // This event is called for decorated pots broken by an arrow. WATER is needed for waterlogged decorated pots.
        final boolean broken = e.getTo().isAir() || e.getTo().equals(Material.WATER);
        if (!(getDamagerSource(e.getEntity()) instanceof final Player player) || !plugin.canAccess(protection, player, broken ? Permission.DESTROY : Permission.INTERACT)) {
            e.setCancelled(true);
        }
    }

    private Set<Block> findEndPortalFrames(final Block current, final BlockFace direction, final Set<Block> found) {
        if (current.getBlockData() instanceof final EndPortalFrame frame) {
            found.add(current);
            if (found.size() == 12) {
                return found;
            }
            final Block next = switch (frame.getFacing()) {
                case NORTH -> current.getRelative(BlockFace.WEST);
                case EAST -> current.getRelative(BlockFace.NORTH);
                case SOUTH -> current.getRelative(BlockFace.EAST);
                case WEST -> current.getRelative(BlockFace.SOUTH);
                default -> null;
            };
            if (next != null) {
                findEndPortalFrames(next, direction, found);
            }
        } else {
            final Block next = current.getRelative(direction);
            if (next.getBlockData() instanceof final EndPortalFrame frame) {
                findEndPortalFrames(next, frame.getFacing(), found);
            }
        }
        return found;
    }

    private Set<Block> getEndPortalCenterBlocks(final Set<Block> endPortalFrames) {
        final Set<Block> centerBlocks = new HashSet<>();
        for (final Block block : endPortalFrames) {
            if (block.getBlockData() instanceof final EndPortalFrame frame) {
                final BlockFace direction = frame.getFacing();
                centerBlocks.add(block.getRelative(direction));
                centerBlocks.add(block.getRelative(direction, 2));
            }
        }
        return centerBlocks;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityChangeBlockMonitor(final EntityChangeBlockEvent e) {
        final boolean broken = e.getTo().isAir() || e.getTo().equals(Material.WATER);
        // This event is called for waxing or axing a copper block. We need to update the protection to avoid mismatches.
        final Protection findBlock = plugin.findProtection(e.getBlock());
        if (findBlock instanceof final BlockProtection blockProtection && e.getEntity() instanceof Player) {
            if (!broken && blockProtection.getBlock().equals(e.getBlock().getType().name()) && e.getBlock().getType() != e.getTo()) {
                blockProtection.setBlock(e.getTo().name());
                plugin.saveProtection(blockProtection);
            }
        }

        final BlockProtection blockProtection = plugin.loadProtection(e.getBlock());
        if (blockProtection != null && broken && e.getEntity() instanceof Player) {
            // This event is called for axing copper golems. This could cause it to reanimate so we need to keep track of it.
            // Future: use Tag.COPPER_GOLEM_STATUES
            if (COPPER_GOLEM_STATUES != null && COPPER_GOLEM_STATUES.isTagged(e.getBlock().getType())) {
                final BlockLocation location = BlockLocation.fromProtection(blockProtection);
                reanimatedCopperGolems.put(location, blockProtection);
                SchedulerUtil.schedule(plugin, e.getEntity(), () -> reanimatedCopperGolems.remove(location));
            }
            plugin.removeProtection(blockProtection);
        }

        // This event is called for copper golems solidifying. Transfer the protection over to the statue.
        final EntityProtection entityProtection = plugin.loadProtection(e.getEntity());
        // Future: can just instanceof CopperGolem or something. also use Tag.COPPER_GOLEM_STATUES
        if (entityProtection != null && e.getEntity().getType() == COPPER_GOLEM && COPPER_GOLEM_STATUES != null && COPPER_GOLEM_STATUES.isTagged(e.getTo())) {
            final BlockProtection newProtection = plugin.createProtection(e.getBlock(), entityProtection.getOwner(), entityProtection.getType());
            newProtection.setBlock(e.getTo().name());
            newProtection.setAccess(entityProtection.getAccess());
            plugin.saveProtection(newProtection);
            plugin.removeProtection(entityProtection);
        }
    }

    public void onItemTransportingEntityValidateTarget(Entity entity, Block block, Consumer<Boolean> setAllowed) {
        final Protection blockProtection = plugin.findProtection(block);
        if (blockProtection == null) {
            return;
        }
        final Protection entityProtection = plugin.findProtection(entity);
        final SourceResolver resolver =
                entityProtection != null ? new BukkitPlayerResolver(this.plugin.getBolt(), entityProtection.getOwner()) : ENTITY_SOURCE_RESOLVER;
        // Future: replace with entity instanceof CopperGolem or something
        if (entity instanceof LivingEntity livingEntity && entity.getType() == COPPER_GOLEM) {
            // For copper golems, we know if they're depositing or withdrawing based on if they're holding something.
            final boolean isPickingUpItem = Objects.requireNonNull(livingEntity.getEquipment()).getItemInMainHand().getAmount() == 0;
            final String permission = isPickingUpItem ? Permission.WITHDRAW : Permission.DEPOSIT;
            if (!plugin.canAccess(blockProtection, resolver, permission)) {
                setAllowed.accept(false);
            }
        } else {
            // A plugin has added the item transporting goal to some other entity. Apparently according to Paper this is
            // valid, but Bolt can't really know what the entity is doing, so just assume both withdrawing and depositing.
            if (!plugin.canAccess(blockProtection, resolver, Permission.WITHDRAW, Permission.DEPOSIT)) {
                setAllowed.accept(false);
            }
        }
    }

    @EventHandler
    public void onEntityExplode(final EntityExplodeEvent e) {
        if (WindChargeExplosionListener.canUse()) {
            return; // Already handled below
        }
        e.blockList().removeIf(plugin::isProtected);
    }

    public void onEntityExplodeNew(final EntityExplodeEvent e, final boolean trigger) {
        if (trigger) {
            e.blockList().removeIf(block -> {
                final Protection protection = plugin.findProtection(block);
                if (protection == null) {
                    return false;
                }
                return !plugin.canAccess(protection, getDamagerSourceResolver(e.getEntity()), Permission.INTERACT);
            });
        } else {
            // Destructive explosion
            e.blockList().removeIf(plugin::isProtected);
        }
    }

    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent e) {
        if (!plugin.getEnableHangingCache()) {
            return;
        }
        for (Entity entity : e.getEntities()) {
            if (plugin.isProtectedExact(entity)) {
                plugin.getHangingCache().addToCache(entity);
            }
        }
    }

    @EventHandler
    public void onEntityRemoveFromWorld(EntityRemoveFromWorldEvent e) {
        if (!plugin.getEnableHangingCache()) {
            return;
        }
        plugin.getHangingCache().removeFromCache(e.getEntity());
    }

    @EventHandler
    public void onEntityTeleport(EntityTeleportEvent e) {
        if (!plugin.getEnableHangingCache()) {
            return;
        }
        Entity entity = e.getEntity();
        if (plugin.isProtectedExact(entity) && plugin.getHangingCache().entityInCache(entity)) {
            // Most hanging entities "snap" into place after being teleported, so we need to wait a tick for that to happen
            SchedulerUtil.schedule(plugin, entity, () -> {
                plugin.getHangingCache().removeFromCache(entity);
                if (entity.isValid() && plugin.isProtectedExact(entity)) {
                    plugin.getHangingCache().addToCache(entity);
                }
            });
        }
    }

    @EventHandler
    public void onEntityRemove(EntityRemoveEvent e) {
        EntityProtection protection = plugin.loadProtection(e.getEntity());
        if (protection == null) {
            return;
        }
        // Last resort event. We can't cancel it, all we can do is clean up stale DB entries.
        if (e.getCause() == EntityRemoveEvent.Cause.DEATH
                || e.getCause() == EntityRemoveEvent.Cause.OUT_OF_WORLD
                || e.getCause() == EntityRemoveEvent.Cause.EXPLODE
                || e.getCause() == EntityRemoveEvent.Cause.DROP
                || e.getCause() == EntityRemoveEvent.Cause.DESPAWN) {
            plugin.removeProtection(protection);
        }
    }

    public <E extends EntityEvent & Cancellable> void onEntityConstruct(E e, List<Block> blocks) {
        UUID player = null;
        for (final Block block : blocks) {
            if (plugin.isProtected(block)) {
                e.setCancelled(true);
                return;
            }
            final BlockLocation location = new BlockLocation(block.getWorld().getName(), block.getX(), block.getY(), block.getZ());
            final UUID tracked = EntityConstructListener.placedPumpkins.remove(location);
            if (tracked != null) {
                player = tracked;
            }
        }

        if (player != null) {
            // According to Javadocs, this event doesn't guarantee the entity will spawn, so we keep track of it again
            // until the spawn event.
            spawnEntityPlayers.put(e.getEntityType().getKey(), player);
            SchedulerUtil.schedule(plugin, e.getEntity(), () -> spawnEntityPlayers.remove(e.getEntityType().getKey()));
        }
    }

    private Entity getDamagerSource(final Entity damager) {
        if (damager instanceof final Projectile projectile && projectile.getShooter() instanceof final Entity source) {
            return source;
        } else {
            return damager;
        }
    }

    /**
     * Finds the player who indirectly caused damage dealt by {@code damager}, in simple cases.
     * Anything not simple counts as environmental damage.
     */
    private @Nullable Player getIndirectPlayerSource(final @Nullable Entity damager) {
        if (damager instanceof final TNTPrimed tnt && getDamagerSource(tnt.getSource()) instanceof final Player player) {
            return player;
        }
        if (damager instanceof final LightningStrike lightning && lightning.getCausingEntity() instanceof final Player player) {
            return player;
        }
        return null;
    }

    /**
     * Like {@link #forbidDamagingEntity}, for damage not dealt directly by a player. If a player indirectly caused it,
     * it's treated as damage from that player.
     */
    private boolean forbidNonPlayerDamage(final @NotNull Protection protection, final @Nullable Entity damager, final @NotNull Entity victim) {
        final Player player = getIndirectPlayerSource(damager);
        if (player == null) {
            return forbidDamagingEntity(damager, victim);
        }
        return !plugin.canAccess(protection, player, Permission.DESTROY) && forbidDamagingEntity(player, victim);
    }

    private SourceResolver getDamagerSourceResolver(final Entity damager) {
        final Entity source = getDamagerSource(damager);
        if (source instanceof Player player) {
            return new BukkitPlayerResolver(this.plugin.getBolt(), player.getUniqueId());
        } else {
            return ENTITY_SOURCE_RESOLVER;
        }
    }

    // An ArmorStand is an instanceof a LivingEntity, but it doesn't "feel" living, and it would break the old default
    // config to classify it as such.
    private boolean isLivingEntity(@NotNull Entity victim) {
        return victim instanceof LivingEntity && !(victim instanceof ArmorStand);
    }

    /**
     * The locked entity {@code victim} has just been damaged by {@code damager}; check if that damage is allowed.
     * {@code damager} may be null for environmental damage.
     * @return true if the damage shouldn't be allowed
     */
    private boolean forbidDamagingEntity(@Nullable Entity damager, @NotNull Entity victim) {
        if (damager instanceof Player player) {
            final BoltPlayer boltPlayer = plugin.player(player);
            // Hitting an entity to interact with it using an action should not damage it
            if (boltPlayer.triggeredAction()) {
                return true;
            }
            if (isLivingEntity(victim)) {
                return !plugin.getEntitiesAllowLivingPlayerDamage();
            } else {
                return !plugin.getEntitiesAllowNonlivingPlayerDamage();
            }
        } else {
            if (isLivingEntity(victim)) {
                return !plugin.getEntitiesAllowLivingEnvironmentDamage();
            } else {
                return !plugin.getEntitiesAllowNonlivingEnvironmentDamage();
            }
        }
    }
}
