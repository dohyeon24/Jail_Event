package org.Jail_Event.jail_Event;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public class Jail_Event implements Listener {

    private final JavaPlugin plugin;
    private final JailManager jail;
    private final MessageUtil msg;
    private final NamespacedKey jailKey;

    public Jail_Event(JavaPlugin plugin, JailManager jailManager, MessageUtil msg) {
        this.plugin = plugin;
        this.jail = jailManager;
        this.msg = msg;
        this.jailKey = new NamespacedKey(plugin, "jail_ticket");
    }

    private boolean isJailTicket(ItemStack stack) {
        if (stack == null || stack.getType() != Material.BOOK) return false;
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) return false;
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        return pdc.has(jailKey, PersistentDataType.BYTE);
    }

    @EventHandler
    public void onPlayerHitWithJailBook(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player attacker)) return;
        if (!(event.getEntity() instanceof Player target)) return;

        ItemStack item = attacker.getInventory().getItemInMainHand();
        if (!isJailTicket(item)) return;

        // 감옥권 1개 소모
        if (item.getAmount() <= 1) attacker.getInventory().setItemInMainHand(null);
        else item.setAmount(item.getAmount() - 1);

        // ★ 여기서 반드시 수감 상태로 등록해야 가드가 작동함
        int duration = Math.max(1, jail.getJailDurationSeconds());
        jail.jail(target, duration);

        attacker.sendMessage(Component.text(target.getName() + "님을 감옥으로 보냈습니다.", NamedTextColor.GREEN));
    }
}
