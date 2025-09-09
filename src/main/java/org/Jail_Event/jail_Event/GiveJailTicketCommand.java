package org.Jail_Event.jail_Event;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public class GiveJailTicketCommand implements CommandExecutor {

    private final JavaPlugin plugin;
    private final NamespacedKey jailKey;

    public GiveJailTicketCommand(JavaPlugin plugin) {
        this.plugin = plugin;
        this.jailKey = new NamespacedKey(plugin, "jail_ticket");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("플레이어만 사용할 수 있습니다.");
            return true;
        }

        ItemStack book = new ItemStack(Material.BOOK);
        ItemMeta meta = book.getItemMeta();
        meta.displayName(Component.text("[감옥권]", NamedTextColor.WHITE));
        meta.getPersistentDataContainer().set(jailKey, org.bukkit.persistence.PersistentDataType.BYTE, (byte) 1);
        book.setItemMeta(meta);

        player.getInventory().addItem(book);
        player.sendMessage(Component.text("감옥권을 지급했습니다.", NamedTextColor.GREEN));
        return true;
    }
}
