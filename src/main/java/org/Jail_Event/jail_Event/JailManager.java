package org.Jail_Event.jail_Event;

import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;

public class JailManager {

    private final JavaPlugin plugin;
    private final MessageUtil msg;

    // 감옥 관리
    private final Map<UUID, Location> returnLocations = new HashMap<>();
    private final Map<UUID, Long> releaseAtEpoch = new HashMap<>();
    private final Map<UUID, BukkitRunnable> countdownTasks = new HashMap<>();

    // 내부 텔레포트 허용(보안 가드 우회용)
    private final Set<UUID> teleportBypassOnce = Collections.synchronizedSet(new HashSet<>());

    // ★ MessageUtil을 받는 생성자
    public JailManager(JavaPlugin plugin, MessageUtil msg) {
        this.plugin = plugin;
        this.msg = msg;
    }

    // (호환용) 예전 생성자도 유지하고 싶다면 주석 해제
    // public JailManager(JavaPlugin plugin) { this(plugin, new MessageUtil(plugin)); }

    // ====== 설정 로드 ======

    public Location getJailLocation() {
        ConfigurationSection sec = plugin.getConfig().getConfigurationSection("jail");
        if (sec == null) {
            World world = Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().get(0);
            if (world == null) throw new IllegalStateException("No worlds loaded.");
            return new Location(world, 100, 64, 100);
        }
        String worldName = sec.getString("world", "world");
        World w = Bukkit.getWorld(worldName);
        if (w == null) w = Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().get(0);
        if (w == null) throw new IllegalStateException("No worlds loaded.");

        double x = sec.getDouble("x", 100);
        double y = sec.getDouble("y", 64);
        double z = sec.getDouble("z", 100);
        float yaw = (float) sec.getDouble("yaw", 0.0);
        float pitch = (float) sec.getDouble("pitch", 0.0);
        return new Location(w, x, y, z, yaw, pitch);
    }

    public int getJailDurationSeconds() {
        return plugin.getConfig().getInt("jail.duration_seconds", 120);
    }

    public double getJailRadius() {
        return plugin.getConfig().getDouble("jail.radius", 5.0); // 반경 밖으로 벗어나면 되돌림
    }

    public Set<String> getBlockedCommandRoots() {
        List<String> list = plugin.getConfig().getStringList("jail.blocked_commands");
        if (list == null || list.isEmpty()) {
            list = Arrays.asList(
                    "tpa","tpahere","tpaccept","tpdeny","etpa","etpahere","etpaccept","etpdeny",
                    "home","sethome","delhome","spawn","back","warp","rtp","wild","hub","lobby",
                    "tp","teleport","mvtp","suicide","kill","unstuck","escape"
            );
        }
        // 소문자로 통일
        Set<String> s = new HashSet<>();
        for (String it : list) s.add(it.toLowerCase(Locale.ROOT));
        return s;
    }

    public boolean blockEnderPearl() { return plugin.getConfig().getBoolean("jail.block_ender_pearl", true); }
    public boolean blockChorusFruit() { return plugin.getConfig().getBoolean("jail.block_chorus_fruit", true); }
    public boolean blockPortals() { return plugin.getConfig().getBoolean("jail.block_portals", true); }

    // ====== 상태 ======

    public boolean isJailed(UUID uuid) {
        return releaseAtEpoch.containsKey(uuid);
    }

    public long secondsLeft(UUID uuid) {
        Long at = releaseAtEpoch.get(uuid);
        if (at == null) return 0;
        long now = System.currentTimeMillis();
        long ms = at - now;
        return Math.max(0, ms / 1000);
    }

    // ====== 동작 ======

    public void jail(Player target, int durationSeconds) {
        if (durationSeconds <= 0) durationSeconds = getJailDurationSeconds();

        // 원위치 저장
        returnLocations.put(target.getUniqueId(), target.getLocation().clone());
        long releaseAt = System.currentTimeMillis() + durationSeconds * 1000L;
        releaseAtEpoch.put(target.getUniqueId(), releaseAt);

        // 감옥으로 이동(보안가드 우회)
        internalTeleport(target, getJailLocation());

        // 수감 멘트 (config 기반)
        target.sendMessage(
                msg.msg("messages.jailed", "&c당신은 감옥에 수감되었습니다! (&e{seconds}&c초)",
                        Map.of("seconds", String.valueOf(durationSeconds)))
        );

        // 카운트다운 액션바 (config 기반)
        BukkitRunnable task = new BukkitRunnable() {
            @Override
            public void run() {
                if (!target.isOnline() || !isJailed(target.getUniqueId())) {
                    cancel();
                    return;
                }
                long left = secondsLeft(target.getUniqueId());
                if (left <= 0) {
                    release(target);
                    cancel();
                    return;
                }
                Component bar = msg.msg(
                        "messages.actionbar_countdown",
                        "&e감옥에서 풀리기까지 남은 시간: &c{seconds}초",
                        Map.of("seconds", String.valueOf(left))
                );
                target.sendActionBar(bar);
            }
        };
        task.runTaskTimer(plugin, 0L, 20L);
        countdownTasks.put(target.getUniqueId(), task);
    }

    public void release(Player p) {
        UUID id = p.getUniqueId();

        // 상태 해제
        releaseAtEpoch.remove(id);
        BukkitRunnable t = countdownTasks.remove(id);
        if (t != null) t.cancel();

        Location back = returnLocations.remove(id);
        if (back == null) back = p.getWorld().getSpawnLocation();

        internalTeleport(p, back);

        // 해제 멘트 (config 기반)
        p.sendMessage(msg.msg("messages.released", "&a당신은 감옥에서 풀려났습니다."));
    }

    public void releaseAll() {
        for (UUID id : new HashSet<>(releaseAtEpoch.keySet())) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && p.isOnline()) release(p);
            else {
                // 오프라인이면 기록만 청소
                releaseAtEpoch.remove(id);
                BukkitRunnable t = countdownTasks.remove(id);
                if (t != null) t.cancel();
                returnLocations.remove(id);
            }
        }
    }

    // 내부 텔레포트: 다음 한 번의 텔레포트만 가드 우회
    public void internalTeleport(Player p, Location to) {
        teleportBypassOnce.add(p.getUniqueId());
        p.teleport(to);
        // 2틱 뒤 자동 제거(안전망)
        new BukkitRunnable() {
            @Override public void run() { teleportBypassOnce.remove(p.getUniqueId()); }
        }.runTaskLater(plugin, 2L);
    }

    public boolean consumeBypassIfPresent(UUID id) {
        return teleportBypassOnce.remove(id);
    }
}
