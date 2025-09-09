package org.Jail_Event.jail_Event;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.EnderPearl;
import org.bukkit.entity.Player;
import org.bukkit.entity.Vehicle;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.*;
import org.bukkit.event.vehicle.VehicleEnterEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;


import java.util.Map;

public class JailGuard implements Listener {

    private final Main plugin;
    private final JailManager jail;
    private final MessageUtil msg;

    public JailGuard(Main plugin, JailManager jail, MessageUtil msg) {
        this.plugin = plugin;
        this.jail = jail;
        this.msg = msg;
    }

    private boolean isJailed(Player p) { return jail.isJailed(p.getUniqueId()); }

    // ===== 텔레포트·명령어·아이템 사용 차단 (기존) =====

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onTeleport(PlayerTeleportEvent e) {
        Player p = e.getPlayer();
        if (!isJailed(p)) return;
        if (jail.consumeBypassIfPresent(p.getUniqueId())) return;
        e.setCancelled(true);
        p.sendMessage(msg.msg("messages.blocked_teleport", "&c감옥 수감 중에는 텔레포트할 수 없습니다."));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onPearl(ProjectileLaunchEvent e) {
        if (!(e.getEntity().getShooter() instanceof Player p)) return;
        if (!isJailed(p)) return;
        if (!jail.blockEnderPearl()) return;
        if (e.getEntity() instanceof EnderPearl) {
            e.setCancelled(true);
            p.getInventory().addItem(new ItemStack(Material.ENDER_PEARL, 1));
            p.sendMessage(msg.msg("messages.blocked_pearl", "&c감옥 수감 중에는 엔더 진주를 사용할 수 없습니다."));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onChorusEat(PlayerItemConsumeEvent e) {
        Player p = e.getPlayer();
        if (!isJailed(p)) return;
        if (!jail.blockChorusFruit()) return;
        if (e.getItem().getType() == Material.CHORUS_FRUIT) {
            e.setCancelled(true);
            p.sendMessage(msg.msg("messages.blocked_chorus", "&c감옥 수감 중에는 코러스 과일을 먹을 수 없습니다."));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onPortal(PlayerPortalEvent e) {
        Player p = e.getPlayer();
        if (!isJailed(p)) return;
        if (!jail.blockPortals()) return;
        e.setCancelled(true);
        p.sendMessage(msg.msg("messages.blocked_portal", "&c감옥 수감 중에는 포탈을 사용할 수 없습니다."));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onCommand(PlayerCommandPreprocessEvent e) {
        Player p = e.getPlayer();
        if (!isJailed(p)) return;

        String raw = e.getMessage();
        if (raw == null || raw.isEmpty() || !raw.startsWith("/")) return;
        String root = raw.substring(1).split("\\s+")[0].toLowerCase();
        if (jail.getBlockedCommandRoots().contains(root)) {
            e.setCancelled(true);
            p.sendMessage(
                    msg.msg("messages.blocked_command",
                            "&c감옥 수감 중에는 '&e{command}&c' 명령어를 사용할 수 없습니다.",
                            Map.of("command", root))
            );
        }
    }

    // ===== 새로 추가: 건설/파괴 금지 + 탈것·침대·설치형 엔티티/버킷 등 상호작용 금지 =====

    // 블록 파괴 금지
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onBreak(BlockBreakEvent e) {
        Player p = e.getPlayer();
        if (!isJailed(p)) return;
        e.setCancelled(true);
        p.sendMessage(msg.msg("messages.block_break", "&c수감 중에는 블록을 파괴할 수 없습니다."));
    }

    // 블록 설치 금지
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onPlace(BlockPlaceEvent e) {
        Player p = e.getPlayer();
        if (!isJailed(p)) return;
        e.setCancelled(true);
        p.sendMessage(msg.msg("messages.block_place", "&c수감 중에는 블록을 설치할 수 없습니다."));
    }

    // 보트/수레 등 설치 시도 차단 (아이템 사용으로 스폰되는 엔티티)
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onInteractForSpawnables(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        if (!isJailed(p)) return;

        // 메인핸드만 처리(오프핸드 중복 방지)
        if (e.getHand() != EquipmentSlot.HAND) return;

        ItemStack item = e.getItem();
        if (item == null) return;

        Material t = item.getType();
        String name = t.name();

        // 보트 전종류 + 체스트 보트
        boolean isBoat = name.endsWith("_BOAT");
        // 마인카트 전종류
        boolean isMinecart = name.endsWith("MINECART");
        // 침대 우클릭(침대는 블록 우클릭 이벤트로도 잡히는데, 여기선 아이템으로 침대 설치 방지도 커버)
        boolean isBedItem = name.endsWith("_BED");
        // 버릇 악용 방지: 앵커/침대 상호작용 등은 아래 onRightClickBlock에서 추가로 차단

        if (isBoat || isMinecart || isBedItem) {
            e.setCancelled(true);
            // 구체 메시지 분기
            if (isBoat || isMinecart) {
                p.sendMessage(msg.msg("messages.block_vehicle_interact", "&c수감 중에는 탈것을 사용할 수 없습니다."));
            } else if (isBedItem) {
                p.sendMessage(msg.msg("messages.block_bed", "&c수감 중에는 침대를 사용할 수 없습니다."));
            }
        }
    }

    // 블록 우클릭 상호작용: 침대/리스폰앵커 등 탈출·스폰설정 지름길 차단
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onRightClickBlock(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        Player p = e.getPlayer();
        if (!isJailed(p)) return;

        Block b = e.getClickedBlock();
        if (b == null) return;

        Material type = b.getType();
        String name = type.name();

        // 침대 블록 전종류
        if (name.endsWith("_BED")) {
            e.setCancelled(true);
            p.sendMessage(msg.msg("messages.block_bed", "&c수감 중에는 침대를 사용할 수 없습니다."));
            return;
        }

        // 리스폰 앵커 (네더 등)
        if (type == Material.RESPAWN_ANCHOR) {
            e.setCancelled(true);
            p.sendMessage(msg.msg("messages.block_anchor", "&c수감 중에는 리스폰 앵커를 사용할 수 없습니다."));
            return;
        }

        // (선택) 문/레버/버튼/플레이트 등 상호작용도 막고 싶다면 주석 해제
        /*
        if (type.name().endsWith("_DOOR") || type.name().endsWith("_BUTTON") ||
            type.name().endsWith("_PRESSURE_PLATE") || type.name().contains("LEVER")) {
            e.setCancelled(true);
            p.sendMessage(msg.msg("messages.block_interact", "&c수감 중에는 상호작용을 할 수 없습니다."));
        }
        */
    }

    // 엔티티 우클릭: 차량(보트/마인카트/말 등) 탑승 시도 차단
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onEntityInteract(PlayerInteractEntityEvent e) {
        Player p = e.getPlayer();
        if (!isJailed(p)) return;

        if (e.getRightClicked() instanceof Vehicle) {
            e.setCancelled(true);
            p.sendMessage(msg.msg("messages.block_vehicle_interact", "&c수감 중에는 탈것을 사용할 수 없습니다."));
        }
    }

    // 차량 탑승 시도 자체 차단(일부 케이스 보강)
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onVehicleEnter(VehicleEnterEvent e) {
        if (!(e.getEntered() instanceof Player p)) return;
        if (!isJailed(p)) return;

        e.setCancelled(true);
        p.sendMessage(msg.msg("messages.block_vehicle_interact", "&c수감 중에는 탈것을 사용할 수 없습니다."));
    }

    // 버킷 사용(물/용암)으로 탈출 루트 만들기 방지
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onBucketEmpty(PlayerBucketEmptyEvent e) {
        Player p = e.getPlayer();
        if (!isJailed(p)) return;
        e.setCancelled(true);
        p.sendMessage(msg.msg("messages.block_bucket", "&c수감 중에는 양동이를 사용할 수 없습니다."));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onBucketFill(PlayerBucketFillEvent e) {
        Player p = e.getPlayer();
        if (!isJailed(p)) return;
        e.setCancelled(true);
        p.sendMessage(msg.msg("messages.block_bucket", "&c수감 중에는 양동이를 사용할 수 없습니다."));
    }

    // 리스폰 시 감옥 고정
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        if (!isJailed(p)) return;
        e.setRespawnLocation(jail.getJailLocation());
        plugin.getServer().getScheduler().runTask(plugin,
                () -> jail.internalTeleport(p, jail.getJailLocation()));
    }

    // 범위 이탈시 즉시 복귀
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onMove(PlayerMoveEvent e) {
        Player p = e.getPlayer();
        if (!isJailed(p)) return;

        if (e.getFrom().getBlockX() == e.getTo().getBlockX() &&
                e.getFrom().getBlockY() == e.getTo().getBlockY() &&
                e.getFrom().getBlockZ() == e.getTo().getBlockZ()) return;

        double radius = jail.getJailRadius();
        if (radius <= 0) return;

        if (e.getTo().distanceSquared(jail.getJailLocation()) > radius * radius) {
            jail.internalTeleport(p, jail.getJailLocation());
            p.sendMessage(
                    msg.msg("messages.out_of_bounds",
                            "&c감옥을 벗어날 수 없습니다. (반경 &e{radius}&c)",
                            Map.of("radius", String.valueOf(radius)))
            );
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onDeath(PlayerDeathEvent e) {
        if (!isJailed(e.getEntity())) return;
        e.setDeathMessage(null);
    }
}
